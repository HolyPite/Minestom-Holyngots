package org.example.mmo.dungeon;

import net.kyori.adventure.nbt.BinaryTag;
import net.kyori.adventure.nbt.CompoundBinaryTag;
import net.kyori.adventure.nbt.ListBinaryTag;
import net.kyori.adventure.nbt.StringBinaryTag;
import net.kyori.adventure.nbt.TagStringIO;
import net.minestom.server.MinecraftServer;
import net.minestom.server.instance.InstanceContainer;
import net.minestom.server.instance.anvil.AnvilLoader;
import net.minestom.server.instance.block.Block;
import org.example.config.ConfigService;
import org.example.mmo.dungeon.DungeonTuning.Dungeon;
import org.example.mmo.dungeon.DungeonTuning.Room;
import org.example.mmo.dungeon.DungeonTuning.RoomType;
import org.example.mmo.dungeon.RoomScan.Facing;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.StringJoiner;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Stream;

/**
 * Dev tool: writes the test dungeon {@code worlds/donjon_test} — one open concrete cube per room
 * (edges + floor, one colour per type; the PUITS has no floor, the ESCALIER (entered from above, exits on its sides at the bottom) a scaffolding column, a floor door opens a 3×3 hole), Jigsaw doors and marker signs — and declares its rooms as the
 * {@code test} dungeon in {@code donjons.json5}. Run with the server stopped:
 * {@code java -cp build/libs/Minestom-Holyngots-1.0-SNAPSHOT.jar org.example.mmo.dungeon.TestWorldGenerator}.
 */
public final class TestWorldGenerator {

    private static final String WORLD = "donjon_test";
    private static final int FLOOR_Y = 64;
    private static final int GAP = 4;

    /** A door: its side, and its position along that side ({@code -1} = centre). */
    private record DoorSpec(Facing facing, int along) {}

    private record Spec(String name, RoomType type, int sx, int sy, int sz, List<DoorSpec> doors, List<List<String>> signs) {
        boolean hasDoor(Facing f) {
            return doors.stream().anyMatch(d -> d.facing() == f);
        }
    }

    private TestWorldGenerator() {}

