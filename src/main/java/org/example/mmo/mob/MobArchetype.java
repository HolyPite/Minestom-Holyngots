package org.example.mmo.mob;

import net.kyori.adventure.text.Component;
import net.minestom.server.entity.Entity;
import net.minestom.server.entity.EntityCreature;
import net.minestom.server.entity.EntityType;
import net.minestom.server.entity.EquipmentSlot;
import net.minestom.server.entity.LivingEntity;
import net.minestom.server.entity.attribute.Attribute;
import net.minestom.server.entity.damage.Damage;
import org.example.mmo.combat.mechanic.damage.DamageElement;
import org.example.mmo.combat.mechanic.damage.DamageType;
import org.example.mmo.combat.util.HealthUtils;
import org.example.mmo.item.datas.StatType;
import org.example.mmo.item.skill.Power;
import org.example.mmo.item.skill.PowerRegistry;
import org.example.mmo.item.skill.SkillDefinition;
import org.example.mmo.item.skill.SkillInstance;
import org.example.mmo.mob.behaviour.MobBehaviour;
import org.example.mmo.mob.behaviour.MobBehaviourFactory;
import org.example.mmo.mob.behaviour.MobSkillBehaviour;
import org.example.mmo.mob.loot.MobLootTable;
import org.example.mmo.mob.loot.MobQuestLootTable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.DoubleSupplier;
import java.util.function.Function;
import java.util.function.Supplier;

/**
 * Immutable definition of a mob archetype (stats, equipment, behaviours, loot).
 */
public final class MobArchetype {

    private static final Logger LOGGER = LoggerFactory.getLogger(MobArchetype.class);

    private final String id;
    private final String name;
    private final Component displayName;
    private final EntityType entityType;
    private final Map<StatType, Double> stats;
    private final MobEquipment equipment;
    private final MobLootTable lootTable;
    private final MobQuestLootTable questLootTable;
    private final Set<MobTag> tags;
    private final List<MobBehaviourFactory> behaviourFactories;
    private final MobAiFactory aiFactory;
    private final MobEntityFactory entityFactory;
    private final double lootContributionThreshold;
    private final Supplier<Map<StatType, Double>> statsSupplier;
    private final DamageType meleeDamageType;
    private final DamageElement meleeElement;
    private final BiConsumer<LivingEntity, LivingEntity> onMeleeHit;
    private final WaterMovement water;

    private MobArchetype(Builder builder) {
        this.id = builder.id;
        this.name = builder.name;
        this.displayName = builder.displayName != null ? builder.displayName : Component.text(builder.name);
        this.entityType = builder.entityType;
        this.stats = Collections.unmodifiableMap(new EnumMap<>(builder.stats));
        this.equipment = builder.equipment != null ? builder.equipment : MobEquipment.EMPTY;
        this.lootTable = builder.lootTable != null ? builder.lootTable : MobLootTable.EMPTY;
        this.questLootTable = builder.questLootTable != null ? builder.questLootTable : MobQuestLootTable.EMPTY;
        this.tags = Set.copyOf(builder.tags);
        this.behaviourFactories = List.copyOf(builder.behaviourFactories);
        this.aiFactory = builder.aiFactory;
        this.entityFactory = builder.entityFactory;
        this.lootContributionThreshold = clampThreshold(builder.lootContributionThreshold);
        this.statsSupplier = builder.statsSupplier;
        this.meleeDamageType = builder.meleeDamageType;
        this.meleeElement = builder.meleeElement;
        this.onMeleeHit = builder.onMeleeHit;
        this.water = builder.water;
    }

    public String id() {
        return id;
    }

    public String name() {
        return name;
    }

    public Component displayName() {
        return displayName;
    }

    public EntityType entityType() {
        return entityType;
    }

    public Map<StatType, Double> stats() {
        return stats;
    }

    /** Stats to apply at spawn: the static map, overridden by the tuned supplier (config) when set. */
    public Map<StatType, Double> resolvedStats() {
        if (statsSupplier == null) return stats;
        Map<StatType, Double> merged = new EnumMap<>(StatType.class);
        merged.putAll(stats);
        merged.putAll(statsSupplier.get());
        return merged;
    }

    /** Damage type of this mob's basic melee hits (default PHYSICAL). */
    public DamageType meleeDamageType() {
        return meleeDamageType;
    }

    public DamageElement meleeElement() {
        return meleeElement;
    }

    /** What the mob does in water (default {@link WaterMovement#FLOTTE}). */
    public WaterMovement water() {
        return water;
    }

    /** Called after one of this mob's basic melee hits lands: (attacker, victim). */
    public Optional<BiConsumer<LivingEntity, LivingEntity>> onMeleeHit() {
        return Optional.ofNullable(onMeleeHit);
    }

    public MobEquipment equipment() {
        return equipment;
    }

