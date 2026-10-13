package org.example.mmo.mob.archetype.archetypes.legacy;

import net.minestom.server.entity.EntityType;
import net.minestom.server.entity.EquipmentSlot;
import net.minestom.server.item.ItemStack;
import net.minestom.server.item.Material;
import org.example.mmo.item.datas.StatType;
import org.example.mmo.mob.MobArchetype;
import org.example.mmo.mob.MobTag;
import org.example.mmo.mob.ai.MobAi;
import org.example.mmo.mob.loot.loots.BanditArcherLoot;

public final class BanditArcherMob {

    public static final MobArchetype ARCHETYPE = MobArchetype.builder("bandit_archer", "Bandit archer", EntityType.SKELETON)
            .stat(StatType.HEALTH, 26)
            .tag(MobTag.RANGED)
            .movementSpeed(0.18)
            .ai(MobAi.ranged()
                    .projectile(EntityType.ARROW)
                    .attackDelay(55)
                    .range(20)
                    .desirableRange(12)
                    .speed(1.5)
                    .precision(0.92))
            .onSpawn(entity -> entity.setEquipment(EquipmentSlot.MAIN_HAND, ItemStack.of(Material.BOW)))
            .loot(BanditArcherLoot.TABLE)
            .register();

    private BanditArcherMob() {}
}
