package org.example.mmo.combat.mechanic;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.minestom.server.entity.LivingEntity;
import net.minestom.server.entity.Player;
import net.minestom.server.entity.attribute.Attribute;
import net.minestom.server.entity.attribute.AttributeModifier;
import net.minestom.server.entity.attribute.AttributeOperation;
import net.minestom.server.event.Event;
import net.minestom.server.event.EventNode;
import net.minestom.server.event.entity.EntityTickEvent;
import org.example.mmo.combat.util.StatUtils;
import org.example.mmo.item.datas.StatType;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public class StabilityManager {

    private static final long REGEN_DELAY_MS = 3000; // 3 seconds before regen starts
    private static final double REGEN_RATE_PER_TICK = 2.0; // Points per tick
    private static final int STUN_DURATION_TICKS = 40; // 2 seconds
    
    private static final AttributeModifier STUN_MODIFIER = new AttributeModifier("stun_slow", -1.0, AttributeOperation.ADD_MULTIPLIED_TOTAL);

    private static final Map<UUID, StabilityState> STATES = new ConcurrentHashMap<>();

    public static void init(EventNode<Event> node) {
        node.addListener(EntityTickEvent.class, event -> {
            if (!(event.getEntity() instanceof LivingEntity living)) return;
            tick(living);
        });
    }

    public static void applyStabilityDamage(LivingEntity victim, double amount) {
        if (amount <= 0) return;

        double maxStability = StatUtils.getTotal(victim, StatType.MAX_STABILITY);
        if (maxStability <= 0) return; // Entity has no stability system (or immune)

        StabilityState state = STATES.computeIfAbsent(victim.getUuid(), k -> new StabilityState());
        
        if (state.stunned) return; // Already stunned, don't add more

        state.current += amount;
        state.lastHitTime = System.currentTimeMillis();

        // Debug Feedback
        if (victim instanceof Player p) {
            // p.sendActionBar(Component.text("Stabilité: " + (int)state.current + " / " + (int)maxStability, NamedTextColor.YELLOW));
        }

        if (state.current >= maxStability) {
            triggerStun(victim, state);
        }
    }
    
    public static boolean isStunned(LivingEntity entity) {
        StabilityState state = STATES.get(entity.getUuid());
        return state != null && state.stunned;
    }

    private static void triggerStun(LivingEntity victim, StabilityState state) {
        state.stunned = true;
        state.current = 0;
        state.stunEndTime = System.currentTimeMillis() + (STUN_DURATION_TICKS * 50L);

        // Apply Movement Block
        victim.getAttribute(Attribute.MOVEMENT_SPEED).addModifier(STUN_MODIFIER);
        
        // Visual feedback
        if (victim instanceof Player p) {
            p.sendTitlePart(net.kyori.adventure.title.TitlePart.TITLE, Component.text("ETOURDI !", NamedTextColor.RED));
            p.playSound(net.kyori.adventure.sound.Sound.sound(net.kyori.adventure.key.Key.key("entity.zombie.break_wooden_door"), net.kyori.adventure.sound.Sound.Source.PLAYER, 1f, 0.5f));
        } else {
            // Mob sound
        }
        
        // Mob AI interruption is handled in TelegraphedAttackGoal
    }

    private static void tick(LivingEntity entity) {
        StabilityState state = STATES.get(entity.getUuid());
        if (state == null) return;

        long now = System.currentTimeMillis();

        if (state.stunned) {
            if (now >= state.stunEndTime) {
                state.stunned = false;
                entity.getAttribute(Attribute.MOVEMENT_SPEED).removeModifier(STUN_MODIFIER);
            }
            return;
        }

        if (state.current > 0 && now - state.lastHitTime > REGEN_DELAY_MS) {
            state.current = Math.max(0, state.current - REGEN_RATE_PER_TICK);
        }
        
        // Clean up memory if full regen and inactive
        if (state.current == 0 && !state.stunned && now - state.lastHitTime > 10000) {
            STATES.remove(entity.getUuid());
        }
    }

    private static class StabilityState {
        double current = 0;
        long lastHitTime = 0;
        boolean stunned = false;
        long stunEndTime = 0;
    }
}
