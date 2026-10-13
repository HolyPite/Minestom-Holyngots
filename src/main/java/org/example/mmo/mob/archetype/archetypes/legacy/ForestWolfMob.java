package org.example.mmo.mob.archetype.archetypes.legacy;

import net.minestom.server.entity.EntityType;
import org.example.mmo.item.datas.StatType;
import org.example.mmo.item.skill.SkillTrigger;
import org.example.mmo.mob.MobArchetype;
import org.example.mmo.mob.MobTag;
import org.example.mmo.mob.ai.MobAi;
import org.example.mmo.mob.loot.loots.ForestWolfLoot;
import org.example.mmo.mob.skill.MobSkills;

import java.time.Duration;

public final class ForestWolfMob {

    public static final MobArchetype ARCHETYPE = MobArchetype.builder("forest_wolf", "Loup des bois", EntityType.WOLF)
            .stat(StatType.HEALTH, 24)
            .tag(MobTag.AGGRESSIVE)
            .movementSpeed(0.24)
            .ai(MobAi.melee().range(2.0).attackDelay(25))
            .skill(MobSkills.frenzy(0.4, 100, 4, 0.20, Duration.ofSeconds(6), SkillTrigger.ENTITY_DAMAGED))
            .loot(ForestWolfLoot.TABLE)
            .register();

    private ForestWolfMob() {}
}
