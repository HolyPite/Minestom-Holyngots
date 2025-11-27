package org.example.mmo.combat.mechanic;

import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.minestom.server.MinecraftServer;
import net.minestom.server.entity.Player;
import net.minestom.server.event.Event;
import net.minestom.server.event.EventNode;
import net.minestom.server.event.player.PlayerDisconnectEvent;
import net.minestom.server.event.player.PlayerTickEvent;
import net.minestom.server.timer.TaskSchedule;
import org.example.mmo.combat.util.StatUtils;
import org.example.mmo.item.datas.StatType;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public class StaminaManager {

    private static final Map<UUID, Double> currentStamina = new ConcurrentHashMap<>();
    private static final Map<UUID, BossBar> staminaBars = new ConcurrentHashMap<>();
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
            BossBar bar = staminaBars.remove(uuid);
            if (bar != null) event.getPlayer().hideBossBar(bar);
        });
    }

    private static void regenerate(Player player) {
        double max = getMaxStamina(player);
        double current = currentStamina.getOrDefault(player.getUuid(), max);

        if (current >= max) return;

        double regenRate = StatUtils.getTotal(player, StatType.STAMINA_REGEN) + BASE_REGEN;
        // Rate is per second, so per tick is / 20
        double gain = regenRate / 20.0;
        
        // Pause regen if recently consumed? (Classic Soulslike mechanic)
        // For now, simple linear regen
        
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

        BossBar bar = staminaBars.computeIfAbsent(player.getUuid(), uuid -> {
            BossBar b = BossBar.bossBar(Component.text("Endurance"), 1f, BossBar.Color.GREEN, BossBar.Overlay.PROGRESS);
            player.showBossBar(b);
            return b;
        });

        bar.progress((float) Math.max(0, Math.min(1, current / max)));
        
        // Hide bar if full? Or keep it visible? 
        // Let's keep it visible for now for testing feedback
        if (current >= max) {
             // optional fade out logic
        }
    }
}
