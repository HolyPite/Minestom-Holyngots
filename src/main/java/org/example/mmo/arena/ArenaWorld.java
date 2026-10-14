package org.example.mmo.arena;

import net.kyori.adventure.key.Key;
import net.minestom.server.MinecraftServer;
import net.minestom.server.instance.Chunk;
import net.minestom.server.instance.ChunkLoader;
import net.minestom.server.instance.Instance;
import net.minestom.server.instance.InstanceContainer;
import net.minestom.server.instance.LightingChunk;
import net.minestom.server.instance.anvil.AnvilLoader;
import net.minestom.server.instance.block.Block;
import net.minestom.server.instance.generator.GenerationUnit;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Creates the arena instance: the hand-built map named by {@code arene.json5 → place.world}
 * (loaded read-only from {@code worlds/}), or, when none is set or found, a procedural fallback —
 * a round pit with 4 pillars, a wall pierced by 4 gates and a gallery all around. Never saved.
 * The positions players and mobs use come from {@code place.*}, whose defaults match the fallback.
 *
 * <pre>
 *  y=70  gallery (players arrive here)        parapet  ▏  outer wall
 *  y=64  pit floor (combat)   pillars at r=10    wall r∈(20,22], gates at 0/90/180/270°
 * </pre>
 */
final class ArenaWorld {

    private static final Logger LOG = LoggerFactory.getLogger(ArenaWorld.class);

    private static final int R = 20;                 // pit radius
    private static final int FLOOR_Y = 64;           // y players stand on in the pit
    private static final int GALLERY_Y = 70;         // y players stand on in the gallery
    private static final int WALL_OUT = R + 2;
    private static final int GALLERY_OUT = R + 6;
    private static final int OUTER_WALL = R + 7;
    private static final double PILLAR_RING = R / 2.0;
    private static final double PILLAR_RADIUS = 1.6;
    private static final double[] GATE_ANGLES = {0, 90, 180, 270};
    private static final int BELL_X = 2, BELL_Z = -(R + 4);

    private ArenaWorld() {}

    /** @return the instance and whether it is the hand-built map */
    static Result create(ArenaTuning.Place place) {
        InstanceContainer instance = MinecraftServer.getInstanceManager().createInstanceContainer();
        instance.setChunkSupplier(LightingChunk::new);
        ChunkLoader map = place.world == null || place.world.isBlank() ? null : readOnlyMap(place.world.trim());
        if (map != null) {
            instance.setChunkLoader(map);
        } else {
            instance.setChunkLoader(ChunkLoader.noop());
            instance.setGenerator(ArenaWorld::generate);
        }
        instance.enableAutoChunkLoad(true);
        return new Result(instance, map != null);
    }

    record Result(InstanceContainer instance, boolean handBuilt) {}

    /** Anvil loader for {@code worlds/<name>} (legacy {@code region/} or 26.x {@code dimensions/} layout) that never writes. */
    private static ChunkLoader readOnlyMap(String name) {
        Path folder = Path.of("worlds", name);
        AnvilLoader anvil;
        if (Files.isDirectory(folder.resolve("region"))) {
            anvil = new AnvilLoader(folder);
        } else if (Files.isDirectory(folder.resolve("dimensions/minecraft/overworld/region"))) {
            anvil = new AnvilLoader(folder, Key.key("minecraft", "overworld"));
        } else {
            LOG.warn("Arena map '{}' not found (no region folder in {}) - falling back to the generated arena", name, folder.toAbsolutePath());
            return null;
        }
        return new ChunkLoader() {
            @Override
            public Chunk loadChunk(Instance instance, int chunkX, int chunkZ) {
                return anvil.loadChunk(instance, chunkX, chunkZ);
            }

            @Override
            public void loadInstance(Instance instance) {
                anvil.loadInstance(instance);
            }

            @Override
            public void saveChunk(Chunk chunk) {
                // read-only: blocks broken during a fight come back on restart
            }

            @Override
            public void saveInstance(Instance instance) {
            }
        };
    }

    private static void generate(GenerationUnit unit) {
        var start = unit.absoluteStart();
        var end = unit.absoluteEnd();
        var mod = unit.modifier();
        for (int x = start.blockX(); x < end.blockX(); x++) {
            for (int z = start.blockZ(); z < end.blockZ(); z++) {
                column(mod, x, z);
            }
        }
    }

