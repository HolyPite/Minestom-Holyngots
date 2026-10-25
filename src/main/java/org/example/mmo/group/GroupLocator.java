package org.example.mmo.group;

import net.minestom.server.MinecraftServer;
import net.minestom.server.color.Color;
import net.minestom.server.entity.Player;
import net.minestom.server.event.GlobalEventHandler;
import net.minestom.server.event.player.PlayerSpawnEvent;
import net.minestom.server.network.packet.server.play.TrackedWaypointPacket;
import net.minestom.server.network.packet.server.play.TrackedWaypointPacket.Operation;
import net.minestom.server.timer.TaskSchedule;
import net.minestom.server.utils.Either;

import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Group mates on the locator bar (design §3): one waypoint per mate in the same world, in the mate's colour,
 * moved every second. Minestom sends no player waypoints by itself, so the bar shows mates only (and quest
 * places, {@code LocationObjective}). Waypoints are client state lost on an instance change: re-sent on spawn.
 */
final class GroupLocator {

    /** Viewer → mates whose waypoint the viewer's client has. */
    private static final Map<UUID, Set<UUID>> TRACKED = new ConcurrentHashMap<>();

    private GroupLocator() {}

    static void init(GlobalEventHandler events) {
        events.addListener(PlayerSpawnEvent.class, e -> TRACKED.remove(e.getPlayer().getUuid()));
        MinecraftServer.getSchedulerManager().buildTask(GroupLocator::tick).repeat(TaskSchedule.tick(20)).schedule();
    }

    /** Drops every waypoint the player sees (left the group, disconnected). */
    static void forget(Player viewer) {
        Set<UUID> shown = TRACKED.remove(viewer.getUuid());
        if (shown == null || !viewer.isOnline()) return;
        for (UUID mate : shown) viewer.sendPacket(packet(Operation.UNTRACK, mate, null, null));
    }

    private static void tick() {
        boolean enabled = GroupTuning.get().locator == GroupTuning.LocatorMode.BARRE;
        for (Player viewer : MinecraftServer.getConnectionManager().getOnlinePlayers()) {
            Group g = GroupService.groupOf(viewer);
            Set<UUID> shown = TRACKED.computeIfAbsent(viewer.getUuid(), k -> ConcurrentHashMap.newKeySet());
            Set<UUID> wanted = new HashSet<>();
            if (enabled && g != null) {
                for (Player mate : g.onlinePlayers()) {
                    if (mate == viewer || mate.getInstance() != viewer.getInstance()) continue;
                    wanted.add(mate.getUuid());
                    Color color = new Color(GroupTuning.get().color(g.index(mate.getUuid())));
                    viewer.sendPacket(packet(shown.add(mate.getUuid()) ? Operation.TRACK : Operation.UPDATE, mate.getUuid(), color, mate));
                }
            }
            for (UUID old : Set.copyOf(shown)) {
                if (wanted.contains(old)) continue;
                shown.remove(old);
                viewer.sendPacket(packet(Operation.UNTRACK, old, null, null));
            }
        }
    }

    private static TrackedWaypointPacket packet(Operation op, UUID mate, Color color, Player at) {
        TrackedWaypointPacket.Target target = at == null ? new TrackedWaypointPacket.Target.Empty()
                : new TrackedWaypointPacket.Target.Vec3i(at.getPosition());
        TrackedWaypointPacket.Icon icon = color == null ? TrackedWaypointPacket.Icon.DEFAULT
                : new TrackedWaypointPacket.Icon(TrackedWaypointPacket.Icon.DEFAULT_STYLE, color);
        return new TrackedWaypointPacket(op, new TrackedWaypointPacket.Waypoint(Either.left(mate), icon, target));
    }
}
