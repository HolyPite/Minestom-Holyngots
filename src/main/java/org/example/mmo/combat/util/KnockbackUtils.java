package org.example.mmo.combat.util;

import net.minestom.server.coordinate.Pos;
import net.minestom.server.coordinate.Vec;
import net.minestom.server.entity.LivingEntity;

public final class KnockbackUtils {

    /**
     * Horizontal velocity (blocks/s) per unit of knockback strength. Roughly the vanilla MC
     * baseline (≈0.4 blocks/tick × 20 ticks/s) so strength = 1 reads like a normal hit.
     */
    private static final double HORIZONTAL_PER_STRENGTH = 8.0;

    /**
     * The directional Y component is divided by this before being applied — keeps a
     * meaningful "punched from below = pop up" signal without launching targets 20 blocks
     * skyward when the angle is steep.
     */
    private static final double VERTICAL_DAMP = 5.0;

    /** Base upward velocity (blocks/s) added on every hit so even flat ground hits "lift". */
    private static final double VERTICAL_LIFT = 3.0;

    private KnockbackUtils() {
    }

    public static void apply(LivingEntity attacker, LivingEntity victim, double strength) {
        if (strength <= 0) return;
        Pos attackerPos = attacker.getPosition();
        Pos victimPos = victim.getPosition();

        double dx = victimPos.x() - attackerPos.x();
        double dy = victimPos.y() - attackerPos.y();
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

        // Directional Y from the full 3D unit vector, dampened. dyNorm ∈ [-1, 1] keeps the
        // contribution bounded regardless of cliff/pit height between attacker and victim.
        double len3d = Math.sqrt(dx * dx + dy * dy + dz * dz);
        double dyNorm = len3d > 1.0e-4 ? dy / len3d : 0.0;
        double vy = VERTICAL_LIFT + (dyNorm * horizontal) / VERTICAL_DAMP;

        victim.setVelocity(new Vec(vx, vy, vz));
    }
}
