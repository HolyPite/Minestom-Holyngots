package org.example.mmo.mob.archetype.archetypes.legacy;

import net.minestom.server.entity.EntityType;
import org.example.mmo.item.datas.StatType;
import org.example.mmo.item.skill.SkillTrigger;
import org.example.mmo.mob.MobArchetype;
import org.example.mmo.mob.MobTag;
import org.example.mmo.mob.ai.MobAi;
import org.example.mmo.mob.loot.loots.BanditSkirmisherLoot;
import org.example.mmo.mob.skill.MobSkills;

import java.time.Duration;

public final class BanditSkirmisherMob {

    public static final MobArchetype ARCHETYPE = MobArchetype.builder("bandit_skirmisher", "Bandit maraudeur", EntityType.ZOMBIE)
            .stat(StatType.HEALTH, 32)
            .stat(StatType.MAX_STABILITY, 60)
            .tag(MobTag.AGGRESSIVE)
            .movementSpeed(0.20)
            .ai(MobAi.melee().range(2.5).attackDelay(30))
            .skill(MobSkills.dash(8.5, 0.05, Duration.ofSeconds(5),
                    SkillTrigger.ENTITY_AGGRO, SkillTrigger.ENTITY_DAMAGED))
            .loot(BanditSkirmisherLoot.TABLE)
            .register();

    private BanditSkirmisherMob() {}
}
