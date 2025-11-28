package org.example.mmo.combat.mechanic;

import net.minestom.server.entity.LivingEntity;
import org.example.mmo.combat.util.StatUtils;
import org.example.mmo.item.GameItem;
import org.example.mmo.item.ItemUtils;
import org.example.mmo.item.datas.StatType;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public class AttackSpeedManager {
    private static final Map<UUID, Long> LAST_ATTACK_TIMES = new ConcurrentHashMap<>();

    public static void markAttack(LivingEntity attacker) {
        LAST_ATTACK_TIMES.put(attacker.getUuid(), System.currentTimeMillis());
    }

    /**
     * Gets the attack cooldown in milliseconds for a given entity.
     * @param attacker The entity.
     * @return The cooldown time in milliseconds.
     */
    public static double getAttackCooldown(LivingEntity attacker) {
        double speed = StatUtils.getTotal(attacker, StatType.ATTACK_SPEED) / 100.0;
        
        double baseCooldown = 1000.0;
        GameItem item = ItemUtils.resolve(attacker.getItemInMainHand());
        if (item != null) {
            baseCooldown = item.baseAttackCooldown();
        }
        
        // Formula: Base / (1 + Speed%)
        // If speed is -50% (0.5 multiplier), cooldown doubles.
        // If speed is +100% (2.0 multiplier), cooldown halves.
        double multiplier = Math.max(0.1, 1.0 + speed); // Prevent division by zero or negative
        
        return baseCooldown / multiplier;
    }

    public static void syncAttackSpeedAttribute(LivingEntity attacker) {
        double cooldownMs = getAttackCooldown(attacker);
        // Attack Speed (attacks per second) = 1000 / Cooldown(ms)
        double attackSpeed = 1000.0 / cooldownMs;
        
        // Update Minestom Attribute to sync visual cooldown bar
        var instance = attacker.getAttribute(net.minestom.server.entity.attribute.Attribute.ATTACK_SPEED);
        if (instance != null) {
            instance.setBaseValue(attackSpeed);
        }
    }

    public static double getCharge(LivingEntity attacker) {
        Long lastAttack = LAST_ATTACK_TIMES.get(attacker.getUuid());
        if (lastAttack == null) return 1.0; // full charge on first attack

        double cd = getAttackCooldown(attacker);
        long timeSince = System.currentTimeMillis() - lastAttack;
        return Math.min(1.5, timeSince / cd);
    }
}
