package org.example.mmo.mob.archetype.archetypes.legacy;

import net.minestom.server.entity.EntityType;
import net.minestom.server.entity.EquipmentSlot;
import org.example.mmo.item.datas.StatType;
import org.example.mmo.item.skill.SkillTrigger;
import org.example.mmo.mob.MobArchetype;
import org.example.mmo.mob.MobTag;
import org.example.mmo.mob.ai.MobAi;
import org.example.mmo.mob.loot.loots.BanditSkirmisherLoot;
import org.example.mmo.mob.skill.MobSkills;

import java.time.Duration;

public final class BanditSlingerMob {

    public static final MobArchetype ARCHETYPE = MobArchetype.builder("bandit_slinger", "Bandit frondeur", EntityType.PILLAGER)
            .stat(StatType.HEALTH, 24)
            .tag(MobTag.RANGED)
            .equip(EquipmentSlot.MAIN_HAND, "bandit_coin")
            .ai(MobAi.ranged()
                    .projectile(EntityType.EGG)
                    .attackDelay(25)
                    .range(14)
                    .desirableRange(8)
                    .speed(1.2)
                    .precision(0.60)
                    .gravity(true))
            .skill(MobSkills.teleport(4.5, 0.1, Duration.ofSeconds(10), SkillTrigger.ENTITY_DAMAGED))
            .skill(MobSkills.dash(7.0, 0.05, Duration.ofSeconds(6), SkillTrigger.ENTITY_AGGRO))
            .loot(BanditSkirmisherLoot.TABLE)
            .register();

    private BanditSlingerMob() {}
}
