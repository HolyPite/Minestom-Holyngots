package org.example.mmo.mob.archetype.archetypes.legacy;

import net.minestom.server.entity.EntityType;
import org.example.mmo.item.datas.StatType;
import org.example.mmo.mob.MobArchetype;
import org.example.mmo.mob.MobTag;
import org.example.mmo.mob.ai.MobAi;

public final class KnightZombieMob {

    public static final MobArchetype ARCHETYPE = MobArchetype.builder("knight_zombie", "Chevalier Zombie", EntityType.ZOMBIE)
            .stat(StatType.HEALTH, 100)
            .stat(StatType.ATTACK, 15)
            .stat(StatType.ARMOR, 10)
            .stat(StatType.MAX_STABILITY, 100)
            .tag(MobTag.AGGRESSIVE)
            .movementSpeed(0.15)
            .ai(MobAi.telegraphed().range(2.5).windup(30).cooldown(40).damageMultiplier(2.0))
            .register();

    private KnightZombieMob() {}
}
