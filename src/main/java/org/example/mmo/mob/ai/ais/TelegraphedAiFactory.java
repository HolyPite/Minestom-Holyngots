package org.example.mmo.mob.ai.ais;

import net.minestom.server.entity.EntityCreature;
import net.minestom.server.entity.LivingEntity;
import net.minestom.server.entity.Player;
import net.minestom.server.entity.ai.EntityAIGroup;
import net.minestom.server.entity.ai.EntityAIGroupBuilder;
import net.minestom.server.entity.ai.goal.FollowTargetGoal;
import net.minestom.server.entity.ai.goal.RandomLookAroundGoal;
import net.minestom.server.entity.ai.goal.RandomStrollGoal;
import net.minestom.server.entity.ai.target.ClosestEntityTarget;
import net.minestom.server.utils.time.TimeUnit;
import org.example.mmo.mob.MobAiFactory;
import org.example.mmo.mob.ai.goal.TelegraphedAttackGoal;

import java.time.Duration;
import java.util.List;

public final class TelegraphedAiFactory implements MobAiFactory {

    private final double range;
    private final int windupTicks;
    private final int cooldownTicks;
    private final double damageMultiplier;

    public TelegraphedAiFactory(double range, int windupTicks, int cooldownTicks, double damageMultiplier) {
        this.range = range;
        this.windupTicks = windupTicks;
        this.cooldownTicks = cooldownTicks;
        this.damageMultiplier = damageMultiplier;
    }

    @Override
    public EntityAIGroup build(LivingEntity entity) {
        EntityCreature creature = asCreature(entity);
        if (creature == null) {
            return null;
        }
        return new EntityAIGroupBuilder()
                // Priority is determination by order of addition in Minestom?
                // Actually Minestom executes all compatible goals, but usually attack overrides movement.
                
                // 1. Combat (Attack if close)
                .addGoalSelector(new TelegraphedAttackGoal(creature, range, windupTicks, cooldownTicks, damageMultiplier))
                
                // 2. Chase (If not attacking, run to target)
                // FollowTargetGoal(creature, rangeToStop, maxRange)
                .addGoalSelector(new FollowTargetGoal(creature, Duration.ofMillis(100))) // Re-calc path every 100ms
                
                // 3. Idle
                .addGoalSelector(new RandomStrollGoal(creature, 16))
                .addGoalSelector(new RandomLookAroundGoal(creature, 20))
                
                .addTargetSelector(new ClosestEntityTarget(creature, 32f, target -> target instanceof Player))
                .build();
    }

    private EntityCreature asCreature(LivingEntity entity) {
        return (entity instanceof EntityCreature creature) ? creature : null;
    }
}
