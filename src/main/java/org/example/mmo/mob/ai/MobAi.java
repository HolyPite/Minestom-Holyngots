package org.example.mmo.mob.ai;

import net.minestom.server.coordinate.Pos;
import net.minestom.server.entity.EntityCreature;
import net.minestom.server.entity.EntityType;
import net.minestom.server.entity.LivingEntity;
import net.minestom.server.entity.ai.EntityAIGroup;
import net.minestom.server.entity.ai.EntityAIGroupBuilder;
import net.minestom.server.entity.ai.goal.FollowTargetGoal;
import net.minestom.server.entity.ai.goal.MeleeAttackGoal;
import net.minestom.server.utils.time.TimeUnit;
import net.minestom.server.entity.ai.goal.RandomLookAroundGoal;
import net.minestom.server.entity.ai.goal.RandomStrollGoal;
import org.example.mmo.mob.MobAiFactory;
import org.example.mmo.mob.ai.goal.MobRangedAttackGoal;
import org.example.mmo.mob.ai.goal.TelegraphedAttackGoal;
import org.example.mmo.mob.ai.target.AggroTargetSelector;
import org.example.mmo.projectile.ProjectileLaunchConfig;
import org.example.mmo.projectile.ProjectileLauncher;

import java.time.Duration;

/**
 * Unified AI factory entry point. Each mode returns a builder that is itself
 * a {@link MobAiFactory}, so it can be passed directly to {@code MobArchetype.Builder.ai(...)}.
 */
public final class MobAi {

    private MobAi() {}

    /** Which entities a cone-style attack is allowed to hit. */
    public enum Targets {
        /** Only Players. */
        PLAYERS,
        /** Any LivingEntity except the attacker itself (full chaos). */
        ALL,
        /** Players + LivingEntity not sharing the attacker's archetype (no friendly fire on same-kind). */
        HOSTILE
    }

    /** How the attacker's facing direction evolves during the wind-up of a telegraphed attack. */
    public enum Tracking {
        /** Direction fixed at wind-up start. Easiest to dodge — sidestep. */
        LOCKED,
        /** Tracks the target during the wind-up, frozen at strike. Default. */
        WINDUP,
        /** Tracks during wind-up AND snaps to target one last time at strike. Hardest to dodge. */
        STRIKE
    }

    public static Melee melee() { return new Melee(); }
    public static Ranged ranged() { return new Ranged(); }
    public static Telegraphed telegraphed() { return new Telegraphed(); }

    /** Stands still and looks around. No combat goals. */
    public static MobAiFactory passive() {
        return entity -> {
            if (!(entity instanceof EntityCreature creature)) return null;
            return new EntityAIGroupBuilder()
                    .addGoalSelector(new RandomLookAroundGoal(creature, 2))
                    .build();
        };
    }

    /** Escape hatch: provide a custom factory directly. */
    public static MobAiFactory custom(MobAiFactory factory) {
        return factory;
    }

    // ── Melee ─────────────────────────────────────────────────────────────────

    public static final class Melee implements MobAiFactory {
        private double range = 2.5;
        private int attackDelay = 30;
        private float detectionRange = 16f;

        /** Maximum reach (blocks) to land a melee hit. Default 2.5 — slightly above vanilla zombie reach. */
        public Melee range(double blocks) { this.range = blocks; return this; }
        public Melee attackDelay(int ticks) { this.attackDelay = ticks; return this; }
        public Melee detectionRange(float r) { this.detectionRange = r; return this; }

        @Override
        public EntityAIGroup build(LivingEntity entity) {
            if (!(entity instanceof EntityCreature creature)) return null;
            return new EntityAIGroupBuilder()
                    .addGoalSelector(new RandomLookAroundGoal(creature, 2))
                    .addGoalSelector(new MeleeAttackGoal(creature, range, attackDelay, TimeUnit.SERVER_TICK))
                    .addTargetSelector(new AggroTargetSelector(creature, detectionRange))
                    .build();
        }
    }

