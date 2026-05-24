package org.example.mmo.combat;

import org.example.mmo.combat.ui.HitQuality;

import java.util.Collections;
import java.util.List;

/**
 * Represents the outcome of a combat calculation.
 * Contains all necessary data to apply damage and effects without performing logic inside the engine.
 *
 * @param damage            The final calculated damage amount.
 * @param isHit             True if the attack hit (not dodged).
 * @param isCrit            True if the attack was a critical hit.
 * @param hitQuality        Timing classification of the attack (orthogonal to {@code isCrit}).
 * @param knockbackStrength The calculated knockback factor to apply (0 if none).
 * @param debugLogs         Detailed logs of the calculation process for debugging.
 */
public record CombatResult(
        double damage,
        boolean isHit,
        boolean isCrit,
        HitQuality hitQuality,
        double knockbackStrength,
        List<String> debugLogs
) {
    public static CombatResult dodged() {
        return new CombatResult(0, false, false, HitQuality.NORMAL, 0, Collections.singletonList("DODGED via RNG check"));
    }
}
