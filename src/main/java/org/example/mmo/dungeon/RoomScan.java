package org.example.mmo.dungeon;

import net.kyori.adventure.nbt.BinaryTag;
import net.kyori.adventure.nbt.CompoundBinaryTag;
import net.kyori.adventure.nbt.ListBinaryTag;
import net.kyori.adventure.nbt.StringBinaryTag;
import net.minestom.server.coordinate.Vec;
import net.minestom.server.instance.Instance;
import net.minestom.server.instance.block.Block;
import org.example.mmo.dungeon.DungeonTuning.Box;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;

/**
 * What a room holds in the build world, read again at every load: its doors (Jigsaw blocks) and its
 * markers (signs). Nothing of it is saved — move a Jigsaw or a sign in solo, copy the world, reload.
 */
record RoomScan(List<Door> doors, List<Marker> markers) {

    /** Exit direction of a door, from the Jigsaw's front face. */
    enum Facing {
        NORTH(0, 0, -1), SOUTH(0, 0, 1), WEST(-1, 0, 0), EAST(1, 0, 0), UP(0, 1, 0), DOWN(0, -1, 0);

        final int dx, dy, dz;

        Facing(int dx, int dy, int dz) {
            this.dx = dx;
            this.dy = dy;
            this.dz = dz;
        }

        boolean vertical() {
            return dy != 0;
        }

        Facing opposite() {
            return switch (this) {
                case NORTH -> SOUTH;
                case SOUTH -> NORTH;
                case WEST -> EAST;
                case EAST -> WEST;
                case UP -> DOWN;
                case DOWN -> UP;
            };
        }

        static Facing of(String orientation) {
            String front = orientation == null ? "" : orientation.split("_")[0];
            try {
                return valueOf(front.toUpperCase(Locale.ROOT));
            } catch (IllegalArgumentException e) {
                return NORTH;
            }
        }
    }

    /**
     * @param label text of the Jigsaw's "name" field without namespace, "" when empty: two labelled doors
     *              only connect when their labels match
     * @param valid the Jigsaw sits on the face of the room it points out of
     */
    record Door(Vec pos, Facing facing, String label, boolean valid) {}

    /**
     * A sign: its first line is the marker type ("[mob]"), the next ones its settings.
     * @param facing the way its text faces (north, south, east, west): a chest put there faces the same way
     */
    record Marker(Vec pos, List<String> lines, String facing) {
        String kind() {
            return lines.isEmpty() ? "" : lines.getFirst().trim().toLowerCase(Locale.ROOT);
        }
    }

    int invalidDoors() {
        return (int) doors.stream().filter(d -> !d.valid()).count();
    }

    /** Loads the chunks of {@code box} (the room without its outer layer) and lists its Jigsaws and signs. */
    static CompletableFuture<RoomScan> scan(Instance build, Box box) {
        List<CompletableFuture<?>> chunks = new ArrayList<>();
        for (int cx = box.minX() >> 4; cx <= box.maxX() >> 4; cx++) {
            for (int cz = box.minZ() >> 4; cz <= box.maxZ() >> 4; cz++) {
                chunks.add(build.loadChunk(cx, cz));
            }
        }
        return CompletableFuture.allOf(chunks.toArray(CompletableFuture[]::new)).thenApply(v -> {
            List<Door> doors = new ArrayList<>();
            List<Marker> markers = new ArrayList<>();
            for (int y = box.minY(); y <= box.maxY(); y++) {
                for (int z = box.minZ(); z <= box.maxZ(); z++) {
                    for (int x = box.minX(); x <= box.maxX(); x++) {
                        Block b = build.getBlock(x, y, z);
                        if (b.compare(Block.JIGSAW)) {
                            Facing f = Facing.of(b.getProperty("orientation"));
                            doors.add(new Door(new Vec(x, y, z), f, label(b), onFace(box, x, y, z, f)));
                        } else if (b.name().endsWith("_sign")) {
                            List<String> lines = signLines(b);
                            if (!lines.isEmpty()) markers.add(new Marker(new Vec(x, y, z), lines, signFacing(b)));
                        }
                    }
                }
            }
            return new RoomScan(List.copyOf(doors), List.copyOf(markers));
        });
    }

    private static boolean onFace(Box box, int x, int y, int z, Facing f) {
        return switch (f) {
            case NORTH -> z == box.minZ();
            case SOUTH -> z == box.maxZ();
            case WEST -> x == box.minX();
            case EAST -> x == box.maxX();
            case UP -> y == box.maxY();
            case DOWN -> y == box.minY();
        };
    }

    private static String label(Block jigsaw) {
        CompoundBinaryTag nbt = jigsaw.nbt();
        String name = nbt == null ? "" : nbt.getString("name");
        int colon = name.indexOf(':');
        if (colon >= 0) name = name.substring(colon + 1);
        return name.equals("empty") ? "" : name.trim();
    }

    /** Standing signs have a 0-15 rotation (0 = text facing south), wall and hanging signs a facing. */
    static String signFacing(Block sign) {
        String facing = sign.getProperty("facing");
        if (facing != null) return facing;
        String rotation = sign.getProperty("rotation");
        int r = rotation == null ? 0 : Integer.parseInt(rotation);
        return switch (Math.round(r / 4f) % 4) {
            case 1 -> "west";
            case 2 -> "north";
            case 3 -> "east";
            default -> "south";
        };
    }

    /** Non-empty lines of the sign's front, then back. */
    static List<String> signLines(Block sign) {
        CompoundBinaryTag nbt = sign.nbt();
        List<String> lines = new ArrayList<>();
        if (nbt == null) return lines;
        for (String side : List.of("front_text", "back_text")) {
            ListBinaryTag messages = nbt.getCompound(side).getList("messages");
            for (BinaryTag msg : messages) {
                String text = plain(msg).trim();
                if (!text.isEmpty()) lines.add(text);
            }
            if (!lines.isEmpty()) break;
        }
        return lines;
    }

    /** Sign lines are text components: a plain string, a JSON string, or a compound with "text" / "extra". */
    private static String plain(BinaryTag tag) {
        if (tag instanceof StringBinaryTag s) {
            String v = s.value();
            if (v.startsWith("\"") && v.endsWith("\"") && v.length() >= 2) return v.substring(1, v.length() - 1);
            if (v.startsWith("{")) {
                int i = v.indexOf("\"text\"");
                if (i >= 0) {
                    int start = v.indexOf('"', v.indexOf(':', i) + 1);
                    int end = start < 0 ? -1 : v.indexOf('"', start + 1);
                    if (start >= 0 && end > start) return v.substring(start + 1, end);
                }
                return "";
            }
            return v;
        }
        if (tag instanceof CompoundBinaryTag c) {
            StringBuilder out = new StringBuilder(c.getString("text"));
            for (BinaryTag extra : c.getList("extra")) out.append(plain(extra));
            return out.toString();
        }
        return "";
    }
}
