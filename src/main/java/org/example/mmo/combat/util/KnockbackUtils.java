package org.example.mmo.combat.util;

import net.minestom.server.coordinate.Pos;
import net.minestom.server.coordinate.Vec;
import net.minestom.server.entity.LivingEntity;
import net.minestom.server.entity.Player;
import org.example.mmo.admin.AdminToggleService;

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

    /**
     * Minimum horizontal separation (blocks) required to trust the attacker→victim
     * delta as a knockback direction. Below this, the delta is essentially noise
     * (entities overlapping after a charge, cone-attack hitting a target at the
     * attacker's feet, etc.) and we fall back to the attacker's facing.
     */
    private static final double MIN_DELTA_HORIZ = 0.5;

    public static void apply(LivingEntity attacker, LivingEntity victim, double strength) {
        if (strength <= 0) return;
        if (victim instanceof Player player && AdminToggleService.isGod(player)) return;
        Pos attackerPos = attacker.getPosition();
        Pos victimPos = victim.getPosition();

        double dx = victimPos.x() - attackerPos.x();
        double dy = victimPos.y() - attackerPos.y();
        double dz = victimPos.z() - attackerPos.z();

        double horizLen = Math.sqrt(dx * dx + dz * dz);

        // Attacker facing projected to XZ. We use it whenever the position delta is
        // too small to be meaningful, OR when it points backward relative to the
        // attacker's facing — both cases produce the "mob teleports behind me" feel
        // when the attacker has charged through / is standing on top of the victim
        // and the cone test still passes (eye→body vector is mostly vertical).
        Vec look = attackerPos.direction();
        double lx = look.x();
        double lz = look.z();
        double lookHorizLen = Math.sqrt(lx * lx + lz * lz);

        boolean deltaTrustworthy = horizLen >= MIN_DELTA_HORIZ
                && (lookHorizLen < 1.0e-4 || (dx * lx + dz * lz) > 0);

        double dirX, dirZ;
        if (deltaTrustworthy) {
            dirX = dx / horizLen;
            dirZ = dz / horizLen;
        } else if (lookHorizLen > 1.0e-4) {
            dirX = lx / lookHorizLen;
            dirZ = lz / lookHorizLen;
        } else if (horizLen > 1.0e-4) {
            dirX = dx / horizLen;
            dirZ = dz / horizLen;
        } else {
            // No usable horizontal direction — apply lift only.
            victim.setVelocity(new Vec(0, VERTICAL_LIFT, 0));
            return;
        }

        double horizontal = HORIZONTAL_PER_STRENGTH * strength;
        double vx = dirX * horizontal;
        double vz = dirZ * horizontal;

        // Directional Y from the full 3D unit vector, dampened. dyNorm ∈ [-1, 1] keeps the
        // contribution bounded regardless of cliff/pit height between attacker and victim.
        double len3d = Math.sqrt(dx * dx + dy * dy + dz * dz);
        double dyNorm = len3d > 1.0e-4 ? dy / len3d : 0.0;
        double vy = VERTICAL_LIFT + (dyNorm * horizontal) / VERTICAL_DAMP;

        victim.setVelocity(new Vec(vx, vy, vz));
    }
}
