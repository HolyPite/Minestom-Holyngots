package org.example.mmo.combat.mechanic;

import net.minestom.server.entity.LivingEntity;
import net.minestom.server.entity.Player;
import net.minestom.server.event.Event;
import net.minestom.server.event.EventNode;
import net.minestom.server.event.entity.EntityDamageEvent;
import net.minestom.server.event.player.PlayerDisconnectEvent;
import org.example.mmo.combat.CombatTuning;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Predicate;

/**
 * Who may not be hit right now (players only):
 * <ul>
 *   <li><b>after a hit</b> — a blow from a creature opens a short window ({@code combat/coups.json5 → immunityMs})
 *   during which no other creature's blow lands, knockback included: five Grégane no longer juggle a player.
 *   Damage over time (acid, fire, clouds) neither opens nor respects it;</li>
 *   <li><b>always</b> — the {@link #addImmunity} predicates (god mode).</li>
 * </ul>
 * Attacks ask {@link #immune} before striking and call {@link #hit} once they landed. The damage listener registered
 * here runs before every other one (it is registered first): it cancels anything aimed at an immune player, so
 * no later listener (the death sequence) ever sees it.
 */
public final class HitImmunity {

    private static final Map<UUID, Long> UNTIL = new ConcurrentHashMap<>();
    private static final List<Predicate<Player>> ALWAYS = new CopyOnWriteArrayList<>();

    private HitImmunity() {}

    /** Register before any other {@link EntityDamageEvent} listener. */
    public static void init(EventNode<Event> gameNode) {
        gameNode.addListener(EntityDamageEvent.class, e -> {
            if (!(e.getEntity() instanceof Player player)) return;
            if (always(player)) {
                e.setCancelled(true);
                return;
            }
            // A creature's blow that did not go through immune() (a missed call site) still respects the window.
            var attacker = e.getDamage().getAttacker();
            if (attacker instanceof LivingEntity && !(attacker instanceof Player) && inWindow(player)) e.setCancelled(true);
        });
        gameNode.addListener(PlayerDisconnectEvent.class, e -> UNTIL.remove(e.getPlayer().getUuid()));
    }

    /** Always immune while {@code rule} holds (god mode). */
    public static void addImmunity(Predicate<Player> rule) {
        ALWAYS.add(rule);
    }

    /** True when a creature's blow must not land on {@code victim} now. */
    public static boolean immune(LivingEntity victim) {
        return victim instanceof Player p && (always(p) || inWindow(p));
    }

    /** A creature's blow landed on {@code victim}: opens its window. */
    public static void hit(LivingEntity victim) {
        if (!(victim instanceof Player p)) return;
        long ms = Math.max(0, CombatTuning.get().hits.immunityMs);
        if (ms > 0) UNTIL.put(p.getUuid(), System.currentTimeMillis() + ms);
    }

    private static boolean inWindow(Player p) {
        Long until = UNTIL.get(p.getUuid());
        return until != null && System.currentTimeMillis() < until;
    }

    private static boolean always(Player p) {
        for (Predicate<Player> rule : ALWAYS) if (rule.test(p)) return true;
        return false;
    }
}