    public static void main(String[] args) throws Exception {
        MinecraftServer.init();
        org.example.mmo.world.VanillaBlockHandlers.init();
        List<Spec> specs = specs();

        Path folder = Path.of("worlds", WORLD);
        if (Files.exists(folder)) {
            try (Stream<Path> walk = Files.walk(folder)) {
                walk.sorted(Comparator.reverseOrder()).forEach(p -> {
                    if (!p.toFile().delete()) System.out.println("Impossible d'effacer " + p + " (serveur lancé ?) : les salles sont réécrites par-dessus.");
                });
            }
        }
        InstanceContainer world = MinecraftServer.getInstanceManager().createInstanceContainer(new AnvilLoader(folder));

        // Lay the rooms out in two rows along x, each box (margin included) GAP blocks from the next.
        List<Room> rooms = new ArrayList<>();
        List<int[]> origins = new ArrayList<>();
        int x = 0, z = 0, rowDepth = 0;
        for (Spec s : specs) {
            if (x > 120) {
                x = 0;
                z += rowDepth + 2 + GAP;
                rowDepth = 0;
            }
            origins.add(new int[]{x + 1, FLOOR_Y, z + 1});
            Room r = new Room();
            r.name = s.name();
            r.type = s.type();
            r.corner1 = x + " " + (FLOOR_Y - 1) + " " + z;
            r.corner2 = (x + s.sx() + 1) + " " + (FLOOR_Y + s.sy()) + " " + (z + s.sz() + 1);
            rooms.add(r);
            x += s.sx() + 2 + GAP;
            rowDepth = Math.max(rowDepth, s.sz());
        }
        int maxX = x + 200, maxZ = z + rowDepth + 2;

        List<CompletableFuture<?>> loads = new ArrayList<>();
        for (int cx = -1; cx <= (maxX >> 4) + 1; cx++) {
            for (int cz = -1; cz <= (maxZ >> 4) + 1; cz++) loads.add(world.loadChunk(cx, cz));
        }
        CompletableFuture.allOf(loads.toArray(CompletableFuture[]::new)).join();

        // Superflat ground, as in a default flat world.
        for (int bx = -16; bx < ((maxX >> 4) + 2) * 16; bx++) {
            for (int bz = -16; bz < ((maxZ >> 4) + 2) * 16; bz++) {
                world.setBlock(bx, -64, bz, Block.BEDROCK);
                world.setBlock(bx, -63, bz, Block.DIRT);
                world.setBlock(bx, -62, bz, Block.DIRT);
                world.setBlock(bx, -61, bz, Block.GRASS_BLOCK);
            }
        }

        Datapack pack = new Datapack();
        Sink sink = new Sink() {
            @Override
            public void set(int bx, int by, int bz, Block block) {
                world.setBlock(bx, by, bz, block);
                pack.set(bx, by, bz, block);
            }

            @Override
            public void fill(int x1, int y1, int z1, int x2, int y2, int z2, Block block) {
                for (int by = y1; by <= y2; by++) {
                    for (int bz = z1; bz <= z2; bz++) {
                        for (int bx = x1; bx <= x2; bx++) world.setBlock(bx, by, bz, block);
                    }
                }
                pack.fill(x1, y1, z1, x2, y2, z2, block);
            }
        };
        for (int i = 0; i < specs.size(); i++) build(sink, specs.get(i), origins.get(i));
        world.saveChunksToStorage().join();
        int boxMaxX = 0, boxMaxZ = 0;
        for (Room r : rooms) {
            String[] c = r.corner2.split(" ");
            boxMaxX = Math.max(boxMaxX, Integer.parseInt(c[0]));
            boxMaxZ = Math.max(boxMaxZ, Integer.parseInt(c[2]));
        }
        Path packFolder = pack.write(folder.resolve("datapacks").resolve(WORLD), boxMaxX, boxMaxZ, rooms.size());
        System.out.println("Datapack pour le solo : " + packFolder.toAbsolutePath()
                + " (à copier dans <monde>/datapacks/, puis /reload et /function donjon:test)");

        DungeonTuning[] loaded = {new DungeonTuning()};
        ConfigService.register("donjons.json5", DungeonTuning.class, t -> loaded[0] = t);
        DungeonTuning tuning = loaded[0];
        Dungeon d = new Dungeon("le Donjon d'essai", WORLD);
        d.wallBlock = "minecraft:gray_concrete";
        d.rooms = rooms;
        tuning.dungeons.put("test", d);
        String error = ConfigService.save("donjons.json5", tuning);
        System.out.println(error == null
                ? "OK : " + rooms.size() + " salles dans worlds/" + WORLD + ", donjon 'test' déclaré dans config/donjons.json5"
                : "Monde écrit, mais donjons.json5 n'a pas pu être enregistré : " + error);
        System.exit(0);
    }

    /** Where the rooms are written: the Anvil world and, alongside, the singleplayer datapack. */
    private interface Sink {
        void set(int x, int y, int z, Block block);

        void fill(int x1, int y1, int z1, int x2, int y2, int z2, Block block);
    }

    /**
     * The same rooms as {@code /setblock} / {@code /fill} commands, for singleplayer: region files written by
     * Minestom may be refused (and regenerated) by the vanilla client, commands never are.
     */
    private static final class Datapack {
        private final List<String> commands = new ArrayList<>();

        void set(int x, int y, int z, Block block) {
            commands.add("setblock " + x + " " + y + " " + z + " " + state(block));
        }

        void fill(int x1, int y1, int z1, int x2, int y2, int z2, Block block) {
            commands.add("fill " + x1 + " " + y1 + " " + z1 + " " + x2 + " " + y2 + " " + z2 + " " + state(block));
        }

        private static String state(Block block) {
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

        Path write(Path folder, int maxX, int maxZ, int roomCount) throws IOException {
            // The build runs a few seconds after the forceload, once the chunks are really loaded.
            String area = "-16 -16 " + (maxX + 16) + " " + (maxZ + 16);
            List<String> start = List.of(
                    "forceload add " + area,
                    "tellraw @s {\"text\":\"Chargement de la zone, construction dans 3 s…\",\"color\":\"gray\"}",
                    "schedule function donjon:test_construire 60t");
            List<String> build = new ArrayList<>(commands);
            build.add("forceload remove " + area);
            build.add("tellraw @a {\"text\":\"" + roomCount + " salles construites autour de 0 64 0.\",\"color\":\"green\"}");
            Path functions = folder.resolve("data").resolve("donjon").resolve("function");
            Files.createDirectories(functions);
            Files.writeString(folder.resolve("pack.mcmeta"), """
                    {
                      "pack": {
                        "description": "Holyngots : salles du donjon d'essai (/function donjon:test)",
                        "min_format": 88,
                        "max_format": 999
                      }
                    }
                    """);
            Files.write(functions.resolve("test.mcfunction"), start);
            Files.write(functions.resolve("test_construire.mcfunction"), build);
            return folder;
        }
    }

