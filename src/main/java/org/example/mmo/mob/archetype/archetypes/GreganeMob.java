package org.example.mmo.mob.archetype.archetypes;

import net.minestom.server.entity.EntityCreature;
import net.minestom.server.entity.EntityType;
import net.minestom.server.entity.Player;
import net.minestom.server.entity.ai.EntityAIGroupBuilder;
import net.minestom.server.entity.ai.goal.MeleeAttackGoal;
import net.minestom.server.entity.ai.goal.RandomLookAroundGoal;
import net.minestom.server.entity.metadata.monster.zombie.ZombieMeta;
import net.minestom.server.utils.time.TimeUnit;
import org.example.mmo.mob.MobArchetype;
import org.example.mmo.mob.MobTag;
import org.example.mmo.mob.ai.goal.FleeGoal;
import org.example.mmo.mob.ai.target.AggroTargetSelector;
import org.example.mmo.mob.bestiary.BestiaryTuning;
import org.example.mmo.mob.bestiary.GrabService;
import org.example.mmo.mob.bestiary.PackCourage;

/**
 * Grégane — the pack (docs/design/combat/bestiaire-v1.md §1). Flees when fewer than {@code packMin} kin are
 * near, attacks in numbers; every landed hit grabs (slows) the player until they dodge.
 */
public final class GreganeMob {

    public static final MobArchetype ARCHETYPE = MobArchetype.builder("gregane", "Grégane", EntityType.ZOMBIE)
            .tunedStats(() -> t().stats.toStatMap())
            .movementSpeed(() -> t().stats.speed)
            .tag(MobTag.AGGRESSIVE)
            .ai(entity -> {
                EntityCreature creature = (EntityCreature) entity;
                return new EntityAIGroupBuilder()
                        .addGoalSelector(new FleeGoal(creature, PackCourage::isAlone, 10))
                        .addGoalSelector(new MeleeAttackGoal(creature, t().attackRange, t().attackDelayTicks, TimeUnit.SERVER_TICK))
                        .addGoalSelector(new RandomLookAroundGoal(creature, 2))
                        .addTargetSelector(new AggroTargetSelector(creature, 16f))
                        .build();
            })
            .onSpawn(entity -> {
                if (entity.getEntityMeta() instanceof ZombieMeta meta) meta.setBaby(true);
            })
            .onMeleeHit((gregane, victim) -> {
                if (victim instanceof Player player) GrabService.grab(player);
            })
            .register();

    private static BestiaryTuning.Gregane t() {
        return BestiaryTuning.get().gregane;
    }

    private GreganeMob() {}
}
