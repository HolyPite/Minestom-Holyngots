package org.example.mmo.combat.mechanic;

import net.kyori.adventure.key.Key;
import net.minestom.server.entity.EquipmentSlot;
import net.minestom.server.entity.LivingEntity;
import net.minestom.server.entity.attribute.Attribute;
import net.minestom.server.entity.attribute.AttributeInstance;
import net.minestom.server.entity.attribute.AttributeModifier;
import net.minestom.server.entity.attribute.AttributeOperation;
import net.minestom.server.event.Event;
import net.minestom.server.event.EventNode;
import net.minestom.server.event.item.EntityEquipEvent;
import net.minestom.server.item.ItemStack;
import org.example.mmo.item.GameItem;
import org.example.mmo.item.ItemUtils;
import org.example.mmo.item.datas.StatType;

/**
 * Bakes the HEALTH stat of every equipped item into the entity's MAX_HEALTH
 * attribute via a single replaceable AttributeModifier. Applies to both players
 * (inventory clicks fire EntityEquipEvent through PlayerInventory) and mobs.
 */
public final class EquipmentStatsService {

    private static final Key HEALTH_MOD_KEY = Key.key("holyngots", "equipment_health");

    private EquipmentStatsService() {}

    public static void init(EventNode<Event> node) {
        node.addListener(EntityEquipEvent.class, EquipmentStatsService::onEquip);
    }

    private static void onEquip(EntityEquipEvent event) {
        if (!(event.getEntity() instanceof LivingEntity living)) return;
        int bonus = computeHealthBonus(living, event.getSlot(), event.getEquippedItem());
        applyHealthModifier(living, bonus);
    }

    /** Recompute from the current equipment state — useful when no event fires. */
    public static void refresh(LivingEntity living) {
        applyHealthModifier(living, computeHealthBonus(living, null, ItemStack.AIR));
    }

    private static int computeHealthBonus(LivingEntity entity, EquipmentSlot overrideSlot, ItemStack overrideStack) {
        int sum = 0;
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            ItemStack stack = (slot == overrideSlot) ? overrideStack : entity.getEquipment(slot);
            GameItem gi = ItemUtils.resolve(stack);
            if (gi != null) sum += gi.stats.getOrDefault(StatType.HEALTH, 0);
        }
        return sum;
    }

    private static void applyHealthModifier(LivingEntity living, int bonus) {
        AttributeInstance instance = living.getAttribute(Attribute.MAX_HEALTH);
        if (instance == null) return;
        instance.removeModifier(HEALTH_MOD_KEY);
        if (bonus != 0) {
            instance.addModifier(new AttributeModifier(HEALTH_MOD_KEY, bonus, AttributeOperation.ADD_VALUE));
        }
        float max = (float) instance.getValue();
        if (living.getHealth() > max) living.setHealth(max);
    }
}
