package org.example.mmo.combat.util;

import net.minestom.server.coordinate.Pos;
import net.minestom.server.coordinate.Vec;
import net.minestom.server.entity.LivingEntity;

public final class KnockbackUtils {

    /**
     * Horizontal velocity (blocks/s) per unit of knockback strength. Vanilla MC applies
     * roughly 0.4 blocks/tick = 8 b/s on a base hit, so this matches at strength = 1.
     */
    private static final double HORIZONTAL_PER_STRENGTH = 8.0;

    /** Small upward lift (blocks/s) so the hit reads visually even on flat ground. */
    private static final double VERTICAL_LIFT = 4.0;

    private KnockbackUtils() {
    }

    public static void apply(LivingEntity attacker, LivingEntity victim, double strength) {
        if (strength <= 0) return;
        Pos attackerPos = attacker.getPosition();
        Pos victimPos = victim.getPosition();

        // Horizontal direction only — Y is supplied as a fixed lift below so the kb doesn't
        // launch upward (or worse, push down) just because the attacker stands on a slope.
        double dx = victimPos.x() - attackerPos.x();
        double dz = victimPos.z() - attackerPos.z();
        double horizLen = Math.sqrt(dx * dx + dz * dz);
        if (horizLen < 1.0e-4) {
            // Entities stacked on the same tile — fall back to the attacker's look direction.
            Vec look = attackerPos.direction();
            dx = look.x();
            dz = look.z();
            horizLen = Math.max(1.0e-4, Math.sqrt(dx * dx + dz * dz));
        }

        double horizontal = HORIZONTAL_PER_STRENGTH * strength;
        double vx = (dx / horizLen) * horizontal;
        double vz = (dz / horizLen) * horizontal;
        victim.setVelocity(new Vec(vx, VERTICAL_LIFT, vz));
    }
}
