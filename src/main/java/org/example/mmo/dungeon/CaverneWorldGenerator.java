package org.example.mmo.dungeon;

import net.kyori.adventure.nbt.BinaryTag;
import net.kyori.adventure.nbt.CompoundBinaryTag;
import net.kyori.adventure.nbt.ListBinaryTag;
import net.kyori.adventure.nbt.StringBinaryTag;
import net.minestom.server.MinecraftServer;
import net.minestom.server.instance.block.Block;
import org.example.mmo.dungeon.DungeonTuning.Room;
import org.example.mmo.dungeon.DungeonTuning.RoomType;
import org.example.mmo.dungeon.RoomCanvas.Palette;
import org.example.mmo.dungeon.RoomScan.Facing;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.IntBinaryOperator;

/**
 * Dev tool: sculpts the build world of the first biome, <b>la Caverne</b> ({@code worlds/donjon_caverne}, design
 * §6) — closed cave rooms on a 9-block grid, mineral near the Gueule, living (moss, roots, flesh) deeper, crystalline
 * around the Cœur, lit by invisible light blocks — and declares them as dungeon {@code caverne} in
 * {@code donjons/} (its other settings are kept). With the argument {@code datapack}, also writes the
 * singleplayer datapack ({@link DevWorld}). Run with the server stopped:
 * {@code java -cp build/libs/Minestom-Holyngots-1.0-SNAPSHOT.jar org.example.mmo.dungeon.CaverneWorldGenerator [datapack]}.
 *
 * <p>Rules every room follows so the generator can chain them: side doors have their Jigsaw in the floor row
 * {@link #D} (3 wide × 3 high opening above it), at an offset ≡ 4 (mod 9) along the face; vertical doors open a
 * 3×3 hole, and a floor hole has a ladder on its west side (the way up from an {@code ESCALIER}); the outer layer
 * of every inner box is solid except the openings, so an unused door is walled cleanly.
 */
public final class CaverneWorldGenerator {

    private static final String WORLD = "donjon_caverne";
    private static final int BASE_Y = 64;
    private static final int GAP = 4;
    private static final int ROW_WIDTH = 150;
    /** Floor row of the side doors in every room: two layers under it for pools, the same in all rooms so doors line up. */
    private static final int D = 2;

    enum Style { MINERAL, VIVANT, CRISTAL, CHAIR }

    /** Side door: {@code a} = position along the face, {@code b} = floor row. Vertical door: {@code a} = x, {@code b} = z. */
    private record DoorSpec(Facing facing, int a, int b) {}

    /**
     * CENTRE / MUR / FOND: a standing sign on the floor; PASSAGE: on the way between two doors, away from them and
     * from the arrival (a Claqueur: off the path, nobody steps on it); PAROI: a wall sign high on a wall (a Bulbe Aigre).
     */
    private enum Where { CENTRE, MUR, FOND, PASSAGE, PAROI, POINT }

    /**
     * @param at for {@code POINT}: the x, z the sign should stand nearest to (room coordinates), and which floor when
     *           several are stacked there (a ramp over the bottom): 1 = the highest, -1 = the lowest, 0 = any; else null
     */
    private record SignSpec(Where where, List<String> lines, int[] at) {}

    /** A room recipe. */
    private static final class R {
        final String name;
        final RoomType type;
        final Style style;
        final int sx, sy, sz;
        final List<DoorSpec> doors = new ArrayList<>();
        final List<SignSpec> signs = new ArrayList<>();
        int wallVar = 2;
        int headroom = 4;
        int lightLevel = -1;
        /** Straight walls and a flat ceiling (shafts and stairs). */
        boolean shaft;
        boolean bumps = true;
        IntBinaryOperator floor;
        Consumer<RoomCanvas> shape = c -> {};
        Consumer<RoomCanvas> dress = c -> {};

        R(String name, RoomType type, Style style, int sx, int sy, int sz) {
            this.name = name;
            this.type = type;
            this.style = style;
            this.sx = sx;
            this.sy = sy;
            this.sz = sz;
        }

        R n(int along) { return side(Facing.NORTH, along, D); }
        R s(int along) { return side(Facing.SOUTH, along, D); }
        R e(int along) { return side(Facing.EAST, along, D); }
        R w(int along) { return side(Facing.WEST, along, D); }

        R side(Facing f, int along, int row) {
            doors.add(new DoorSpec(f, along, row));
            return this;
        }

        R up(int x, int z) {
            doors.add(new DoorSpec(Facing.UP, x, z));
            return this;
        }

        R down(int x, int z) {
            doors.add(new DoorSpec(Facing.DOWN, x, z));
            return this;
        }

        R sign(Where where, String... lines) {
            signs.add(new SignSpec(where, List.of(lines), null));
            return this;
        }

        /** A standing sign on the floor as near as possible to (x, z). */
        R signAt(int x, int z, String... lines) {
            signs.add(new SignSpec(Where.POINT, List.of(lines), new int[]{x, z, 0}));
            return this;
        }

        /** {@link #signAt}, on the highest floor there (a ramp) or the lowest (the bottom). */
        R signAt(int x, int z, boolean high, String... lines) {
            signs.add(new SignSpec(Where.POINT, List.of(lines), new int[]{x, z, high ? 1 : -1}));
            return this;
        }

        R shape(Consumer<RoomCanvas> c) {
            shape = shape.andThen(c);
            return this;
        }

        R dress(Consumer<RoomCanvas> c) {
            dress = dress.andThen(c);
            return this;
        }

        R walls(int var) {
            wallVar = var;
            return this;
        }

        R headroom(int h) {
            headroom = h;
            return this;
        }

        R flat() {
            bumps = false;
            return this;
        }
    }

    private CaverneWorldGenerator() {}

    public static void main(String[] args) throws Exception {
        MinecraftServer.init();
        org.example.mmo.world.VanillaBlockHandlers.init();
        List<R> recipes = recipes();

        List<Room> rooms = new ArrayList<>();
        List<int[]> origins = new ArrayList<>();
        int x = 0, z = 0, rowDepth = 0, maxX = 0;
        for (R r : recipes) {
            if (x > ROW_WIDTH) {
                x = 0;
                z += rowDepth + 2 + GAP;
                rowDepth = 0;
            }
            origins.add(new int[]{x + 1, BASE_Y, z + 1});
            Room room = new Room();
            room.name = r.name;
            room.type = r.type;
            room.corner1 = x + " " + (BASE_Y - 1) + " " + z;
            room.corner2 = (x + r.sx + 1) + " " + (BASE_Y + r.sy) + " " + (z + r.sz + 1);
            rooms.add(room);
            maxX = Math.max(maxX, x + r.sx + 1);
            x += r.sx + 2 + GAP;
            rowDepth = Math.max(rowDepth, r.sz);
        }
        int maxZ = z + rowDepth + 2;

        DevWorld world = DevWorld.create(WORLD, maxX, maxZ);
        for (int i = 0; i < recipes.size(); i++) {
            R r = recipes.get(i);
            int[] o = origins.get(i);
            RoomCanvas c = r.type == RoomType.MUR ? mur(r) : cave(r);
            world.clear(o[0] - 1, o[1] - 1, o[2] - 1, o[0] + r.sx, o[1] + r.sy, o[2] + r.sz);
            for (int y = 0; y < r.sy; y++) {
                for (int cz = 0; cz < r.sz; cz++) {
                    for (int cx = 0; cx < r.sx; cx++) {
                        Block b = c.get(cx, y, cz);
                        if (b == RoomCanvas.ROCK) b = Block.STONE;
                        if (!b.air()) world.set(o[0] + cx, o[1] + y, o[2] + cz, b);
                    }
                }
            }
        }
        world.save();
        if (List.of(args).contains("datapack")) {
            Path pack = world.writeDatapack("caverne", recipes.size() + " salles de la Caverne construites autour de 0 64 0.");
            System.out.println("Datapack pour le solo : " + pack.toAbsolutePath()
                    + " (à copier dans <monde>/datapacks/, puis /reload et /function donjon:caverne)");
        }

        String error = DevWorld.declare("caverne", "la Caverne", WORLD, "minecraft:stone", rooms);
        System.out.println(error == null
                ? "OK : " + rooms.size() + " salles dans worlds/" + WORLD + ", donjon 'caverne' déclaré dans config/donjons/liste/caverne.json5"
                : "Monde écrit, mais config/donjons/ n'a pas pu être enregistré : " + error);
        System.exit(0);
    }

    // ------------------------------------------------------------------------------------------------
    // The rooms
    // ------------------------------------------------------------------------------------------------