    // ── Ranged ────────────────────────────────────────────────────────────────

    public static final class Ranged implements MobAiFactory {
        /**
         * Maximum spread value (in Minestom's RangedAttackGoal scale) when precision = 0.
         * Tuned so 0.5 precision already feels visibly inaccurate while 1.0 lands every shot.
         */
        private static final double MAX_SPREAD = 0.30;

        private EntityType projectile = EntityType.ARROW;
        private int aimTime = 20;
        private int attackDelay = 50;
        private int attackRange = 28;
        private int desirableRange = 14;
        private double projectileSpeed = 1.0;
        private double projectileSpread = 0.05;
        private boolean gravity = true;
        private boolean shootWhileMoving = false;

        public Ranged projectile(EntityType type) { this.projectile = type; return this; }
        /**
         * Ticks between the mob stopping (entering the firing stance) and the projectile leaving the bow.
         * Default 20 (1 s). Only meaningful when {@code shootWhileMoving} is false — when the mob
         * keeps moving while shooting, this is the in-motion charge time before each shot.
         */
        public Ranged aimTime(int ticks) { this.aimTime = ticks; return this; }
        public Ranged attackDelay(int ticks) { this.attackDelay = ticks; return this; }
        public Ranged range(int blocks) { this.attackRange = blocks; return this; }
        public Ranged desirableRange(int blocks) { this.desirableRange = blocks; return this; }
        public Ranged speed(double s) { this.projectileSpeed = s; return this; }
        /** Raw spread (Minestom scale). Prefer {@link #precision(double)} for an intuitive 0–1 knob. */
        public Ranged spread(double s) { this.projectileSpread = s; return this; }
        /**
         * Accuracy knob in {@code [0, 1]}: {@code 1.0} = pinpoint, {@code 0.0} = wild scatter.
         * Internally maps to {@code spread = (1 - p) × MAX_SPREAD}.
         */
        public Ranged precision(double p) {
            double clamped = Math.max(0.0, Math.min(1.0, p));
            this.projectileSpread = (1.0 - clamped) * MAX_SPREAD;
            return this;
        }
        public Ranged gravity(boolean g) { this.gravity = g; return this; }
        /**
         * Allow the mob to keep moving while it winds up and fires. Default {@code false}:
         * the mob halts its navigator during the wind-up so the shot is taken from a
         * stationary stance, then resumes chasing during the cooldown.
         */
        public Ranged shootWhileMoving(boolean b) { this.shootWhileMoving = b; return this; }

        @Override
        public EntityAIGroup build(LivingEntity entity) {
            if (!(entity instanceof EntityCreature creature)) return null;
            int ballisticReach = computeBallisticReach();
            int resolvedAttack = Math.min(Math.max(attackRange, desirableRange), ballisticReach);
            int resolvedDesirable = Math.min(desirableRange, resolvedAttack);

            MobRangedAttackGoal goal = new MobRangedAttackGoal(
                    creature,
                    aimTime,
                    attackDelay,
                    resolvedAttack,
                    resolvedDesirable,
                    projectileSpeed,
                    projectileSpread,
                    shootWhileMoving,
                    (shooter, targetPos, power, spread) -> {
                        if (shooter.isDead() || shooter.isRemoved()) return;
                        Pos aim = gravity ? compensateForGravity(shooter.getPosition(), targetPos, power) : targetPos;
                        ProjectileLaunchConfig config = ProjectileLaunchConfig.builder(projectile)
                                .speed(power)
                                .spread(spread)
                                .hasGravity(gravity)
                                .build();
                        ProjectileLauncher.launchTowards(shooter, aim, config);
                    }
            );
            return new EntityAIGroupBuilder()
                    .addGoalSelector(new RandomLookAroundGoal(creature, 2))
                    .addGoalSelector(goal)
                    .addTargetSelector(new AggroTargetSelector(creature, resolvedAttack))
                    .build();
        }

