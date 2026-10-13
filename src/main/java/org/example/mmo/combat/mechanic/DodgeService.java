package org.example.mmo.combat.mechanic;

import net.kyori.adventure.key.Key;
import net.kyori.adventure.sound.Sound;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.minestom.server.coordinate.Pos;
import net.minestom.server.coordinate.Vec;
import net.minestom.server.entity.LivingEntity;
import net.minestom.server.entity.Player;
import net.minestom.server.entity.vehicle.PlayerInputs;
import net.minestom.server.event.Event;
import net.minestom.server.event.EventNode;
import net.minestom.server.event.player.PlayerDisconnectEvent;
import net.minestom.server.event.player.PlayerSwapItemEvent;
import net.minestom.server.event.player.PlayerTickEvent;
import net.minestom.server.network.packet.server.play.ParticlePacket;
import net.minestom.server.particle.Particle;
import org.example.mmo.combat.util.StatUtils;
import org.example.mmo.item.datas.StatType;
import org.example.mmo.player.death.PlayerDeathService;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Active dodge on the swap-hands key (F): a short dash in the movement-input direction (backwards
 * with no input) with brief i-frames, paid in Souffle. Cost scales down with {@link StatType#AGILITY}.
 *
 * <p>I-frames are honoured by {@code CombatEngine} via {@link #absorbs(LivingEntity)}, so they
 * cover melee, telegraphed strikes and projectiles, not DOTs / environmental damage. A hit absorbed
 * in the first ticks is a <b>perfect dodge</b>: Souffle refund + the next swing counts as PERFECT.</p>
 */
public final class DodgeService {

    private static final double BASE_COST = 25.0;
    private static final long IFRAME_MS = 300;          // 6 ticks
    private static final long PERFECT_MS = 200;         // 4 ticks
    private static final long MIN_INTERVAL_MS = 500;    // 10 ticks
    private static final double PERFECT_REFUND = 15.0;
    private static final long RIPOSTE_WINDOW_MS = 1_000;

    private static final double HORIZONTAL_SPEED = 9.0; // blocks/s, ~4 blocks
    private static final double VERTICAL_SPEED = 2.5;   // small hop so ground friction doesn't eat the dash

    private static final Sound WHOOSH = Sound.sound(Key.key("entity.phantom.flap"), Sound.Source.PLAYER, 0.6f, 1.6f);
    private static final Sound PERFECT = Sound.sound(Key.key("block.amethyst_block.chime"), Sound.Source.PLAYER, 1.0f, 1.8f);
    private static final Sound REFUSED = Sound.sound(Key.key("block.note_block.basedrum"), Sound.Source.PLAYER, 0.5f, 0.6f);

    private static final class State {
        long dodgeStartMs;
        boolean perfectUsed;
        boolean airDodgeUsed;
        long riposteUntilMs;
    }

    private static final Map<UUID, State> STATES = new ConcurrentHashMap<>();

    private DodgeService() {}

    public static void init(EventNode<Event> node) {
        node.addListener(PlayerSwapItemEvent.class, event -> {
            event.setCancelled(true);
            tryDodge(event.getPlayer());
        });
        node.addListener(PlayerTickEvent.class, event -> {
            State s = STATES.get(event.getPlayer().getUuid());
            if (s != null && s.airDodgeUsed && event.getPlayer().isOnGround()) s.airDodgeUsed = false;
        });
        node.addListener(PlayerDisconnectEvent.class, event -> STATES.remove(event.getPlayer().getUuid()));
    }

    public static double cost(Player player) {
        double agility = Math.max(-90, StatUtils.getTotal(player, StatType.AGILITY));
        return BASE_COST * 100.0 / (100.0 + agility);
    }

    /**
     * True if the victim is inside dodge i-frames: the attack must be ignored. Handles the
     * perfect-dodge reward on the first absorbed hit.
     */
    public static boolean absorbs(LivingEntity victim) {
        if (!(victim instanceof Player player)) return false;
        State s = STATES.get(player.getUuid());
        if (s == null) return false;
        long elapsed = System.currentTimeMillis() - s.dodgeStartMs;
        if (elapsed >= IFRAME_MS) return false;
        if (elapsed < PERFECT_MS && !s.perfectUsed) {
            s.perfectUsed = true;
            perfectDodge(player, s);
        }
        return true;
    }

    /** Consumes the perfect-dodge riposte: true if the player's next swing should count as PERFECT. */
    public static boolean consumeRiposte(Player player) {
        State s = STATES.get(player.getUuid());
        if (s == null || System.currentTimeMillis() >= s.riposteUntilMs) return false;
        s.riposteUntilMs = 0;
        return true;
    }

    private static void tryDodge(Player player) {
        if (PlayerDeathService.isDying(player) || StabilityManager.isStunned(player)) return;
        State s = STATES.computeIfAbsent(player.getUuid(), k -> new State());
        long now = System.currentTimeMillis();
        if (now - s.dodgeStartMs < MIN_INTERVAL_MS) return;
        boolean airborne = !player.isOnGround();
        if (airborne && s.airDodgeUsed) return;

        if (!SouffleService.trySpend(player, cost(player))) {
            player.sendActionBar(Component.text("Trop essoufflé pour esquiver", NamedTextColor.GRAY));
            player.playSound(REFUSED, Sound.Emitter.self());
            return;
        }

        s.dodgeStartMs = now;
        s.perfectUsed = false;
        if (airborne) s.airDodgeUsed = true;

        Vec dir = inputDirection(player);
        player.setVelocity(new Vec(dir.x() * HORIZONTAL_SPEED, VERTICAL_SPEED, dir.z() * HORIZONTAL_SPEED));
        if (player.getInstance() != null) {
            Pos p = player.getPosition();
            player.getInstance().playSound(WHOOSH, p.x(), p.y(), p.z());
        }
    }

    /** Horizontal unit vector from WASD inputs relative to the player's yaw; backwards when idle. */
    private static Vec inputDirection(Player player) {
        PlayerInputs in = player.inputs();
        int forward = (in.forward() ? 1 : 0) - (in.backward() ? 1 : 0);
        int left = (in.left() ? 1 : 0) - (in.right() ? 1 : 0);
        double yaw = Math.toRadians(player.getPosition().yaw());
        Vec f = new Vec(-Math.sin(yaw), 0, Math.cos(yaw));
        Vec l = new Vec(Math.cos(yaw), 0, Math.sin(yaw));
        if (forward == 0 && left == 0) return f.neg();
        return f.mul(forward).add(l.mul(left)).normalize();
    }

    private static void perfectDodge(Player player, State s) {
        SouffleService.refund(player, PERFECT_REFUND);
        s.riposteUntilMs = System.currentTimeMillis() + RIPOSTE_WINDOW_MS;
        player.sendActionBar(Component.text("Esquive parfaite !", NamedTextColor.LIGHT_PURPLE));
        if (player.getInstance() != null) {
            Pos p = player.getPosition();
            player.getInstance().playSound(PERFECT, p.x(), p.y(), p.z());
            player.getInstance().sendGroupedPacket(new ParticlePacket(Particle.END_ROD,
                    p.x(), p.y() + 1.0, p.z(), 0.4f, 0.5f, 0.4f, 0.05f, 10));
        }
    }
}
