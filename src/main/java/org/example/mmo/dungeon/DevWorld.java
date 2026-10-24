package org.example.mmo.dungeon;

import net.kyori.adventure.nbt.CompoundBinaryTag;
import net.kyori.adventure.nbt.TagStringIO;
import net.minestom.server.MinecraftServer;
import net.minestom.server.instance.InstanceContainer;
import net.minestom.server.instance.anvil.AnvilLoader;
import net.minestom.server.instance.block.Block;
import org.example.config.ConfigService;
import org.example.mmo.dungeon.DungeonTuning.Dungeon;
import org.example.mmo.dungeon.DungeonTuning.Room;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.StringJoiner;
import java.util.TreeMap;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Stream;

/**
 * Output of the dev world generators ({@link TestWorldGenerator}, {@link CaverneWorldGenerator}): a build world
 * {@code worlds/<name>} written through Minestom for the server, and the same blocks as a singleplayer datapack
 * {@code worlds/<name>/datapacks/<name>} — the vanilla client may refuse region files written by Minestom and
 * regenerate them, commands always work.
 */
final class DevWorld {

    /** Commands per function file: a function runs within one tick, and the game caps a tick's command chain. */
    private static final int COMMANDS_PER_PART = 20_000;
    private static final int FILL_LIMIT = 32_768;

    private final String name;
    private final Path folder;
    private final InstanceContainer instance;
    /** Blocks for the datapack, sorted by y, z, x so rows of identical blocks merge into {@code /fill}s. */
    private final TreeMap<Long, Block> placed = new TreeMap<>();
    private final List<String> clears = new ArrayList<>();
    private int minX = Integer.MAX_VALUE, minZ = Integer.MAX_VALUE, maxX = Integer.MIN_VALUE, maxZ = Integer.MIN_VALUE;

    private DevWorld(String name, Path folder, InstanceContainer instance) {
        this.name = name;
        this.folder = folder;
        this.instance = instance;
    }

    /**
     * Wipes {@code worlds/<name>} and opens it, with a superflat ground over x, z ∈ [-16, max + 16].
     * {@code MinecraftServer.init()} must have run.
     */
    @SuppressWarnings("removal")
    static DevWorld create(String name, int maxX, int maxZ) throws IOException {
        Path folder = Path.of("worlds", name);
        if (Files.exists(folder)) {
            try (Stream<Path> walk = Files.walk(folder)) {
                walk.sorted(Comparator.reverseOrder()).forEach(p -> {
                    if (!p.toFile().delete()) System.out.println("Impossible d'effacer " + p + " (serveur lancé ?) : les salles sont réécrites par-dessus.");
                });
            }
        }
        InstanceContainer instance = MinecraftServer.getInstanceManager().createInstanceContainer(new AnvilLoader(folder));
        List<CompletableFuture<?>> loads = new ArrayList<>();
        for (int cx = -1; cx <= (maxX >> 4) + 1; cx++) {
            for (int cz = -1; cz <= (maxZ >> 4) + 1; cz++) loads.add(instance.loadChunk(cx, cz));
        }
        CompletableFuture.allOf(loads.toArray(CompletableFuture[]::new)).join();
        // Superflat ground, as in a default flat world (the datapack goes into one, so it is not in the commands).
        for (int bx = -16; bx < ((maxX >> 4) + 2) * 16; bx++) {
            for (int bz = -16; bz < ((maxZ >> 4) + 2) * 16; bz++) {
                instance.setBlock(bx, -64, bz, Block.BEDROCK);
                instance.setBlock(bx, -63, bz, Block.DIRT);
                instance.setBlock(bx, -62, bz, Block.DIRT);
                instance.setBlock(bx, -61, bz, Block.GRASS_BLOCK);
            }
        }
        return new DevWorld(name, folder, instance);
    }

    void set(int x, int y, int z, Block block) {
        instance.setBlock(x, y, z, block);
        placed.put(key(x, y, z), block);
        extend(x, z);
    }

    /** Empties a box (an old copy of the world may still be there): done first by the datapack, before any block. */
    void clear(int x1, int y1, int z1, int x2, int y2, int z2) {
        for (int y = y1; y <= y2; y++) {
            for (int z = z1; z <= z2; z++) {
                for (int x = x1; x <= x2; x++) instance.setBlock(x, y, z, Block.AIR);
            }
        }
        int layer = (x2 - x1 + 1) * (z2 - z1 + 1);
        int step = Math.max(1, FILL_LIMIT / layer);
        for (int y = y1; y <= y2; y += step) {
            clears.add("fill " + x1 + " " + y + " " + z1 + " " + x2 + " " + Math.min(y2, y + step - 1) + " " + z2 + " minecraft:air");
        }
        extend(x1, z1);
        extend(x2, z2);
    }

    void save() {
        instance.saveChunksToStorage().join();
    }

