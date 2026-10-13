package org.example.mmo.mob.ai.goal;

import org.example.mmo.combat.mechanic.StabilityManager;
import net.minestom.server.coordinate.Pos;
import net.minestom.server.entity.Entity;
import net.minestom.server.entity.EntityCreature;
import net.minestom.server.entity.ai.GoalSelector;

/**
 * Ranged attack goal with optional stop-to-shoot behaviour.
 *
 * <p>Default: the mob chases the target until it is within {@code desirableRange}, then halts
 * its navigator during the wind-up, fires, and resumes moving on the next tick. If
 * {@code shootWhileMoving} is true, the mob keeps pathing while it shoots (classic Minestom
 * behaviour).</p>
 */
public class MobRangedAttackGoal extends GoalSelector {

    @FunctionalInterface
    public interface ProjectileShooter {
        void shoot(EntityCreature shooter, Pos targetPos, double power, double spread);
    }

    private final EntityCreature creature;
    private final int aimTicks;
    private final int attackDelay;
    private final double attackRangeSq;
    private final double desirableRangeSq;
    private final double projectileSpeed;
    private final double projectileSpread;
    private final boolean shootWhileMoving;
    private final ProjectileShooter shooter;

    private long cooldownEnd;
    private int windupTicks;
    private boolean firing;

    public MobRangedAttackGoal(EntityCreature creature,
                               int aimTicks,
                               int attackDelay,
                               int attackRange,
                               int desirableRange,
                               double projectileSpeed,
                               double projectileSpread,
                               boolean shootWhileMoving,
                               ProjectileShooter shooter) {
        super(creature);
        this.creature = creature;
        this.aimTicks = Math.max(0, aimTicks);
        this.attackDelay = Math.max(1, attackDelay);
        this.attackRangeSq = (double) attackRange * attackRange;
        this.desirableRangeSq = (double) desirableRange * desirableRange;
        this.projectileSpeed = projectileSpeed;
        this.projectileSpread = projectileSpread;
        this.shootWhileMoving = shootWhileMoving;
        this.shooter = shooter;
    }

    @Override
    public boolean shouldStart() {
        // Trigger the target selectors so AggroTargetSelector can lock onto a player; Minestom's
        // built-in MeleeAttackGoal/RangedAttackGoal do the same — without this call the goal
        // never sees a target and the mob just stands there.
        Entity target = findTarget();
        return target != null;
    }

    @Override
    public void start() {
        windupTicks = 0;
        firing = false;
    }

    @Override
    public void tick(long time) {
        Entity target = findTarget();
        if (target == null) target = creature.getTarget();
        if (target == null) return;
        if (creature.isDead() || creature.isRemoved()) return;
        if (StabilityManager.isInBreach(creature)) {   // guard broken: drop the shot in progress
            firing = false;
            windupTicks = 0;
            return;
        }

        double distSq = creature.getDistanceSquared(target);

        // Out of desirable range: chase the target, don't shoot.
        if (distSq > desirableRangeSq) {
            firing = false;
            windupTicks = 0;
            creature.getNavigator().setPathTo(target.getPosition());
            return;
        }

        // In range: face the target and (optionally) hold position.
        creature.lookAt(target);

        long now = System.currentTimeMillis();
        if (now < cooldownEnd) {
            // Cooling down between shots — free to reposition unless stop-to-shoot rules say otherwise.
            return;
        }

        if (!firing) {
            firing = true;
            windupTicks = 0;
            if (!shootWhileMoving) {
                creature.getNavigator().setPathTo(null);
            }
        }

        if (!shootWhileMoving) {
            // Hold the line during the wind-up so the shot is taken from a stationary stance.
            creature.getNavigator().setPathTo(null);
        }

        windupTicks++;
        if (windupTicks >= aimTicks) {
            Pos aim = target.getPosition().add(0, target.getBoundingBox().height() / 2.0, 0);
            shooter.shoot(creature, aim, projectileSpeed, projectileSpread);
            firing = false;
            windupTicks = 0;
            cooldownEnd = now + attackDelay * 50L;
        }
    }

    @Override
    public boolean shouldEnd() {
        Entity target = creature.getTarget();
        return target == null;
    }

    @Override
    public void end() {
        firing = false;
        windupTicks = 0;
    }
}
