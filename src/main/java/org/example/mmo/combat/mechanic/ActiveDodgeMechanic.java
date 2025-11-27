package org.example.mmo.combat.mechanic;

import net.minestom.server.coordinate.Vec;
import net.minestom.server.entity.Player;
import net.minestom.server.event.Event;
import net.minestom.server.event.EventNode;
import net.minestom.server.event.player.PlayerStartSneakingEvent;
import net.minestom.server.sound.Sound;
import net.minestom.server.timer.TaskSchedule;
import org.example.mmo.combat.util.StatUtils;
import org.example.mmo.item.datas.StatType;
import org.example.utils.TKit;

import java.time.Duration;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public class ActiveDodgeMechanic {

    private static final double DODGE_COST = 25.0;
    private static final double DODGE_VELOCITY = 1.2; // Strength of the dash
    private static final long COOLDOWN_MS = 800;
    private static final Map<UUID, Long> lastDodge = new ConcurrentHashMap<>();

    public static void init(EventNode<Event> node) {
        node.addListener(PlayerStartSneakingEvent.class, event -> {
            Player player = event.getPlayer();
            
            // 1. Check Cooldown
            long now = System.currentTimeMillis();
            if (now - lastDodge.getOrDefault(player.getUuid(), 0L) < COOLDOWN_MS) {
                return;
            }

            // 2. Check Movement (Must be moving to dash)
            Vec velocity = player.getVelocity();
            // Getting velocity from player is tricky in Minestom as it reflects server-side velocity.
            // Instead, we check input if possible, or infer intention.
            // For simplicity, let's assume if they are on ground and sneak, they want to backstep or dash.
            // Actually, let's dash in the direction they are looking if they are moving, 
            // or backwards if they are stationary?
            
            // Better approach: Dash in look direction
            Vec direction = player.getPosition().direction().normalize().mul(DODGE_VELOCITY).withY(0.2);
            
            // 3. Check Stamina
            if (!StaminaManager.consume(player, DODGE_COST)) {
                // Feedback: Not enough stamina (sound or particle)
                return;
            }

            // 4. Execute Dash
            player.setVelocity(direction);
            lastDodge.put(player.getUuid(), now);
            
            // Visuals
            player.playSound(Sound.sound(net.kyori.adventure.key.Key.key("entity.bat.takeoff"), Sound.Source.PLAYER, 1f, 1.5f));
            
            // 5. I-Frames (Invulnerability)
            // Base: 8 ticks (0.4s). Bonus: +1 tick per 5 Dodge points (approx 0.01s per point)
            double dodgeStat = StatUtils.getTotal(player, StatType.DODGE);
            int baseTicks = 8;
            int bonusTicks = (int) (dodgeStat / 5.0); 
            int totalTicks = Math.min(20, baseTicks + bonusTicks); // Cap at 1 second invulnerability max

            player.setInvulnerable(true);
            player.scheduler().buildTask(() -> player.setInvulnerable(false))
                    .delay(TaskSchedule.tick(totalTicks)) 
                    .schedule();
        });
    }
}
