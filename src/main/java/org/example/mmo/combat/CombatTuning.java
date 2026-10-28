package org.example.mmo.combat;

import org.example.config.Comment;
import org.example.config.ConfigFile;
import org.example.config.ConfigService;

/**
 * Combat feel values, loaded from {@code config/combat/} and reloadable with {@code /reloadconfig}.
 * Field initialisers are the defaults; {@link Comment}s become the descriptions in the file. Services
 * read {@link #get()} at use time, so a reload applies immediately. Design intent:
 * {@code docs/design/combat/souffle-esquive.md}.
 */
@Comment("""
        Réglages du combat. Modifie une valeur, sauvegarde, puis /reloadconfig en jeu.
        Ce fichier est régénéré au chargement : garde les valeurs, mais tes propres commentaires seront écrasés.
        1 tick = 50 ms (20 ticks par seconde).""")
public final class CombatTuning {

    @Comment("=== SOUFFLE : la réserve d'énergie payée par l'esquive et les Cercles de Volonté ===")
    @ConfigFile("souffle")
    public Souffle souffle = new Souffle();
    @Comment("=== ESQUIVE : touche « Échanger les mains » (F) ou double-tap ===")
    @ConfigFile("esquive")
    public Dodge dodge = new Dodge();
    @Comment("=== GARDE : la résistance des mobs aux coups lourds (voir docs/design/combat/garde.md) ===")
    @ConfigFile("garde")
    public Garde garde = new Garde();

    @Comment("Coups reçus : l'invulnérabilité qui suit un coup, pour qu'une meute ne te fasse pas tourner en boucle.")
    @ConfigFile("coups")
    public Hits hits = new Hits();

    public static final class Hits {
        @Comment("Après un coup de créature, temps (ms) pendant lequel aucun autre coup de créature ne passe, recul compris. Joueurs seulement ; les dégâts sur la durée (acide, feu, nuages) l'ignorent. 0 = aucun.")
        public long immunityMs = 500;
    }

    public static final class Souffle {
        @Comment("Souffle maximum de base (la stat Souffle de l'équipement s'y ajoute).")
        public double baseMax = 100.0;
        @Comment("Plancher du maximum, même avec beaucoup d'équipement qui réduit le Souffle.")
        public double minMax = 10.0;
        @Comment("Souffle regagné par seconde (la stat Récup. Souffle s'y ajoute).")
        public double regenPerSecond = 25.0;
        @Comment("Temps sans dépenser avant que la régénération reprenne (ms).")
        public long regenDelayMs = 800;
        @Comment("Sous cette part du maximum, le joueur est « Haletant » : son d'essoufflement (0.25 = 25 %).")
        public double lowRatio = 0.25;
        @Comment("Intervalle entre deux sons d'essoufflement quand on est Haletant (ms).")
        public long pantIntervalMs = 2_000;
        @Comment("Épuisé (Souffle tombé à 0) : pause avant que la régénération reprenne (ms).")
        public long exhaustPauseMs = 1_500;
        @Comment("Épuisé : multiplicateur de la régénération (0.5 = deux fois plus lente).")
        public double exhaustRegenFactor = 0.5;
        @Comment("On sort de l'état Épuisé quand le Souffle remonte à cette part du maximum (0.4 = 40 %).")
        public double exhaustRecoverRatio = 0.40;
        @Comment("Épuisé : ralentissement du déplacement (0.2 = -20 % de vitesse).")
        public double exhaustSlow = 0.20;
    }

    public static final class Dodge {
        @Comment("Coût d'une esquive sans Agilité. Coût réel = baseCost × 100 / (100 + Agilité).")
        public double baseCost = 25.0;
        @Comment("Durée d'invincibilité au début de l'esquive (ms). 300 ms = 6 ticks.")
        public long iframeMs = 300;
        @Comment("Un coup esquivé dans cette fenêtre (ms, depuis le début) est une esquive parfaite.")
        public long perfectMs = 200;
        @Comment("Délai minimum entre deux esquives, anti-spam (ms).")
        public long minIntervalMs = 500;
        @Comment("Souffle rendu par une esquive parfaite.")
        public double perfectRefund = 15.0;
        @Comment("Après une esquive parfaite, la frappe lancée dans ce délai compte comme PARFAITE (ms).")
        public long riposteWindowMs = 1_000;
        @Comment("Délai max entre les deux appuis d'un double-tap (ms). Plus grand = plus facile, mais plus d'esquives involontaires.")
        public long doubleTapMs = 250;
        @Comment("Vitesse de la ruée, en blocs par seconde (20 = 1 bloc par tick).")
        public double dashSpeed = 20.0;
        @Comment("Durée de la ruée en ticks. Distance ≈ dashSpeed / 20 × dashTicks.")
        public int dashTicks = 5;
        @Comment("Part de la vitesse gardée à la fin de la ruée : 0 = arrêt sec, 1 = longue glissade.")
        public double endSpeedFactor = 0.35;
        @Comment("Bonus de vitesse pendant la ruée, qui élargit le champ de vision (0.6 = +60 %, 0 = désactivé).")
        public double fovBoost = 0.6;
    }

    public static final class Garde {
        @Comment("Impact ajouté à chaque frappe au corps à corps du joueur, en plus de l'Impact de l'arme.")
        public double baseImpact = 10.0;
        @Comment("Charge minimale (barre d'attaque, 0 à 1) pour qu'une frappe entame la Garde. En dessous (spam-clic) : aucun Impact.")
        public double minChargeForImpact = 0.5;
        @Comment("Courbe de l'Impact entre cette charge minimale et la charge pleine : 1 = linéaire, 2 = une frappe à moitié chargée compte très peu.")
        public double chargeExponent = 2.0;
        @Comment("Multiplicateur d'Impact d'un coup parfait (frappé pile à la charge pleine).")
        public double perfectImpactFactor = 1.5;
        @Comment("Part de Garde entamée qui déclenche les étincelles (0.5 = 50 %).")
        public double sparkRatio = 0.5;
        @Comment("Part de Garde entamée à partir de laquelle le mob titube (0.8 = 80 %).")
        public double staggerRatio = 0.8;
        @Comment("Durée de la Brèche une fois la garde brisée : le mob ne bouge et n'attaque plus (ms).")
        public long breachMs = 2_000;
        @Comment("Bonus de dégâts subis pendant la Brèche (0.3 = +30 %).")
        public double breachDamageBonus = 0.3;
        @Comment("Temps sans prendre de coup avant que la Garde remonte (ms).")
        public long regenDelayMs = 3_000;
        @Comment("Garde récupérée par seconde après ce délai.")
        public double regenPerSecond = 40.0;
    }

    private static volatile CombatTuning current = new CombatTuning();

    public static CombatTuning get() {
        return current;
    }

    public static void init() {
        ConfigService.register("combat", CombatTuning.class, tuning -> current = tuning);
    }
}
