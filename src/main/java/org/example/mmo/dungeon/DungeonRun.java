package org.example.mmo.dungeon;

import net.minestom.server.MinecraftServer;
import net.minestom.server.coordinate.Pos;
import net.minestom.server.coordinate.Vec;
import net.minestom.server.instance.ChunkLoader;
import net.minestom.server.instance.InstanceContainer;
import net.minestom.server.instance.LightingChunk;
import net.minestom.server.instance.block.Block;
import net.minestom.server.instance.generator.GenerationUnit;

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
    volatile long emptySinceMs = -1;
    volatile boolean failed;

    DungeonRun(String dungeonId, String dungeonName, List<Placement> placements, Map<Vec, Block> fills, long seed) {
        this.dungeonId = dungeonId;
        this.dungeonName = dungeonName;
        this.placements = List.copyOf(placements);
        this.fills = Map.copyOf(fills);
        this.seed = seed;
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
        for (Map.Entry<Vec, Block> fill : fills.entrySet()) {
            Vec v = fill.getKey();
            if (v.blockX() >= start.blockX() && v.blockX() < end.blockX() && v.blockY() >= start.blockY() && v.blockY() < end.blockY()
                    && v.blockZ() >= start.blockZ() && v.blockZ() < end.blockZ()) {
                unit.modifier().setBlock(v.blockX(), v.blockY(), v.blockZ(), fill.getValue());
            }
        }
    }
}
