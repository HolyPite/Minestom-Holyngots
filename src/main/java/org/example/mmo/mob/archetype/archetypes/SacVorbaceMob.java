package org.example.mmo.mob.archetype.archetypes;

import net.minestom.server.entity.EntityCreature;
import net.minestom.server.entity.EntityType;
import net.minestom.server.entity.ai.EntityAIGroupBuilder;
import net.minestom.server.entity.ai.goal.FollowTargetGoal;
import net.minestom.server.entity.ai.goal.RandomLookAroundGoal;
import net.minestom.server.entity.metadata.animal.HoglinMeta;
import org.example.mmo.mob.MobArchetype;
import org.example.mmo.mob.MobInstance;
import org.example.mmo.mob.MobTag;
import org.example.mmo.mob.ai.MobAi;
import org.example.mmo.mob.ai.goal.ChargeGoal;
import org.example.mmo.mob.ai.goal.FleeGoal;
import org.example.mmo.mob.ai.goal.TelegraphedAttackGoal;
import org.example.mmo.mob.ai.target.AggroTargetSelector;
import org.example.mmo.mob.behaviour.MobBehaviour;
import org.example.mmo.mob.bestiary.BestiaryTuning;
import org.example.mmo.mob.bestiary.SacVorbaceService;

import java.time.Duration;

/**
 * Sac-Vorbace — the weak point (docs/design/combat/bestiaire-v1.md §2). Telegraphed charge + heavy bite;
 * the dorsal pocket takes bonus damage from behind and bursts (→ zoglin); flees with its cargo at
 * low HP. Mechanics live in {@link SacVorbaceService}.
 */
public final class SacVorbaceMob {

    public static final MobArchetype ARCHETYPE = MobArchetype.builder(SacVorbaceService.ARCHETYPE_ID, "Sac-Vorbace", EntityType.HOGLIN)
            .tunedStats(() -> t().stats.toStatMap())
            .movementSpeed(() -> t().stats.speed)
            .tag(MobTag.AGGRESSIVE)
            .ai(entity -> {
                EntityCreature creature = (EntityCreature) entity;
                BestiaryTuning.SacVorbace t = t();
                return new EntityAIGroupBuilder()
                        .addGoalSelector(new FleeGoal(creature, SacVorbaceService::shouldFlee, 12))
                        .addGoalSelector(new ChargeGoal(creature, SacVorbaceMob::chargeSettings))
                        .addGoalSelector(new TelegraphedAttackGoal(creature, t.biteRange, t.biteWindupTicks, t.biteCooldownTicks,
                                t.biteDamageMultiplier, MobAi.Targets.PLAYERS, MobAi.Tracking.WINDUP))
                        .addGoalSelector(new FollowTargetGoal(creature, Duration.ofMillis(500)))
                        .addGoalSelector(new RandomLookAroundGoal(creature, 20))
                        .addTargetSelector(new AggroTargetSelector(creature, 18f))
                        .build();
            })
            .onSpawn(entity -> {
                // Overworld hoglins shake (zombification) client-side unless flagged immune.
                if (entity.getEntityMeta() instanceof HoglinMeta meta) meta.setImmuneToZombification(true);
            })
            .behaviour(entity -> new MobBehaviour() {
                @Override
                public void onTick(MobInstance instance, long tickTime) {
                    SacVorbaceService.tickEscape(entity);
                }
            })
            .onDeath((entity, killer) -> SacVorbaceService.onDeath(entity))
            .register();

    private static BestiaryTuning.SacVorbace t() {
        return BestiaryTuning.get().sacVorbace;
    }

    private static ChargeGoal.Settings chargeSettings() {
        BestiaryTuning.SacVorbace t = t();
        return new ChargeGoal.Settings(t.chargeMinRange, t.chargeMaxRange, t.chargeWindupTicks, t.chargeSpeed,
                t.chargeTicks, t.chargeRecoverTicks, t.chargeCooldownMs, t.chargeDamageMultiplier, t.chargeKnockback,
                t.chargeWallBreach);
    }

    private SacVorbaceMob() {}
}