    public MobLootTable lootTable() {
        return lootTable;
    }

    public MobQuestLootTable questLootTable() {
        return questLootTable;
    }

    public Set<MobTag> tags() {
        return tags;
    }

    public List<MobBehaviourFactory> behaviourFactories() {
        return behaviourFactories;
    }

    public Optional<MobAiFactory> aiFactory() {
        return Optional.ofNullable(aiFactory);
    }

    public MobEntityFactory entityFactory() {
        return entityFactory;
    }

    public double lootContributionThreshold() {
        return lootContributionThreshold;
    }

    private double clampThreshold(double value) {
        if (Double.isNaN(value) || Double.isInfinite(value)) {
            return 0.1d;
        }
        return Math.max(0d, Math.min(1d, value));
    }

    public static Builder builder(String id, String name, EntityType entityType) {
        return new Builder(id, name, entityType);
    }

    public static final class Builder {

        /**
         * Default mob movement speed (attribute units, ≈ blocks per tick).
         * <p>Minestom's global default is 0.7 (= 14 blocks/sec) which is far faster than a sprinting player.
         * 0.20 = 4 blocks/sec — slower than vanilla player sprint (~5.6 b/s) so the player can outrun
         * a casual mob.</p>
         */
        private static final double DEFAULT_MOVEMENT_SPEED = 0.20d;

        private final String id;
        private final String name;
        private final EntityType entityType;
        private final EnumMap<StatType, Double> stats = new EnumMap<>(StatType.class);
        private final EnumMap<EquipmentSlot, String> equipmentMap = new EnumMap<>(EquipmentSlot.class);
        private MobEquipment equipment;
        private MobLootTable lootTable;
        private MobQuestLootTable questLootTable;
        private final Set<MobTag> tags = EnumSet.noneOf(MobTag.class);
        private final List<MobBehaviourFactory> behaviourFactories = new ArrayList<>();
        private Component displayName;
        private MobAiFactory aiFactory;
        private MobEntityFactory entityFactory;
        private double lootContributionThreshold = 0.1d;
        private boolean movementSpeedSet;
        private Supplier<Map<StatType, Double>> statsSupplier;
        private DamageType meleeDamageType = DamageType.PHYSICAL;
        private DamageElement meleeElement = DamageElement.NEUTRAL;
        private BiConsumer<LivingEntity, LivingEntity> onMeleeHit;
        private WaterMovement water = WaterMovement.FLOTTE;

        private Builder(String id, String name, EntityType entityType) {
            this.name = Objects.requireNonNull(name, "name");
            this.id = id;
            this.entityType = entityType;
        }

        // ── Core ──────────────────────────────────────────────────────────────

        public Builder stat(StatType statType, double value) {
            stats.put(statType, value);
            return this;
        }

        public Builder stats(Map<StatType, Double> values) {
            stats.putAll(values);
            return this;
        }

        public Builder tag(MobTag tag) {
            this.tags.add(tag);
            return this;
        }

        public Builder tags(Set<MobTag> tags) {
            this.tags.addAll(tags);
            return this;
        }

        public Builder displayName(Component displayName) {
            this.displayName = displayName;
            return this;
        }

        public Builder lootContributionThreshold(double threshold) {
            this.lootContributionThreshold = threshold;
            return this;
        }

        // ── AI ────────────────────────────────────────────────────────────────

        public Builder ai(MobAiFactory aiFactory) {
            this.aiFactory = aiFactory;
            return this;
        }

        public Builder entityFactory(MobEntityFactory factory) {
            this.entityFactory = factory;
            return this;
        }

        // ── Equipment ─────────────────────────────────────────────────────────

        public Builder equip(EquipmentSlot slot, String itemId) {
            equipmentMap.put(slot, itemId);
            return this;
        }

        public Builder equipment(MobEquipment equipment) {
            this.equipment = equipment;
            equipmentMap.putAll(equipment.equipment());
            return this;
        }

        // ── Convenience attribute setters ─────────────────────────────────────

        public Builder movementSpeed(double value) {
            this.movementSpeedSet = true;
            return attribute(Attribute.MOVEMENT_SPEED, value);
        }

        /** Movement speed read at each spawn (e.g. from a config file). */
        public Builder movementSpeed(DoubleSupplier value) {
            this.movementSpeedSet = true;
            return onSpawn(entity -> {
                var inst = entity.getAttribute(Attribute.MOVEMENT_SPEED);
                if (inst != null) inst.setBaseValue(value.getAsDouble());
            });
        }

        /** Stats read at each spawn (e.g. from a config file), overriding {@link #stat}. */
        public Builder tunedStats(Supplier<Map<StatType, Double>> supplier) {
            this.statsSupplier = supplier;
            return this;
        }

        /** Damage type/element of the mob's basic melee hits (default PHYSICAL / NEUTRAL). */
        public Builder meleeDamage(DamageType type, DamageElement element) {
            this.meleeDamageType = type;
            this.meleeElement = element;
            return this;
        }

