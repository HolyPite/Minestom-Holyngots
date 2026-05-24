package org.example.mmo.combat.util;

import net.minestom.server.entity.EquipmentSlot;
import net.minestom.server.entity.LivingEntity;
import net.minestom.server.entity.attribute.Attribute;
import net.minestom.server.item.ItemStack;
import org.example.mmo.item.GameItem;
import org.example.mmo.item.ItemUtils;
import org.example.mmo.item.datas.StatType;
import org.example.mmo.gem.GemTags;
import org.example.mmo.mob.MobMetadataKeys;

import java.util.Map;

/**
 * Utility class for calculating cumulative stats from entities and items.
 */
public final class StatUtils {

    private static final Map<StatType, Attribute> ATTR_MAP = Map.of(
            StatType.ATTACK, Attribute.ATTACK_DAMAGE,
            StatType.ARMOR , Attribute.ARMOR,
            StatType.HEALTH, Attribute.MAX_HEALTH,
            StatType.KNOCKBACK_RES, Attribute.KNOCKBACK_RESISTANCE,
            StatType.KNOCKBACK, Attribute.ATTACK_KNOCKBACK
    );

    private StatUtils() {}

    /**
     * Gets the total value of a specific stat for an entity by summing it up
     * from its base attributes and all its equipment.
     */
    public static int getTotal(LivingEntity ent, StatType type) {
        int sum = 0;
        sum += fromAttribute(ent, type);
        sum += fromMobStats(ent, type);
        sum += fromGemStats(ent, type);
        if (type != StatType.HEALTH) {
            sum += fromStack(ent.getItemInMainHand(), type);
            sum += fromStack(ent.getItemInOffHand(),  type);
            for (EquipmentSlot slot : EquipmentSlot.armors())
                sum += fromStack(ent.getEquipment(slot), type);
        }

        if (type.kind == StatType.ValueKind.PERCENT && sum < -99) sum =-99;
        if (type.kind == StatType.ValueKind.PROBA && sum < 0) sum = 0;

        if (type == StatType.MAX_STABILITY) {
            if (sum == 0) return 100;
            if (sum < 0) return 0;
        }

        return sum;
    }

    /**
     * Returns the Minestom attribute backing a given stat type, when applicable.
     * Used by mob spawning to write archetype stats into the entity's attributes.
     */
    public static Attribute attributeFor(StatType type) {
        return ATTR_MAP.get(type);
    }

    private static int fromStack(ItemStack stack, StatType type) {
        GameItem gi = ItemUtils.resolve(stack);
        return gi == null ? 0 : gi.stats.getOrDefault(type, 0);
    }

    private static int fromAttribute(LivingEntity ent, StatType type) {
        var attr = ATTR_MAP.get(type);
        var inst = attr == null ? null : ent.getAttribute(attr);
        return inst == null ? 0 : (int) Math.round(inst.getValue());
    }

    private static int fromMobStats(LivingEntity ent, StatType type) {
        if (ATTR_MAP.containsKey(type)) return 0;
        Map<StatType, Double> stats = ent.getTag(MobMetadataKeys.MOB_STATS);
        if (stats == null) return 0;
        Double value = stats.get(type);
        return value == null ? 0 : (int) Math.round(value);
    }

    /**
     * Non-attribute gem stats (crit, lifesteal, resistances, …). Attribute-backed gem stats are
     * baked into the entity's attributes by GemLoadoutService, so they are skipped here to avoid
     * double counting.
     */
    private static int fromGemStats(LivingEntity ent, StatType type) {
        if (ATTR_MAP.containsKey(type)) return 0;
        Map<StatType, Double> stats = ent.getTag(GemTags.GEM_STATS);
        if (stats == null) return 0;
        Double value = stats.get(type);
        return value == null ? 0 : (int) Math.round(value);
    }
}
