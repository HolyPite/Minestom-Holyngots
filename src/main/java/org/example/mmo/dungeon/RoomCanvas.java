package org.example.mmo.dungeon;

import net.minestom.server.instance.block.Block;
import org.example.mmo.dungeon.RoomScan.Facing;

import java.util.List;

/**
 * A room being sculpted by {@link CaverneWorldGenerator}: a block grid the size of the room's inner box, plus
 * the cells decoration must leave alone (door tunnels, holes, walking paths). Starts as solid {@link #ROCK},
 * which the painter turns into the style's blocks where it shows.
 */
final class RoomCanvas {

    /** Unpainted rock: painted where it touches air, plain stone where hidden. */
    static final Block ROCK = Block.BEDROCK;

    final int sx, sy, sz;
    private final long seed;
    private final Block[] blocks;
    /** Cells nothing may be added to (tunnels, holes, stairs). */
    private final boolean[] keep;
    /** Columns where nothing may block the way (door → centre paths). */
    private final boolean[] path;

    RoomCanvas(int sx, int sy, int sz, long seed) {
        this.sx = sx;
        this.sy = sy;
        this.sz = sz;
        this.seed = seed;
        this.blocks = new Block[sx * sy * sz];
        this.keep = new boolean[sx * sy * sz];
        this.path = new boolean[sx * sz];
        java.util.Arrays.fill(blocks, ROCK);
    }

    boolean in(int x, int y, int z) {
        return x >= 0 && y >= 0 && z >= 0 && x < sx && y < sy && z < sz;
    }

    private int index(int x, int y, int z) {
        return (y * sz + z) * sx + x;
    }

    Block get(int x, int y, int z) {
        return in(x, y, z) ? blocks[index(x, y, z)] : ROCK;
    }

    void set(int x, int y, int z, Block block) {
        if (in(x, y, z)) blocks[index(x, y, z)] = block;
    }

    void fill(int x1, int y1, int z1, int x2, int y2, int z2, Block block) {
        for (int y = Math.min(y1, y2); y <= Math.max(y1, y2); y++) {
            for (int z = Math.min(z1, z2); z <= Math.max(z1, z2); z++) {
                for (int x = Math.min(x1, x2); x <= Math.max(x1, x2); x++) set(x, y, z, block);
            }
        }
    }

    boolean air(int x, int y, int z) {
        return in(x, y, z) && get(x, y, z).air();
    }

    /** Something one can stand on or that holds a hanging block. */
    boolean solid(int x, int y, int z) {
        return get(x, y, z).solid();
    }

    void keep(int x, int y, int z) {
        if (in(x, y, z)) keep[index(x, y, z)] = true;
    }

    boolean kept(int x, int y, int z) {
        return in(x, y, z) && keep[index(x, y, z)];
    }

    void markPath(int x, int z) {
        if (x >= 0 && z >= 0 && x < sx && z < sz) path[z * sx + x] = true;
    }

    boolean onPath(int x, int z) {
        return x >= 0 && z >= 0 && x < sx && z < sz && path[z * sx + x];
    }

    /** Free for decoration: air, not kept. */
    boolean free(int x, int y, int z) {
        return air(x, y, z) && !kept(x, y, z);
    }

    /** Distance to the nearest side face of the box. */
    int edge(int x, int z) {
        return Math.min(Math.min(x, sx - 1 - x), Math.min(z, sz - 1 - z));
    }

    /** Row of the floor block under the first air of the column, or -1. */
    int floorAt(int x, int z) {
        for (int y = 1; y < sy; y++) if (air(x, y, z) && solid(x, y - 1, z)) return y - 1;
        return -1;
    }

    /** Air cells straight below (x, y, z), itself included. */
    int clearanceDown(int x, int y, int z) {
        int n = 0;
        while (air(x, y - n, z)) n++;
        return n;
    }

    /** Horizontal distance (up to 3) to the nearest solid block at this height. */
    int wallDistance(int x, int y, int z) {
        for (int r = 1; r <= 3; r++) {
            for (int dx = -r; dx <= r; dx++) {
                for (int dz = -r; dz <= r; dz++) {
                    if (Math.max(Math.abs(dx), Math.abs(dz)) == r && solid(x + dx, y, z + dz)) return r;
                }
            }
        }
        return 4;
    }

