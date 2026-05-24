package org.example.mmo.mob.ai.target;

import net.minestom.server.entity.Entity;
import net.minestom.server.entity.EntityCreature;
import net.minestom.server.entity.Player;
import net.minestom.server.entity.ai.TargetSelector;
import net.minestom.server.instance.Instance;
import org.example.mmo.player.death.PlayerDeathService;

import java.util.Comparator;

/**
 * Target selector with four guards on top of {@code ClosestEntityTarget}:
 * <ul>
 *   <li><b>LOS on first detection</b> — a player can't be aggro'd through walls.</li>
 *   <li><b>Leash</b> — once locked, the target is kept only while within {@code 2 × detectionRange}.</li>
 *   <li><b>LOS grace</b> — losing line of sight drops the target after {@value #LOS_GRACE_MS}ms.</li>
 *   <li><b>Pursuit re-acquire</b> — for {@value #PURSUIT_REACQUIRE_MS}ms after losing the lock,
 *       re-acquisition searches the full leash radius (instead of {@code detectionRange}), so a chase
 *       doesn't fall apart when the player briefly steps outside detection while the mob lags behind.</li>
 * </ul>
 *
 * <p>Behaviour: only Players are valid targets (matches the previous filter). The selector
 * remembers the last locked target between calls; the goal layer treats a {@code null}
 * return as "no target", which causes goals to end and the selector to re-acquire on the
 * next tick when conditions are met again.</p>
 */
public final class AggroTargetSelector extends TargetSelector {

    private static final long LOS_GRACE_MS = 8000L;
    private static final long PURSUIT_REACQUIRE_MS = 8000L;

    private final float detectionRange;
    private final double leashRange;
    private final double leashRangeSquared;

    private Entity lockedTarget;
    private long lastLosMs;
    private long lastLockMs;

    public AggroTargetSelector(EntityCreature creature, float detectionRange) {
        super(creature);
        this.detectionRange = detectionRange;
        this.leashRange = detectionRange * 2.0;
        this.leashRangeSquared = leashRange * leashRange;
    }

    @Override
    public Entity findTarget() {
        Instance instance = entityCreature.getInstance();
        if (instance == null) {
            lockedTarget = null;
            return syncCreatureTarget(null);
        }

        long now = System.currentTimeMillis();

        if (lockedTarget != null) {
            if (isStillValid(lockedTarget, instance, now)) {
                lastLockMs = now;
                return syncCreatureTarget(lockedTarget);
            }
            lockedTarget = null;
        }

        // Pursuit re-acquire: widen the search to the leash radius for a short window after the lock drops.
        // Prevents the chase from collapsing the instant the mob falls outside detection range.
        double searchRange = (now - lastLockMs) <= PURSUIT_REACQUIRE_MS ? leashRange : detectionRange;

        Entity candidate = instance.getNearbyEntities(entityCreature.getPosition(), searchRange).stream()
                .filter(e -> e instanceof Player p && !e.isRemoved() && !e.equals(entityCreature)
                        && !PlayerDeathService.isDying(p))
                .filter(entityCreature::hasLineOfSight)
                .min(Comparator.comparingDouble(e -> e.getDistanceSquared(entityCreature)))
                .orElse(null);
        if (candidate != null) {
            lockedTarget = candidate;
            lastLosMs = now;
            lastLockMs = now;
        }

        return syncCreatureTarget(lockedTarget);
    }

    // Minestom's MeleeAttackGoal / RangedAttackGoal call findTarget() directly and never invoke
    // EntityCreature.setTarget(), so creature.getTarget() stays null forever for those mobs.
    // We mirror the lock here so external systems (zone leash, dev tooling) can observe aggro state.
    private Entity syncCreatureTarget(Entity target) {
        if (entityCreature.getTarget() != target) {
            entityCreature.setTarget(target);
        }
        return target;
    }

    private boolean isStillValid(Entity target, Instance instance, long now) {
        if (target.isRemoved() || target.getInstance() != instance) return false;
        if (target instanceof Player p && PlayerDeathService.isDying(p)) return false;
        if (target.getDistanceSquared(entityCreature) > leashRangeSquared) return false;
        if (entityCreature.hasLineOfSight(target)) {
            lastLosMs = now;
            return true;
        }
        return (now - lastLosMs) <= LOS_GRACE_MS;
    }
}
