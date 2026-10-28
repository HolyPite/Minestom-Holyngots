package org.example.mmo.combat.mechanic;

import net.kyori.adventure.key.Key;
import net.kyori.adventure.sound.Sound;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.minestom.server.MinecraftServer;
import net.minestom.server.coordinate.Pos;
import net.minestom.server.coordinate.Vec;
import net.minestom.server.entity.LivingEntity;
import net.minestom.server.entity.Player;
import net.minestom.server.entity.attribute.Attribute;
import net.minestom.server.entity.attribute.AttributeModifier;
import net.minestom.server.entity.attribute.AttributeOperation;
import net.minestom.server.entity.vehicle.PlayerInputs;
import net.minestom.server.event.Event;
import net.minestom.server.event.EventNode;
import net.minestom.server.event.player.PlayerDisconnectEvent;
import net.minestom.server.event.player.PlayerPacketEvent;
import net.minestom.server.event.player.PlayerSwapItemEvent;
import net.minestom.server.event.player.PlayerTickEvent;
import net.minestom.server.network.packet.client.play.ClientInputPacket;
import net.minestom.server.network.packet.server.play.ParticlePacket;
import net.minestom.server.particle.Particle;
import net.minestom.server.timer.TaskSchedule;
import org.example.bootstrap.GameContext;
import org.example.data.data_class.PlayerData;
import org.example.mmo.combat.CombatTuning;
import org.example.mmo.combat.util.StatUtils;
import org.example.mmo.gem.GemLoadoutService;
import org.example.mmo.item.datas.StatType;
import org.example.mmo.player.death.PlayerDeathService;
import org.example.mmo.player.settings.DoubleTapDodge;

import java.util.Map;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;

/**
 * Active dodge on the swap-hands key (F): a short dash in the movement-input direction (backwards
 * with no input) with brief i-frames, paid in Souffle. Cost scales down with {@link StatType#AGILITY}.
 *
 * <p>I-frames are honoured by {@code CombatEngine} via {@link #absorbs(LivingEntity)}, so they
 * cover melee, telegraphed strikes and projectiles, not DOTs / environmental damage. A hit absorbed
 * in the first ticks is a <b>perfect dodge</b>: Souffle refund + the next swing counts as PERFECT.</p>
 *
 * <p>Opt-in alternative ({@link DoubleTapDodge}, player options): double-tapping a movement key
 * dodges in that key's direction. Detected from {@link ClientInputPacket} rising edges.</p>
 */
public final class DodgeService {

    private static final int FORWARD = 0, BACKWARD = 1, LEFT = 2, RIGHT = 3;
    /** Movement-speed boost during the dash: the client widens the FOV with it, which sells the speed. */
    private static final Key FOV_KICK = Key.key("holyngots", "dodge_fov");

    private static final Sound WHOOSH = Sound.sound(Key.key("entity.breeze.wind_burst"), Sound.Source.PLAYER, 0.7f, 1.5f);
    private static final Sound PERFECT = Sound.sound(Key.key("block.amethyst_block.chime"), Sound.Source.PLAYER, 1.0f, 1.8f);
    private static final Sound REFUSED = Sound.sound(Key.key("block.note_block.basedrum"), Sound.Source.PLAYER, 0.5f, 0.6f);

    private static final class State {
        long dodgeStartMs;
        boolean perfectUsed;
        boolean airDodgeUsed;
        long riposteUntilMs;
        boolean[] held = new boolean[4];
        long[] lastPressMs = new long[4];
    }

    private static final Map<UUID, State> STATES = new ConcurrentHashMap<>();
    private static final List<Consumer<Player>> DODGE_LISTENERS = new CopyOnWriteArrayList<>();

    private DodgeService() {}

    public static void init(EventNode<Event> node) {
        node.addListener(PlayerSwapItemEvent.class, event -> {
            event.setCancelled(true);
            if (org.example.mmo.bag.BagService.tryQuickOpen(event.getPlayer())) return;   // sneak + F opens the bag
            tryDodge(event.getPlayer(), null);
        });
        // Packet events only reach the global handler.
        MinecraftServer.getGlobalEventHandler().addListener(PlayerPacketEvent.class, event -> {
            if (event.getPacket() instanceof ClientInputPacket input) onInput(event.getPlayer(), input);
        });
        node.addListener(PlayerTickEvent.class, event -> {
            State s = STATES.get(event.getPlayer().getUuid());
            if (s != null && s.airDodgeUsed && event.getPlayer().isOnGround()) s.airDodgeUsed = false;
        });
        node.addListener(PlayerDisconnectEvent.class, event -> STATES.remove(event.getPlayer().getUuid()));
    }

    private static CombatTuning.Dodge t() {
        return CombatTuning.get().dodge;
    }

    /** Called after every successful dodge (e.g. Grégane grabs are released). */
    public static void addDodgeListener(Consumer<Player> listener) {
        DODGE_LISTENERS.add(listener);
    }

