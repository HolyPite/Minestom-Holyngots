package org.example.mmo.combat.mechanic;

import net.minestom.server.coordinate.Vec;
import net.minestom.server.entity.Player;
import net.minestom.server.event.Event;
import net.minestom.server.event.EventNode;
import net.minestom.server.event.player.PlayerStartSneakingEvent;
import net.kyori.adventure.sound.Sound;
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

            // 2. Calculate Direction (Movement based)
            Vec velocity = player.getVelocity();
            Vec direction;
            
            // Flatten velocity to horizontal plane
            Vec horizontalVel = velocity.withY(0);
            
            if (horizontalVel.lengthSquared() > 0.005) {
                // Dash in movement direction
                direction = horizontalVel.normalize();
            } else {
                // Fallback: Dash forward (look direction)
                direction = player.getPosition().direction().withY(0).normalize();
            }
            
            // Calculate Strength based on Agility/Dodge
            double dodgeStat = StatUtils.getTotal(player, StatType.DODGE);
            double strength = 0.8 + (dodgeStat / 200.0); // 20 Dodge => +0.1 strength
            
            // Apply jump component
            Vec dashVec = direction.add(direction.normalize().mul(strength)).add(0,1,0) ;

            // 3. Check Stamina
            if (!StaminaManager.consume(player, DODGE_COST)) {
                // Feedback: Not enough stamina
                player.playSound(Sound.sound(net.kyori.adventure.key.Key.key("ui.button.click"), Sound.Source.MASTER, 1f, 0.5f));
                player.sendActionBar(net.kyori.adventure.text.Component.text("Not enough Stamina!", net.kyori.adventure.text.format.NamedTextColor.RED));
                return;
            }

            // 4. Execute Dash
            player.setVelocity(dashVec);
            lastDodge.put(player.getUuid(), now);
            
            // Visuals
            player.playSound(Sound.sound(net.kyori.adventure.key.Key.key("entity.bat.takeoff"), Sound.Source.PLAYER, 1f, 1.5f));
            player.getInstance().sendGroupedPacket(new net.minestom.server.network.packet.server.play.ParticlePacket(
                    net.minestom.server.particle.Particle.POOF,
                    player.getPosition().x(), player.getPosition().y(), player.getPosition().z(),
                    0.2f, 0.1f, 0.2f,
                    0.05f, 5
            ));
            
            // 5. I-Frames (Invulnerability)
            // Base: 8 ticks (0.4s). Bonus: +1 tick per 5 Dodge points (approx 0.01s per point)
            // dodgeStat is already calculated above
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
