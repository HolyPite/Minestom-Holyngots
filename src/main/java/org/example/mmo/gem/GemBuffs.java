package org.example.mmo.gem;

import net.kyori.adventure.key.Key;
import net.minestom.server.MinecraftServer;
import net.minestom.server.entity.LivingEntity;
import net.minestom.server.entity.attribute.Attribute;
import net.minestom.server.entity.attribute.AttributeInstance;
import net.minestom.server.entity.attribute.AttributeModifier;
import net.minestom.server.entity.attribute.AttributeOperation;
import net.minestom.server.timer.TaskSchedule;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Refresh-safe temporary attribute modifiers for gem actives. We deliberately avoid vanilla potion
 * effects (the custom combat engine reads {@code StatType} via {@code StatUtils} — attribute-backed
 * stats are honoured, vanilla RESISTANCE/STRENGTH potions are not). Recasting before expiry refreshes
 * the value and pushes the removal back instead of letting an earlier task strip the buff early.
 */
public final class GemBuffs {

    private static final Map<String, Long> EXPIRY = new ConcurrentHashMap<>();

    private GemBuffs() {}

    public static void applyTemporary(LivingEntity entity, Attribute attribute, Key key,
                                      double value, AttributeOperation operation, int durationTicks) {
        AttributeInstance instance = entity.getAttribute(attribute);
        if (instance == null) return;

        instance.removeModifier(key);
        instance.addModifier(new AttributeModifier(key, value, operation));

        String token = entity.getUuid() + ":" + key.asString();
        long expiry = System.currentTimeMillis() + durationTicks * 50L;
        EXPIRY.put(token, expiry);

        MinecraftServer.getSchedulerManager().buildTask(() -> {
            Long stored = EXPIRY.get(token);
            if (stored == null || System.currentTimeMillis() < stored - 5) {
                return; // a later cast extended the buff — leave it
            }
            AttributeInstance current = entity.getAttribute(attribute);
            if (current != null) current.removeModifier(key);
            EXPIRY.remove(token);
        }).delay(TaskSchedule.tick(durationTicks)).schedule();
    }
}