    private static void column(net.minestom.server.instance.block.Block.Setter mod, int x, int z) {
        double cx = x + 0.5, cz = z + 0.5;
        double r = Math.hypot(cx, cz);
        if (r > OUTER_WALL) return;

        if (r <= R) {
            for (int y = 58; y < FLOOR_Y - 1; y++) mod.setBlock(x, y, z, Block.STONE);
            mod.setBlock(x, FLOOR_Y - 1, z, floorBlock(x, z, r, cx, cz));
            if (isPillar(cx, cz)) {
                for (int y = FLOOR_Y; y < GALLERY_Y; y++) mod.setBlock(x, y, z, Block.DEEPSLATE_TILES);
                mod.setBlock(x, GALLERY_Y - 1, z, Block.CHISELED_DEEPSLATE);
            }
            return;
        }

        if (r <= WALL_OUT) {
            for (int y = 58; y < GALLERY_Y; y++) mod.setBlock(x, y, z, Block.DEEPSLATE_BRICKS);
            if (inGate(cx, cz)) {
                for (int y = FLOOR_Y; y < FLOOR_Y + 4; y++) mod.setBlock(x, y, z, Block.AIR);
                mod.setBlock(x, FLOOR_Y - 1, z, Block.MUD_BRICKS);
                mod.setBlock(x, FLOOR_Y + 4, z, Block.CHISELED_DEEPSLATE);
            }
            if (r <= R + 1) {
                mod.setBlock(x, GALLERY_Y, z, Block.POLISHED_DEEPSLATE);   // parapet
                if (onAngle(cx, cz, 30, 2.5) && !inGate(cx, cz)) mod.setBlock(x, GALLERY_Y + 1, z, Block.CANDLE.withProperty("candles", "4"));
            }
            return;
        }

        if (r <= GALLERY_OUT) {
            for (int y = 58; y < GALLERY_Y; y++) mod.setBlock(x, y, z, Block.STONE_BRICKS);
            mod.setBlock(x, GALLERY_Y - 1, z, ((x * 31 + z * 17) & 7) == 0 ? Block.CRACKED_STONE_BRICKS : Block.POLISHED_ANDESITE);
            if (x == BELL_X && z == BELL_Z) mod.setBlock(x, GALLERY_Y, z, Block.BELL);
            return;
        }

        for (int y = 58; y < GALLERY_Y + 4; y++) mod.setBlock(x, y, z, Block.DEEPSLATE_BRICKS);
        if (onAngle(cx, cz, 45, 3.0)) mod.setBlock(x, GALLERY_Y + 2, z, Block.SOUL_LANTERN);
    }

    private static Block floorBlock(int x, int z, double r, double cx, double cz) {
        if (r > R - 1.5 && onAngle(cx, cz, 30, 1.5)) return Block.REDSTONE_LAMP;
        if (r < 2.5) return Block.CHISELED_STONE_BRICKS;
        int h = (x * 73856093) ^ (z * 19349663);
        return switch (Math.floorMod(h, 10)) {
            case 0, 1 -> Block.CRACKED_STONE_BRICKS;
            case 2 -> Block.MOSSY_STONE_BRICKS;
            case 3 -> Block.ANDESITE;
            default -> Block.STONE_BRICKS;
        };
    }

    private static boolean isPillar(double cx, double cz) {
        for (int i = 0; i < 4; i++) {
            double a = Math.toRadians(45 + 90 * i);
            if (Math.hypot(cx - Math.cos(a) * PILLAR_RING, cz - Math.sin(a) * PILLAR_RING) <= PILLAR_RADIUS) return true;
        }
        return false;
    }

    private static boolean inGate(double cx, double cz) {
        for (double deg : GATE_ANGLES) {
            double a = Math.toRadians(deg);
            double along = cx * Math.cos(a) + cz * Math.sin(a);
            double lateral = Math.abs(-cx * Math.sin(a) + cz * Math.cos(a));
            if (along > 0 && lateral <= 1.6) return true;
        }
        return false;
    }

    /** True near a ray every {@code stepDeg} degrees (within {@code width} blocks laterally). */
    private static boolean onAngle(double cx, double cz, double stepDeg, double width) {
        double deg = Math.toDegrees(Math.atan2(cz, cx));
        double nearest = Math.round(deg / stepDeg) * stepDeg;
        double a = Math.toRadians(nearest);
        double lateral = Math.abs(-cx * Math.sin(a) + cz * Math.cos(a));
        return lateral <= width / 2;
    }
}
