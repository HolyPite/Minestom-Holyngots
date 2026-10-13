package org.example.mmo.combat.mechanic;

import net.kyori.adventure.key.Key;
import net.kyori.adventure.sound.Sound;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.title.Title;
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
import org.example.mmo.combat.util.StatUtils;
import org.example.mmo.item.datas.StatType;

import java.time.Duration;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The Souffle — a player's vital energy (Aetheidos lore). Paid by the dodge and by Volonté-source
 * Circles; attacks and sprint are free. Shown on the XP bar (bar = ratio, level = current value).
 *
 * <p>Spending is allowed while any Souffle remains: an action costing more than what is left drops
 * the bar to zero and the player becomes {@link SouffleState#EPUISE}.</p>
 */
public final class SouffleService {

    private static final double BASE_MAX = 100.0;
    private static final double MIN_MAX = 10.0;
    private static final double BASE_REGEN = 25.0;          // per second
    private static final long REGEN_DELAY_MS = 800;
    private static final double LOW_RATIO = 0.25;

    private static final long EXHAUST_PAUSE_MS = 1_500;
    private static final double EXHAUST_REGEN_FACTOR = 0.5;
    private static final double EXHAUST_RECOVER_RATIO = 0.40;
    private static final AttributeModifier EXHAUST_SLOW = new AttributeModifier(
            Key.key("holyngots", "souffle_exhausted"), -0.20, AttributeOperation.ADD_MULTIPLIED_TOTAL);

    private static final long PANT_INTERVAL_MS = 2_000;
    private static final Sound PANT = Sound.sound(Key.key("entity.wolf.pant"), Sound.Source.PLAYER, 0.35f, 1.4f);
    private static final Sound EXHAUST = Sound.sound(Key.key("entity.player.hurt_drown"), Sound.Source.PLAYER, 0.6f, 0.8f);

    private static final class State {
        double current = Double.NaN;
        long lastSpendMs;
        boolean exhausted;
        long lastPantMs;
    }

    private static final Map<UUID, State> STATES = new ConcurrentHashMap<>();

    private SouffleService() {}

    public static void init(EventNode<Event> node) {
        node.addListener(PlayerTickEvent.class, event -> {
            Player player = event.getPlayer();
            if (player.getInstance() == null) return;
            tick(player);
        });
        node.addListener(PlayerDisconnectEvent.class, event -> STATES.remove(event.getPlayer().getUuid()));
    }

    /* ------------------------------------------------------------------ */
    /* API                                                                */
    /* ------------------------------------------------------------------ */

    /**
     * Spends Souffle. Fails only when exhausted or the bar is empty; otherwise the bar may drop to
     * zero, which exhausts the player.
     */
    public static boolean trySpend(Player player, double amount) {
        State s = state(player);
        if (s.exhausted || s.current <= 0) return false;
        s.current -= amount;
        s.lastSpendMs = System.currentTimeMillis();
        if (s.current <= 0) {
            s.current = 0;
            exhaust(player, s);
        }
        updateBar(player, s);
        return true;
    }

    public static void refund(Player player, double amount) {
        State s = state(player);
        s.current = Math.min(max(player), s.current + amount);
        updateBar(player, s);
    }

    public static double current(Player player) {
        return state(player).current;
    }

    public static double max(Player player) {
        return Math.max(MIN_MAX, BASE_MAX + StatUtils.getTotal(player, StatType.STAMINA));
    }

    public static SouffleState stateOf(Player player) {
        State s = state(player);
        if (s.exhausted) return SouffleState.EPUISE;
        return s.current <= max(player) * LOW_RATIO ? SouffleState.HALETANT : SouffleState.FRAIS;
    }

    /* ------------------------------------------------------------------ */
    /* internals                                                          */
    /* ------------------------------------------------------------------ */

    private static State state(Player player) {
        State s = STATES.computeIfAbsent(player.getUuid(), k -> new State());
        if (Double.isNaN(s.current)) s.current = max(player);
        return s;
    }

    private static void tick(Player player) {
        State s = state(player);
        double max = max(player);
        long now = System.currentTimeMillis();

        long delay = s.exhausted ? EXHAUST_PAUSE_MS : REGEN_DELAY_MS;
        if (s.current < max && now - s.lastSpendMs >= delay) {
            double rate = Math.max(0, BASE_REGEN + StatUtils.getTotal(player, StatType.STAMINA_REGEN));
            if (s.exhausted) rate *= EXHAUST_REGEN_FACTOR;
            s.current = Math.min(max, s.current + rate / 20.0);
        }
        if (s.current > max) s.current = max;

        if (s.exhausted && s.current >= max * EXHAUST_RECOVER_RATIO) {
            s.exhausted = false;
            player.getAttribute(Attribute.MOVEMENT_SPEED).removeModifier(EXHAUST_SLOW);
        }

        if (!s.exhausted && s.current <= max * LOW_RATIO && now - s.lastPantMs >= PANT_INTERVAL_MS) {
            s.lastPantMs = now;
            player.playSound(PANT, Sound.Emitter.self());
        }

        updateBar(player, s);
    }

    private static void exhaust(Player player, State s) {
        if (s.exhausted) return;
        s.exhausted = true;
        player.getAttribute(Attribute.MOVEMENT_SPEED).addModifier(EXHAUST_SLOW);
        player.showTitle(Title.title(Component.empty(),
                Component.text("Épuisé", NamedTextColor.GRAY),
                Title.Times.times(Duration.ZERO, Duration.ofMillis(800), Duration.ofMillis(300))));
        player.playSound(EXHAUST, Sound.Emitter.self());
        if (player.getInstance() != null) {
            Pos p = player.getPosition();
            player.getInstance().sendGroupedPacket(new ParticlePacket(Particle.CLOUD,
                    p.x(), p.y() + 1.0, p.z(), 0.3f, 0.4f, 0.3f, 0.02f, 12));
        }
    }

    private static void updateBar(Player player, State s) {
        double max = max(player);
        player.setExp((float) Math.max(0, Math.min(1, s.current / max)));
        player.setLevel((int) Math.floor(s.current));
    }
}
