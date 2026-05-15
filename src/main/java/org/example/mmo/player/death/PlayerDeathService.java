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
            TextStyles.gradientBold("Vous êtes mort", NamedTextColor.RED, NamedTextColor.DARK_RED);

    /** Long stay time so a missed update doesn't leave the player with no title. */
    private static final Title.Times COUNTDOWN_TIMES = Title.Times.times(
            Duration.ofMillis(150), Duration.ofMillis(1200), Duration.ofMillis(200));

    private static final int RESPAWN_DELAY_SECONDS = 5;
    private static final float RESPAWN_HEALTH_RESET = 20f; // 10 hearts
    private static final float DYING_HEALTH = 1.0f;        // half a heart, ≥ 1 to avoid death animations

    /** Per-player snapshot of the locked position during the death sequence. */
    private static final Map<UUID, Pos> deathLocks = new ConcurrentHashMap<>();

    private static InstanceRegistry instanceRegistry;
    private static PlayerDataService playerDataService;

    private PlayerDeathService() {
    }

    /** True while the player is in the death-countdown sequence (locked + invisible). */
    public static boolean isDying(Player player) {
        return player != null && deathLocks.containsKey(player.getUuid());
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
        Pos current = event.getNewPosition();
        if (current.x() != locked.x() || current.y() != locked.y() || current.z() != locked.z()) {
            event.setNewPosition(new Pos(locked.x(), locked.y(), locked.z(), current.yaw(), current.pitch()));
        }
    }

    private static void startDeathSequence(Player player, Damage cause) {
        UUID uuid = player.getUuid();
        deathLocks.put(uuid, player.getPosition());

        player.setInvulnerable(true);
        player.setInvisible(true);
        player.setHealth(DYING_HEALTH);

        Component killerName = resolveKillerName(cause);

        // Show the first frame immediately, then update each second.
        // Send via both title + action bar so even if one channel hiccups the player sees the countdown.
        showCountdownFrame(player, killerName, RESPAWN_DELAY_SECONDS);
        for (int second = 1; second < RESPAWN_DELAY_SECONDS; second++) {
            int remaining = RESPAWN_DELAY_SECONDS - second;
            player.scheduler().buildTask(() -> {
                if (!deathLocks.containsKey(uuid)) return;
                showCountdownFrame(player, killerName, remaining);
            }).delay(TaskSchedule.tick(second * 20)).schedule();
        }

        player.scheduler().buildTask(() -> finishDeath(player))
                .delay(TaskSchedule.tick(RESPAWN_DELAY_SECONDS * 20))
                .schedule();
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
        player.setHealth(RESPAWN_HEALTH_RESET);
        player.setFood(20);
        player.clearTitle();

        teleportToRespawn(player);
    }

    private static void teleportToRespawn(Player player) {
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