        /**
         * Maximum range the AI engages from. With arc compensation enabled, the projectile
         * is lobbed upward to reach the target; the practical limit comes from the
         * vertical aim offset growing as {@code 0.025·d²/v²}. We cap that offset at ~6
         * blocks (above the target) to keep arcs sane, which yields {@code d ≤ √240·v ≈ 15.5·v}.
         */
        private int computeBallisticReach() {
            if (!gravity) return Math.max(attackRange, desirableRange);
            double maxArcOffset = 6.0;
            double reach = Math.sqrt(maxArcOffset / 0.025) * projectileSpeed;
            int rounded = Math.max(2, (int) Math.floor(reach));
            return Math.min(Math.max(attackRange, desirableRange), rounded);
        }
    }

    /**
     * Returns an aim position with the Y axis offset so a projectile fired at
     * {@code projectileSpeed} blocks/tick (with gravity ≈ 0.05 blocks/tick²) arcs back
     * down onto {@code targetPos}. No offset is added when the shooter has gravity
     * disabled on the projectile — that's handled by passing through the original aim.
     *
     * <p>Derivation: horizontal flight time t ≈ hd/speed. Drop during flight = ½·g·t².
     * To compensate, the launch direction must include an upward Y component such that
     * the trajectory crosses {@code targetPos.y()} at t. Mapping that back to a Pos
     * offset gives Δy = 0.025·hd²/speed². The arrow lift factor ({@code dy·mul·0.9} in
     * {@code ArrowMobProjectile}) is compensated by a 10% over-aim.</p>
     */
    private static Pos compensateForGravity(Pos shooterPos, Pos targetPos, double projectileSpeed) {
        if (projectileSpeed <= 0.01) return targetPos;
        double dx = targetPos.x() - shooterPos.x();
        double dz = targetPos.z() - shooterPos.z();
        double hd = Math.sqrt(dx * dx + dz * dz);
        if (hd < 1.0) return targetPos;
        double yOffset = 0.025 * hd * hd / (projectileSpeed * projectileSpeed) * 1.10;
        return targetPos.add(0, yOffset, 0);
    }

    // ── Telegraphed (heavy melee with wind-up) ────────────────────────────────

    public static final class Telegraphed implements MobAiFactory {
        private double range = 2.5;
        private int windup = 30;
        private int cooldown = 40;
        private double damageMultiplier = 1.5;
        private float detectionRange = 16f;
        private Duration pathRefresh = Duration.ofMillis(500);
        private Targets targets = Targets.PLAYERS;
        private Tracking tracking = Tracking.WINDUP;

        public Telegraphed range(double blocks) { this.range = blocks; return this; }
        public Telegraphed windup(int ticks) { this.windup = ticks; return this; }
        public Telegraphed cooldown(int ticks) { this.cooldown = ticks; return this; }
        public Telegraphed damageMultiplier(double m) { this.damageMultiplier = m; return this; }
        public Telegraphed detectionRange(float r) { this.detectionRange = r; return this; }
        public Telegraphed pathRefresh(Duration d) { this.pathRefresh = d; return this; }
        public Telegraphed targets(Targets t) { this.targets = t; return this; }
        public Telegraphed tracking(Tracking t) { this.tracking = t; return this; }

        @Override
        public EntityAIGroup build(LivingEntity entity) {
            if (!(entity instanceof EntityCreature creature)) return null;
            return new EntityAIGroupBuilder()
                    .addGoalSelector(new TelegraphedAttackGoal(creature, range, windup, cooldown, damageMultiplier, targets, tracking))
                    .addGoalSelector(new FollowTargetGoal(creature, pathRefresh))
                    .addGoalSelector(new RandomStrollGoal(creature, 16))
                    .addGoalSelector(new RandomLookAroundGoal(creature, 20))
                    .addTargetSelector(new AggroTargetSelector(creature, detectionRange))
                    .build();
        }
    }
}