    private static List<R> recipes() {
        List<R> list = new ArrayList<>();

        // --- La Gueule: a wide mineral mouth, teeth of dripstone all around, a guild camp by the wall.
        list.add(new R("gueule", RoomType.GUEULE, Style.MINERAL, 18, 12, 18).s(13).e(4).w(13).headroom(5)
                .sign(Where.MUR, "Ici, la roche", "respire.", "", "— la Guilde")
                .sign(Where.PASSAGE, "[piege]", "claqueur")
                .dress(c -> teeth(c))
                .dress(c -> camp(c)));

        // --- Couloirs
        list.add(new R("couloir_galets", RoomType.COULOIR, Style.MINERAL, 7, 9, 9).n(3).s(3).walls(1));
        list.add(new R("couloir_racines", RoomType.COULOIR, Style.VIVANT, 7, 9, 18).n(3).s(3).walls(1)
                .sign(Where.CENTRE, "[mob]", "rampant 1-2")
                .sign(Where.PASSAGE, "[piege]", "claqueur"));
        list.add(new R("couloir_ardoise", RoomType.COULOIR, Style.MINERAL, 9, 9, 7).w(3).e(3).walls(1));
        list.add(new R("couloir_geode", RoomType.COULOIR, Style.CRISTAL, 18, 9, 7).w(3).e(3).walls(1));
        list.add(new R("coude_nord_est", RoomType.COULOIR, Style.MINERAL, 9, 9, 9).n(4).e(4).walls(1));
        list.add(new R("coude_sud_ouest", RoomType.COULOIR, Style.VIVANT, 9, 9, 9).s(4).w(4).walls(1));
        list.add(new R("coude_nord_ouest", RoomType.COULOIR, Style.VIVANT, 9, 9, 9).n(4).w(4).walls(1));
        list.add(new R("coude_sud_est", RoomType.COULOIR, Style.CRISTAL, 9, 9, 9).s(4).e(4).walls(1));
        list.add(slope(new R("pente_nord_sud", RoomType.COULOIR, Style.MINERAL, 7, 13, 18), true)
                .sign(Where.CENTRE, "[mob]", "gregane 1-2"));
        list.add(slope(new R("pente_ouest_est", RoomType.COULOIR, Style.VIVANT, 18, 13, 7), false));

        // --- Carrefours
        list.add(new R("carrefour_piliers", RoomType.CARREFOUR, Style.MINERAL, 18, 11, 18).n(4).s(13).e(13).w(4)
                .shape(c -> pillars(c, 3, 21))
                .sign(Where.CENTRE, "[mob]", "gregane 2"));
        list.add(new R("carrefour_racines", RoomType.CARREFOUR, Style.VIVANT, 18, 11, 18).n(13).e(4).w(13)
                .dress(c -> rootPillars(c, 4))
                .sign(Where.CENTRE, "[mob]", "rampant 2"));
        list.add(new R("carrefour_etroit", RoomType.CARREFOUR, Style.CRISTAL, 9, 9, 9).n(4).s(4).e(4).w(4).walls(1));

        // --- Salles
        list.add(new R("salle_stalagmites", RoomType.SALLE, Style.MINERAL, 18, 13, 18).n(4).s(13).e(4).w(13).headroom(5)
                .dress(c -> forest(c))
                .sign(Where.CENTRE, "[mob]", "gregane 2-3"));
        list.add(new R("salle_lac", RoomType.SALLE, Style.MINERAL, 27, 14, 18).w(4).e(13).s(4).headroom(5)
                .shape(c -> lake(c))
                .sign(Where.CENTRE, "[mob]", "rampant 2")
                .sign(Where.FOND, "[coffre]", "caverne_salle"));
        list.add(new R("salle_mousse", RoomType.SALLE, Style.VIVANT, 18, 12, 18).n(13).s(4).e(13).headroom(5)
                .dress(c -> azaleaTree(c))
                .sign(Where.CENTRE, "[mob]", "gregane 2-3")
                .sign(Where.PAROI, "[piege]", "bulbe"));
        list.add(new R("salle_racines", RoomType.SALLE, Style.VIVANT, 18, 12, 18).e(4).w(4).s(13).headroom(5)
                .dress(c -> rootPillars(c, 6))
                .sign(Where.CENTRE, "[mob]", "sac_vorbace 1")
                .sign(Where.PAROI, "[piege]", "bulbe"));
        list.add(new R("salle_essaim", RoomType.SALLE, Style.VIVANT, 18, 9, 9).w(4).e(4).walls(1)
                .dress(c -> bones(c))
                .sign(Where.CENTRE, "[mob]", "rampant 2", "repete 15s max 6", "rayon 5"));
        list.add(new R("salle_gouffre", RoomType.SALLE, Style.MINERAL, 18, 12, 18).n(4).e(13).down(13, 4).headroom(5)
                .dress(c -> rim(c, 13, 4))
                .sign(Where.CENTRE, "[mob]", "gregane 2"));
        list.add(new R("salle_eboulement", RoomType.SALLE, Style.VIVANT, 18, 11, 18).s(4).w(13).down(4, 13)
                .shape(c -> mounds(c, 5))
                .dress(c -> rim(c, 4, 13))
                .sign(Where.CENTRE, "[mob]", "sac_vorbace 1")
                .sign(Where.PASSAGE, "[piege]", "claqueur"));
        list.add(new R("salle_chute", RoomType.SALLE, Style.CRISTAL, 18, 13, 18).e(4).n(13).up(13, 13).headroom(5)
                .shape(c -> pool(c, 13, 13, 2.6))
                .sign(Where.CENTRE, "[mob]", "rampant 3"));
        list.add(new R("salle_haute", RoomType.SALLE, Style.MINERAL, 18, 16, 18).n(13).w(4).up(4, 13).headroom(7)
                .shape(c -> pool(c, 4, 13, 2.6))
                .shape(c -> pillars(c, 2, 23))
                .sign(Where.CENTRE, "[mob]", "gregane 2-3")
                .sign(Where.MUR, "[coffre]", "caverne_salle"));
        // Dead ends with a chest, one per side so any free door can end on one.
        list.add(new R("cache_nord", RoomType.SALLE, Style.MINERAL, 9, 8, 9).n(4).walls(1)
                .sign(Where.FOND, "[coffre]", "caverne_salle").dress(c -> candles(c)));
        list.add(new R("cache_sud", RoomType.SALLE, Style.VIVANT, 9, 8, 9).s(4).walls(1)
                .sign(Where.FOND, "[coffre]", "caverne_salle").dress(c -> candles(c)));
        list.add(new R("cache_est", RoomType.SALLE, Style.CRISTAL, 9, 8, 9).e(4).walls(1)
                .sign(Where.FOND, "[coffre]", "caverne_salle"));
        list.add(new R("cache_ouest", RoomType.SALLE, Style.MINERAL, 9, 8, 9).w(4).walls(1)
                .sign(Where.FOND, "[coffre]", "caverne_salle")
                .sign(Where.CENTRE, "[mob]", "gregane 1")
                .dress(c -> bones(c)));

        // --- Puits (one-way drops) and escaliers (climbable both ways)
        list.add(shaft(new R("puits_racines", RoomType.PUITS, Style.VIVANT, 7, 16, 7)));
        list.add(shaft(new R("puits_cristal", RoomType.PUITS, Style.CRISTAL, 7, 22, 7)));
        list.add(stairs(new R("escalier_taille", RoomType.ESCALIER, Style.MINERAL, 9, 16, 9).s(4).e(4), 1, 200,
                Block.STONE_BRICKS, Block.STONE_BRICK_SLAB));
        list.add(stairs(new R("escalier_moussu", RoomType.ESCALIER, Style.VIVANT, 9, 16, 9).n(4).e(4), -1, 160,
                Block.MOSSY_COBBLESTONE, Block.MOSSY_COBBLESTONE_SLAB));

        // --- La Cuve, l'Estomac, le Cœur
        list.add(new R("cuve", RoomType.CUVE, Style.VIVANT, 18, 11, 18).n(4).headroom(5).flat()
                .shape(c -> vat(c))
                .dress(c -> veins(c, 0.05))
                .sign(Where.FOND, "[source]", "poche_ichon", "nom cuve1")
                .sign(Where.CENTRE, "[mob]", "slime_ichon 1", "repete 5s max 8", "rayon 4 source cuve1"));
        list.add(new R("cuve_longue", RoomType.CUVE, Style.VIVANT, 27, 11, 13).n(13).headroom(5).flat()
                .shape(c -> vatAt(c, 6.5, 7.5, 4.2, 3.4))
                .shape(c -> vatAt(c, 20.5, 7, 4.0, 3.6))
                .dress(c -> veins(c, 0.05))
                .sign(Where.FOND, "[source]", "poche_ichon", "nom cuve2")
                .sign(Where.CENTRE, "[mob]", "slime_ichon 1", "repete 5s max 8", "rayon 6 source cuve2"));
        // Estomacs (design estomac §5): deep pits one enters high in the wall, where the monsters throw the corpses down.
        // A ledge at the door, a ramp spiralling down the walls, acid pits and corpses at the bottom.
        list.add(stomach(new R("estomac_fosse", RoomType.ESTOMAC, Style.CHAIR, 18, 22, 18).side(Facing.SOUTH, 13, 13),
                8.4, 8.4, -1, 40)
                .shape(c -> acidPit(c, 6, 11, 2.4))
                .shape(c -> acidPit(c, 12, 6, 2.0))
                .signAt(6, 11, false, "[bassin]", "acide")
                .signAt(12, 6, false, "[bassin]", "acide")
                .signAt(12, 15, false, "[cadavre]")
                .signAt(14, 14, false, "[cadavre]")
                .signAt(9, 9, false, "[cadavre]")
                .signAt(4, 6, false, "[cadavre]")
                .signAt(14, 9, false, "[cadavre]")
                .signAt(5, 14, false, "[cadavre]")
                .sign(Where.PAROI, "[piege]", "bulbe")
                .sign(Where.PAROI, "[piege]", "bulbe")
                .signAt(16, 9, true, "[piege]", "claqueur"));
        list.add(stomach(new R("estomac_gouffre", RoomType.ESTOMAC, Style.CHAIR, 13, 30, 13).side(Facing.WEST, 4, 22),
                5.7, 5.7, 1, 20)
                .shape(c -> acidPit(c, 6, 6, 2.2))
                .signAt(6, 6, false, "[bassin]", "acide")
                .signAt(3, 7, false, "[cadavre]")
                .signAt(9, 5, false, "[cadavre]")
                .signAt(7, 9, false, "[cadavre]")
                .signAt(5, 3, false, "[cadavre]")
                .signAt(9, 9, false, "[cadavre]")
                .sign(Where.PAROI, "[piege]", "bulbe")
                .sign(Where.PAROI, "[piege]", "bulbe")
                .sign(Where.PAROI, "[piege]", "bulbe"));
        list.add(new R("coeur", RoomType.COEUR, Style.CRISTAL, 27, 17, 27).s(13).walls(3).headroom(6).flat()
                .shape(c -> pillars(c, 4, 29))
                .dress(c -> heart(c))
                .dress(c -> veins(c, 0.025))
                .sign(Where.CENTRE, "[gardien]", "ostiaire")
                // The Ostiaire anchors in front of the heart (x = middle, the heart's front is near z = 6).
                .signAt(13, 9, "[ancre]", "coeur")
                .sign(Where.PAROI, "[ancre]", "noeud")
                .sign(Where.PAROI, "[ancre]", "noeud")
                .sign(Where.PAROI, "[ancre]", "noeud")
                .sign(Where.PAROI, "[ancre]", "noeud")
                .sign(Where.PAROI, "[ancre]", "noeud")
                // Armed in its last phase only.
                .sign(Where.PASSAGE, "[piege]", "claqueur")
                .sign(Where.PASSAGE, "[piege]", "claqueur"));

        // --- Murs: plugs for unused doors, rubble or roots, one per side each.
        for (Facing f : List.of(Facing.NORTH, Facing.SOUTH, Facing.EAST, Facing.WEST)) {
            boolean alongX = f.dz != 0;
            list.add(murRecipe("eboulis_" + side(f), Style.MINERAL, f, alongX));
            list.add(murRecipe("racines_" + side(f), Style.VIVANT, f, alongX));
        }
        // Floor and ceiling plugs: under an unused floor hole (door facing up), over an unused ceiling hole.
        for (Style style : List.of(Style.MINERAL, Style.VIVANT)) {
            String prefix = style == Style.MINERAL ? "eboulis_" : "racines_";
            list.add(new R(prefix + "sol", RoomType.MUR, style, 3, 2, 3).up(1, 1));
            list.add(new R(prefix + "plafond", RoomType.MUR, style, 3, 2, 3).down(1, 1));
        }
        return list;
    }

