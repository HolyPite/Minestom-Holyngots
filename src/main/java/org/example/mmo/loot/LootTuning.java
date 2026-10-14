package org.example.mmo.loot;

import org.example.config.Comment;
import org.example.config.ConfigService;
import org.example.mmo.item.datas.Category;
import org.example.mmo.item.datas.Rarity;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Rarity-based loot profiles, loaded from {@code config/butin.json5} and reloadable with
 * {@code /reloadconfig}. Design: {@code docs/design-loot.md}. One field per loot source.
 */
@Comment("""
        Le butin par rareté (fiche docs/design-loot.md). Modifie, sauvegarde, puis /reloadconfig.
        Ce fichier est régénéré au chargement : garde les valeurs, mais tes propres commentaires seront écrasés.""")
public final class LootTuning {

    public static final class Money {
        @Comment("Montant au premier palier, en pièces de cuivre (100 PC = 1 PA, 10 000 PC = 1 PO).")
        public long baseCopper = 3_000;
        @Comment("Multiplicateur à chaque palier (1.4 = +40 % par palier, cumulé).")
        public double growthPerTier = 1.4;
        @Comment("Incertitude : 0.25 = le montant varie de -25 % à +25 %.")
        public double margin = 0.25;
    }

    public static final class LootProfile {
        @Comment("La monnaie : base × croissance^palier, à plus ou moins la marge.")
        public Money money = new Money();
        @Comment("Chance (en %) d'obtenir un Cercle à chaque tirage.")
        public double circleChance = 30;
        @Comment("Chance (en %) d'obtenir un objet à chaque tirage.")
        public double itemChance = 60;
        @Comment("""
                Chances de rareté (en %), tirées en cascade du haut vers le bas : MYTHIC, puis LEGENDARY, EPIC, RARE, UNCOMMON.
                La première qui réussit l'emporte ; si aucune ne passe, c'est COMMON. Toutes sont multipliées par la chance du palier :
                quand UNCOMMON dépasse 100 %, il devient le plancher, puis RARE, etc.""")
        public Map<Rarity, Double> rarityChances = defaultRarityChances();
        @Comment("Multiplicateur de chance par palier (1er, 2e, 3e...). Au-delà de la liste, la dernière valeur est gardée.")
        public List<Double> luckByTier = new ArrayList<>(List.of(1.0, 1.5, 3.0, 5.0, 8.0));
        @Comment("Catégories d'objets qui peuvent tomber (MATERIAL, AMMO, WEAPON, ARMOR, RESOURCE, MISC...).")
        public List<Category> itemCategories = new ArrayList<>(List.of(Category.MATERIAL, Category.AMMO, Category.WEAPON, Category.ARMOR));
        @Comment("Objets exclus à la main (ids, comme pour /giveitem).")
        public List<String> excludedItems = new ArrayList<>(List.of("admin_slayer"));
    }

    @Comment("Butin de l'arène, tiré à chaque vague de récompense (palier 1 = première vague de récompense).")
    public LootProfile arene = new LootProfile();

    private static Map<Rarity, Double> defaultRarityChances() {
        Map<Rarity, Double> m = new LinkedHashMap<>();
        m.put(Rarity.MYTHIC, 0.005);
        m.put(Rarity.LEGENDARY, 0.05);
        m.put(Rarity.EPIC, 0.5);
        m.put(Rarity.RARE, 5.0);
        m.put(Rarity.UNCOMMON, 25.0);
        return m;
    }

    private static volatile LootTuning current = new LootTuning();

    public static LootTuning get() {
        return current;
    }

    public static void init() {
        ConfigService.register("butin.json5", LootTuning.class, tuning -> current = tuning);
    }
}
