package org.example.mmo.player.death;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.title.Title;
import net.minestom.server.coordinate.Pos;
import net.minestom.server.entity.Entity;
import net.minestom.server.entity.GameMode;
import net.minestom.server.entity.LivingEntity;
import net.minestom.server.entity.Player;
import net.minestom.server.entity.damage.Damage;
import net.minestom.server.event.Event;
import net.minestom.server.event.EventNode;
import net.minestom.server.event.entity.EntityDamageEvent;
import net.minestom.server.event.player.PlayerDeathEvent;
import net.minestom.server.event.player.PlayerDisconnectEvent;
import net.minestom.server.event.player.PlayerMoveEvent;
import net.minestom.server.instance.Instance;
import net.minestom.server.instance.InstanceContainer;
import net.minestom.server.timer.TaskSchedule;
import org.example.bootstrap.InstanceRegistry;
import org.example.data.data_class.PlayerData;
import org.example.mmo.combat.util.HealthUtils;
import org.example.mmo.player.data.PlayerDataService;
import org.example.utils.TextStyles;

import java.time.Duration;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.function.Consumer;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Handles player death without the vanilla death screen.
 * <p>
 * Fatal damage is intercepted: the event is cancelled before health reaches zero, the player
 * is locked (invulnerable, invisible, movement frozen), and a {@code 5..1} countdown title is
 * displayed. After 5 s the player is healed and teleported to their respawn point.
 * <p>
 * Other systems (mob aggro, combat, pickup) can call {@link #isDying(Player)} to skip a
 * dying player.
 */
public final class PlayerDeathService {

    private static final Component DEATH_TITLE =
            TextStyles.gradientBold("Tu es mort", NamedTextColor.RED, NamedTextColor.DARK_RED);

    /**
     * Refresh interval for the countdown title. We re-send the same title every {@value} ticks
     * so a position-correction packet (from the move-freeze) can't visually wipe it for long.
     * Fade-in is kept near-zero so consecutive refreshes don't strobe.
     */
    private static final int TITLE_REFRESH_TICKS = 5;
    private static final Title.Times COUNTDOWN_TIMES = Title.Times.times(
            Duration.ZERO, Duration.ofMillis(400), Duration.ZERO);

    private static final int RESPAWN_DELAY_SECONDS = 5;
    private static final long DEATH_DURATION_MS = RESPAWN_DELAY_SECONDS * 1000L;
    private static final float RESPAWN_HEALTH_RESET = 20f; // 10 hearts
    private static final float DYING_HEALTH = 1.0f;        // half a heart, ≥ 1 to avoid death animations

    /** Per-player snapshot of the locked position during the death sequence. */
    private static final Map<UUID, Pos> deathLocks = new ConcurrentHashMap<>();

    /** Where a player respawns instead of their respawn stone (e.g. the arena gallery). */
    public record RespawnTarget(Instance instance, Pos position) {}

    private static final List<Consumer<Player>> DEATH_LISTENERS = new CopyOnWriteArrayList<>();
    private static final List<Function<Player, RespawnTarget>> RESPAWN_OVERRIDES = new CopyOnWriteArrayList<>();

    private static InstanceRegistry instanceRegistry;
    private static PlayerDataService playerDataService;

    private PlayerDeathService() {
    }

    /** True while the player is in the death-countdown sequence (locked + invisible). */
    public static boolean isDying(Player player) {
        return player != null && deathLocks.containsKey(player.getUuid());
    }

    /** Called when a player's death sequence starts. */
    public static void addDeathListener(Consumer<Player> listener) {
        DEATH_LISTENERS.add(listener);
    }

    /** First non-null target wins; null = default respawn-stone behaviour. */
    public static void addRespawnOverride(Function<Player, RespawnTarget> override) {
        RESPAWN_OVERRIDES.add(override);
    }

    public static void init(EventNode<Event> gameNode,
                            InstanceRegistry instances,
                            PlayerDataService dataService) {
        instanceRegistry = instances;
        playerDataService = dataService;

        gameNode.addListener(EntityDamageEvent.class, PlayerDeathService::onDamage);
        gameNode.addListener(PlayerMoveEvent.class, PlayerDeathService::onMove);
        gameNode.addListener(PlayerDisconnectEvent.class, event ->
                deathLocks.remove(event.getPlayer().getUuid()));

        // Safety net: if anything bypasses the damage interception and reaches kill(),
        // at least suppress the chat broadcast and replace the screen text.
        gameNode.addListener(PlayerDeathEvent.class, event -> {
            event.setChatMessage(null);
            event.setDeathText(Component.empty());
        });
    }

    private static void onDamage(EntityDamageEvent event) {
        if (!(event.getEntity() instanceof Player player)) return;

        if (player.getGameMode() == GameMode.CREATIVE || player.getGameMode() == GameMode.SPECTATOR) {
            event.setCancelled(true);
            return;
        }

        if (deathLocks.containsKey(player.getUuid())) {
            event.setCancelled(true);
            return;
        }

        float damage = event.getDamage().getAmount();
        if (damage < player.getHealth()) {
            return;
        }

        event.setCancelled(true);
        startDeathSequence(player, event.getDamage());
    }

    private static void onMove(PlayerMoveEvent event) {
        Pos locked = deathLocks.get(event.getPlayer().getUuid());
        if (locked == null) return;

        Pos newPos = event.getNewPosition();
        if (newPos.samePoint(locked)) {
            // Rotation-only update — let it pass so the player can look around.
            return;
        }
        // Position changed: pin x/y/z to the lock but accept the new view direction.
        // Preserving yaw/pitch is what avoids the visual fight that pure cancellation
        // caused with rotation events.
        event.setNewPosition(locked.withView(newPos.yaw(), newPos.pitch()));
    }

    /**
     * Picks a lock position 2–3 blocks above the death point when the air column allows it,
     * so the player gets a better view of the scene during the countdown. Falls back to the
     * exact death position if neither elevation has enough clearance.
     */
    private static Pos computeLockPosition(Player player) {
        Pos base = player.getPosition();
        Instance instance = player.getInstance();
        if (instance == null) return base;
        for (int dy = 3; dy >= 2; dy--) {
            if (isAir(instance, base, dy) && isAir(instance, base, dy + 1)) {
                return base.add(0, dy, 0);
            }
        }
        return base;
    }

    private static boolean isAir(Instance instance, Pos base, int dy) {
        return instance.getBlock(base.blockX(), base.blockY() + dy, base.blockZ()).air();
    }

    private static void startDeathSequence(Player player, Damage cause) {
        DEATH_LISTENERS.forEach(l -> l.accept(player));
        UUID uuid = player.getUuid();
        Pos lockPos = computeLockPosition(player);
        deathLocks.put(uuid, lockPos);

        player.setInvulnerable(true);
        player.setInvisible(true);
        player.setNoGravity(true);     // freeze Y so the body doesn't bob/tremble while locked
        player.setHealth(DYING_HEALTH);
        player.setVelocity(net.minestom.server.coordinate.Vec.ZERO);
        if (!lockPos.samePoint(player.getPosition())) {
            player.teleport(lockPos);
        }

        Component killerName = resolveKillerName(cause);
        long deadlineMs = System.currentTimeMillis() + DEATH_DURATION_MS;

        // First frame inline; the recurring task takes over from there.
        showCountdownFrame(player, killerName, RESPAWN_DELAY_SECONDS);

        // One self-rescheduling task that refreshes the title 4×/second so movement
        // attempts (which trigger position corrections) can't wipe it for long. The
        // remaining seconds are derived from a real-time deadline — moving cannot
        // reset it because we never read mutable state from inside the task.
        player.scheduler().submitTask(() -> {
            if (!deathLocks.containsKey(uuid)) return TaskSchedule.stop();
            long remainingMs = deadlineMs - System.currentTimeMillis();
            if (remainingMs <= 0) {
                finishDeath(player);
                return TaskSchedule.stop();
            }
            int remainingSeconds = (int) Math.ceil(remainingMs / 1000.0);
            showCountdownFrame(player, killerName, remainingSeconds);
            return TaskSchedule.tick(TITLE_REFRESH_TICKS);
        });
    }

    private static void showCountdownFrame(Player player, Component killerName, int remainingSeconds) {
        Component subtitle = buildSubtitle(killerName, remainingSeconds);
        player.showTitle(Title.title(DEATH_TITLE, subtitle, COUNTDOWN_TIMES));
        player.sendActionBar(Component.text("Respawn dans " + remainingSeconds + "s", NamedTextColor.GRAY)
                .decoration(TextDecoration.BOLD, true));
    }

    private static Component buildSubtitle(Component killerName, int remainingSeconds) {
        Component countdown = Component.text("Respawn dans " + remainingSeconds + "s", NamedTextColor.GRAY)
                .decoration(TextDecoration.BOLD, true);
        if (killerName == null) {
            return countdown;
        }
        return Component.text()
                .append(Component.text("Tué par ", NamedTextColor.GRAY))
                .append(killerName)
                .append(Component.text(" — ", NamedTextColor.DARK_GRAY))
                .append(countdown)
                .build();
    }

    private static void finishDeath(Player player) {
        UUID uuid = player.getUuid();
        if (deathLocks.remove(uuid) == null) return;
        if (!player.isOnline()) return;

        player.setInvulnerable(false);
        player.setInvisible(false);
        player.setNoGravity(false);
        player.setHealth(RESPAWN_HEALTH_RESET);
        player.setFood(20);
        player.clearTitle();

        teleportToRespawn(player);
    }

    private static void teleportToRespawn(Player player) {
        for (Function<Player, RespawnTarget> override : RESPAWN_OVERRIDES) {
            RespawnTarget target = override.apply(player);
            if (target == null) continue;
            if (player.getInstance() != target.instance()) player.setInstance(target.instance(), target.position());
            else player.teleport(target.position());
            return;
        }
        if (playerDataService == null) return;
        PlayerData data = playerDataService.get(player);

        Pos respawnPos = data != null && data.respawnPosition != null
                ? data.respawnPosition
                : player.getRespawnPoint();
        if (respawnPos == null) {
            respawnPos = player.getPosition();
        }

        InstanceContainer target = resolveInstance(data);
        if (target != null && player.getInstance() != target) {
            player.setInstance(target, respawnPos);
        } else {
            player.teleport(respawnPos);
        }
    }

    private static InstanceContainer resolveInstance(PlayerData data) {
        if (data == null || data.respawnInstance == null || instanceRegistry == null) {
            return null;
        }
        Instance instance = instanceRegistry.byName(data.respawnInstance);
        return instance instanceof InstanceContainer container ? container : null;
    }

    private static Component resolveKillerName(Damage source) {
        if (source == null) return null;
        Entity attacker = source.getAttacker();
        if (!(attacker instanceof LivingEntity living)) return null;
        return HealthUtils.baseDisplayName(living);
    }
}
