package org.example.mmo.mob.bestiary;

import org.example.config.Comment;
import org.example.config.ConfigFile;
import org.example.config.ConfigService;
import org.example.mmo.item.datas.StatType;

import java.util.EnumMap;
import java.util.Map;

/**
 * Bestiary v1 values, loaded from {@code config/bestiaire/} and reloadable with {@code /reloadconfig}.
 * Stats apply to mobs spawned after a reload; mechanic values apply immediately.
 * Design: {@code docs/design/combat/bestiaire-v1.md}.
 */
@Comment("""
        Bestiaire v1 : Grégane, Sac-Vorbace, Rampant. Modifie, sauvegarde, puis /reloadconfig.
        Les stats (section "stats") s'appliquent aux mobs qui apparaissent APRÈS le rechargement.
        Ce fichier est régénéré au chargement : garde les valeurs, mais tes propres commentaires seront écrasés.""")
public final class BestiaryTuning {

    @Comment("=== COMMUN : ce qui vaut pour tous les monstres ===")
    @ConfigFile("commun")
    public Common common = new Common();
    @Comment("=== GRÉGANE : la meute qui agrippe ===")
    @ConfigFile("gregane")
    public Gregane gregane = new Gregane();
    @Comment("=== SAC-VORBACE : le tank à la poche fragile ===")
    @ConfigFile("sac_vorbace")
    public SacVorbace sacVorbace = new SacVorbace();
    @Comment("=== RAMPANT : l'essaim de chitine ===")
    @ConfigFile("rampant")
    public Rampant rampant = new Rampant();

    public static final class Stats {
        @Comment("Points de vie.")
        public double health;
        @Comment("Attaque (dégâts de base).")
        public double attack;
        @Comment("Armure.")
        public double armor;
        @Comment("Garde : résistance aux coups lourds avant la Brèche (0 = pas de Garde).")
        public double garde;
        @Comment("Vitesse de déplacement (0.2 ≈ 4 blocs/s, le joueur sprinte à ~5.6).")
        public double speed;

        public Stats() {}

        Stats(double health, double attack, double armor, double garde, double speed) {
            this.health = health;
            this.attack = attack;
            this.armor = armor;
            this.garde = garde;
            this.speed = speed;
        }

        public Map<StatType, Double> toStatMap() {
            Map<StatType, Double> map = new EnumMap<>(StatType.class);
            map.put(StatType.HEALTH, health);
            map.put(StatType.ATTACK, attack);
            map.put(StatType.ARMOR, armor);
            if (garde > 0) map.put(StatType.MAX_STABILITY, garde);
            return map;
        }
    }

    public static final class Common {
        @Comment("Vitesse d'un monstre qui marche ou nage dans l'eau, en % de sa vitesse au sol (40 = 40 %).")
        public double waterSpeedPercent = 40;
    }

    public static final class Gregane {
        public Stats stats = new Stats(25, 4, 0, 30, 0.27);
        @Comment("Portée de l'attaque au corps à corps (blocs).")
        public double attackRange = 1.8;
        @Comment("Délai entre deux attaques (ticks, 20 = 1 s).")
        public int attackDelayTicks = 15;
        @Comment("Rayon dans lequel un Grégane compte ses congénères (blocs).")
        public double packRadius = 8.0;
        @Comment("Nombre de Gréganes (lui compris) à partir duquel la meute attaque. En dessous, il fuit.")
        public int packMin = 3;
        @Comment("Agrippe : ralentissement par Grégane accroché (0.15 = -15 % de vitesse).")
        public double grabSlowPerStack = 0.15;
        @Comment("Agrippe : nombre maximum d'accroches cumulées.")
        public int grabMaxStacks = 4;
        @Comment("Agrippe : durée d'une accroche, relancée à chaque coup (ms). Une esquive libère de tout.")
        public long grabDurationMs = 2_000;
    }

    public static final class SacVorbace {
        public Stats stats = new Stats(120, 14, 20, 150, 0.20);
        @Comment("Morsure : portée (blocs), préparation et récupération (ticks), multiplicateur de dégâts.")
        public double biteRange = 2.8;
        public int biteWindupTicks = 25;
        public int biteCooldownTicks = 40;
        public double biteDamageMultiplier = 1.6;
        @Comment("Charge : distance minimale et maximale de la cible pour la déclencher (blocs).")
        public double chargeMinRange = 5.0;
        public double chargeMaxRange = 14.0;
        @Comment("Charge : préparation, avec raclement de sabot et fumée (ticks). C'est le moment d'esquiver.")
        public int chargeWindupTicks = 25;
        @Comment("Charge : vitesse (blocs/s) et durée (ticks) de la course en ligne droite.")
        public double chargeSpeed = 16.0;
        public int chargeTicks = 14;
        @Comment("Charge : temps immobile après la course, dos exposé (ticks).")
        public int chargeRecoverTicks = 30;
        @Comment("Charge : délai entre deux charges (ms).")
        public long chargeCooldownMs = 7_000;
        @Comment("Charge : multiplicateur de dégâts et force de projection si elle touche.")
        public double chargeDamageMultiplier = 1.5;
        public double chargeKnockback = 12.0;
        @Comment("Charge : s'il percute un mur ou un pilier pendant sa course, il se brise la garde (Brèche immédiate).")
        public boolean chargeWallBreach = true;
        @Comment("Point faible : un coup venant de plus de cet angle par rapport à l'avant du mob touche la poche (degrés).")
        public double weakPointAngle = 110.0;
        @Comment("Point faible : bonus de dégâts sur la poche (0.75 = +75 %).")
        public double weakPointDamageBonus = 0.75;
        @Comment("Point faible : Impact supplémentaire, en multiple de l'Impact normal du coup (1 = Impact doublé).")
        public double weakPointExtraImpact = 1.0;
        @Comment("Dégâts à infliger à la poche pour la percer.")
        public double pocketHealth = 40.0;
        @Comment("Poche percée : perte d'armure (0.5 = -50 %) et ralentissement (0.25 = -25 %).")
        public double burstArmorMalus = 0.5;
        public double burstSlow = 0.25;
        @Comment("Fuite : sous cette part de PV, poche intacte, il s'enfuit (0.35 = 35 %).")
        public double fleeHealthRatio = 0.35;
        @Comment("Fuite : il disparaît avec son butin s'il s'éloigne de plus de tant de blocs, ou fuit plus de tant de ms.")
        public double fleeMaxDistance = 30.0;
        public long fleeMaxMs = 15_000;
    }

    public static final class Rampant {
        public Stats stats = new Stats(6, 3, 0, 0, 0.32);
        @Comment("Portée de la morsure (blocs) et délai entre deux morsures (ticks).")
        public double attackRange = 1.4;
        public int attackDelayTicks = 12;
        @Comment("Cadavres : quand un mob meurt à moins de tant de blocs d'un Rampant, des Rampants surgissent du corps.")
        public double corpseRadius = 10.0;
        @Comment("Cadavres : nombre de Rampants qui surgissent d'un corps.")
        public int corpseSpawnCount = 2;
        @Comment("Cadavres : plafond de Rampants autour du corps au-delà duquel plus rien ne surgit.")
        public int maxNearby = 20;
    }

    private static volatile BestiaryTuning current = new BestiaryTuning();

    public static BestiaryTuning get() {
        return current;
    }

    public static void init() {
        ConfigService.register("bestiaire", BestiaryTuning.class, tuning -> current = tuning);
    }
}
