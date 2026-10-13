package org.example.mmo.mob.bestiary;

import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.minestom.server.coordinate.Pos;
import net.minestom.server.entity.Player;
import net.minestom.server.entity.attribute.Attribute;
import net.minestom.server.entity.attribute.AttributeModifier;
import net.minestom.server.entity.attribute.AttributeOperation;
import net.minestom.server.event.Event;
import net.minestom.server.event.EventNode;
import net.minestom.server.event.player.PlayerDisconnectEvent;
import net.minestom.server.event.player.PlayerTickEvent;
import net.minestom.server.network.packet.server.play.ParticlePacket;
import net.minestom.server.particle.Particle;
import org.example.mmo.combat.mechanic.DodgeService;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Grégane grab: each landed hit adds a stacking slow on the player; any dodge clears it.
 * Values: {@code BestiaryTuning.gregane}.
 */
public final class GrabService {

    private static final Key SLOW = Key.key("holyngots", "gregane_grab");

    private record Grab(int stacks, long untilMs) {}

    private static final Map<UUID, Grab> GRABS = new ConcurrentHashMap<>();

    private GrabService() {}

    public static void init(EventNode<Event> node) {
        node.addListener(PlayerTickEvent.class, e -> {
            Grab g = GRABS.get(e.getPlayer().getUuid());
            if (g != null && System.currentTimeMillis() >= g.untilMs()) clear(e.getPlayer(), false);
        });
        node.addListener(PlayerDisconnectEvent.class, e -> GRABS.remove(e.getPlayer().getUuid()));
        DodgeService.addDodgeListener(player -> clear(player, true));
    }

    public static void grab(Player player) {
        BestiaryTuning.Gregane t = BestiaryTuning.get().gregane;
        Grab old = GRABS.get(player.getUuid());
        int stacks = Math.min(t.grabMaxStacks, (old == null ? 0 : old.stacks()) + 1);
        GRABS.put(player.getUuid(), new Grab(stacks, System.currentTimeMillis() + t.grabDurationMs));
        var speed = player.getAttribute(Attribute.MOVEMENT_SPEED);
        speed.removeModifier(SLOW);
        speed.addModifier(new AttributeModifier(SLOW, -t.grabSlowPerStack * stacks, AttributeOperation.ADD_MULTIPLIED_TOTAL));
        if (old == null) {
            player.sendActionBar(Component.text("Agrippé ! Esquive pour te dégager", NamedTextColor.RED));
        }
    }

    private static void clear(Player player, boolean byDodge) {
        Grab g = GRABS.remove(player.getUuid());
        if (g == null) return;
        player.getAttribute(Attribute.MOVEMENT_SPEED).removeModifier(SLOW);
        if (byDodge && player.getInstance() != null) {
            Pos p = player.getPosition();
            player.getInstance().sendGroupedPacket(new ParticlePacket(Particle.ITEM_SLIME,
                    p.x(), p.y() + 0.8, p.z(), 0.4f, 0.4f, 0.4f, 0.05f, 12));
            player.sendActionBar(Component.text("Dégagé !", NamedTextColor.GREEN));
        }
    }
}
