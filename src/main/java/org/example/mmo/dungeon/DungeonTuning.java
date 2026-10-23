package org.example.mmo.dungeon;

import net.minestom.server.coordinate.Vec;
import net.minestom.server.instance.block.Block;
import org.example.config.Comment;
import org.example.config.ConfigService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Dungeon values, loaded from {@code config/donjons.json5} and reloadable with {@code /reloadconfig}
 * (applies to the next run). Design: {@code docs/design-donjon.md}.
 */
@Comment("""
        Les donjons : un monde de construction par donjon (worlds/<monde>), et la liste de ses salles.
        Modifie, sauvegarde, puis /reloadconfig : effet au prochain run.
        Ce fichier est régénéré au chargement : garde les valeurs, mais tes propres commentaires seront écrasés.""")
public final class DungeonTuning {

    private static final Logger LOG = LoggerFactory.getLogger(DungeonTuning.class);

    /** Room types from the dungeon anatomy (design §1). */
    public enum RoomType { GUEULE, COULOIR, PUITS, CARREFOUR, SALLE, CUVE, ESTOMAC, COEUR, MUR }

    /** What happens when every player of a run is down at the same time. */
    public enum GroupWipe { ECHEC, GUEULE }

    public static final class Room {
        @Comment("Nom de la salle (unique dans le donjon).")
        public String name = "salle";
        @Comment("Type : GUEULE, COULOIR, PUITS, CARREFOUR, SALLE, CUVE, ESTOMAC, COEUR ou MUR.")
        public RoomType type = RoomType.SALLE;
        @Comment("Deux coins opposés de la boîte, marge comprise, en coordonnées de bloc \"x y z\" (F3). La couche extérieure est ignorée.")
        public String corner1 = "0 0 0";
        public String corner2 = "0 0 0";

        public Room() {}

        /** @return the room itself, outer layer removed, or null if the corners are unreadable or the box too thin */
        Box inner() {
            try {
                int[] a = parse(corner1), b = parse(corner2);
                Box box = new Box(Math.min(a[0], b[0]) + 1, Math.min(a[1], b[1]) + 1, Math.min(a[2], b[2]) + 1,
                        Math.max(a[0], b[0]) - 1, Math.max(a[1], b[1]) - 1, Math.max(a[2], b[2]) - 1);
                return box.valid() ? box : null;
            } catch (RuntimeException e) {
                return null;
            }
        }
    }

    public static final class Dungeon {
        @Comment("Nom affiché aux joueurs.")
        public String name = "la Caverne";
        @Comment("Dossier du monde de construction dans worlds/ (copié depuis un monde solo).")
        public String world = "donjon_caverne";
        @Comment("Bloc qui remplace les Jigsaw (et plus tard mure les portes inutilisées).")
        public String wallBlock = "minecraft:stone";
        @Comment("Les salles du donjon, par exemple { \"name\": \"entree\", \"type\": \"GUEULE\", \"corner1\": \"10 70 10\", \"corner2\": \"30 80 30\" } (coins de la boîte, marge d'un bloc comprise). Pour l'instant, seule la première GUEULE est copiée (sinon, une salle d'essai générée).")
        public List<Room> rooms = new ArrayList<>();

        public Dungeon() {}

        Dungeon(String name, String world) {
            this.name = name;
            this.world = world;
        }

        Block wall() {
            Block b = wallBlock == null ? null : Block.fromKey(wallBlock.trim());
            return b != null ? b : Block.STONE;
        }
    }

    /** Inclusive block box. */
    record Box(int minX, int minY, int minZ, int maxX, int maxY, int maxZ) {
        boolean valid() {
            return minX <= maxX && minY <= maxY && minZ <= maxZ;
        }

        int sizeX() { return maxX - minX + 1; }

        int sizeY() { return maxY - minY + 1; }

        int sizeZ() { return maxZ - minZ + 1; }

        Vec min() { return new Vec(minX, minY, minZ); }
    }

    @Comment("Secondes avant de fermer un run vide (tout le monde est sorti ou déconnecté).")
    public int closeEmptySeconds = 30;
    @Comment("Quand tout le groupe est à terre en même temps : ECHEC (tout le monde ressort, le run est perdu) ou GUEULE (on réapparaît à la Gueule, pratique pour tester seul).")
    public GroupWipe groupWipe = GroupWipe.ECHEC;
    @Comment("Un joueur qui tombe plus bas que ce nombre de blocs sous la Gueule est ramené à la Gueule (porte ouverte sur le vide).")
    public int voidFallDepth = 24;
    @Comment("Les donjons, par identifiant (celui de /donjon entrer <id>).")
    public Map<String, Dungeon> dungeons = defaultDungeons();

    private static Map<String, Dungeon> defaultDungeons() {
        Map<String, Dungeon> map = new LinkedHashMap<>();
        map.put("caverne", new Dungeon("la Caverne", "donjon_caverne"));
        return map;
    }

    Dungeon dungeon(String id) {
        return dungeons == null || id == null ? null : dungeons.get(id.trim().toLowerCase());
    }

    private static int[] parse(String text) {
        String[] parts = text.trim().split("\\s*[;/]\\s*|\\s*,\\s+|\\s+");
        if (parts.length < 3) throw new IllegalArgumentException("il faut x y z");
        int[] v = new int[3];
        for (int i = 0; i < 3; i++) v[i] = (int) Math.floor(Double.parseDouble(parts[i].replace(',', '.')));
        return v;
    }

    private static void validate(DungeonTuning t) {
        if (t.dungeons == null) return;
        t.dungeons.forEach((id, d) -> {
            if (d == null || d.rooms == null) return;
            for (Room r : d.rooms) {
                if (r != null && r.inner() == null) {
                    LOG.warn("donjons.json5: salle '{}' du donjon '{}' : coins illisibles ou boîte trop fine ({} / {})",
                            r.name, id, r.corner1, r.corner2);
                }
            }
        });
    }

    private static volatile DungeonTuning current = new DungeonTuning();

    public static DungeonTuning get() {
        return current;
    }

    public static void init() {
        ConfigService.register("donjons.json5", DungeonTuning.class, tuning -> {
            validate(tuning);
            current = tuning;
        });
    }
}
