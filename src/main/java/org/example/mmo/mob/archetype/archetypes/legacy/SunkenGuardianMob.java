package org.example.mmo.mob.archetype.archetypes.legacy;

import net.minestom.server.entity.EntityType;
import net.minestom.server.entity.EquipmentSlot;
import org.example.mmo.item.datas.StatType;
import org.example.mmo.item.skill.SkillTrigger;
import org.example.mmo.mob.MobArchetype;
import org.example.mmo.mob.MobTag;
import org.example.mmo.mob.WaterMovement;
import org.example.mmo.mob.ai.MobAi;
import org.example.mmo.mob.loot.loots.SunkenGuardianLoot;
import org.example.mmo.mob.loot.loots.SunkenGuardianQuestLoot;
import org.example.mmo.mob.skill.MobSkills;

import java.time.Duration;

public final class SunkenGuardianMob {

    public static final MobArchetype ARCHETYPE = MobArchetype.builder("sunken_guardian", "Gardien des ruines", EntityType.DROWNED)
            .water(WaterMovement.COULE)
            .stat(StatType.HEALTH, 60)
            .stat(StatType.ARMOR, 18)
            .stat(StatType.ATTACK, 18)
            .stat(StatType.MAX_STABILITY, 200)
            .tag(MobTag.AGGRESSIVE)
            .tag(MobTag.BOSS)
            .movementSpeed(0.15)
            .equip(EquipmentSlot.MAIN_HAND, "sunken_guardian_halberd")
            .equip(EquipmentSlot.CHESTPLATE, "sunken_guardian_plate")
            .ai(MobAi.melee().range(3.0).attackDelay(30).detectionRange(20f))
            .skill(MobSkills.bulwark(20, 100, Duration.ofSeconds(8), SkillTrigger.ENTITY_TICK))
            .skill(MobSkills.frenzy(0.5, 80, 6, 0.15, Duration.ofSeconds(10), SkillTrigger.ENTITY_DAMAGED))
            .loot(SunkenGuardianLoot.TABLE)
            .questLoot(SunkenGuardianQuestLoot.TABLE)
            .lootContributionThreshold(0.12)
            .register();

    private SunkenGuardianMob() {}
}
