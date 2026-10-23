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
    public enum RoomType { GUEULE, COULOIR, PUITS, ESCALIER, CARREFOUR, SALLE, CUVE, ESTOMAC, COEUR, MUR }

    /** What happens when every player of a run is down at the same time. */
    public enum GroupWipe { ECHEC, GUEULE }

    /** Dungeon sizes: only the number of rooms changes (design §4). */
    public enum DungeonSize { PETIT, MOYEN, GRAND, GEANT }

    public static final class SizeRule {
        @Comment("Salles du chemin principal, Gueule et Cœur compris (\"min-max\" ou un nombre).")
        public String mainPath = "8-12";
        @Comment("Nombre de branches qui partent du chemin (ou d'une autre branche).")
        public String branches = "2-3";
        @Comment("Salles par branche.")
        public String branchLength = "1-3";

        public SizeRule() {}

        SizeRule(String mainPath, String branches, String branchLength) {
            this.mainPath = mainPath;
            this.branches = branches;
            this.branchLength = branchLength;
        }
    }

    public static final class MarkerDefaults {
        @Comment("Rayon (en blocs) autour du panneau pour un [mob] unique sans « rayon ».")
        public double uniqueRadius = 2;
        @Comment("Pour un [mob] « repete » : secondes entre deux apparitions, s'il n'y a pas de nombre après « repete ».")
        public int repeatSeconds = 20;
        @Comment("Pour un [mob] « repete » : monstres en vie au maximum, sans « max ».")
        public int repeatMax = 6;
        @Comment("Pour un [mob] « repete » : rayon par défaut.")
        public double repeatRadius = 3;
        @Comment("Catégorie de butin.json5 d'un [coffre] qui ne précise que le nom de la table.")
        public String chestCategory = "donjon";
        @Comment("Palier de butin des coffres (1 = premier palier, comme /butin).")
        public int chestTier = 1;

        public MarkerDefaults() {}
    }

    /** A destructible source ({@code [source]} sign): an entity with hit points, still, that feeds repeated spawns. */
    public static final class SourceKind {
        @Comment("Nom affiché au-dessus.")
        public String name = "Poche d'Ichon";
        @Comment("Entité Minecraft qui la représente (minecraft:slime, minecraft:magma_cube…).")
        public String entity = "minecraft:slime";
        @Comment("Points de vie.")
        public double health = 60;
        @Comment("Taille, pour un slime ou un cube de magma (1 = petit, 4 = gros).")
        public int size = 4;
        @Comment("Message à tous les joueurs du run quand elle est détruite.")
        public String destroyedMessage = "La Poche d'Ichon éclate : la Cuve se tait.";

        public SourceKind() {}
    }

    /** {@code "min-max"} or a single number; unreadable = {@code fallback}. */
    record Range(int min, int max) {
        static Range of(String text, int fallback) {
            try {
                String t = text.trim();
                int dash = t.indexOf('-', 1);
                int a = Integer.parseInt((dash < 0 ? t : t.substring(0, dash)).trim());
                int b = dash < 0 ? a : Integer.parseInt(t.substring(dash + 1).trim());
                return new Range(Math.max(0, Math.min(a, b)), Math.max(0, Math.max(a, b)));
            } catch (RuntimeException e) {
                return new Range(fallback, fallback);
            }
        }

        int pick(java.util.Random random) {
            return min + random.nextInt(max - min + 1);
        }
    }

    public static final class Room {
        @Comment("Nom de la salle (unique dans le donjon).")
        public String name = "salle";
        @Comment("Type : GUEULE, COULOIR, PUITS (chute à sens unique, chemin principal seulement), ESCALIER (passage vertical qu'on peut remonter : seul passage vertical permis sur une branche ; sa porte du haut peut mener aux étages au-dessus), CARREFOUR, SALLE, CUVE, ESTOMAC, COEUR ou MUR.")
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
        @Comment("Bloc qui remplace les Jigsaw de côté et mure les portes inutilisées quand aucune salle MUR ne rentre.")
        public String wallBlock = "minecraft:stone";
        @Comment("Les salles du donjon, par exemple { \"name\": \"entree\", \"type\": \"GUEULE\", \"corner1\": \"10 70 10\", \"corner2\": \"30 80 30\" } (coins de la boîte, marge d'un bloc comprise). Sans GUEULE déclarée, une salle d'essai est générée.")
        public List<Room> rooms = new ArrayList<>();
        @Comment("Taille d'un run quand /donjon entrer ne la précise pas : PETIT, MOYEN, GRAND ou GEANT.")
        public DungeonSize defaultSize = DungeonSize.MOYEN;
        @Comment("Chance (en %) de chercher une boucle à chaque salle posée et à chaque porte libre : deux chemins qui se rejoignent. 0 = arbre sans boucle.")
        public double loopChance = 60;
        @Comment("Nombre de salles par taille de donjon.")
        public Map<DungeonSize, SizeRule> sizes = defaultSizes();

        public Dungeon() {}

        SizeRule size(DungeonSize size) {
            SizeRule rule = sizes == null ? null : sizes.get(size);
            return rule != null ? rule : defaultSizes().get(size);
        }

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
    @Comment("Un joueur qui tombe plus bas que ce nombre de blocs sous la salle la plus basse du run est ramené à la Gueule (porte ouverte sur le vide).")
    public int voidFallDepth = 24;
    @Comment("Les panneaux marqueurs ([mob], [coffre], [source]...) : valeurs par défaut.")
    public MarkerDefaults markers = new MarkerDefaults();
    @Comment("Les types de source d'un panneau [source] (« [source] / poche_ichon / nom cuve1 »).")
    public Map<String, SourceKind> sources = defaultSources();
    @Comment("Essais du générateur avant d'abandonner (chaque essai repart d'une graine dérivée). S'il échoue, le run n'a que la Gueule.")
    public int generationAttempts = 300;
    @Comment("Les donjons, par identifiant (celui de /donjon entrer <id>).")
    public Map<String, Dungeon> dungeons = defaultDungeons();

    private static Map<String, SourceKind> defaultSources() {
        Map<String, SourceKind> map = new LinkedHashMap<>();
        map.put("poche_ichon", new SourceKind());
        return map;
    }

    SourceKind source(String kind) {
        return sources == null || kind == null ? null : sources.get(kind);
    }

    static String number(double v) {
        return v == Math.rint(v) ? String.valueOf((long) v) : String.valueOf(v);
    }

    private static Map<DungeonSize, SizeRule> defaultSizes() {
        Map<DungeonSize, SizeRule> map = new LinkedHashMap<>();
        map.put(DungeonSize.PETIT, new SizeRule("4-6", "1", "1-2"));
        map.put(DungeonSize.MOYEN, new SizeRule("8-12", "2-3", "1-3"));
        map.put(DungeonSize.GRAND, new SizeRule("14-20", "4-6", "1-3"));
        map.put(DungeonSize.GEANT, new SizeRule("25-35", "8-12", "2-4"));
        return map;
    }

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
