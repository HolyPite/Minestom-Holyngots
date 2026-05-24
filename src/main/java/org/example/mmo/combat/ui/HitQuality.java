package org.example.mmo.combat.ui;

/**
 * Classifies an attack's timing relative to the attacker's charge cycle.
 * Orthogonal to crit — a hit can be {@link #WEAK}, {@link #NORMAL} or {@link #PERFECT}
 * and additionally critical or not.
 *
 * <p>Perfect window is intentionally asymmetric around 1.0: hitting before full charge
 * is a real mistake (the attack ramp is incomplete), while hitting slightly after is
 * just patience.
 */
public enum HitQuality {
    /** Charge well below the cycle — under-charged, hammered attack. */
    WEAK,
    /** Default timing — no penalty, no bonus. */
    NORMAL,
    /** Hit landed inside the perfect-timing window around full charge. */
    PERFECT;

    private static final double PERFECT_LOWER = 0.95;
    private static final double PERFECT_UPPER = 1.15;
    private static final double WEAK_UPPER = 0.95;

    public static HitQuality fromCharge(double charge) {
        if (charge < WEAK_UPPER) return WEAK;
        if (charge <= PERFECT_UPPER) return PERFECT;
        return NORMAL;
    }
}