    private static void build(Sink world, Spec s, int[] o) {
        Block concrete = colour(s.type());
        int ox = o[0], oy = o[1], oz = o[2];
        // Start from an empty box (margin included): an old copy of the world may still be there.
        world.fill(ox - 1, oy - 1, oz - 1, ox + s.sx(), oy + s.sy(), oz + s.sz(), Block.AIR);
        for (int y = 0; y < s.sy(); y++) {
            for (int z = 0; z < s.sz(); z++) {
                for (int x = 0; x < s.sx(); x++) {
                    boolean ex = x == 0 || x == s.sx() - 1, ey = y == 0 || y == s.sy() - 1, ez = z == 0 || z == s.sz() - 1;
                    int onEdges = (ex ? 1 : 0) + (ey ? 1 : 0) + (ez ? 1 : 0);
                    boolean floor = y == 0 && s.type() != RoomType.PUITS && !(s.hasDoor(Facing.DOWN)
                            && Math.abs(x - s.sx() / 2) <= 1 && Math.abs(z - s.sz() / 2) <= 1);
                    boolean solid = s.type() == RoomType.MUR || floor || onEdges >= 2;
                    if (solid) world.set(ox + x, oy + y, oz + z, concrete);
                }
            }
        }
        if (s.type() == RoomType.ESCALIER) {
            // A scaffolding column beside the holes: climb it to go back up.
            for (int y = 1; y < s.sy(); y++) world.set(ox + s.sx() / 2 + 1, oy + y, oz + s.sz() / 2, Block.SCAFFOLDING);
        }
        for (DoorSpec door : s.doors()) {
            Facing f = door.facing();
            int cx = f.dz != 0 && door.along() >= 0 ? door.along() : s.sx() / 2;
            int cz = f.dx != 0 && door.along() >= 0 ? door.along() : s.sz() / 2;
            int[] p = switch (f) {
                case NORTH -> new int[]{cx, 0, 0};
                case SOUTH -> new int[]{cx, 0, s.sz() - 1};
                case WEST -> new int[]{0, 0, cz};
                case EAST -> new int[]{s.sx() - 1, 0, cz};
                case UP -> new int[]{cx, s.sy() - 1, cz};
                case DOWN -> new int[]{cx, 0, cz};
            };
            String orientation = f.vertical() ? f.name().toLowerCase() + "_north" : f.name().toLowerCase() + "_up";
            CompoundBinaryTag nbt = CompoundBinaryTag.builder()
                    .putString("id", "minecraft:jigsaw")
                    .putString("name", "minecraft:empty")
                    .putString("target", "minecraft:empty")
                    .putString("pool", "minecraft:empty")
                    .putString("final_state", "minecraft:air")
                    .putString("joint", "rollable")
                    .build();
            world.set(ox + p[0], oy + p[1], oz + p[2], Block.JIGSAW.withProperty("orientation", orientation).withNbt(nbt));
        }
        int sx = 2;
        for (List<String> lines : s.signs()) {
            List<BinaryTag> messages = new ArrayList<>();
            for (int i = 0; i < 4; i++) messages.add(StringBinaryTag.stringBinaryTag(i < lines.size() ? lines.get(i) : ""));
            CompoundBinaryTag front = CompoundBinaryTag.builder()
                    .put("messages", ListBinaryTag.from(messages))
                    .putString("color", "black")
                    .putBoolean("has_glowing_text", false)
                    .build();
            List<BinaryTag> empty = List.of(StringBinaryTag.stringBinaryTag(""), StringBinaryTag.stringBinaryTag(""),
                    StringBinaryTag.stringBinaryTag(""), StringBinaryTag.stringBinaryTag(""));
            CompoundBinaryTag back = CompoundBinaryTag.builder()
                    .put("messages", ListBinaryTag.from(empty))
                    .putString("color", "black")
                    .putBoolean("has_glowing_text", false)
                    .build();
            CompoundBinaryTag nbt = CompoundBinaryTag.builder()
                    .putString("id", "minecraft:sign")
                    .put("front_text", front)
                    .put("back_text", back)
                    .putBoolean("is_waxed", false)
                    .build();
            world.set(ox + sx, oy + 1, oz + 2, Block.OAK_SIGN.withProperty("rotation", "0").withNbt(nbt));
            sx += 2;
        }
    }

