package org.example.mmo.alchemy;

import org.example.config.Comment;
import org.example.config.ConfigFile;
import org.example.config.ConfigService;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Liquids and vials, loaded from {@code config/alchimie/} and reloadable with {@code /reloadconfig} (read at use).
 * Design: {@code docs/design/fioles-et-ichon.md}.
 */
@Comment("""
        L'alchimie : les liquides qu'on met en fiole et la contenance de chaque fiole.
        Modifie, sauvegarde, puis /reloadconfig.
        Ce fichier est régénéré au chargement : garde les valeurs, mais tes propres commentaires seront écrasés.""")
public final class AlchemyTuning {

    public static final class Liquid {
        @Comment("Nom du liquide, dans le lore de la fiole (« Ichon · 3/4 doses »).")
        public String name = "Ichon";
        @Comment("Ce qu'on ajoute au nom de la fiole pleine : « Petite fiole » + « d'Ichon ».")
        public String suffix = "d'Ichon";
        @Comment("Couleur du liquide (hexadécimal) : dans la fiole, et l'eau d'un bassin de ce liquide (la couleur de l'eau ne change qu'au redémarrage du serveur).")
        public String color = "#A8B820";
        @Comment("Une ligne de description dans le lore de la fiole pleine.")
        public String lore = "Le mucus brut des Cuves. Il sert à presque tout, dit-on à la Guilde.";
        @Comment("Les seules fioles qui le tiennent (identifiants d'objet). Absent = toutes.")
        public java.util.List<String> vials = null;
        @Comment("Avec une autre fiole : chance (%) qu'elle se fissure au remplissage (la fiole est perdue).")
        public double crackChance = 0;
        @Comment("Dégâts de l'éclaboussure quand une fiole se fissure.")
        public double crackDamage = 0;

        public Liquid() {}

        Liquid(String name, String suffix, String color, String lore) {
            this.name = name;
            this.suffix = suffix;
            this.color = color;
            this.lore = lore;
        }

        /** Whether this vial holds the liquid without risk. */
        public boolean holdsSafely(String vialId) {
            return vials == null || vials.isEmpty() || vials.contains(vialId);
        }

        /** The colour as RGB, grey when unreadable. */
        public int rgb() {
            try {
                return Integer.parseInt(color.trim().replace("#", ""), 16) & 0xFFFFFF;
            } catch (RuntimeException e) {
                return 0x808080;
            }
        }
    }

    @Comment("Les liquides, par identifiant (celui d'un panneau « [bassin] <liquide> »).")
    @ConfigFile("liquides")
    public Map<String, Liquid> liquids = defaultLiquids();

    @Comment("Contenance de chaque fiole, en doses, par identifiant d'objet.")
    @ConfigFile("fioles")
    public Map<String, Integer> vials = defaultVials();

    private static Map<String, Liquid> defaultLiquids() {
        Map<String, Liquid> map = new LinkedHashMap<>();
        map.put("ichon", new Liquid());
        map.put("eau", new Liquid("Eau", "d'eau", "#6CB8F0", "De l'eau claire, rare si profond sous terre."));
        map.put("vie", new Liquid("Sang de vie", "de vie", "#7A1424", "Épais et chaud. Les alchimistes en font des soins."));
        Liquid acid = new Liquid("Acide", "d'acide", "#7FE03A", "Le suc de l'Estomac, encore actif. Il ronge le verre ordinaire.");
        acid.vials = java.util.List.of("petite_fiole_cristal", "grande_fiole_cristal");
        acid.crackChance = 50;
        acid.crackDamage = 6;
        map.put("acide", acid);
        return map;
    }

    private static Map<String, Integer> defaultVials() {
        Map<String, Integer> map = new LinkedHashMap<>();
        map.put("petite_fiole", 1);
        map.put("grande_fiole", 2);
        map.put("fiole_alchimiste", 4);
        map.put("petite_fiole_cristal", 6);
        map.put("grande_fiole_cristal", 10);
        return map;
    }

    public Liquid liquid(String id) {
        return liquids == null || id == null ? null : liquids.get(id);
    }

    /** Capacity in doses of a vial item, 0 when it is not a vial. */
    public int capacity(String itemId) {
        Integer c = vials == null || itemId == null ? null : vials.get(itemId);
        return c == null ? 0 : Math.max(1, c);
    }

    private static volatile AlchemyTuning current = new AlchemyTuning();

    public static AlchemyTuning get() {
        return current;
    }

    public static void init() {
        ConfigService.register("alchimie", AlchemyTuning.class, tuning -> current = tuning);
    }
}
