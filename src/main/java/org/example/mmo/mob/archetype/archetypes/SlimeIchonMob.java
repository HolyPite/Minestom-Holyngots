package org.example.mmo.mob.archetype.archetypes;

import net.minestom.server.entity.EntityType;
import net.minestom.server.entity.metadata.cube.SlimeMeta;
import org.example.mmo.item.datas.StatType;
import org.example.mmo.mob.MobArchetype;
import org.example.mmo.mob.MobTag;
import org.example.mmo.mob.ai.MobAi;

/**
 * Slime d'Ichon — the larval stage of every monster (lore: Gestation_des_Monstres.md), born without end in
 * the Cuve while its Poche d'Ichon lives (design-donjon §3). Weak alone, dangerous in numbers. Fixed stats
 * for now; it joins {@code bestiaire.json5} when it gets a real design.
 */
public final class SlimeIchonMob {

    public static final String ID;
    public static final MobArchetype ARCHETYPE;

    static {
        ID = "slime_ichon";
        ARCHETYPE = MobArchetype.builder(ID, "Slime d'Ichon", EntityType.SLIME)
                .stat(StatType.HEALTH, 18)
                .stat(StatType.ATTACK, 4)
                .stat(StatType.ARMOR, 0)
                .tag(MobTag.AGGRESSIVE)
                .movementSpeed(0.22)
                .onSpawn(e -> {
                    if (e.getEntityMeta() instanceof SlimeMeta slime) slime.setSize(2);
                })
                .ai(entity -> MobAi.melee().attackDelay(24).detectionRange(12f).build(entity))
                .register();
    }

    private SlimeIchonMob() {}
}
