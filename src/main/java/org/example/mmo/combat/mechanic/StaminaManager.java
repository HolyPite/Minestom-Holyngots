package org.example.mmo.combat.mechanic;

import net.minestom.server.entity.Player;
import net.minestom.server.event.Event;
import net.minestom.server.event.EventNode;
import net.minestom.server.event.player.PlayerDisconnectEvent;
import net.minestom.server.event.player.PlayerTickEvent;
import org.example.mmo.combat.util.StatUtils;
import org.example.mmo.item.datas.StatType;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public class StaminaManager {

    private static final Map<UUID, Double> currentStamina = new ConcurrentHashMap<>();
    private static final double BASE_STAMINA = 100.0;
    private static final double BASE_REGEN = 5.0; // Per second

    public static void init(EventNode<Event> node) {
        node.addListener(PlayerTickEvent.class, event -> {
            Player player = event.getPlayer();
            if (player.getInstance() == null) return;

            // Regen logic (run every tick, but scale regen)
            regenerate(player);
            updateBar(player);
        });

        node.addListener(PlayerDisconnectEvent.class, event -> {
            UUID uuid = event.getPlayer().getUuid();
            currentStamina.remove(uuid);
        });
    }

    private static void regenerate(Player player) {
        double max = getMaxStamina(player);
        double current = currentStamina.getOrDefault(player.getUuid(), max);

        if (current >= max) return;

        double regenRate = StatUtils.getTotal(player, StatType.STAMINA_REGEN) + BASE_REGEN;
        // Rate is per second, so per tick is / 20
        double gain = regenRate / 20.0;
        
        current = Math.min(max, current + gain);
        currentStamina.put(player.getUuid(), current);
    }

    public static boolean consume(Player player, double amount) {
        double current = currentStamina.getOrDefault(player.getUuid(), getMaxStamina(player));
        if (current >= amount) {
            currentStamina.put(player.getUuid(), current - amount);
            return true;
        }
        return false;
    }

    public static double getMaxStamina(Player player) {
        return BASE_STAMINA + StatUtils.getTotal(player, StatType.STAMINA);
    }

    private static void updateBar(Player player) {
        double max = getMaxStamina(player);
        double current = currentStamina.getOrDefault(player.getUuid(), max);

        // Update XP Bar
        // setExp takes a float between 0.0 and 1.0
        player.setExp((float) Math.max(0, Math.min(1, current / max)));
        
        // Optional: Use the level number to show the exact stamina amount
        player.setLevel((int) current);
    }
}