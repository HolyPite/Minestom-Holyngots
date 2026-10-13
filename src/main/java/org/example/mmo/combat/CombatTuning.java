package org.example.mmo.combat;

import org.example.config.ConfigService;

/**
 * Combat feel values, loaded from {@code config/combat.json} and reloadable with {@code /reloadconfig}.
 * Field initialisers are the defaults. Services read {@link #get()} at use time, so a reload applies
 * immediately. Design intent for each value: {@code docs/design-souffle-esquive.md}.
 */
public final class CombatTuning {

    public Souffle souffle = new Souffle();
    public Dodge dodge = new Dodge();

    public static final class Souffle {
        public double baseMax = 100.0;
        public double minMax = 10.0;
        public double regenPerSecond = 25.0;
        public long regenDelayMs = 800;
        /** At or below this ratio of max: HALETANT (panting sound). */
        public double lowRatio = 0.25;
        public long pantIntervalMs = 2_000;
        public long exhaustPauseMs = 1_500;
        public double exhaustRegenFactor = 0.5;
        /** EPUISE ends when Souffle climbs back to this ratio of max. */
        public double exhaustRecoverRatio = 0.40;
        /** Movement-speed malus while exhausted (0.20 = -20 %). */
        public double exhaustSlow = 0.20;
    }

    public static final class Dodge {
        /** Cost before Agility: cost = baseCost × 100 / (100 + AGILITY). */
        public double baseCost = 25.0;
        public long iframeMs = 300;
        /** Hits absorbed within this window are perfect dodges. */
        public long perfectMs = 200;
        public long minIntervalMs = 500;
        public double perfectRefund = 15.0;
        /** After a perfect dodge, the next swing within this window counts as PERFECT. */
        public long riposteWindowMs = 1_000;
        public long doubleTapMs = 250;
        /** Dash velocity in blocks/s, re-applied every tick for {@link #dashTicks}. */
        public double dashSpeed = 20.0;
        public int dashTicks = 5;
        /** Fraction of the dash velocity kept on release (short slide). */
        public double endSpeedFactor = 0.35;
        /** Movement-speed boost during the dash; the client widens the FOV with it (0 = off). */
        public double fovBoost = 0.6;
    }

    private static volatile CombatTuning current = new CombatTuning();

    public static CombatTuning get() {
        return current;
    }

    public static void init() {
        ConfigService.register("combat.json", CombatTuning.class, tuning -> current = tuning);
    }
}