        /** What the mob does in water: {@link WaterMovement#FLOTTE} (default) or {@link WaterMovement#COULE}. */
        public Builder water(WaterMovement movement) {
            this.water = movement;
            return this;
        }

        /** Hook run after each landed basic melee hit: (this mob, victim). */
        public Builder onMeleeHit(BiConsumer<LivingEntity, LivingEntity> action) {
            this.onMeleeHit = action;
            return this;
        }

        public Builder attribute(Attribute attribute, double value) {
            return onSpawn(entity -> {
                var inst = entity.getAttribute(attribute);
                if (inst != null) inst.setBaseValue(value);
            });
        }

        // ── Skills (powers) ───────────────────────────────────────────────────

        public Builder skill(@NotNull SkillDefinition definition) {
            Power power = PowerRegistry.resolve(definition.powerId());
            if (power == null) {
                LOGGER.warn("Failed to resolve power {} for mob {}", definition.powerId(), id);
                return this;
            }
            SkillInstance instance = new SkillInstance(definition, power);
            this.behaviourFactories.add((archetype, entity) ->
                    new MobSkillBehaviour(instance, definition.triggers()));
            return this;
        }

        // ── Loot ──────────────────────────────────────────────────────────────

        public Builder loot(MobLootTable table) {
            this.lootTable = table;
            return this;
        }

        public Builder questLoot(MobQuestLootTable table) {
            this.questLootTable = table;
            return this;
        }

        // ── Lifecycle hooks ───────────────────────────────────────────────────

        public Builder onSpawn(Consumer<LivingEntity> action) {
            this.behaviourFactories.add((archetype, entity) -> new MobBehaviour() {
                @Override public void onSpawn(MobInstance instance) { action.accept(entity); }
            });
            return this;
        }

        public Builder onDamaged(BiConsumer<LivingEntity, Damage> action) {
            this.behaviourFactories.add((archetype, entity) -> new MobBehaviour() {
                @Override public void onDamaged(MobInstance instance, Damage damage) {
                    action.accept(entity, damage);
                }
            });
            return this;
        }

        public Builder onDeath(BiConsumer<LivingEntity, Entity> action) {
            this.behaviourFactories.add((archetype, entity) -> new MobBehaviour() {
                @Override public void onDeath(MobInstance instance, Entity killer) {
                    action.accept(entity, killer);
                }
            });
            return this;
        }

        /**
         * Fires {@code action} exactly once when the mob's health ratio drops at or below {@code thresholdRatio}.
         */
        public Builder onLowHealth(float thresholdRatio, Consumer<LivingEntity> action) {
            this.behaviourFactories.add((archetype, entity) -> new LowHealthHook(entity, thresholdRatio, action));
            return this;
        }

        // ── Escape hatches ────────────────────────────────────────────────────

        public Builder behaviour(Function<LivingEntity, MobBehaviour> factory) {
            this.behaviourFactories.add((archetype, entity) -> factory.apply(entity));
            return this;
        }

        public Builder behaviourFactory(@NotNull MobBehaviourFactory factory) {
            this.behaviourFactories.add(factory);
            return this;
        }

        // ── Build / register ──────────────────────────────────────────────────

        public MobArchetype build() {
            if (entityFactory == null) {
                EntityType type = this.entityType;
                this.entityFactory = () -> new EntityCreature(type);
            }
            if (!equipmentMap.isEmpty()) {
                this.equipment = new MobEquipment(equipmentMap);
            }
            if (!movementSpeedSet) {
                // Minestom defaults MOVEMENT_SPEED to 0.7 (14 b/s) — apply a sane fallback.
                attribute(Attribute.MOVEMENT_SPEED, DEFAULT_MOVEMENT_SPEED);
            }
            return new MobArchetype(this);
        }

        /** Builds the archetype and registers it in one shot. */
        public MobArchetype register() {
            MobArchetype archetype = build();
            MobRegistry.register(archetype);
            return archetype;
        }
    }

    // ── Internal hook helpers ─────────────────────────────────────────────────

    private static final class LowHealthHook implements MobBehaviour {
        private final LivingEntity entity;
        private final float thresholdRatio;
        private final Consumer<LivingEntity> action;
        private boolean fired;

        LowHealthHook(LivingEntity entity, float thresholdRatio, Consumer<LivingEntity> action) {
            this.entity = entity;
            this.thresholdRatio = thresholdRatio;
            this.action = action;
        }

        @Override
        public void onDamaged(MobInstance instance, Damage damage) {
            if (fired) return;
            float max = HealthUtils.resolveMaxHealth(entity);
            if (max <= 0f) return;
            if (entity.getHealth() / max <= thresholdRatio) {
                fired = true;
                action.accept(entity);
            }
        }
    }
}
