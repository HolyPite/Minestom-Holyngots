package org.example.mmo.dungeon;

import net.minestom.server.coordinate.Pos;
import net.minestom.server.instance.Instance;
import net.minestom.server.instance.block.Block;
import org.example.mmo.dungeon.DungeonTuning.Box;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;

/**
 * The blocks of one room, read once from the build world and pasted into run instances by their generator.
 * Side Jigsaws become the dungeon's wall block, vertical ones (holes) and marker signs become air: players never see them.
 */
record RoomSnapshot(String name, int sizeX, int sizeY, int sizeZ, Block[] blocks) {

    Block get(int x, int y, int z) {
        return blocks[(y * sizeZ + z) * sizeX + x];
    }

    /** Loads the chunks covering {@code box} in the build world, then copies its blocks. */
    static CompletableFuture<RoomSnapshot> capture(Instance build, String name, Box box, Block wall) {
        List<CompletableFuture<?>> chunks = new ArrayList<>();
        for (int cx = box.minX() >> 4; cx <= box.maxX() >> 4; cx++) {
            for (int cz = box.minZ() >> 4; cz <= box.maxZ() >> 4; cz++) {
                chunks.add(build.loadChunk(cx, cz));
            }
        }
        return CompletableFuture.allOf(chunks.toArray(CompletableFuture[]::new)).thenApply(v -> {
            int sx = box.sizeX(), sy = box.sizeY(), sz = box.sizeZ();
            Block[] blocks = new Block[sx * sy * sz];
            for (int y = 0; y < sy; y++) {
                for (int z = 0; z < sz; z++) {
                    for (int x = 0; x < sx; x++) {
                        Block b = build.getBlock(box.minX() + x, box.minY() + y, box.minZ() + z);
                        blocks[(y * sz + z) * sx + x] = clean(b, wall);
                    }
                }
            }
            return new RoomSnapshot(name, sx, sy, sz, blocks);
        });
    }

    private static Block clean(Block b, Block wall) {
        if (b.compare(Block.JIGSAW)) {
            // A vertical door marks a hole in the floor or ceiling; a side door sits in the floor.
            String o = b.getProperty("orientation");
            return o != null && (o.startsWith("up") || o.startsWith("down")) ? Block.AIR : wall;
        }
        // Marker signs vanish; a sign whose first line is not in brackets is decoration and stays.
        if (b.name().endsWith("_sign") && MarkerSpec.parse(RoomScan.signLines(b)) != null) return Block.AIR;
        return b;
    }

    /**
     * Spot to arrive on: the column nearest the centre with a solid floor and two free blocks above.
     * Relative to the snapshot origin.
     */
    Pos arrival() {
        int cx = sizeX / 2, cz = sizeZ / 2;
        int maxR = Math.max(sizeX, sizeZ);
        for (int r = 0; r <= maxR; r++) {
            for (int dx = -r; dx <= r; dx++) {
                for (int dz = -r; dz <= r; dz++) {
                    if (Math.max(Math.abs(dx), Math.abs(dz)) != r) continue;
                    int x = cx + dx, z = cz + dz;
                    if (x < 0 || z < 0 || x >= sizeX || z >= sizeZ) continue;
                    for (int y = 0; y + 2 < sizeY; y++) {
                        if (get(x, y, z).solid() && free(get(x, y + 1, z)) && free(get(x, y + 2, z))) {
                            return new Pos(x + 0.5, y + 1, z + 0.5);
                        }
                    }
                }
            }
        }
        return new Pos(cx + 0.5, sizeY / 2.0, cz + 0.5);
    }

    private static boolean free(Block b) {
        return !b.solid() && !b.liquid();
    }

    /** Stand-in Gueule while no room is declared: a 17×9×17 cave room with an exit gap on each side. */
    static RoomSnapshot testRoom() {
        int sx = 17, sy = 9, sz = 17;
        Block[] blocks = new Block[sx * sy * sz];
        for (int y = 0; y < sy; y++) {
            for (int z = 0; z < sz; z++) {
                for (int x = 0; x < sx; x++) {
                    boolean shell = x == 0 || z == 0 || x == sx - 1 || z == sz - 1 || y == 0 || y == sy - 1;
                    Block b = Block.AIR;
                    if (shell) {
                        int h = (x * 73856093) ^ (y * 19349663) ^ (z * 83492791);
                        b = switch (Math.floorMod(h, 6)) {
                            case 0 -> Block.COBBLED_DEEPSLATE;
                            case 1 -> Block.MOSSY_COBBLESTONE;
                            case 2 -> Block.TUFF;
                            default -> Block.DEEPSLATE;
                        };
                        if (y == sy - 1 && x % 5 == 3 && z % 5 == 3) b = Block.SHROOMLIGHT;
                    }
                    boolean gap = y >= 1 && y <= 3 && ((x == 0 || x == sx - 1) && Math.abs(z - sz / 2) <= 1
                            || (z == 0 || z == sz - 1) && Math.abs(x - sx / 2) <= 1);
                    if (gap) b = Block.AIR;
                    blocks[(y * sz + z) * sx + x] = b;
                }
            }
        }
        return new RoomSnapshot("salle d'essai", sx, sy, sz, blocks);
    }
}
