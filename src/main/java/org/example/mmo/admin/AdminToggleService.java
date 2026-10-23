package org.example.mmo.admin;

import net.minestom.server.MinecraftServer;
import net.minestom.server.entity.Player;
import net.minestom.server.event.Event;
import net.minestom.server.event.EventNode;
import net.minestom.server.event.entity.EntityDamageEvent;
import net.minestom.server.event.player.PlayerDisconnectEvent;
import net.minestom.server.timer.Task;
import net.minestom.server.timer.TaskSchedule;
import org.example.mmo.dungeon.RoomVisualizer;
import org.example.mmo.mob.zone.MobSpawningZoneService;

import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * In-memory state for the admin panel toggles. Per-player, reset on disconnect / server restart.
 *
 * <p>Effects are wired here too: god mode cancels {@link EntityDamageEvent}, vanish flips
 * the player's invisibility + viewable rule. Zone / AI visualisations are driven by
 * {@link AdminVisualizationTick}, which polls these sets every few ticks.</p>
 */
public final class AdminToggleService {

    private static final Set<UUID> GOD = ConcurrentHashMap.newKeySet();
    private static final Set<UUID> VANISH = ConcurrentHashMap.newKeySet();
    private static final Set<UUID> SHOW_ZONES = ConcurrentHashMap.newKeySet();
    private static final Set<UUID> SHOW_AI = ConcurrentHashMap.newKeySet();

    private static MobSpawningZoneService zoneService;
    private static Task tickTask;

    private AdminToggleService() {}

    public static void init(EventNode<Event> gameNode, MobSpawningZoneService zones) {
        zoneService = zones;

        gameNode.addListener(EntityDamageEvent.class, event -> {
            if (event.getEntity() instanceof Player player && GOD.contains(player.getUuid())) {
                event.setCancelled(true);
            }
        });

        gameNode.addListener(PlayerDisconnectEvent.class, event -> {
            UUID uuid = event.getPlayer().getUuid();
            GOD.remove(uuid);
            VANISH.remove(uuid);
            SHOW_ZONES.remove(uuid);
            SHOW_AI.remove(uuid);
        });

        tickTask = MinecraftServer.getSchedulerManager()
                .buildTask(AdminVisualizationTick::tick)
                .delay(TaskSchedule.tick(5))
                .repeat(TaskSchedule.tick(5))
                .schedule();
    }

    public static void shutdown() {
        if (tickTask != null) {
            tickTask.cancel();
            tickTask = null;
        }
        GOD.clear();
        VANISH.clear();
        SHOW_ZONES.clear();
        SHOW_AI.clear();
    }

    /** Turns every toggle off for this player (used when they drop admin rights). */
    public static void clear(Player p) {
        setGod(p, false);
        setVanish(p, false);
        setShowZones(p, false);
        setShowAi(p, false);
        RoomVisualizer.set(p, false);
    }

    public static boolean isGod(Player p) { return GOD.contains(p.getUuid()); }
    public static boolean isVanished(Player p) { return VANISH.contains(p.getUuid()); }
    public static boolean isShowingZones(Player p) { return SHOW_ZONES.contains(p.getUuid()); }
    public static boolean isShowingAi(Player p) { return SHOW_AI.contains(p.getUuid()); }

    public static void setGod(Player p, boolean on) { toggle(GOD, p, on); }
    public static void setShowZones(Player p, boolean on) { toggle(SHOW_ZONES, p, on); }
    public static void setShowAi(Player p, boolean on) { toggle(SHOW_AI, p, on); }

    public static void setVanish(Player p, boolean on) {
        toggle(VANISH, p, on);
        p.setInvisible(on);
        if (on) {
            p.updateViewableRule(viewer -> false);
        } else {
            p.updateViewableRule(null);
        }
    }

    static MobSpawningZoneService zoneService() { return zoneService; }
    static Set<UUID> zoneViewers() { return SHOW_ZONES; }
    static Set<UUID> aiViewers() { return SHOW_AI; }

    private static void toggle(Set<UUID> set, Player p, boolean on) {
        if (on) set.add(p.getUuid());
        else set.remove(p.getUuid());
    }
}