    // ---- randomness: deterministic per room and position ----

    double rand(int x, int y, int z, int salt) {
        long h = seed * 0x9E3779B97F4A7C15L + x * 0x632BE59BD9B4E019L + y * 0x85157AF5L + z * 0xC2B2AE3D27D4EB4FL + salt * 0x27D4EB2F165667C5L;
        h ^= h >>> 33;
        h *= 0xFF51AFD7ED558CCDL;
        h ^= h >>> 33;
        h *= 0xC4CEB9FE1A85EC53L;
        h ^= h >>> 33;
        return (h >>> 11) * 0x1.0p-53;
    }

    /** Smooth value noise in [0, 1). */
    double noise(double x, double y, double z, int salt) {
        int x0 = (int) Math.floor(x), y0 = (int) Math.floor(y), z0 = (int) Math.floor(z);
        double fx = smooth(x - x0), fy = smooth(y - y0), fz = smooth(z - z0);
        double v = 0;
        for (int i = 0; i < 8; i++) {
            int dx = i & 1, dy = (i >> 1) & 1, dz = (i >> 2) & 1;
            double w = (dx == 1 ? fx : 1 - fx) * (dy == 1 ? fy : 1 - fy) * (dz == 1 ? fz : 1 - fz);
            v += w * rand(x0 + dx, y0 + dy, z0 + dz, salt);
        }
        return v;
    }

    private static double smooth(double t) {
        return t * t * (3 - 2 * t);
    }

    // ---- block helpers ----

    /** A weighted list of blocks, picked by a value in [0, 1). */
    record Palette(List<Block> blocks, double[] cumulative) {
        static Palette of(Object... blockThenWeight) {
            List<Block> list = new java.util.ArrayList<>();
            double[] cum = new double[blockThenWeight.length / 2];
            double total = 0;
            for (int i = 0; i < blockThenWeight.length; i += 2) {
                list.add((Block) blockThenWeight[i]);
                total += ((Number) blockThenWeight[i + 1]).doubleValue();
                cum[i / 2] = total;
            }
            for (int i = 0; i < cum.length; i++) cum[i] /= total;
            return new Palette(list, cum);
        }

        Block pick(double v) {
            for (int i = 0; i < cumulative.length; i++) if (v < cumulative[i]) return blocks.get(i);
            return blocks.getLast();
        }
    }

    /** Picks from a palette in patches (noise) with a little speckle, so materials come in veins and spots. */
    Block patch(Palette palette, int x, int y, int z, int salt) {
        double n = noise(x * 0.21, y * 0.21, z * 0.21, salt);
        // Stretch the noise (mostly around 0.5) back over [0, 1).
        double v = Math.clamp((n - 0.5) * 2.2 + 0.5 + (rand(x, y, z, salt + 1) - 0.5) * 0.35, 0, 0.999);
        return palette.pick(v);
    }

    /** A stalactite ({@code down}) hanging from (x, y, z) or a stalagmite rising from it, {@code length} blocks. */
    void dripstone(int x, int y, int z, int length, boolean down) {
        String dir = down ? "down" : "up";
        for (int i = 0; i < length; i++) {
            String thickness;
            int fromTip = length - 1 - i;
            if (fromTip == 0) thickness = "tip";
            else if (fromTip == 1) thickness = "frustum";
            else if (i == 0) thickness = "base";
            else thickness = "middle";
            set(x, down ? y - i : y + i, z, Block.POINTED_DRIPSTONE.withProperties(java.util.Map.of("thickness", thickness, "vertical_direction", dir)));
        }
    }

    /** Glow lichen on the solid faces around an air cell; false if none. */
    boolean lichen(int x, int y, int z) {
        Block b = Block.GLOW_LICHEN;
        boolean any = false;
        for (Facing f : Facing.values()) {
            if (solid(x + f.dx, y + f.dy, z + f.dz)) {
                b = b.withProperty(f.name().toLowerCase(), "true");
                any = true;
            }
        }
        if (any) set(x, y, z, b);
        return any;
    }

    static Block light(int level) {
        return Block.LIGHT.withProperty("level", String.valueOf(level));
    }
}