    public static double cost(Player player) {
        double agility = Math.max(-90, StatUtils.getTotal(player, StatType.AGILITY));
        return t().baseCost * 100.0 / (100.0 + agility);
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
        if (elapsed >= t().iframeMs) return false;
        if (elapsed < t().perfectMs && !s.perfectUsed) {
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

    private static void onInput(Player player, ClientInputPacket input) {
        State s = STATES.computeIfAbsent(player.getUuid(), k -> new State());
        boolean[] now = {input.forward(), input.backward(), input.left(), input.right()};
        long time = System.currentTimeMillis();
        int tapped = -1;
        for (int key = 0; key < 4; key++) {
            if (now[key] && !s.held[key]) {
                if (time - s.lastPressMs[key] <= t().doubleTapMs) tapped = key;
                s.lastPressMs[key] = tapped == key ? 0 : time;   // a third tap starts a new pair
            }
            s.held[key] = now[key];
        }
        if (tapped < 0) return;

        PlayerData data = GameContext.get().playerDataService().get(player);
        DoubleTapDodge mode = data == null ? DoubleTapDodge.OFF : data.doubleTapDodge;
        if (mode == DoubleTapDodge.OFF) return;
        if (tapped == FORWARD && mode != DoubleTapDodge.ALL_DIRECTIONS) return;

        double yaw = Math.toRadians(player.getPosition().yaw());
        Vec f = new Vec(-Math.sin(yaw), 0, Math.cos(yaw));
        Vec l = new Vec(Math.cos(yaw), 0, Math.sin(yaw));
        Vec dir = switch (tapped) {
            case FORWARD -> f;
            case BACKWARD -> f.neg();
            case LEFT -> l;
            default -> l.neg();
        };
        tryDodge(player, dir);
    }

    /** @param forcedDir dodge direction, or {@code null} to derive it from the current movement inputs */
    private static void tryDodge(Player player, Vec forcedDir) {
        if (PlayerDeathService.isDying(player) || StabilityManager.isInBreach(player)) return;
        State s = STATES.computeIfAbsent(player.getUuid(), k -> new State());
        long now = System.currentTimeMillis();
        if (now - s.dodgeStartMs < t().minIntervalMs) return;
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

        Vec dir = forcedDir != null ? forcedDir : inputDirection(player);
        if (player.getInstance() != null) {
            Pos p = player.getPosition();
            player.getInstance().playSound(WHOOSH, p.x(), p.y(), p.z());
        }
        dash(player, dir);
        DODGE_LISTENERS.forEach(l -> l.accept(player));
    }

    /*
     * The dash is *sustained*: velocity is re-applied every tick for dashTicks. A single impulse is
     * eaten by vanilla ground friction (~45 % kept per tick) and only travels ~1 block.
     * Distance ~= dashSpeed / 20 * dashTicks + a short slide after release.
     */
    private static void dash(Player player, Vec dir) {
        Vec velocity = dir.mul(t().dashSpeed);   // y = 0: flat dash, also a short air-dash when airborne
        int dashTicks = t().dashTicks;
        double endFactor = t().endSpeedFactor;
        var speed = player.getAttribute(Attribute.MOVEMENT_SPEED);
        speed.removeModifier(FOV_KICK);
        if (t().fovBoost > 0) {
            speed.addModifier(new AttributeModifier(FOV_KICK, t().fovBoost, AttributeOperation.ADD_MULTIPLIED_TOTAL));
        }
        int[] tick = {0};
        player.scheduler().submitTask(() -> {
            if (tick[0] >= dashTicks || player.isRemoved() || PlayerDeathService.isDying(player)) {
                if (!player.isRemoved()) player.setVelocity(velocity.mul(endFactor));
                speed.removeModifier(FOV_KICK);
                return TaskSchedule.stop();
            }
            player.setVelocity(velocity);
            if (player.getInstance() != null) {
                Pos p = player.getPosition();
                player.getInstance().sendGroupedPacket(new ParticlePacket(Particle.CLOUD,
                        p.x(), p.y() + 0.2, p.z(), 0.15f, 0.05f, 0.15f, 0.01f, 2));
            }
            tick[0]++;
            return TaskSchedule.nextTick();
        });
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
        SouffleService.refund(player, t().perfectRefund);
        s.riposteUntilMs = System.currentTimeMillis() + t().riposteWindowMs;
        GemLoadoutService.onPerfectDodge(player);
        player.sendActionBar(Component.text("Esquive parfaite !", NamedTextColor.LIGHT_PURPLE));
        if (player.getInstance() != null) {
            Pos p = player.getPosition();
            player.getInstance().playSound(PERFECT, p.x(), p.y(), p.z());
            player.getInstance().sendGroupedPacket(new ParticlePacket(Particle.END_ROD,
                    p.x(), p.y() + 1.0, p.z(), 0.4f, 0.5f, 0.4f, 0.05f, 10));
        }
    }
}
