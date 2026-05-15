package org.example.mmo.mob.archetype.archetypes;

import net.minestom.server.entity.EntityType;
import org.example.mmo.item.datas.StatType;
import org.example.mmo.item.skill.SkillTrigger;
import org.example.mmo.mob.MobArchetype;
import org.example.mmo.mob.MobTag;
import org.example.mmo.mob.ai.MobAi;
import org.example.mmo.mob.loot.loots.BanditArcherLoot;
import org.example.mmo.mob.skill.MobSkills;

import java.time.Duration;

public final class CultPyromancerMob {

    public static final MobArchetype ARCHETYPE = MobArchetype.builder("cult_pyromancer", "Pyromancien du culte", EntityType.EVOKER)
            .stat(StatType.HEALTH, 32)
            .stat(StatType.ATTACK, 24)
            .tag(MobTag.RANGED)
            .movementSpeed(0.16)
            .ai(MobAi.ranged()
                    .projectile(EntityType.SMALL_FIREBALL)
                    .attackDelay(50)
                    .range(28)
                    .desirableRange(16)
                    .speed(0.8)
                    .precision(0.93)
                    .gravity(false))
            .skill(MobSkills.ignite(3.1, -1.0, Duration.ofSeconds(8), SkillTrigger.ENTITY_TICK))
            .loot(BanditArcherLoot.TABLE)
            .register();

    private CultPyromancerMob() {}
}
