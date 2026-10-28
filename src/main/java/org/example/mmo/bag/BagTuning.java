package org.example.mmo.bag;

import org.example.config.Comment;
import org.example.config.ConfigService;
import org.example.mmo.item.datas.Category;
import org.example.mmo.item.datas.Rarity;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Bags (design {@code sacs.md}), loaded from {@code config/sacs.json5}, reloadable with {@code /reloadconfig} (read at use). */
@Comment("""
        Les sacs : taille, aimant, pouvoirs par rareté, digestion. Modifie, sauvegarde, puis /reloadconfig.
        Ce fichier est régénéré au chargement : garde les valeurs, mais tes propres commentaires seront écrasés.""")
public final class BagTuning {

    @Comment("Rangées (de 9 cases) de chaque sac, par rareté : 1 à 6.")
    public Map<Rarity, Integer> rows = rows();

    @Comment("Rayon de l'aimant (blocs), par rareté. 0 = pas d'aimant.")
    public Map<Rarity, Double> magnetRadius = magnet();
    @Comment("Vitesse (blocs/s) à laquelle un objet glisse vers le joueur.")
    public double magnetSpeed = 8;

    @Comment("Rareté du sac à partir de laquelle vient chaque pouvoir.")
    public Powers powers = new Powers();

    @Comment("Digestion : ce que rapporte un objet digéré.")
    public Digestion digestion = new Digestion();

    @Comment("Sac-Vorbace tué après avoir eu la poche percée : chance (%) qu'il lâche sa poche, un sac épique ou mieux.")
    public double vorbacePocketChance = 3;
    @Comment("Rareté de la poche lâchée, au poids.")
    public Map<Rarity, Double> vorbacePocketRarities = pocket();

    public static final class Powers {
        @Comment("Rangement : tout objet ramassé va dans le sac tant qu'il y a de la place (pile à compléter ou case libre).")
        public Rarity store = Rarity.RARE;
        @Comment("Tri : le sac se range tout seul à la fermeture.")
        public Rarity sort = Rarity.RARE;
        @Comment("Fioles de ceinture : accroupi + clic droit boit une potion de soin du sac.")
        public Rarity belt = Rarity.EPIC;
        @Comment("Fouille rapide : accroupi + clic droit sur un coffre ou un cadavre prend tout sans ouvrir.")
        public Rarity quickSearch = Rarity.LEGENDARY;
        @Comment("Digestion : les objets ramassés jusqu'au rang choisi par le joueur deviennent des pièces.")
        public Rarity digest = Rarity.MYTHIC;
    }

    public static final class Digestion {
        @Comment("Prix de revente (en PC, pièces de cuivre) d'un objet, par rareté.")
        public Map<Rarity, Long> valueByRarity = values();
        @Comment("Prix de revente d'objets précis, qui remplace celui de leur rareté (id → PC).")
        public Map<String, Long> values = new LinkedHashMap<>();
        @Comment("Catégories jamais digérées.")
        public List<Category> excludedCategories = new ArrayList<>(List.of(Category.CURRENCY, Category.QUEST, Category.GEM,
                Category.CONTAINER, Category.SAC, Category.AMMO, Category.DEV));
    }

    /** The bag's rows, 1 to 6. */
    public int rows(Rarity rarity) {
        Integer r = rows == null ? null : rows.get(rarity);
        return Math.max(1, Math.min(6, r == null ? 1 : r));
    }

    public double magnet(Rarity rarity) {
        Double r = magnetRadius == null ? null : magnetRadius.get(rarity);
        return r == null ? 0 : r;
    }

    public static boolean reaches(Rarity bag, Rarity from) {
        return bag != null && from != null && bag.ordinal() >= from.ordinal();
    }

    private static Map<Rarity, Integer> rows() {
        Map<Rarity, Integer> m = new EnumMap<>(Rarity.class);
        m.put(Rarity.COMMON, 1);
        m.put(Rarity.UNCOMMON, 2);
        m.put(Rarity.RARE, 3);
        m.put(Rarity.EPIC, 4);
        m.put(Rarity.LEGENDARY, 5);
        m.put(Rarity.MYTHIC, 6);
        return m;
    }

    private static Map<Rarity, Double> magnet() {
        Map<Rarity, Double> m = new EnumMap<>(Rarity.class);
        m.put(Rarity.COMMON, 0.0);
        m.put(Rarity.UNCOMMON, 2.0);
        m.put(Rarity.RARE, 3.0);
        m.put(Rarity.EPIC, 4.0);
        m.put(Rarity.LEGENDARY, 5.0);
        m.put(Rarity.MYTHIC, 6.0);
        return m;
    }

    private static Map<Rarity, Long> values() {
        Map<Rarity, Long> m = new EnumMap<>(Rarity.class);
        m.put(Rarity.USELESS, 5L);
        m.put(Rarity.COMMON, 25L);
        m.put(Rarity.UNCOMMON, 100L);
        m.put(Rarity.RARE, 400L);
        return m;
    }

    private static Map<Rarity, Double> pocket() {
        Map<Rarity, Double> m = new EnumMap<>(Rarity.class);
        m.put(Rarity.EPIC, 80.0);
        m.put(Rarity.LEGENDARY, 18.0);
        m.put(Rarity.MYTHIC, 2.0);
        return m;
    }

    private static volatile BagTuning current = new BagTuning();

    public static BagTuning get() {
        return current;
    }

    public static void init() {
        ConfigService.register("sacs.json5", BagTuning.class, tuning -> current = tuning);
    }
}
