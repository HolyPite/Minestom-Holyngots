package org.example.mmo.mob.archetype.archetypes;

import net.kyori.adventure.text.Component;
import net.minestom.server.entity.EntityCreature;
import net.minestom.server.entity.EntityType;
import net.minestom.server.entity.attribute.Attribute;
import org.example.mmo.item.datas.StatType;
import org.example.mmo.mob.MobArchetype;
import org.example.mmo.mob.MobRegistry;
import org.example.mmo.mob.MobTag;
import org.example.mmo.mob.ai.ais.TelegraphedAiFactory;
import org.example.mmo.mob.behaviour.behaviours.AttributeSetterBehaviour;

public final class KnightZombieMob {

    public static final String ID = "knight_zombie";
    public static final String NAME = "Chevalier Zombie";
    public static final MobArchetype ARCHETYPE = create();

    static {
        if (!MobRegistry.contains(ID)) {
            MobRegistry.register(ARCHETYPE);
        }
    }

    private KnightZombieMob() {
    }

    private static MobArchetype create() {
        return MobArchetype.builder(ID, NAME, EntityType.ZOMBIE)
                .entityFactory(() -> new EntityCreature(EntityType.ZOMBIE))
                // Attack Range: 2.5, Windup: 30 ticks (1.5s), Cooldown: 40 ticks (2s), Dmg x2.0
                .aiFactory(new TelegraphedAiFactory(2.5, 30, 40, 2.0))
                .stat(StatType.HEALTH, 100)
                .stat(StatType.ATTACK, 15)
                .stat(StatType.ARMOR, 10)
                .stat(StatType.MAX_STABILITY, 100)
                .tag(MobTag.AGGRESSIVE)
                .behaviourFactory((archetype, entity) -> new AttributeSetterBehaviour(entity, Attribute.MOVEMENT_SPEED, 0.20))
                .displayName(Component.text(NAME))
                .build();
    }
}
