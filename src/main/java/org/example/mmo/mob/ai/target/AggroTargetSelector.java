package org.example.mmo.mob.ai.target;

import net.minestom.server.entity.Entity;
import net.minestom.server.entity.EntityCreature;
import net.minestom.server.entity.Player;
import net.minestom.server.entity.ai.TargetSelector;
import net.minestom.server.instance.Instance;
import org.example.mmo.player.death.PlayerDeathService;

import java.util.Comparator;

/**
 * Target selector with three guards on top of {@code ClosestEntityTarget}:
 * <ul>
 *   <li><b>LOS on first detection</b> — a player can't be aggro'd through walls.</li>
 *   <li><b>Leash</b> — once locked, the target is kept only while within {@code 2 × detectionRange}.</li>
 *   <li><b>LOS grace</b> — losing line of sight drops the target after {@value #LOS_GRACE_MS}ms.</li>
 * </ul>
 *
 * <p>Behaviour: only Players are valid targets (matches the previous filter). The selector
 * remembers the last locked target between calls; the goal layer treats a {@code null}
 * return as "no target", which causes goals to end and the selector to re-acquire on the
 * next tick when conditions are met again.</p>
 */
public final class AggroTargetSelector extends TargetSelector {

    private static final long LOS_GRACE_MS = 3000L;

    private final float detectionRange;
    private final double leashRangeSquared;

    private Entity lockedTarget;
    private long lastLosMs;

    public AggroTargetSelector(EntityCreature creature, float detectionRange) {
        super(creature);
        this.detectionRange = detectionRange;
        double leash = detectionRange * 2.0;
        this.leashRangeSquared = leash * leash;
    }

    @Override
    public Entity findTarget() {
        Instance instance = entityCreature.getInstance();
        if (instance == null) {
            lockedTarget = null;
            return null;
        }

        long now = System.currentTimeMillis();

        if (lockedTarget != null && !isStillValid(lockedTarget, instance, now)) {
            lockedTarget = null;
        }

        if (lockedTarget == null) {
            Entity candidate = instance.getNearbyEntities(entityCreature.getPosition(), detectionRange).stream()
                    .filter(e -> e instanceof Player p && !e.isRemoved() && !e.equals(entityCreature)
                            && !PlayerDeathService.isDying(p))
                    .filter(entityCreature::hasLineOfSight)
                    .min(Comparator.comparingDouble(e -> e.getDistanceSquared(entityCreature)))
                    .orElse(null);
            if (candidate != null) {
                lockedTarget = candidate;
                lastLosMs = now;
            }
        }

        return lockedTarget;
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