    private static String side(Facing f) {
        return switch (f) {
            case NORTH -> "nord";
            case SOUTH -> "sud";
            case EAST -> "est";
            case WEST -> "ouest";
            default -> f.name().toLowerCase();
        };
    }

    private static R murRecipe(String name, Style style, Facing f, boolean alongX) {
        R r = new R(name, RoomType.MUR, style, alongX ? 5 : 3, 6, alongX ? 3 : 5);
        return r.side(f, 2, 0);
    }

    /** A corridor that climbs 4 blocks from one door to the other, in half-steps. */
    private static R slope(R r, boolean northSouth) {
        int len = northSouth ? r.sz : r.sx;
        int high = D + 4;
        if (northSouth) r.side(Facing.NORTH, 3, high).side(Facing.SOUTH, 3, D);
        else r.side(Facing.WEST, 3, high).side(Facing.EAST, 3, D);
        r.walls(1).flat();
        java.util.function.IntToDoubleFunction height = i -> {
            double t = Math.clamp((i - 3) / (double) (len - 7), 0, 1);
            return high - t * (high - D);
        };
        r.floor = (x, z) -> (int) Math.floor(height.applyAsDouble(northSouth ? z : x));
        Block slab = slab(r.style);
        r.shape(c -> {
            for (int x = 0; x < c.sx; x++) {
                for (int z = 0; z < c.sz; z++) {
                    double h = height.applyAsDouble(northSouth ? z : x);
                    int f = (int) Math.floor(h);
                    if (h - f >= 0.5 && c.air(x, f + 1, z) && !c.kept(x, f + 1, z)) c.set(x, f + 1, z, slab);
                }
            }
        });
        return r;
    }

    /** A drop: open core 3×3 from top to bottom, ragged walls. */
    private static R shaft(R r) {
        r.up(3, 3).down(3, 3);
        r.shaft = true;
        r.floor = (x, z) -> 0;
        r.lightLevel = 12;
        r.shape(c -> {
            for (int y = 1; y < c.sy - 1; y++) {
                for (int z = 1; z < c.sz - 1; z++) {
                    for (int x = 1; x < c.sx - 1; x++) {
                        boolean core = x >= 2 && x <= 4 && z >= 2 && z <= 4;
                        if (!core && c.edge(x, z) == 1 && c.noise(x * 0.5, y * 0.35, z * 0.5, 31) > 0.55) c.set(x, y, z, RoomCanvas.ROCK);
                    }
                }
            }
            for (int y = 0; y < c.sy; y++) for (int z = 2; z <= 4; z++) for (int x = 2; x <= 4; x++) c.keep(x, y, z);
        });
        return r;
    }

    /**
     * Stairs: a spiral climbing the walls around an open shaft, to a landing under the hole in the ceiling,
     * then a ladder through it. {@code dir}/{@code startDeg} set where the low end is: the side doors must open
     * where the steps already pass overhead.
     */
    private static R stairs(R r, int dir, double startDeg, Block step, Block slab) {
        r.up(4, 4);
        r.shaft = true;
        r.bumps = false;
        r.lightLevel = 12;
        r.shape(c -> {
            int top = c.sy - 5;
            int hs0 = 2 * (D + 1) + 1, hsTop = 2 * (top + 1);
            for (int z = 1; z <= 7; z++) {
                for (int x = 1; x <= 7; x++) {
                    if (Math.max(Math.abs(x - 4), Math.abs(z - 4)) < 2) continue;
                    double theta = Math.toDegrees(Math.atan2(z - 4, x - 4));
                    double u = Math.floorMod((long) Math.round(dir * (theta - startDeg) * 10), 3600) / 10.0;
                    int hs = u >= 330 ? hsTop : hs0 + (int) Math.round(u / 330 * (hsTop - hs0));
                    step(c, x, z, hs, step, slab);
                }
            }
            for (int z = 3; z <= 5; z++) step(c, 3, z, hsTop, step, slab);
            for (int y = top + 1; y <= c.sy - 2; y++) c.set(2, y, 4, RoomCanvas.ROCK);
            for (int y = top + 1; y <= c.sy - 1; y++) {
                c.set(3, y, 4, Block.LADDER.withProperty("facing", "east"));
                c.keep(3, y, 4);
            }
        });
        r.dress(c -> {
            // Light down the open shaft (invisible, it does not stop a fall).
            for (int y = 4; y < c.sy - 1; y += 3) if (c.air(4, y, 4)) c.set(4, y, 4, RoomCanvas.light(12));
        });
        return r;
    }

    /**
     * An Estomac pit (design estomac §5): its only door is high in the wall; a ledge in front of it, then a ramp two
     * blocks wide spiralling down the round wall ({@code dir} 1 or -1, {@code perTurn} half-blocks lost per turn: at most
     * the inner ring's length, so each step is half a block) to the bottom. The inner side is open: a fall ends below.
     */
    private static R stomach(R r, double rx, double rz, int dir, int perTurn) {
        r.shaft = true;
        r.bumps = false;
        r.walls(1);
        r.lightLevel = 9;
        DoorSpec door = r.doors.getFirst();
        int high = door.b();
        Block step = Block.MUD_BRICKS, slab = Block.MUD_BRICK_SLAB;
        r.shape(c -> {
            double cx = (c.sx - 1) / 2.0, cz = (c.sz - 1) / 2.0;
            // A round chamber, ragged.
            for (int y = D + 1; y < c.sy - 1; y++) {
                for (int z = 1; z < c.sz - 1; z++) {
                    for (int x = 1; x < c.sx - 1; x++) {
                        double d = Math.hypot((x - cx) / rx, (z - cz) / rz) + (c.noise(x * 0.35, y * 0.2, z * 0.35, 301) - 0.5) * 0.16;
                        if (d > 1 && !c.kept(x, y, z)) c.set(x, y, z, RoomCanvas.ROCK);
                    }
                }
            }
            // The ledge, three blocks deep in front of the door.
            int[] face = jigsawPos(r, door);
            Facing f = door.facing();
            for (int k = 0; k <= 4; k++) {
                for (int l = -2; l <= 2; l++) {
                    int x = face[0] - f.dx * k + (f.dz != 0 ? l : 0), z = face[2] - f.dz * k + (f.dx != 0 ? l : 0);
                    if (x < 1 || z < 1 || x > c.sx - 2 || z > c.sz - 2) continue;
                    for (int y = high - 2; y <= high; y++) c.set(x, y, z, RoomCanvas.ROCK);
                    for (int y = high + 1; y <= high + 3; y++) {
                        if (!c.kept(x, y, z)) c.set(x, y, z, Block.AIR);
                        c.keep(x, y, z);
                    }
                }
            }
            // The ramp: the two rings of air along the wall, lower and lower with the angle from the door.
            int hsTop = 2 * (high + 1), hsFloor = 2 * (D + 1);
            double ring = Math.min(rx, rz);
            double theta0 = Math.toDegrees(Math.atan2(face[2] - cz, face[0] - cx));
            for (int z = 1; z < c.sz - 1; z++) {
                for (int x = 1; x < c.sx - 1; x++) {
                    double d = Math.hypot((x - cx) / rx, (z - cz) / rz);
                    if (d > 1.02 || (1 - d) * ring > 2.3) continue;
                    double theta = Math.toDegrees(Math.atan2(z - cz, x - cx));
                    double u = Math.floorMod((long) Math.round(dir * (theta - theta0) * 10), 3600) / 10.0;
                    for (int turn = 0; ; turn++) {
                        int hs = hsTop - (int) Math.round((u + 360 * turn) / 360 * perTurn);
                        if (hs <= hsFloor + 1) break;
                        step(c, x, z, hs, step, slab);
                    }
                }
            }
        });
        r.dress(c -> veins(c, 0.08));
        r.dress(c -> {
            // Light all the way down the pit (invisible, it does not stop a fall).
            int cx = c.sx / 2, cz = c.sz / 2;
            for (int y = D + 4; y < c.sy - 2; y += 4) {
                for (int[] o : new int[][]{{-2, -2}, {2, 2}, {-2, 2}, {2, -2}}) {
                    if (c.air(cx + o[0], y, cz + o[1])) c.set(cx + o[0], y, cz + o[1], RoomCanvas.light(9));
                }
            }
        });
        return r;
    }