    /**
     * Writes the datapack: {@code /function donjon:<function>} forceloads the area, then builds it in parts,
     * one per tick. Returns its folder.
     */
    Path writeDatapack(String function, String doneMessage) throws IOException {
        List<String> commands = new ArrayList<>(clears);
        Map.Entry<Long, Block> run = null;
        int runLength = 0;
        for (Map.Entry<Long, Block> e : placed.entrySet()) {
            if (run != null && e.getKey() == run.getKey() + runLength && sameRow(run.getKey(), e.getKey())
                    && e.getValue().equals(run.getValue()) && e.getValue().nbt() == null) {
                runLength++;
                continue;
            }
            if (run != null) emit(commands, run, runLength);
            run = e;
            runLength = 1;
        }
        if (run != null) emit(commands, run, runLength);

        List<String> forceload = new ArrayList<>();
        // A forceload covers at most 256 chunks: one strip of chunk columns per command.
        int cx1 = Math.floorDiv(minX, 16), cx2 = Math.floorDiv(maxX, 16), cz1 = Math.floorDiv(minZ, 16), cz2 = Math.floorDiv(maxZ, 16);
        int width = Math.max(1, 256 / (cz2 - cz1 + 1));
        for (int cx = cx1; cx <= cx2; cx += width) {
            forceload.add(cx * 16 + " " + cz1 * 16 + " " + (Math.min(cx2, cx + width - 1) * 16 + 15) + " " + (cz2 * 16 + 15));
        }

        Path pack = folder.resolve("datapacks").resolve(name);
        Path functions = pack.resolve("data").resolve("donjon").resolve("function");
        Files.createDirectories(functions);
        Files.writeString(pack.resolve("pack.mcmeta"), """
                {
                  "pack": {
                    "description": "Holyngots : salles de %s (/function donjon:%s)",
                    "min_format": 88,
                    "max_format": 999
                  }
                }
                """.formatted(name, function));
        int parts = Math.max(1, (commands.size() + COMMANDS_PER_PART - 1) / COMMANDS_PER_PART);
        List<String> start = new ArrayList<>();
        for (String area : forceload) start.add("forceload add " + area);
        start.add("tellraw @s {\"text\":\"Chargement de la zone, construction dans 3 s (" + parts + " étapes)…\",\"color\":\"gray\"}");
        start.add("schedule function donjon:" + function + "_1 60t");
        Files.write(functions.resolve(function + ".mcfunction"), start);
        try (Stream<Path> old = Files.list(functions)) {
            for (Path p : old.toList()) if (p.getFileName().toString().matches(function + "_\\d+\\.mcfunction|" + function + "_construire\\.mcfunction")) Files.delete(p);
        }
        for (int i = 0; i < parts; i++) {
            List<String> part = new ArrayList<>(commands.subList(i * COMMANDS_PER_PART, Math.min(commands.size(), (i + 1) * COMMANDS_PER_PART)));
            if (i + 1 < parts) {
                part.add("schedule function donjon:" + function + "_" + (i + 2) + " 2t");
            } else {
                for (String area : forceload) part.add("forceload remove " + area);
                part.add("tellraw @a {\"text\":\"" + doneMessage + "\",\"color\":\"green\"}");
            }
            Files.write(functions.resolve(function + "_" + (i + 1) + ".mcfunction"), part);
        }
        return pack;
    }

    /** Declares {@code rooms} as dungeon {@code id} in {@code donjons.json5}, keeping its other settings. Returns an error or null. */
    static String declare(String id, String displayName, String world, String wallBlock, List<Room> rooms) {
        DungeonTuning[] loaded = {new DungeonTuning()};
        ConfigService.register("donjons.json5", DungeonTuning.class, t -> loaded[0] = t);
        DungeonTuning tuning = loaded[0];
        Dungeon d = tuning.dungeons.get(id);
        if (d == null) {
            d = new Dungeon(displayName, world);
            tuning.dungeons.put(id, d);
        }
        d.name = displayName;
        d.world = world;
        d.wallBlock = wallBlock;
        d.rooms = rooms;
        return ConfigService.save("donjons.json5", tuning);
    }

    private void emit(List<String> commands, Map.Entry<Long, Block> run, int length) {
        Block block = run.getValue();
        if (block.air()) return;
        long k = run.getKey();
        int x = x(k), y = y(k), z = z(k);
        commands.add(length == 1
                ? "setblock " + x + " " + y + " " + z + " " + state(block)
                : "fill " + x + " " + y + " " + z + " " + (x + length - 1) + " " + y + " " + z + " " + state(block));
    }

    static String state(Block block) {
        StringBuilder sb = new StringBuilder(block.name());
        if (!block.properties().isEmpty()) {
            StringJoiner props = new StringJoiner(",", "[", "]");
            block.properties().forEach((k, v) -> props.add(k + "=" + v));
            sb.append(props);
        }
        CompoundBinaryTag nbt = block.nbt();
        if (nbt != null) {
            try {
                sb.append(TagStringIO.tagStringIO().asString(nbt.remove("id")));
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        }
        return sb.toString();
    }

    private void extend(int x, int z) {
        minX = Math.min(minX, x);
        maxX = Math.max(maxX, x);
        minZ = Math.min(minZ, z);
        maxZ = Math.max(maxZ, z);
    }

    // Key: y (11 bits) | z (26 bits) | x (26 bits), all offset to stay positive, so the natural order is y, z, x.
    private static long key(int x, int y, int z) {
        return ((long) (y + 1024) << 52) | ((long) (z + (1 << 25)) << 26) | (x + (1 << 25));
    }

    private static int x(long k) {
        return (int) (k & ((1 << 26) - 1)) - (1 << 25);
    }

    private static int z(long k) {
        return (int) ((k >> 26) & ((1 << 26) - 1)) - (1 << 25);
    }

    private static int y(long k) {
        return (int) (k >> 52) - 1024;
    }

    private static boolean sameRow(long a, long b) {
        return a >> 26 == b >> 26;
    }
}
