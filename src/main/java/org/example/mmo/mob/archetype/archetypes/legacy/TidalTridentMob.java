package org.example.mmo.mob.archetype.archetypes.legacy;

import net.minestom.server.entity.EntityType;
import net.minestom.server.entity.EquipmentSlot;
import org.example.mmo.item.datas.StatType;
import org.example.mmo.item.skill.SkillTrigger;
import org.example.mmo.mob.MobArchetype;
import org.example.mmo.mob.MobTag;
import org.example.mmo.mob.ai.MobAi;
import org.example.mmo.mob.loot.loots.SunkenGuardianLoot;
import org.example.mmo.mob.skill.MobSkills;

import java.time.Duration;

public final class TidalTridentMob {

    public static final MobArchetype ARCHETYPE = MobArchetype.builder("tidal_trident", "Trident des marees", EntityType.DROWNED)
            .stat(StatType.HEALTH, 50)
            .stat(StatType.ATTACK, 20)
            .tag(MobTag.RANGED)
            .movementSpeed(0.18)
            .equip(EquipmentSlot.MAIN_HAND, "sunken_guardian_halberd")
            .ai(MobAi.ranged()
                    .projectile(EntityType.TRIDENT)
                    .attackDelay(40)
                    .range(18)
                    .desirableRange(11)
                    .speed(1.6)
                    .precision(0.87)
                    .gravity(true))
            .skill(MobSkills.dash(10.0, 0.15, Duration.ofSeconds(6), SkillTrigger.ENTITY_AGGRO))
            .skill(MobSkills.teleport(6.0, 0.2, Duration.ofSeconds(12), SkillTrigger.ENTITY_DAMAGED))
            .loot(SunkenGuardianLoot.TABLE)
            .register();

    private TidalTridentMob() {}
}