    private static void step(RoomCanvas c, int x, int z, int hs, Block step, Block slab) {
        int topRow;
        if (hs % 2 == 0) {
            topRow = hs / 2 - 1;
            c.set(x, topRow, z, step);
        } else {
            topRow = (hs - 1) / 2;
            c.set(x, topRow, z, slab);
            if (!c.kept(x, topRow - 1, z)) c.set(x, topRow - 1, z, step);
            topRow--;
        }
        // Low steps sit on rock; higher ones float, so one walks underneath.
        if (topRow - 1 - (D + 1) < 3) {
            for (int y = D + 1; y < topRow; y++) if (!c.kept(x, y, z)) c.set(x, y, z, step);
        } else if (!c.kept(x, topRow - 1, z)) {
            c.set(x, topRow - 1, z, step);
        }
        for (int y = topRow; y <= topRow + 3; y++) c.keep(x, y, z);
    }

    // ------------------------------------------------------------------------------------------------
    // Sculpting a cave room
    // ------------------------------------------------------------------------------------------------

    private static RoomCanvas cave(R r) {
        RoomCanvas c = new RoomCanvas(r.sx, r.sy, r.sz, r.name.hashCode());
        int cx = r.sx / 2, cz = r.sz / 2;
        List<int[]> entrances = new ArrayList<>();
        for (DoorSpec d : r.doors) if (!d.facing().vertical()) entrances.add(facePoint(r, d));

        // 1. The hollow: walls of noisy thickness, a floor with a few bumps, a dome-shaped ceiling.
        for (int x = 0; x < r.sx; x++) {
            for (int z = 0; z < r.sz; z++) {
                int e = c.edge(x, z);
                int floor = r.floor != null ? r.floor.applyAsInt(x, z) : D;
                boolean nearDoor = false;
                for (int[] p : entrances) if (Math.abs(p[0] - x) + Math.abs(p[2] - z) < 6) nearDoor = true;
                boolean nearCentre = Math.abs(x - cx) <= 2 && Math.abs(z - cz) <= 2;
                if (r.bumps && r.floor == null && !nearDoor && !nearCentre && c.noise(x * 0.23, 0, z * 0.23, 11) > 0.68) floor++;
                int top;
                if (r.shaft) {
                    top = r.sy - 2;
                } else {
                    double half = Math.min(r.sx, r.sz) / 2.0;
                    double dome = Math.sqrt(Math.clamp(e / half, 0, 1));
                    top = (int) Math.round(floor + r.headroom + (r.sy - 2 - floor - r.headroom) * dome - c.noise(x * 0.3, 5, z * 0.3, 12) * 2);
                    top = Math.clamp(top, floor + 3, r.sy - 2);
                }
                for (int y = floor + 1; y <= top; y++) {
                    int t = r.shaft ? 1 : 1 + (int) (c.noise(x * 0.17, y * 0.22, z * 0.17, 13) * (r.wallVar + 1));
                    if (e >= t) c.set(x, y, z, Block.AIR);
                }
            }
        }

        // 2. Doors: a 3×3 tunnel from each side door to the hollow, holes for vertical doors.
        for (DoorSpec d : r.doors) {
            switch (d.facing()) {
                case UP -> {
                    for (int z = d.b() - 1; z <= d.b() + 1; z++) {
                        for (int x = d.a() - 1; x <= d.a() + 1; x++) {
                            for (int y = r.sy - 1; y > 0 && !c.air(x, y, z); y--) c.set(x, y, z, Block.AIR);
                            for (int y = 0; y < r.sy; y++) c.keep(x, y, z);
                        }
                    }
                }
                case DOWN -> {
                    int fr = Math.max(0, c.floorAt(d.a(), d.b()));
                    for (int z = d.b() - 1; z <= d.b() + 1; z++) {
                        for (int x = d.a() - 1; x <= d.a() + 1; x++) {
                            for (int y = 0; y <= fr; y++) c.set(x, y, z, Block.AIR);
                            for (int y = 0; y < r.sy; y++) c.keep(x, y, z);
                        }
                    }
                    // The ladder's wall, on the west side of the hole.
                    for (int y = 0; y <= fr; y++) c.set(d.a() - 2, y, d.b(), RoomCanvas.ROCK);
                }
                default -> tunnel(c, r, d);
            }
        }
        for (int[] p : entrances) pathTo(c, p[0], p[2], cx, cz);
        if (r.type == RoomType.GUEULE) {
            // Arrival spot: the column at the centre stays clear.
            for (int y = 0; y < r.sy; y++) for (int z = cz - 1; z <= cz + 1; z++) for (int x = cx - 1; x <= cx + 1; x++) if (c.air(x, y, z)) c.keep(x, y, z);
        }

        // 3. Room-specific shaping, then paint, signs, decoration, light.
        r.shape.accept(c);
        paint(c, r.style);
        signs(c, r);
        decorate(c, r.style);
        int level = r.lightLevel > 0 ? r.lightLevel : switch (r.style) {
            case MINERAL -> 13;
            case VIVANT -> 11;
            case CRISTAL -> 10;
            case CHAIR -> 9;
        };
        lights(c, level);
        r.dress.accept(c);

        // 4. Ladders in floor holes, then the Jigsaws.
        for (DoorSpec d : r.doors) {
            if (d.facing() != Facing.DOWN || r.type == RoomType.PUITS) continue;
            for (int y = 0; y <= D + 2 && y < r.sy; y++) {
                if (!c.air(d.a() - 1, y, d.b())) break;
                if (y > 0 && c.solid(d.a() - 1, y - 1, d.b())) break;
                if (!c.solid(d.a() - 2, y, d.b())) break;
                c.set(d.a() - 1, y, d.b(), Block.LADDER.withProperty("facing", "east"));
            }
        }
        for (DoorSpec d : r.doors) {
            int[] p = jigsawPos(r, d);
            c.set(p[0], p[1], p[2], jigsaw(d.facing()));
        }
        int signs = 0;
        for (int y = 0; y < r.sy; y++) for (int z = 0; z < r.sz; z++) for (int x = 0; x < r.sx; x++) if (c.get(x, y, z).name().endsWith("_sign")) signs++;
        if (signs != r.signs.size()) System.out.println("ATTENTION : " + r.name + " a " + signs + " panneau(x) au lieu de " + r.signs.size());
        return c;
    }

    /** Face point of a side door (where its Jigsaw sits): x, floor row, z. */
    private static int[] facePoint(R r, DoorSpec d) {
        return jigsawPos(r, d);
    }

    private static int[] jigsawPos(R r, DoorSpec d) {
        return switch (d.facing()) {
            case NORTH -> new int[]{d.a(), d.b(), 0};
            case SOUTH -> new int[]{d.a(), d.b(), r.sz - 1};
            case WEST -> new int[]{0, d.b(), d.a()};
            case EAST -> new int[]{r.sx - 1, d.b(), d.a()};
            case UP -> new int[]{d.a(), r.sy - 1, d.b()};
            case DOWN -> new int[]{d.a(), 0, d.b()};
        };
    }

    private static void tunnel(RoomCanvas c, R r, DoorSpec d) {
        Facing f = d.facing();
        int[] p = facePoint(r, d);
        int inX = -f.dx, inZ = -f.dz;
        int depthMax = (f.dx != 0 ? r.sx : r.sz) / 2;
        for (int k = 0; k <= depthMax; k++) {
            boolean alreadyOpen = k > 0;
            for (int l = -1; l <= 1; l++) {
                for (int y = d.b() + 1; y <= d.b() + 3; y++) {
                    int x = p[0] + inX * k + (f.dz != 0 ? l : 0);
                    int z = p[2] + inZ * k + (f.dx != 0 ? l : 0);
                    if (!c.air(x, y, z)) alreadyOpen = false;
                    c.set(x, y, z, Block.AIR);
                    c.keep(x, y, z);
                }
                int x = p[0] + inX * k + (f.dz != 0 ? l : 0);
                int z = p[2] + inZ * k + (f.dx != 0 ? l : 0);
                c.set(x, d.b(), z, RoomCanvas.ROCK);
                c.markPath(x, z);
            }
            if (alreadyOpen && k >= 2) break;
        }
    }

