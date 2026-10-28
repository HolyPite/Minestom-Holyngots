package org.example.mmo.item.gear;

import org.example.config.Comment;
import org.example.config.ConfigFile;
import org.example.config.ConfigService;
import org.example.mmo.item.datas.Rarity;
import org.example.mmo.item.datas.StatType;

import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * The gear budget (design {@code equipement.md}), loaded from {@code config/equipement/}. Item stats are computed
 * from it once, when the items are built at boot: a change needs a restart (items already owned carry their lore).
 */
@Comment("""
        L'équipement : le budget par rareté, les familles d'armes et les poids d'armure.
        Les stats des objets sont calculées au DÉMARRAGE du serveur : après une modification, redémarre (/reloadconfig ne suffit pas).
        Ce fichier est régénéré au chargement : garde les valeurs, mais tes propres commentaires seront écrasés.""")
public final class GearTuning {

    public static final class Budget {
        @Comment("Multiplicateur d'un cran de rareté au suivant (commun → peu commun → rare → épique → légendaire → mythique).")
        public double growthPerRarity = 1.25;
        @Comment("Attaque d'une épée commune ; les autres familles en sont un multiple (familles.json5).")
        public double attack = 7;
        @Comment("Armure d'une tenue complète commune de poids moyen (les 4 pièces).")
        public double armor = 12;
        @Comment("Santé (PV en plus) d'une tenue complète commune de poids moyen.")
        public double health = 8;
        @Comment("Part (%) de la tenue portée par chaque pièce.")
        public Map<ArmorPiece, Double> pieces = defaultPieces();

        /** {@code base} grown to {@code rarity}: × growth per step above COMMON. */
        public double grow(double base, Rarity rarity) {
            int steps = Math.max(0, rarity.ordinal() - Rarity.COMMON.ordinal());
            return base * Math.pow(growthPerRarity > 0 ? growthPerRarity : 1, steps);
        }

        public double share(ArmorPiece piece) {
            Double s = pieces == null ? null : pieces.get(piece);
            return s == null ? 25 : s;
        }
    }

    public static final class Family {
        @Comment("Temps entre deux coups pleinement chargés (ms). Pour l'arc : sans effet, c'est le tir chargé qui compte.")
        public long cooldownMs = 1000;
        @Comment("Attaque = celle de l'épée × ce multiplicateur.")
        public double attackFactor = 1;
        @Comment("Portée (blocs) et angle (degrés) du coup.")
        public double range = 3.5;
        public double angle = 70;
        @Comment("Impact au cran commun (casse la Garde), qui grandit avec la rareté comme l'attaque.")
        public double impact = 10;
        @Comment("Stats en plus au cran commun, qui grandissent avec la rareté (CRIT_VALUE, KNOCKBACK…).")
        public Map<StatType, Double> scaled = new LinkedHashMap<>();
        @Comment("Stats en plus, les mêmes à toutes les raretés.")
        public Map<StatType, Double> flat = new LinkedHashMap<>();

        public Family() {}

        Family(long cooldownMs, double attackFactor, double range, double angle, double impact) {
            this.cooldownMs = cooldownMs;
            this.attackFactor = attackFactor;
            this.range = range;
            this.angle = angle;
            this.impact = impact;
        }

        Family scaled(StatType stat, double value) {
            scaled.put(stat, value);
            return this;
        }

        Family flat(StatType stat, double value) {
            flat.put(stat, value);
            return this;
        }
    }

    public static final class Weight {
        @Comment("Armure et santé = celles du poids moyen × ces multiplicateurs.")
        public double armorFactor = 1;
        public double healthFactor = 1;
        @Comment("Stats en plus PAR PIÈCE au cran commun, qui grandissent avec la rareté.")
        public Map<StatType, Double> scaled = new LinkedHashMap<>();
        @Comment("Stats en plus PAR PIÈCE, les mêmes à toutes les raretés (un malus reste un malus).")
        public Map<StatType, Double> flat = new LinkedHashMap<>();

        public Weight() {}

        Weight(double armorFactor, double healthFactor) {
            this.armorFactor = armorFactor;
            this.healthFactor = healthFactor;
        }

        Weight scaled(StatType stat, double value) {
            scaled.put(stat, value);
            return this;
        }

        Weight flat(StatType stat, double value) {
            flat.put(stat, value);
            return this;
        }
    }

    @Comment("Le budget : ce que vaut chaque cran de rareté. REDÉMARRE le serveur après une modification (/reloadconfig ne recalcule pas les objets).")
    @ConfigFile("budget")
    public Budget budget = new Budget();

    @Comment("Les familles d'armes : même dégât par seconde, rythme différent. REDÉMARRE le serveur après une modification.")
    @ConfigFile("familles")
    public Map<WeaponFamily, Family> families = defaultFamilies();

    @Comment("Les poids d'armure : léger (esquive), moyen, lourd (encaisse). REDÉMARRE le serveur après une modification.")
    @ConfigFile("poids")
    public Map<ArmorWeight, Weight> weights = defaultWeights();

    public Family family(WeaponFamily f) {
        Family v = families == null ? null : families.get(f);
        return v != null ? v : defaultFamilies().get(f);
    }

    public Weight weight(ArmorWeight w) {
        Weight v = weights == null ? null : weights.get(w);
        return v != null ? v : defaultWeights().get(w);
    }

    private static Map<ArmorPiece, Double> defaultPieces() {
        Map<ArmorPiece, Double> m = new EnumMap<>(ArmorPiece.class);
        m.put(ArmorPiece.CASQUE, 20.0);
        m.put(ArmorPiece.PLASTRON, 35.0);
        m.put(ArmorPiece.JAMBIERES, 28.0);
        m.put(ArmorPiece.BOTTES, 17.0);
        return m;
    }

    private static Map<WeaponFamily, Family> defaultFamilies() {
        Map<WeaponFamily, Family> m = new EnumMap<>(WeaponFamily.class);
        m.put(WeaponFamily.EPEE, new Family(1000, 1.0, 3.5, 70, 10));
        m.put(WeaponFamily.DAGUE, new Family(600, 0.6, 3.0, 50, 4)
                .flat(StatType.CRIT_CHANCE, 15).scaled(StatType.CRIT_VALUE, 50));
        m.put(WeaponFamily.HACHE, new Family(1300, 1.3, 3.5, 110, 18));
        m.put(WeaponFamily.MASSE, new Family(1800, 1.9, 3.0, 90, 45).flat(StatType.KNOCKBACK, 30));
        m.put(WeaponFamily.LANCE, new Family(1200, 1.2, 4.5, 25, 12).flat(StatType.ARMOR_PEN, 15));
        m.put(WeaponFamily.ARC, new Family(1250, 1.1, 3.5, 70, 6));
        return m;
    }

    private static Map<ArmorWeight, Weight> defaultWeights() {
        Map<ArmorWeight, Weight> m = new EnumMap<>(ArmorWeight.class);
        m.put(ArmorWeight.LEGER, new Weight(0.6, 0.8).scaled(StatType.AGILITY, 8).scaled(StatType.STAMINA, 5));
        m.put(ArmorWeight.MOYEN, new Weight(1, 1));
        m.put(ArmorWeight.LOURD, new Weight(1.45, 1.2).flat(StatType.KNOCKBACK_RES, 5).flat(StatType.AGILITY, -5));
        return m;
    }

    private static volatile GearTuning current = new GearTuning();

    public static GearTuning get() {
        return current;
    }

    public static void init() {
        ConfigService.register("equipement", GearTuning.class, tuning -> current = tuning);
    }
}
