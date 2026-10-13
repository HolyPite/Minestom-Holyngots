package org.example.mmo.combat.mechanic;

import net.minestom.server.entity.Player;
import net.minestom.server.event.Event;
import net.minestom.server.event.EventNode;
import net.minestom.server.event.player.PlayerDisconnectEvent;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * One-shot bonus on the player's next melee swing (armed by the Contre-Taille Circle after a perfect
 * dodge). Consumed by {@code CombatListener} once per swing and applied to every victim of that swing.
 */
public final class RiposteBuff {

    public record Bonus(double damageMultiplier, double stabilityDamage) {}

    private record Armed(Bonus bonus, long untilMs) {}

    private static final Map<UUID, Armed> ARMED = new ConcurrentHashMap<>();

    private RiposteBuff() {}

    public static void init(EventNode<Event> node) {
        node.addListener(PlayerDisconnectEvent.class, e -> ARMED.remove(e.getPlayer().getUuid()));
    }

    public static void arm(Player player, Bonus bonus, long durationMs) {
        ARMED.put(player.getUuid(), new Armed(bonus, System.currentTimeMillis() + durationMs));
    }

    /** The armed bonus if still valid (removing it), else {@code null}. */
    public static Bonus consume(Player player) {
        Armed armed = ARMED.remove(player.getUuid());
        if (armed == null || System.currentTimeMillis() > armed.untilMs()) return null;
        return armed.bonus();
    }
}