    private static void pathTo(RoomCanvas c, int x0, int z0, int x1, int z1) {
        int steps = Math.max(Math.abs(x1 - x0), Math.abs(z1 - z0));
        for (int i = 0; i <= steps; i++) {
            double t = steps == 0 ? 0 : i / (double) steps;
            int x = (int) Math.round(x0 + (x1 - x0) * t), z = (int) Math.round(z0 + (z1 - z0) * t);
            for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) c.markPath(x + dx, z + dz);
        }
    }

    // ------------------------------------------------------------------------------------------------
    // Styles: what the rock is made of, and what grows on it
    // ------------------------------------------------------------------------------------------------

    private record Palettes(Palette wall, Palette floor, Palette ceiling) {}

    private static final Map<Style, Palettes> PALETTES = Map.of(
            Style.MINERAL, new Palettes(
                    Palette.of(Block.STONE, 32, Block.ANDESITE, 18, Block.TUFF, 14, Block.COBBLESTONE, 10, Block.DEEPSLATE, 10,
                            Block.DRIPSTONE_BLOCK, 8, Block.CALCITE, 3, Block.COAL_ORE, 2, Block.COPPER_ORE, 1),
                    Palette.of(Block.STONE, 24, Block.GRAVEL, 14, Block.COBBLESTONE, 14, Block.ANDESITE, 14, Block.TUFF, 10,
                            Block.DRIPSTONE_BLOCK, 12, Block.COARSE_DIRT, 6),
                    Palette.of(Block.STONE, 34, Block.DRIPSTONE_BLOCK, 30, Block.ANDESITE, 14, Block.TUFF, 12, Block.DEEPSLATE, 8)),
            Style.VIVANT, new Palettes(
                    Palette.of(Block.MOSS_BLOCK, 22, Block.MOSSY_COBBLESTONE, 16, Block.ROOTED_DIRT, 14, Block.STONE, 14, Block.DEEPSLATE, 10,
                            Block.MUD, 8, Block.TUFF, 8, Block.CLAY, 4, Block.NETHER_WART_BLOCK, 3),
                    Palette.of(Block.MOSS_BLOCK, 50, Block.MUD, 12, Block.ROOTED_DIRT, 10, Block.MOSSY_COBBLESTONE, 10, Block.COARSE_DIRT, 8,
                            Block.CLAY, 5, Block.PACKED_MUD, 5),
                    Palette.of(Block.ROOTED_DIRT, 30, Block.MOSS_BLOCK, 28, Block.MOSSY_COBBLESTONE, 12, Block.STONE, 12, Block.DEEPSLATE, 10,
                            Block.NETHER_WART_BLOCK, 6)),
            Style.CRISTAL, new Palettes(
                    Palette.of(Block.CALCITE, 26, Block.AMETHYST_BLOCK, 24, Block.SMOOTH_BASALT, 14, Block.DEEPSLATE, 14, Block.TUFF, 10,
                            Block.BUDDING_AMETHYST, 4),
                    Palette.of(Block.CALCITE, 30, Block.DEEPSLATE, 20, Block.SMOOTH_BASALT, 16, Block.TUFF, 14, Block.AMETHYST_BLOCK, 14,
                            Block.COBBLED_DEEPSLATE, 6),
                    Palette.of(Block.AMETHYST_BLOCK, 34, Block.CALCITE, 28, Block.SMOOTH_BASALT, 16, Block.DEEPSLATE, 16, Block.BUDDING_AMETHYST, 6)),
            Style.CHAIR, new Palettes(
                    Palette.of(Block.NETHER_WART_BLOCK, 34, Block.RED_MUSHROOM_BLOCK, 12, Block.MUD, 12, Block.PACKED_MUD, 10,
                            Block.CRIMSON_HYPHAE, 8, Block.MOSS_BLOCK, 8, Block.DEEPSLATE, 10, Block.SHROOMLIGHT, 3),
                    Palette.of(Block.CRIMSON_NYLIUM, 25, Block.MUD, 25, Block.NETHER_WART_BLOCK, 20, Block.PACKED_MUD, 12, Block.MOSS_BLOCK, 10,
                            Block.MAGMA_BLOCK, 6),
                    Palette.of(Block.NETHER_WART_BLOCK, 34, Block.RED_MUSHROOM_BLOCK, 14, Block.SHROOMLIGHT, 6, Block.MUD, 14,
                            Block.CRIMSON_HYPHAE, 16, Block.DEEPSLATE, 16)));

    private static Block slab(Style style) {
        return switch (style) {
            case MINERAL -> Block.COBBLESTONE_SLAB;
            case VIVANT -> Block.MOSSY_COBBLESTONE_SLAB;
            case CRISTAL -> Block.COBBLED_DEEPSLATE_SLAB;
            case CHAIR -> Block.MUD_BRICK_SLAB;
        };
    }

    private static boolean open(RoomCanvas c, int x, int y, int z) {
        return c.in(x, y, z) && !c.solid(x, y, z);
    }

    /** Rock that shows takes the style's blocks: floor, ceiling or wall palette. */
    private static void paint(RoomCanvas c, Style style) {
        Palettes p = PALETTES.get(style);
        for (int y = 0; y < c.sy; y++) {
            for (int z = 0; z < c.sz; z++) {
                for (int x = 0; x < c.sx; x++) {
                    if (c.get(x, y, z) != RoomCanvas.ROCK) continue;
                    boolean up = open(c, x, y + 1, z), down = open(c, x, y - 1, z);
                    boolean side = open(c, x + 1, y, z) || open(c, x - 1, y, z) || open(c, x, y, z + 1) || open(c, x, y, z - 1);
                    if (!up && !down && !side) continue;
                    Palette palette = up ? p.floor() : down ? p.ceiling() : p.wall();
                    Block b = c.patch(palette, x, y, z, up ? 41 : down ? 43 : 45);
                    // Gravel would fall into a hole or a pool in singleplayer.
                    if (b == Block.GRAVEL && !c.solid(x, y - 1, z)) b = Block.COBBLESTONE;
                    c.set(x, y, z, b);
                }
            }
        }
    }

    private static void decorate(RoomCanvas c, Style style) {
        for (int y = c.sy - 2; y >= 1; y--) {
            for (int z = 0; z < c.sz; z++) {
                for (int x = 0; x < c.sx; x++) {
                    if (!c.free(x, y, z)) continue;
                    boolean onFloor = c.solid(x, y - 1, z), underCeiling = c.solid(x, y + 1, z);
                    boolean byWall = c.solid(x + 1, y, z) || c.solid(x - 1, y, z) || c.solid(x, y, z + 1) || c.solid(x, y, z - 1);
                    double r = c.rand(x, y, z, 51);
                    switch (style) {
                        case MINERAL -> mineral(c, x, y, z, onFloor, underCeiling, byWall, r);
                        case VIVANT -> living(c, x, y, z, onFloor, underCeiling, byWall, r);
                        case CRISTAL -> crystal(c, x, y, z, onFloor, underCeiling, byWall, r);
                        case CHAIR -> flesh(c, x, y, z, onFloor, underCeiling, byWall, r);
                    }
                }
            }
        }
    }

    private static void mineral(RoomCanvas c, int x, int y, int z, boolean onFloor, boolean underCeiling, boolean byWall, double r) {
        if (underCeiling && r < 0.05) {
            hang(c, x, y, z, 1 + (int) (c.rand(x, y, z, 52) * 4));
        } else if (underCeiling && byWall && r < 0.09) {
            c.set(x, y, z, Block.COBWEB);
        } else if (onFloor && !c.onPath(x, z) && c.wallDistance(x, y, z) <= 2 && r < 0.06) {
            rise(c, x, y, z, 1 + (int) (c.rand(x, y, z, 53) * 3));
        } else if (byWall && !onFloor && r < 0.035) {
            c.lichen(x, y, z);
        }
    }

    private static void living(RoomCanvas c, int x, int y, int z, boolean onFloor, boolean underCeiling, boolean byWall, double r) {
        if (onFloor) {
            Block below = c.get(x, y - 1, z);
            if (below == Block.MOSS_BLOCK) {
                if (r < 0.30) c.set(x, y, z, Block.MOSS_CARPET);
                else if (r < 0.40) c.set(x, y, z, Block.SHORT_GRASS);
                else if (r < 0.43) c.set(x, y, z, Block.FERN);
                else if (r < 0.47 && !c.onPath(x, z) && c.wallDistance(x, y, z) <= 2 && c.free(x, y + 1, z)) {
                    c.set(x, y, z, c.rand(x, y, z, 54) < 0.5 ? Block.AZALEA : Block.FLOWERING_AZALEA);
                }
            } else if (r < 0.05 && !c.onPath(x, z)) {
                c.set(x, y, z, c.rand(x, y, z, 55) < 0.5 ? Block.BROWN_MUSHROOM : Block.RED_MUSHROOM);
            }
        } else if (underCeiling) {
            if (r < 0.06) {
                vines(c, x, y, z, 1 + (int) (c.rand(x, y, z, 56) * 5));
            } else if (r < 0.18) {
                c.set(x, y, z, Block.HANGING_ROOTS);
            } else if (r < 0.195) {
                c.set(x, y, z, Block.SPORE_BLOSSOM);
            }
        } else if (byWall && r < 0.045) {
            c.lichen(x, y, z);
        }
    }

    private static void crystal(RoomCanvas c, int x, int y, int z, boolean onFloor, boolean underCeiling, boolean byWall, double r) {
        if (r < 0.065) {
            Facing support = null;
            if (underCeiling && glassy(c.get(x, y + 1, z))) support = Facing.UP;
            else if (onFloor && glassy(c.get(x, y - 1, z)) && !c.onPath(x, z) && c.wallDistance(x, y, z) <= 2) support = Facing.DOWN;
            else {
                for (Facing f : List.of(Facing.NORTH, Facing.SOUTH, Facing.EAST, Facing.WEST)) {
                    if (glassy(c.get(x + f.dx, y, z + f.dz))) {
                        support = f;
                        break;
                    }
                }
            }
            if (support == null) return;
            double t = c.rand(x, y, z, 57);
            Block bud = t < 0.35 ? Block.AMETHYST_CLUSTER : t < 0.6 ? Block.LARGE_AMETHYST_BUD : t < 0.8 ? Block.MEDIUM_AMETHYST_BUD : Block.SMALL_AMETHYST_BUD;
            c.set(x, y, z, bud.withProperty("facing", support.opposite().name().toLowerCase()));
        } else if (underCeiling && r < 0.08) {
            hang(c, x, y, z, 1 + (int) (c.rand(x, y, z, 58) * 3));
        } else if (byWall && r < 0.095) {
            c.lichen(x, y, z);
        }
    }

    private static boolean glassy(Block b) {
        return b == Block.AMETHYST_BLOCK || b == Block.BUDDING_AMETHYST || b == Block.CALCITE;
    }

    private static void flesh(RoomCanvas c, int x, int y, int z, boolean onFloor, boolean underCeiling, boolean byWall, double r) {
        if (underCeiling && r < 0.08) {
            int len = Math.min(1 + (int) (c.rand(x, y, z, 59) * 4), c.clearanceDown(x, y, z) - 3);
            for (int i = 0; i < len; i++) c.set(x, y - i, z, i == len - 1 ? Block.WEEPING_VINES : Block.WEEPING_VINES_PLANT);
        } else if (onFloor && !c.onPath(x, z) && r < 0.06) {
            c.set(x, y, z, c.rand(x, y, z, 60) < 0.6 ? Block.CRIMSON_ROOTS : Block.CRIMSON_FUNGUS);
        }
    }

    /** A stalactite under the ceiling at (x, y, z), shortened so it never hangs lower than head height. */
    private static void hang(RoomCanvas c, int x, int y, int z, int length) {
        int len = Math.min(length, c.clearanceDown(x, y, z) - 3);
        for (int i = 0; i < len; i++) if (!c.free(x, y - i, z)) return;
        if (len >= 1) c.dripstone(x, y, z, len, true);
    }

    private static void rise(RoomCanvas c, int x, int y, int z, int length) {
        int len = length;
        for (int i = 0; i < len; i++) {
            if (!c.free(x, y + i, z)) {
                len = i;
                break;
            }
        }
        if (len >= 1 && c.free(x, y + len, z)) c.dripstone(x, y, z, len, false);
    }

    private static void vines(RoomCanvas c, int x, int y, int z, int length) {
        int len = Math.min(length, c.clearanceDown(x, y, z) - 3);
        for (int i = 0; i < len; i++) if (!c.free(x, y - i, z)) return;
        for (int i = 0; i < len; i++) {
            boolean berries = c.rand(x, y - i, z, 61) < 0.45;
            Block b = i == len - 1 ? Block.CAVE_VINES : Block.CAVE_VINES_PLANT;
            c.set(x, y - i, z, b.withProperty("berries", String.valueOf(berries)));
        }
    }

    /** Invisible light blocks on a loose grid, a few blocks above the floor. */
    private static void lights(RoomCanvas c, int level) {
        int spacing = 6;
        for (int gx = 2; gx < c.sx - 1; gx += spacing) {
            for (int gz = 2; gz < c.sz - 1; gz += spacing) {
                int x = Math.clamp(gx + (int) (c.rand(gx, 0, gz, 71) * 3) - 1, 1, c.sx - 2);
                int z = Math.clamp(gz + (int) (c.rand(gx, 1, gz, 72) * 3) - 1, 1, c.sz - 2);
                int floor = c.floorAt(x, z);
                if (floor < 0) continue;
                for (int y = Math.min(floor + 5, c.sy - 2); y > floor + 2; y--) {
                    if (c.air(x, y, z) && c.air(x, y - 1, z)) {
                        c.set(x, y, z, RoomCanvas.light(level));
                        break;
                    }
                }
            }
        }
    }

    // ------------------------------------------------------------------------------------------------
    // Signs and doors
    // ------------------------------------------------------------------------------------------------

    private static void signs(RoomCanvas c, R r) {
        List<int[]> placed = new ArrayList<>();
        List<int[]> doors = new ArrayList<>();
        for (DoorSpec d : r.doors) doors.add(jigsawPos(r, d));
        int cx = r.sx / 2, cz = r.sz / 2;
        for (SignSpec s : r.signs) {
            int[] best = null;
            double bestScore = Double.MAX_VALUE;
            for (int y = 1; y < c.sy - 2; y++) {
                for (int z = 1; z < c.sz - 1; z++) {
                    for (int x = 1; x < c.sx - 1; x++) {
                        if (!c.free(x, y, z) || !c.air(x, y + 1, z)) continue;
                        Facing wall = null;
                        if (s.where() == Where.PAROI) {
                            // Two blocks or more above the floor, against a wall.
                            if (!c.air(x, y - 1, z) || !c.air(x, y - 2, z) || c.solid(x, y - 3, z) && c.solid(x, y - 2, z)) continue;
                            for (Facing f : List.of(Facing.NORTH, Facing.SOUTH, Facing.EAST, Facing.WEST)) {
                                if (c.solid(x + f.dx, y, z + f.dz) && !c.kept(x + f.dx, y, z + f.dz)) wall = f;
                            }
                            if (wall == null || c.clearanceDown(x, y - 1, z) > 6) continue;
                        } else {
                            if (!c.solid(x, y - 1, z) || c.get(x, y - 1, z).name().contains("slab")) continue;
                        }
                        boolean far = true;
                        for (int[] p : placed) if (Math.abs(p[0] - x) + Math.abs(p[2] - z) < 3) far = false;
                        if (!far) continue;
                        double doorDist = Double.MAX_VALUE;
                        for (int[] p : doors) doorDist = Math.min(doorDist, Math.hypot(p[0] - x, p[2] - z));
                        double noise = c.rand(x, y, z, 81) * 2;
                        double score = switch (s.where()) {
                            case CENTRE -> Math.hypot(x - cx, z - cz) + noise + (c.onPath(x, z) ? 1.5 : 0);
                            case MUR -> c.wallDistance(x, y, z) == 1 && !c.onPath(x, z) && doorDist > 3 ? noise - doorDist * 0.3 : Double.MAX_VALUE;
                            case FOND -> !c.onPath(x, z) && c.wallDistance(x, y, z) <= 2 ? noise - doorDist : Double.MAX_VALUE;
                            case PASSAGE -> c.onPath(x, z) && doorDist > 3 && Math.hypot(x - cx, z - cz) > 3
                                    ? noise - Math.min(doorDist, 6) * 0.3 : Double.MAX_VALUE;
                            case PAROI -> Math.hypot(x - cx, z - cz) * 0.3 + noise * 3;
                            case POINT -> Math.hypot(x - s.at()[0], z - s.at()[1]) + noise * 0.01 - s.at()[2] * y * 0.3;
                        };
                        if (score < bestScore) {
                            bestScore = score;
                            best = new int[]{x, y, z, wall == null ? -1 : wall.ordinal()};
                        }
                    }
                }
            }
            if (best == null) {
                System.out.println("Pas de place pour le panneau " + s.lines() + " dans " + r.name);
                continue;
            }
            if (best[3] >= 0) {
                // A wall sign faces away from its wall.
                c.set(best[0], best[1], best[2], wallSign(Facing.values()[best[3]].opposite(), s.lines()));
            } else {
                double yaw = Math.toDegrees(Math.atan2(-(cx - best[0]), cz - best[2]));
                int rotation = Math.floorMod(Math.round(yaw / 22.5), 16);
                if (best[0] == cx && best[2] == cz) rotation = 0;
                c.set(best[0], best[1], best[2], sign(rotation, s.lines()));
            }
            for (int dy = 0; dy <= 1; dy++) c.keep(best[0], best[1] + dy, best[2]);
            placed.add(best);
        }
    }

    private static Block wallSign(Facing facing, List<String> lines) {
        Block standing = sign(0, lines);
        return Block.SPRUCE_WALL_SIGN.withProperty("facing", facing.name().toLowerCase()).withNbt(standing.nbt());
    }

    private static Block sign(int rotation, List<String> lines) {
        List<BinaryTag> front = new ArrayList<>(), back = new ArrayList<>();
        for (int i = 0; i < 4; i++) {
            front.add(StringBinaryTag.stringBinaryTag(i < lines.size() ? lines.get(i) : ""));
            back.add(StringBinaryTag.stringBinaryTag(""));
        }
        CompoundBinaryTag nbt = CompoundBinaryTag.builder()
                .putString("id", "minecraft:sign")
                .put("front_text", text(front))
                .put("back_text", text(back))
                .putBoolean("is_waxed", false)
                .build();
        return Block.SPRUCE_SIGN.withProperty("rotation", String.valueOf(rotation)).withNbt(nbt);
    }

    private static CompoundBinaryTag text(List<BinaryTag> messages) {
        return CompoundBinaryTag.builder()
                .put("messages", ListBinaryTag.from(messages))
                .putString("color", "black")
                .putBoolean("has_glowing_text", false)
                .build();
    }

    private static Block jigsaw(Facing f) {
        String orientation = f.vertical() ? f.name().toLowerCase() + "_north" : f.name().toLowerCase() + "_up";
        CompoundBinaryTag nbt = CompoundBinaryTag.builder()
                .putString("id", "minecraft:jigsaw")
                .putString("name", "minecraft:empty")
                .putString("target", "minecraft:empty")
                .putString("pool", "minecraft:empty")
                .putString("final_state", "minecraft:air")
                .putString("joint", "rollable")
                .build();
        return Block.JIGSAW.withProperty("orientation", orientation).withNbt(nbt);
    }

    // ------------------------------------------------------------------------------------------------
    // Features
    // ------------------------------------------------------------------------------------------------

    /** The Gueule's teeth: long dripstone fangs from the ceiling and short ones from the floor, in a ring. */
    private static void teeth(RoomCanvas c) {
        for (int z = 0; z < c.sz; z++) {
            for (int x = 0; x < c.sx; x++) {
                int e = c.edge(x, z);
                if (e < 3 || e > 4) continue;
                for (int y = c.sy - 2; y > 1; y--) {
                    if (!c.free(x, y, z)) continue;
                    double r = c.rand(x, y, z, 91);
                    if (c.solid(x, y + 1, z) && r < 0.35) hang(c, x, y, z, 2 + (int) (c.rand(x, y, z, 92) * 5));
                    else if (c.solid(x, y - 1, z) && !c.onPath(x, z) && r < 0.3) rise(c, x, y, z, 1 + (int) (c.rand(x, y, z, 93) * 3));
                }
            }
        }
    }

    /** A Guild camp by a wall: barrels and a lantern on a post. */
    private static void camp(RoomCanvas c) {
        for (int z = 2; z < c.sz - 2; z++) {
            for (int x = 2; x < c.sx - 2; x++) {
                int f = c.floorAt(x, z);
                if (f < 0) continue;
                int y = f + 1;
                if (c.onPath(x, z) || c.wallDistance(x, y, z) != 1 || !c.free(x, y, z) || !c.free(x + 1, y, z) || !c.free(x, y, z + 1)
                        || !c.solid(x + 1, y - 1, z) || !c.solid(x, y - 1, z + 1) || c.onPath(x + 1, z) || c.onPath(x, z + 1)) continue;
                if (!c.free(x, y + 1, z) || !c.free(x, y + 2, z)) continue;
                c.set(x, y, z, Block.SPRUCE_FENCE);
                c.set(x, y + 1, z, Block.LANTERN);
                c.set(x + 1, y, z, Block.BARREL.withProperty("facing", "up"));
                c.set(x, y, z + 1, Block.BARREL.withProperty("facing", "north"));
                return;
            }
        }
    }

    /** Natural columns from floor to ceiling, off the paths. */
    private static void pillars(RoomCanvas c, int count, int salt) {
        int made = 0;
        for (int tries = 0; tries < 200 && made < count; tries++) {
            int px = 3 + (int) (c.rand(tries, 0, salt, 101) * (c.sx - 6));
            int pz = 3 + (int) (c.rand(tries, 1, salt, 102) * (c.sz - 6));
            double radius = 1.2 + c.rand(tries, 2, salt, 103) * 0.9;
            boolean ok = true;
            for (int dz = -3; dz <= 3 && ok; dz++) for (int dx = -3; dx <= 3; dx++) if (c.onPath(px + dx, pz + dz)) ok = false;
            if (!ok || c.edge(px, pz) < 3) continue;
            for (int y = 1; y < c.sy - 1; y++) {
                double rr = radius * (0.85 + 0.35 * c.noise(px, y * 0.3, pz, 104));
                for (int dz = -3; dz <= 3; dz++) {
                    for (int dx = -3; dx <= 3; dx++) {
                        if (Math.hypot(dx, dz) <= rr && c.free(px + dx, y, pz + dz)) c.set(px + dx, y, pz + dz, RoomCanvas.ROCK);
                    }
                }
            }
            made++;
        }
    }

    /** A forest of dripstone: big stalagmites and stalactites everywhere but on the paths. */
    private static void forest(RoomCanvas c) {
        for (int z = 1; z < c.sz - 1; z++) {
            for (int x = 1; x < c.sx - 1; x++) {
                if (c.onPath(x, z)) continue;
                int f = c.floorAt(x, z);
                if (f < 0 || c.rand(x, 0, z, 111) > 0.12) continue;
                int height = 2 + (int) (c.rand(x, 1, z, 112) * 5);
                rise(c, x, f + 1, z, height);
            }
        }
        for (int z = 1; z < c.sz - 1; z++) {
            for (int x = 1; x < c.sx - 1; x++) {
                for (int y = c.sy - 2; y > 2; y--) {
                    if (c.free(x, y, z) && c.solid(x, y + 1, z) && c.rand(x, y, z, 113) < 0.1) hang(c, x, y, z, 2 + (int) (c.rand(x, y, z, 114) * 5));
                }
            }
        }
    }

    /** An underground lake in the middle, the door paths left as natural causeways; lily pads and sea pickles. */
    private static void lake(RoomCanvas c) {
        double cx = c.sx / 2.0, cz = c.sz / 2.0;
        for (int z = 2; z < c.sz - 2; z++) {
            for (int x = 2; x < c.sx - 2; x++) {
                double d = Math.hypot((x - cx) / (c.sx * 0.36), (z - cz) / (c.sz * 0.36)) + (c.noise(x * 0.25, 0, z * 0.25, 121) - 0.5) * 0.5;
                if (d > 1 || c.onPath(x, z) || c.floorAt(x, z) != D) continue;
                c.set(x, D, z, Block.WATER);
                c.set(x, D - 1, z, Block.WATER);
                double r = c.rand(x, 0, z, 122);
                if (r < 0.06) c.set(x, D - 1, z, Block.SEA_PICKLE.withProperties(Map.of("pickles", "3", "waterlogged", "true")));
                else if (r < 0.12 && c.air(x, D + 1, z)) c.set(x, D + 1, z, Block.LILY_PAD);
            }
        }
    }

    /** A pool under a ceiling hole, to break the fall (and the look of it). */
    private static void pool(RoomCanvas c, int px, int pz, double radius) {
        for (int z = 1; z < c.sz - 1; z++) {
            for (int x = 1; x < c.sx - 1; x++) {
                if (Math.hypot(x - px, z - pz) > radius + (c.noise(x * 0.4, 0, z * 0.4, 131) - 0.5)) continue;
                if (c.floorAt(x, z) != D) continue;
                c.set(x, D, z, Block.WATER);
                c.set(x, D - 1, z, Block.WATER);
            }
        }
    }

    /** Mounds of rubble on the floor, off the paths. */
    private static void mounds(RoomCanvas c, int count) {
        Palette rubble = Palette.of(Block.COBBLESTONE, 4, Block.MOSSY_COBBLESTONE, 3, Block.GRAVEL, 3, Block.ANDESITE, 2, Block.ROOTED_DIRT, 2);
        for (int i = 0; i < count; i++) {
            int px = 3 + (int) (c.rand(i, 0, 0, 141) * (c.sx - 6)), pz = 3 + (int) (c.rand(i, 1, 0, 142) * (c.sz - 6));
            double radius = 2 + c.rand(i, 2, 0, 143) * 1.5;
            for (int dz = -4; dz <= 4; dz++) {
                for (int dx = -4; dx <= 4; dx++) {
                    int x = px + dx, z = pz + dz;
                    double d = Math.hypot(dx, dz) / radius;
                    if (d > 1 || c.onPath(x, z)) continue;
                    int f = c.floorAt(x, z);
                    if (f < 0) continue;
                    int h = d < 0.45 ? 2 : 1;
                    for (int y = f + 1; y <= f + h; y++) if (c.free(x, y, z)) c.set(x, y, z, c.patch(rubble, x, y, z, 144));
                }
            }
        }
    }

    /** A rim of cobbled stone around a floor hole. */
    private static void rim(RoomCanvas c, int hx, int hz) {
        for (int dz = -2; dz <= 2; dz++) {
            for (int dx = -2; dx <= 2; dx++) {
                if (Math.max(Math.abs(dx), Math.abs(dz)) != 2) continue;
                int x = hx + dx, z = hz + dz;
                int f = c.floorAt(x, z);
                if (f >= 0 && c.get(x, f, z) != Block.LADDER) c.set(x, f, z, c.rand(x, f, z, 151) < 0.5 ? Block.COBBLED_DEEPSLATE : Block.POLISHED_ANDESITE);
            }
        }
    }

    /** An azalea tree in the moss: an oak trunk and a crown of flowering leaves. */
    private static void azaleaTree(RoomCanvas c) {
        for (int tries = 0; tries < 200; tries++) {
            int px = 4 + (int) (c.rand(tries, 0, 0, 161) * (c.sx - 8)), pz = 4 + (int) (c.rand(tries, 1, 0, 162) * (c.sz - 8));
            boolean ok = true;
            for (int dz = -2; dz <= 2 && ok; dz++) for (int dx = -2; dx <= 2; dx++) if (c.onPath(px + dx, pz + dz)) ok = false;
            int f = c.floorAt(px, pz);
            if (!ok || f < 0 || c.clearanceDown(px, c.sy - 2, pz) < 0) continue;
            int trunk = 4;
            boolean room = true;
            for (int y = f + 1; y <= f + trunk + 2; y++) if (!c.air(px, y, pz) && c.get(px, y, pz) != Block.MOSS_CARPET && c.get(px, y, pz) != Block.SHORT_GRASS) room = false;
            if (!room) continue;
            c.set(px, f, pz, Block.ROOTED_DIRT);
            for (int y = f + 1; y <= f + trunk; y++) c.set(px, y, pz, Block.OAK_LOG);
            int crown = f + trunk + 1;
            for (int dy = -2; dy <= 1; dy++) {
                for (int dz = -3; dz <= 3; dz++) {
                    for (int dx = -3; dx <= 3; dx++) {
                        double d = Math.hypot(Math.hypot(dx, dz), dy * 1.4);
                        if (d > 2.9 + c.noise(px + dx, crown + dy, pz + dz, 163) * 0.6) continue;
                        int x = px + dx, y = crown + dy, z = pz + dz;
                        if (!c.free(x, y, z) && !(c.get(x, y, z) == Block.OAK_LOG && dy == 1)) continue;
                        if (c.get(x, y, z) == Block.OAK_LOG) continue;
                        Block leaves = c.rand(x, y, z, 164) < 0.4 ? Block.FLOWERING_AZALEA_LEAVES : Block.AZALEA_LEAVES;
                        c.set(x, y, z, leaves.withProperty("persistent", "true"));
                    }
                }
            }
            return;
        }
    }

    /** Mangrove-root columns from floor to ceiling, with hanging roots around their tops. */
    private static void rootPillars(RoomCanvas c, int count) {
        int made = 0;
        for (int tries = 0; tries < 300 && made < count; tries++) {
            int px = 2 + (int) (c.rand(tries, 0, 0, 171) * (c.sx - 4)), pz = 2 + (int) (c.rand(tries, 1, 0, 172) * (c.sz - 4));
            if (c.onPath(px, pz) || c.onPath(px + 1, pz) || c.onPath(px - 1, pz) || c.onPath(px, pz + 1) || c.onPath(px, pz - 1)) continue;
            int f = c.floorAt(px, pz);
            if (f < 0) continue;
            int y = f + 1;
            List<Integer> column = new ArrayList<>();
            while (c.free(px, y, pz)) column.add(y++);
            if (column.size() < 3 || !c.solid(px, y, pz)) continue;
            for (int i = 0; i < column.size(); i++) c.set(px, column.get(i), pz, i == 0 ? Block.MUDDY_MANGROVE_ROOTS : Block.MANGROVE_ROOTS);
            for (Facing side : List.of(Facing.NORTH, Facing.SOUTH, Facing.EAST, Facing.WEST)) {
                int top = column.getLast();
                if (c.free(px + side.dx, top, pz + side.dz) && c.rand(px, top, pz, 173 + side.ordinal()) < 0.7) {
                    c.set(px + side.dx, top, pz + side.dz, Block.MANGROVE_ROOTS);
                    if (c.free(px + side.dx, top - 1, pz + side.dz)) c.set(px + side.dx, top - 1, pz + side.dz, Block.HANGING_ROOTS);
                }
            }
            made++;
        }
    }

    /** Bones and cobwebs: a nest. */
    private static void bones(RoomCanvas c) {
        for (int z = 1; z < c.sz - 1; z++) {
            for (int x = 1; x < c.sx - 1; x++) {
                int f = c.floorAt(x, z);
                if (f < 0 || !c.free(x, f + 1, z) || c.onPath(x, z)) continue;
                double r = c.rand(x, f, z, 181);
                if (r < 0.06 && c.wallDistance(x, f + 1, z) == 1) {
                    c.set(x, f + 1, z, Block.BONE_BLOCK.withProperty("axis", c.rand(x, f, z, 182) < 0.5 ? "x" : "z"));
                } else if (r < 0.1) {
                    c.set(x, f + 1, z, Block.COBWEB);
                }
            }
        }
    }

    /** A few lit candles on the floor of a cache. */
    private static void candles(RoomCanvas c) {
        int made = 0;
        for (int z = 1; z < c.sz - 1 && made < 3; z++) {
            for (int x = 1; x < c.sx - 1 && made < 3; x++) {
                int f = c.floorAt(x, z);
                if (f < 0 || !c.free(x, f + 1, z) || c.onPath(x, z) || c.wallDistance(x, f + 1, z) != 1) continue;
                if (c.rand(x, f, z, 191) > 0.25) continue;
                c.set(x, f + 1, z, Block.CANDLE.withProperties(Map.of("candles", String.valueOf(1 + made), "lit", "true")));
                made++;
            }
        }
    }

    /** The Cuve: a pit of mucus (water over slime) ringed with flesh, away from the door. */
    /** An acid pit on the Estomac's bottom: two blocks deep, a rim of mud and flesh. */
    private static void acidPit(RoomCanvas c, int px, int pz, double radius) {
        for (int z = 1; z < c.sz - 1; z++) {
            for (int x = 1; x < c.sx - 1; x++) {
                double d = Math.hypot(x - px, z - pz) + (c.noise(x * 0.4, 0, z * 0.4, 311) - 0.5) * 0.8;
                if (c.floorAt(x, z) != D) continue;
                if (d <= radius) {
                    c.set(x, D, z, Block.WATER);
                    c.set(x, D - 1, z, d <= radius - 0.8 ? Block.WATER : Block.MUD);
                } else if (d <= radius + 1) {
                    c.set(x, D, z, c.rand(x, 0, z, 312) < 0.5 ? Block.NETHER_WART_BLOCK : Block.MUD);
                }
            }
        }
    }

    /** A mucus pit (an elliptic vat) at (px, pz). */
    private static void vatAt(RoomCanvas c, double px, double pz, double rx, double rz) {
        for (int z = 1; z < c.sz - 1; z++) {
            for (int x = 1; x < c.sx - 1; x++) {
                double d = Math.hypot((x - px) / rx, (z - pz) / rz) + (c.noise(x * 0.3, 0, z * 0.3, 201) - 0.5) * 0.35;
                if (c.onPath(x, z) && d > 0.7 || c.floorAt(x, z) != D) continue;
                if (d <= 1) {
                    c.set(x, D, z, Block.WATER);
                    c.set(x, D - 1, z, Block.SLIME_BLOCK);
                } else if (d <= 1.35) {
                    c.set(x, D, z, c.rand(x, 0, z, 202) < 0.6 ? Block.NETHER_WART_BLOCK : Block.MUD);
                }
            }
        }
    }

    private static void vat(RoomCanvas c) {
        double px = c.sx / 2.0, pz = c.sz * 0.62;
        for (int z = 1; z < c.sz - 1; z++) {
            for (int x = 1; x < c.sx - 1; x++) {
                double d = Math.hypot((x - px) / 5.2, (z - pz) / 4.2) + (c.noise(x * 0.3, 0, z * 0.3, 201) - 0.5) * 0.35;
                if (c.onPath(x, z) && d > 0.7 || c.floorAt(x, z) != D) continue;
                if (d <= 1) {
                    c.set(x, D, z, Block.WATER);
                    c.set(x, D - 1, z, Block.SLIME_BLOCK);
                } else if (d <= 1.35) {
                    c.set(x, D, z, c.rand(x, 0, z, 202) < 0.6 ? Block.NETHER_WART_BLOCK : Block.MUD);
                }
            }
        }
    }

    /** Veins of flesh and shroomlight crawling over the walls. */
    private static void veins(RoomCanvas c, double width) {
        for (int y = 1; y < c.sy - 1; y++) {
            for (int z = 0; z < c.sz; z++) {
                for (int x = 0; x < c.sx; x++) {
                    Block b = c.get(x, y, z);
                    // Kept cells hold the signs (solid for Minestom), stairs and ladders: never overgrown.
                    if (!b.solid() || b == RoomCanvas.ROCK || c.kept(x, y, z) || b.nbt() != null) continue;
                    boolean shows = open(c, x + 1, y, z) || open(c, x - 1, y, z) || open(c, x, y + 1, z) || open(c, x, y - 1, z)
                            || open(c, x, y, z + 1) || open(c, x, y, z - 1);
                    if (!shows) continue;
                    double n = c.noise(x * 0.12, y * 0.12, z * 0.12, 211);
                    if (Math.abs(n - 0.5) < width) c.set(x, y, z, c.rand(x, y, z, 212) < 0.18 ? Block.SHROOMLIGHT : Block.NETHER_WART_BLOCK);
                }
            }
        }
    }

    /** The Cœur: a heart of flesh half sunk in the back wall, a shroomlight glow pulsing through it. */
    private static void heart(RoomCanvas c) {
        int hx = c.sx / 2, hz = 2;
        int f = Math.max(D, c.floorAt(hx, c.sz / 2));
        int hy = f + 6;
        for (int dy = -6; dy <= 6; dy++) {
            for (int dz = -2; dz <= 6; dz++) {
                for (int dx = -6; dx <= 6; dx++) {
                    int x = hx + dx, y = hy + dy, z = hz + dz;
                    if (!c.in(x, y, z) || c.kept(x, y, z)) continue;
                    double d = Math.sqrt(dx * dx / 25.0 + dy * dy / 30.0 + (dz - 1) * (dz - 1) / 12.0) + (c.noise(x * 0.4, y * 0.4, z * 0.4, 221) - 0.5) * 0.25;
                    if (d > 1) continue;
                    Block b = d > 0.78 ? (c.rand(x, y, z, 222) < 0.25 ? Block.CRIMSON_HYPHAE : Block.NETHER_WART_BLOCK)
                            : d > 0.6 ? (c.rand(x, y, z, 223) < 0.35 ? Block.SHROOMLIGHT : Block.NETHER_WART_BLOCK)
                            : Block.SHROOMLIGHT;
                    c.set(x, y, z, b);
                }
            }
        }
        // Arteries: weeping vines under the heart.
        for (int dx = -4; dx <= 4; dx++) {
            for (int dz = 0; dz <= 7; dz++) {
                int x = hx + dx, z = hz + dz;
                for (int y = hy; y > f + 3; y--) {
                    if (c.free(x, y, z) && c.solid(x, y + 1, z) && c.rand(x, y, z, 224) < 0.3) {
                        int len = Math.min(3, c.clearanceDown(x, y, z) - 3);
                        for (int i = 0; i < len; i++) c.set(x, y - i, z, i == len - 1 ? Block.WEEPING_VINES : Block.WEEPING_VINES_PLANT);
                        break;
                    }
                }
            }
        }
    }

    // ------------------------------------------------------------------------------------------------
    // Murs
    // ------------------------------------------------------------------------------------------------

    /** A plug of rubble or roots, its rough face towards the door it closes. */
    private static RoomCanvas mur(R r) {
        RoomCanvas c = new RoomCanvas(r.sx, r.sy, r.sz, r.name.hashCode());
        DoorSpec door = r.doors.getFirst();
        Facing f = door.facing();
        Palette palette = r.style == Style.MINERAL
                ? Palette.of(Block.COBBLESTONE, 5, Block.STONE, 3, Block.ANDESITE, 3, Block.GRAVEL, 2, Block.TUFF, 2, Block.MOSSY_COBBLESTONE, 1)
                : Palette.of(Block.ROOTED_DIRT, 4, Block.MUD, 3, Block.MOSS_BLOCK, 3, Block.MUDDY_MANGROVE_ROOTS, 2, Block.PACKED_MUD, 1);
        for (int y = 0; y < r.sy; y++) {
            for (int z = 0; z < r.sz; z++) {
                for (int x = 0; x < r.sx; x++) {
                    Block b = c.patch(palette, x, y, z, 231);
                    if (b == Block.GRAVEL && y > 0 && c.rand(x, y, z, 232) < 0.5) b = Block.COBBLESTONE;
                    c.set(x, y, z, b);
                }
            }
        }
        int[] face = jigsawPos(r, door);
        if (f.vertical()) {
            // A floor or ceiling plug: solid, its Jigsaw (air in a run) leaves a small dent in the middle.
            c.set(face[0], face[1], face[2], jigsaw(f));
            return c;
        }
        // Rough face: a few hollows in the layer facing the door, roots or dripstone hanging in them.
        for (int y = 1; y < r.sy - 1; y++) {
            for (int a = 1; a < 4; a++) {
                int x = f.dz != 0 ? a : face[0], z = f.dx != 0 ? a : face[2];
                if (c.rand(x, y, z, 233) > 0.3 || y == 1 && a == 2) continue;
                c.set(x, y, z, Block.AIR);
            }
        }
        for (int y = 1; y < r.sy - 1; y++) {
            for (int a = 1; a < 4; a++) {
                int x = f.dz != 0 ? a : face[0], z = f.dx != 0 ? a : face[2];
                if (!c.air(x, y, z) || !c.solid(x, y + 1, z)) continue;
                c.set(x, y, z, r.style == Style.MINERAL ? Block.POINTED_DRIPSTONE.withProperties(Map.of("thickness", "tip", "vertical_direction", "down"))
                        : Block.HANGING_ROOTS);
            }
        }
        if (r.style == Style.VIVANT) {
            for (int y = 1; y < r.sy - 1; y++) {
                for (int a = 0; a < 5; a++) {
                    int x = f.dz != 0 ? a : face[0] - f.dx, z = f.dx != 0 ? a : face[2] - f.dz;
                    if (c.in(x, y, z) && c.rand(x, y, z, 234) < 0.3) c.set(x, y, z, Block.MANGROVE_ROOTS);
                }
            }
        }
        c.set(face[0], face[1], face[2], jigsaw(f));
        return c;
    }
}
