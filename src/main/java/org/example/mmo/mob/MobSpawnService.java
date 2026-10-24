package org.example.mmo.mob;

import net.minestom.server.coordinate.Pos;
import net.minestom.server.entity.EntityCreature;
import net.minestom.server.entity.EquipmentSlot;
import net.minestom.server.entity.LivingEntity;
import net.minestom.server.entity.attribute.Attribute;
import net.minestom.server.entity.ai.EntityAI;
import net.minestom.server.entity.ai.EntityAIGroup;
import net.minestom.server.instance.Instance;
import net.minestom.server.item.ItemStack;
import org.example.mmo.item.GameItem;
import org.example.mmo.item.ItemRegistry;
import org.example.mmo.item.datas.StatType;
import org.example.mmo.combat.ui.MobHealthBarService;
import org.example.mmo.combat.util.StatUtils;
import org.example.mmo.mob.ai.pathfinding.CrowdAwareGroundNodeFollower;
import org.example.mmo.mob.ai.pathfinding.FirePermissiveGroundNodeGenerator;
import org.example.mmo.mob.behaviour.MobBehaviour;
import org.example.mmo.mob.behaviour.MobBehaviourFactory;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Handles mob instantiation, equipment application and lifecycle bookkeeping.
 */
public final class MobSpawnService {

    private static final Logger LOGGER = LoggerFactory.getLogger(MobSpawnService.class);
    private final Map<UUID, MobInstance> activeMobs = new ConcurrentHashMap<>();

    public MobInstance spawn(MobArchetype archetype, Instance instance, Pos position) {
        LivingEntity entity = archetype.entityFactory().create();
        ensureChunkLoaded(instance, position);
        entity.setInstance(instance, position);
        entity.setTag(MobMetadataKeys.ARCHETYPE_ID, archetype.id());

        applyEquipment(archetype, entity);
        applyStats(archetype, entity);
        applyCustomName(archetype, entity);
        applyAi(archetype, entity);

        List<MobBehaviour> behaviours = instantiateBehaviours(archetype, entity);
        MobInstance mobInstance = new MobInstance(archetype, instance, entity.getUuid(), behaviours);
        activeMobs.put(entity.getUuid(), mobInstance);

        MobAiService.track(mobInstance);
        return mobInstance;
    }

    public Optional<MobInstance> get(UUID entityUuid) {
        return Optional.ofNullable(activeMobs.get(entityUuid));
    }

    public void remove(UUID entityUuid) {
        activeMobs.remove(entityUuid);
        MobAiService.untrack(entityUuid);
    }

    private void applyStats(MobArchetype archetype, LivingEntity entity) {
        Map<StatType, Double> stats = archetype.resolvedStats();
        if (stats.isEmpty()) return;

        entity.setTag(MobMetadataKeys.MOB_STATS, new EnumMap<>(stats));

        for (Map.Entry<StatType, Double> entry : stats.entrySet()) {
            Attribute attribute = StatUtils.attributeFor(entry.getKey());
            if (attribute == null) continue;
            var instance = entity.getAttribute(attribute);
            if (instance != null) {
                instance.setBaseValue(entry.getValue());
            }
        }

        Double health = stats.get(StatType.HEALTH);
        if (health != null && health > 0) {
            entity.setHealth((float) entity.getAttributeValue(Attribute.MAX_HEALTH));
        }
    }

    private void applyEquipment(MobArchetype archetype, LivingEntity entity) {
        MobEquipment equipment = archetype.equipment();
        if (equipment.isEmpty()) {
            return;
        }
        for (Map.Entry<EquipmentSlot, String> entry : equipment.equipment().entrySet()) {
            GameItem gameItem = ItemRegistry.byId(entry.getValue());
            if (gameItem == null) {
                LOGGER.warn("Unknown game item '{}' for mob '{}'", entry.getValue(), archetype.id());
                continue;
            }
            ItemStack stack = gameItem.toItemStack();
            entity.setEquipment(entry.getKey(), stack);
        }
    }

    private void applyCustomName(MobArchetype archetype, LivingEntity entity) {
        entity.setTag(MobMetadataKeys.DISPLAY_NAME, archetype.displayName());
        MobHealthBarService.attach(entity);
    }

    private void applyAi(MobArchetype archetype, LivingEntity entity) {
        if (entity instanceof EntityCreature creature) {
            creature.getNavigator().setNodeFollower(() -> new CrowdAwareGroundNodeFollower(creature));
            creature.getNavigator().setNodeGenerator(() -> new FirePermissiveGroundNodeGenerator(archetype.water()));
        }
        archetype.aiFactory().ifPresent(factory -> {
            if (!(entity instanceof EntityAI aiEntity)) {
                LOGGER.warn("Mob '{}' uses AI but entity type {} does not implement EntityAI", archetype.id(), entity.getClass().getName());
                return;
            }
            try {
                EntityAIGroup aiGroup = factory.build(entity);
                if (aiGroup != null) {
                    aiEntity.addAIGroup(aiGroup);
                }
            } catch (Exception exception) {
                LOGGER.error("Failed to configure AI for mob {}", archetype.id(), exception);
            }
        });
    }

    private void ensureChunkLoaded(Instance instance, Pos position) {
        int chunkX = chunkCoordinate(position.x());
        int chunkZ = chunkCoordinate(position.z());
        instance.loadChunk(chunkX, chunkZ).join();
        instance.loadChunk(chunkX + 1, chunkZ).join();
        instance.loadChunk(chunkX - 1, chunkZ).join();
        instance.loadChunk(chunkX, chunkZ + 1).join();
        instance.loadChunk(chunkX, chunkZ - 1).join();
        instance.loadChunk(chunkX + 1, chunkZ + 1).join();
        instance.loadChunk(chunkX - 1, chunkZ - 1).join();
        instance.loadChunk(chunkX + 1, chunkZ - 1).join();
        instance.loadChunk(chunkX - 1, chunkZ + 1).join();
    }

    private int chunkCoordinate(double coordinate) {
        int block = (int) Math.floor(coordinate);
        return block >> 4;
    }

    private List<MobBehaviour> instantiateBehaviours(MobArchetype archetype, LivingEntity entity) {
        List<MobBehaviour> behaviours = new ArrayList<>();
        for (MobBehaviourFactory factory : archetype.behaviourFactories()) {
            try {
                behaviours.add(factory.create(archetype, entity));
            } catch (Exception e) {
                LOGGER.error("Failed to instantiate behaviour for mob {}", archetype.id(), e);
            }
        }
        return behaviours;
    }
}
