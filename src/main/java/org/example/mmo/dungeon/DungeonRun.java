package org.example.mmo.dungeon;

import net.minestom.server.MinecraftServer;
import net.minestom.server.coordinate.Pos;
import net.minestom.server.coordinate.Vec;
import net.minestom.server.instance.ChunkLoader;
import net.minestom.server.instance.InstanceContainer;
import net.minestom.server.instance.LightingChunk;
import net.minestom.server.instance.block.Block;
import net.minestom.server.instance.generator.GenerationUnit;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * One dungeon run: its own instance, built by a chunk generator that pastes the placed rooms, then the
 * blocks that wall up unused doors. Never saved. The first placement is the Gueule, at {@link #ORIGIN}.
 */
final class DungeonRun {

    /** Where the first room's minimum corner lands in the run instance. */
    static final Vec ORIGIN = new Vec(0, 64, 0);

    record Placement(RoomSnapshot room, Vec at) {}

    /** A marker of the run, in run coordinates. */
    record PlacedMarker(Vec pos, MarkerSpec spec) {}

    /** A placed room: its box in the run and its markers; it wakes up when a player first walks in. */
    static final class RunRoom {
        final String name;
        final DungeonTuning.RoomType type;
        final DungeonTuning.Box box;
        final List<PlacedMarker> markers;
        /** The liquid its water is tinted as (a basin room), or null. */
        final String liquid;
        volatile boolean active;
        /** The room it hangs from in the layout (null for the Gueule), and the door cell between them. */
        RunRoom parent;
        Vec entryDoor;
        /** Rooms from here to the nearest Estomac down its branch (1 = right before it), 0 = no smell. */
        int smell;
        volatile boolean corpsesLaid;

        RunRoom(String name, DungeonTuning.RoomType type, DungeonTuning.Box box, List<PlacedMarker> markers) {
            this.name = name;
            this.type = type;
            this.box = box;
            this.markers = markers;
            this.liquid = DungeonBasins.roomLiquid(type, markers);
        }
    }

    /** A {@code REPETE} mob sign of an awake room. */
    static final class Spawner {
        final RunRoom room;
        final MarkerSpec.Mob spec;
        final Vec pos;
        final List<net.minestom.server.entity.LivingEntity> alive = new java.util.ArrayList<>();
        long nextAt;
        boolean stopped;

        Spawner(RunRoom room, MarkerSpec.Mob spec, Vec pos, long nextAt) {
            this.room = room;
            this.spec = spec;
            this.pos = pos;
            this.nextAt = nextAt;
        }
    }

    final String dungeonId;
    final String dungeonName;
    final InstanceContainer instance;
    final Pos arrival;
    final List<Placement> placements;
    final Map<Vec, Block> fills;
    final long seed;
    /** Floor of the lowest room: falling far below it means a door open on the void. */
    final int lowestY;
    final Set<UUID> players = ConcurrentHashMap.newKeySet();   // everyone who entered this run
    final List<RunRoom> rooms;
    final Map<Vec, MarkerSpec.Chest> chests = new HashMap<>();
    /** Searched chests: chest → player → their chest inventory (absent = never opened). */
    final Map<Vec, Map<UUID, net.minestom.server.inventory.Inventory>> chestLoot = new ConcurrentHashMap<>();
    final List<Spawner> spawners = new java.util.concurrent.CopyOnWriteArrayList<>();
    /** Destroyed sources, by {@link #sourceKey} (a source name is only unique within its room: a template may be laid twice). */
    final Set<String> destroyedSources = ConcurrentHashMap.newKeySet();

    /** A source's identity in this run: its room, then the name its signs give it. Null for no name. */
    String sourceKey(RunRoom room, String name) {
        return name == null ? null : rooms.indexOf(room) + "/" + name;
    }
    final List<net.minestom.server.entity.LivingEntity> spawned = new java.util.concurrent.CopyOnWriteArrayList<>();
    volatile long emptySinceMs = -1;
    volatile boolean failed;
    final DungeonTuning.DungeonSize size;
    /** The group the run belongs to (its members may join it), -1 for a lone player. */
    volatile int groupId = -1;
    final long openedAtMs = System.currentTimeMillis();
    /** When the Guardian fell, or -1 (see {@link DungeonVictory}). */
    volatile long victoryAtMs = -1;
    /** Where the column of light out of the dungeon stands, once won. */
    volatile Vec exit;
    volatile net.minestom.server.entity.Entity exitLabel;
    /** Players who still have to get the Cœur's loot (handed out once they are not dying). */
    final Set<UUID> heartLoot = ConcurrentHashMap.newKeySet();
    /** Last closing reminder sent (seconds left), so each is sent once. */
    volatile int lastReminder = Integer.MAX_VALUE;
    final List<DungeonTraps.Trap> traps = new java.util.concurrent.CopyOnWriteArrayList<>();
    final List<DungeonBasins.Basin> basins = new java.util.concurrent.CopyOnWriteArrayList<>();
    final List<DisplayedSource> displayedSources = new java.util.concurrent.CopyOnWriteArrayList<>();
    /** Players who got the smell message, gas clouds drifting, next gas per Estomac room (see {@link DungeonStomach}). */
    final Set<UUID> smelled = ConcurrentHashMap.newKeySet();
    final List<DungeonStomach.Gas> gases = new java.util.concurrent.CopyOnWriteArrayList<>();
    final Map<RunRoom, Long> nextGasAt = new ConcurrentHashMap<>();
    /** Corpses laid, by sign position (their loot lives in {@link #chestLoot} under the same key), and their pieces. */
    final Map<Vec, DungeonCorpses.Corpse> corpses = new ConcurrentHashMap<>();
    final List<net.minestom.server.entity.Entity> corpseParts = new java.util.concurrent.CopyOnWriteArrayList<>();

    DungeonRun(String dungeonId, String dungeonName, DungeonTuning.DungeonSize size, List<Placement> placements, Map<Vec, Block> fills,
               long seed, List<RunRoom> rooms) {
        this.dungeonId = dungeonId;
        this.size = size;
        this.dungeonName = dungeonName;
        this.placements = List.copyOf(placements);
        this.fills = Map.copyOf(fills);
        this.seed = seed;
        this.rooms = List.copyOf(rooms);
        for (RunRoom room : rooms) {
            for (PlacedMarker m : room.markers) if (m.spec() instanceof MarkerSpec.Chest c) chests.put(m.pos(), c);
        }
        this.lowestY = placements.stream().mapToInt(p -> p.at().blockY()).min().orElse(ORIGIN.blockY());
        Placement first = placements.getFirst();
        this.arrival = first.room().arrival().add(first.at());
        this.instance = MinecraftServer.getInstanceManager().createInstanceContainer();
        instance.setChunkSupplier(LightingChunk::new);
        instance.setChunkLoader(ChunkLoader.noop());
        instance.setGenerator(this::generate);
        instance.enableAutoChunkLoad(true);
    }

    private void generate(GenerationUnit unit) {
        var start = unit.absoluteStart();
        var end = unit.absoluteEnd();
        for (Placement p : placements) {
            RoomSnapshot room = p.room();
            int ox = p.at().blockX(), oy = p.at().blockY(), oz = p.at().blockZ();
            int x0 = Math.max(start.blockX(), ox), x1 = Math.min(end.blockX(), ox + room.sizeX());
            int y0 = Math.max(start.blockY(), oy), y1 = Math.min(end.blockY(), oy + room.sizeY());
            int z0 = Math.max(start.blockZ(), oz), z1 = Math.min(end.blockZ(), oz + room.sizeZ());
            if (x0 >= x1 || y0 >= y1 || z0 >= z1) continue;
            for (int y = y0; y < y1; y++) {
                for (int z = z0; z < z1; z++) {
                    for (int x = x0; x < x1; x++) {
                        Block b = room.get(x - ox, y - oy, z - oz);
                        if (!b.air()) unit.modifier().setBlock(x, y, z, b);
                    }
                }
            }
        }
        // Basin rooms: their water takes the liquid's colour (one biome per liquid, cells of 4 blocks).
        for (RunRoom room : rooms) {
            var biome = DungeonBasins.biome(room.liquid);
            if (biome == null) continue;
            DungeonTuning.Box b = room.box;
            int x0 = Math.max(start.blockX(), b.minX()), x1 = Math.min(end.blockX() - 1, b.maxX());
            int y0 = Math.max(start.blockY(), b.minY()), y1 = Math.min(end.blockY() - 1, b.maxY());
            int z0 = Math.max(start.blockZ(), b.minZ()), z1 = Math.min(end.blockZ() - 1, b.maxZ());
            for (int y = y0; y <= y1; y++) {
                for (int z = z0; z <= z1; z++) {
                    for (int x = x0; x <= x1; x++) unit.modifier().setBiome(x, y, z, biome);
                }
            }
        }
        for (Map.Entry<Vec, Block> fill : fills.entrySet()) {
            Vec v = fill.getKey();
            if (v.blockX() >= start.blockX() && v.blockX() < end.blockX() && v.blockY() >= start.blockY() && v.blockY() < end.blockY()
                    && v.blockZ() >= start.blockZ() && v.blockZ() < end.blockZ()) {
                unit.modifier().setBlock(v.blockX(), v.blockY(), v.blockZ(), fill.getValue());
            }
        }
    }
}
