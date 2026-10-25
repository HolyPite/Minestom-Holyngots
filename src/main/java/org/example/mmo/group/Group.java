package org.example.mmo.group;

import net.minestom.server.MinecraftServer;
import net.minestom.server.entity.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

/** A group of players (design {@code docs/design/groupe.md}). Mutated only through {@link GroupService}. */
public final class Group {

    private final int id;
    final List<UUID> members = new CopyOnWriteArrayList<>();
    final Map<UUID, String> names = new ConcurrentHashMap<>();
    /** Disconnected members → when they left (their place is kept a while). */
    final Map<UUID, Long> offlineSince = new ConcurrentHashMap<>();
    volatile UUID leader;
    volatile ReadyCheck readyCheck;

    Group(int id, Player leader) {
        this.id = id;
        this.leader = leader.getUuid();
        add(leader);
    }

    void add(Player player) {
        if (!members.contains(player.getUuid())) members.add(player.getUuid());
        names.put(player.getUuid(), player.getUsername());
    }

    public int id() {
        return id;
    }

    public UUID leader() {
        return leader;
    }

    public boolean isLeader(Player player) {
        return player.getUuid().equals(leader);
    }

    /** Every member, in order of arrival (offline ones included). */
    public List<UUID> members() {
        return List.copyOf(members);
    }

    public int size() {
        return members.size();
    }

    public String name(UUID member) {
        return names.getOrDefault(member, "?");
    }

    /** Place of the member in the group (its colour), -1 if not a member. */
    public int index(UUID member) {
        return members.indexOf(member);
    }

    /** Milliseconds since the member disconnected, or -1 when online. */
    public long offlineFor(UUID member, long now) {
        Long since = offlineSince.get(member);
        return since == null ? -1 : now - since;
    }

    public List<Player> onlinePlayers() {
        List<Player> out = new ArrayList<>();
        for (UUID u : members) {
            Player p = MinecraftServer.getConnectionManager().getOnlinePlayerByUuid(u);
            if (p != null && !offlineSince.containsKey(u)) out.add(p);
        }
        return out;
    }

    public ReadyCheck readyCheck() {
        return readyCheck;
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof Group g && g.id == id;
    }

    @Override
    public int hashCode() {
        return Objects.hash(id);
    }
}