    private static Block colour(RoomType type) {
        return switch (type) {
            case GUEULE -> Block.LIME_CONCRETE;
            case COULOIR -> Block.LIGHT_GRAY_CONCRETE;
            case PUITS -> Block.CYAN_CONCRETE;
            case ESCALIER -> Block.BLUE_CONCRETE;
            case CARREFOUR -> Block.YELLOW_CONCRETE;
            case SALLE -> Block.LIGHT_BLUE_CONCRETE;
            case CUVE -> Block.MAGENTA_CONCRETE;
            case ESTOMAC -> Block.ORANGE_CONCRETE;
            case COEUR -> Block.RED_CONCRETE;
            case MUR -> Block.BROWN_CONCRETE;
        };
    }

    /**
     * On a 9-block grid: every room side carrying doors is a multiple of 9 long, every door sits in the middle
     * of a 9-block cell (4, 13, 22…), corridors are 9 or 18 long. Rooms then always land on the grid, so free
     * doors often end up face to face — that is what makes loops. Shafts only have vertical doors, centred.
     */
    private static List<Spec> specs() {
        DoorSpec n = d(Facing.NORTH), s = d(Facing.SOUTH), e = d(Facing.EAST), w = d(Facing.WEST), u = d(Facing.UP), dn = d(Facing.DOWN);
        return List.of(
                new Spec("gueule", RoomType.GUEULE, 9, 6, 9, List.of(s, e, w), List.of()),
                new Spec("couloir_ns", RoomType.COULOIR, 3, 5, 9, List.of(n, s), List.of()),
                new Spec("couloir_ew", RoomType.COULOIR, 9, 5, 3, List.of(e, w), List.of()),
                new Spec("couloir_long", RoomType.COULOIR, 3, 5, 18, List.of(n, s), List.of()),
                new Spec("carrefour_4", RoomType.CARREFOUR, 9, 6, 9, List.of(n, s, e, w), List.of()),
                new Spec("carrefour_3", RoomType.CARREFOUR, 9, 6, 9, List.of(n, e, w), List.of()),
                new Spec("salle_combat", RoomType.SALLE, 18, 7, 18,
                        List.of(d(Facing.NORTH, 4), d(Facing.SOUTH, 13), d(Facing.EAST, 4), d(Facing.WEST, 13)),
                        List.of(List.of("[mob]", "gregane 2-3"))),
                new Spec("salle_essaim", RoomType.SALLE, 9, 6, 18, List.of(d(Facing.WEST, 4), d(Facing.EAST, 13), s),
                        List.of(List.of("[mob]", "rampant 2", "repete 15s max 6", "rayon 5"))),
                new Spec("salle_coffre", RoomType.SALLE, 9, 6, 9, List.of(n),
                        List.of(List.of("[coffre]", "caverne_salle"))),
                new Spec("salle_trappe", RoomType.SALLE, 9, 6, 9, List.of(w, dn), List.of()),
                new Spec("salle_trappe_2", RoomType.SALLE, 9, 6, 9, List.of(n, e, dn), List.of()),
                new Spec("puits", RoomType.PUITS, 5, 12, 5, List.of(u, dn), List.of()),
                new Spec("salle_fond", RoomType.SALLE, 9, 6, 9, List.of(u, e, s), List.of()),
                new Spec("escalier", RoomType.ESCALIER, 9, 12, 9, List.of(u, s, e), List.of()),
                new Spec("cuve", RoomType.CUVE, 9, 5, 9, List.of(n),
                        List.of(List.of("[source]", "poche_ichon", "nom cuve1"), List.of("[mob]", "slime_ichon 1", "repete 5s max 8", "source cuve1"))),
                new Spec("estomac", RoomType.ESTOMAC, 9, 5, 9, List.of(s), List.of(List.of("[piege]", "bulbe"))),
                new Spec("coeur", RoomType.COEUR, 27, 9, 27, List.of(s), List.of(List.of("[gardien]", "sunken_guardian"))),
                new Spec("mur_nord", RoomType.MUR, 5, 5, 1, List.of(n), List.of()),
                new Spec("mur_sud", RoomType.MUR, 5, 5, 1, List.of(s), List.of()),
                new Spec("mur_ouest", RoomType.MUR, 1, 5, 5, List.of(w), List.of()),
                new Spec("mur_est", RoomType.MUR, 1, 5, 5, List.of(e), List.of())
        );
    }

    private static DoorSpec d(Facing facing) {
        return new DoorSpec(facing, -1);
    }

    private static DoorSpec d(Facing facing, int along) {
        return new DoorSpec(facing, along);
    }
}
