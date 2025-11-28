package org.example.mmo.combat;

/**
 * Represents the outcome of a combat calculation.
 * Contains all necessary data to apply damage and effects without performing logic inside the engine.
 *
 * @param damage            The final calculated damage amount.
 * @param isHit             True if the attack hit (not dodged).
 * @param isCrit            True if the attack was a critical hit.
 * @param knockbackStrength The calculated knockback factor to apply (0 if none).
 */
public record CombatResult(
        double damage,
        boolean isHit,
        boolean isCrit,
        double knockbackStrength
) {
    public static CombatResult dodged() {
        return new CombatResult(0, false, false, 0);
    }
}
