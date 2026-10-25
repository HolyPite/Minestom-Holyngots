package org.example.mmo.group;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.minestom.server.MinecraftServer;
import net.minestom.server.entity.Entity;
import net.minestom.server.entity.Player;
import net.minestom.server.event.GlobalEventHandler;
import net.minestom.server.event.player.PlayerDisconnectEvent;
import net.minestom.server.event.player.PlayerSpawnEvent;
import net.minestom.server.timer.TaskSchedule;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Consumer;
import java.util.function.Function;

/**
 * Groups of players (design {@code docs/design/groupe.md}): invitations, leader, disconnections, the appeal
 * before an activity. Knows nothing of dungeons: other systems plug in through {@link #addAction} (buttons of
 * the group window) and {@link #addWhereLabel} (where a member is, e.g. "dans la Caverne"). In memory only.
 */
public final class GroupService {

    private static final Logger LOG = LoggerFactory.getLogger(GroupService.class);

    public record Invite(UUID inviter, String inviterName, long expiresAtMs) {}

    /** A button of the group window offered by another system. */
    public record Action(Component label, Component tooltip, Consumer<Player> run) {}

    private static final Map<UUID, Group> BY_PLAYER = new ConcurrentHashMap<>();
    /** Invitee → inviter → invitation. */
    private static final Map<UUID, Map<UUID, Invite>> INVITES = new ConcurrentHashMap<>();
    private static final List<Function<Player, List<Action>>> ACTIONS = new CopyOnWriteArrayList<>();
    private static final List<Function<Player, String>> WHERE = new CopyOnWriteArrayList<>();
    private static final AtomicInteger IDS = new AtomicInteger();
    private static final AtomicLong TOKENS = new AtomicLong();

    private GroupService() {}

    public static void init() {
        GlobalEventHandler events = MinecraftServer.getGlobalEventHandler();
        events.addListener(PlayerDisconnectEvent.class, e -> disconnected(e.getPlayer()));
        events.addListener(PlayerSpawnEvent.class, e -> {
            if (e.isFirstSpawn()) reconnected(e.getPlayer());
        });
        MinecraftServer.getSchedulerManager().buildTask(GroupService::tick).repeat(TaskSchedule.tick(10)).schedule();
        GroupDialogs.init(events);
        GroupLocator.init(events);
    }

    /* ------------------------------------------------------------------ */
    /* queries                                                            */
    /* ------------------------------------------------------------------ */

    public static Group groupOf(Player player) {
        return player == null ? null : BY_PLAYER.get(player.getUuid());
    }

    public static Group groupOf(UUID player) {
        return player == null ? null : BY_PLAYER.get(player);
    }

    /** Two distinct players of the same group. */
    public static boolean areMates(Entity a, Entity b) {
        if (!(a instanceof Player pa) || !(b instanceof Player pb) || pa == pb) return false;
        Group g = BY_PLAYER.get(pa.getUuid());
        return g != null && g.equals(BY_PLAYER.get(pb.getUuid()));
    }

    /** The other online members of the player's group. */
    public static List<Player> mates(Player player) {
        Group g = groupOf(player);
        if (g == null) return List.of();
        return g.onlinePlayers().stream().filter(p -> p != player).toList();
    }

    /** Mates who share a kill of {@code killer} for their quests: same world, within {@code questShareRadius}. */
    public static List<Player> questSharers(Player killer) {
        double r = Math.max(0, GroupTuning.get().questShareRadius);
        return mates(killer).stream().filter(p -> p.getInstance() == killer.getInstance()
                && p.getPosition().distanceSquared(killer.getPosition()) <= r * r).toList();
    }

    /** Pending invitations of the player, most recent first. */
    public static List<Invite> invites(Player player) {
        Map<UUID, Invite> map = INVITES.get(player.getUuid());
        if (map == null) return List.of();
        long now = System.currentTimeMillis();
        return map.values().stream().filter(i -> i.expiresAtMs() > now)
                .sorted(Comparator.comparingLong(Invite::expiresAtMs).reversed()).toList();
    }

    public static void addAction(Function<Player, List<Action>> provider) {
        ACTIONS.add(provider);
    }

    static List<Action> actions(Player player) {
        List<Action> out = new ArrayList<>();
        for (var provider : ACTIONS) {
            try {
                out.addAll(provider.apply(player));
            } catch (RuntimeException e) {
                LOG.error("Group action provider failed", e);
            }
        }
        return out;
    }

    public static void addWhereLabel(Function<Player, String> provider) {
        WHERE.add(provider);
    }

    /** Where {@code member} is, seen by {@code viewer}: another system's label, or null when nothing special. */
    static String whereLabel(Player member) {
        for (var provider : WHERE) {
            String label = provider.apply(member);
            if (label != null) return label;
        }
        return null;
    }

    /* ------------------------------------------------------------------ */
    /* invitations                                                        */
    /* ------------------------------------------------------------------ */

    public static void invite(Player from, Player to) {
        GroupTuning t = GroupTuning.get();
        Group g = groupOf(from);
        if (to == null || !to.isOnline()) {
            from.sendActionBar(Component.text("Ce joueur n'est pas en ligne", NamedTextColor.RED));
            return;
        }
        if (to == from) {
            from.sendActionBar(Component.text("Tu ne peux pas t'inviter toi-même", NamedTextColor.RED));
            return;
        }
        if (g != null && !g.isLeader(from)) {
            from.sendActionBar(Component.text("Seul le chef du groupe peut inviter", NamedTextColor.RED));
            return;
        }
        if (g != null && g.members.contains(to.getUuid())) {
            from.sendActionBar(Component.text(to.getUsername() + " est déjà dans ton groupe", NamedTextColor.GRAY));
            return;
        }
        if (g != null && g.size() >= Math.max(2, t.maxSize)) {
            from.sendActionBar(Component.text("Ton groupe est complet (" + t.maxSize + " joueurs)", NamedTextColor.RED));
            return;
        }
        long expires = System.currentTimeMillis() + Math.max(5, t.inviteSeconds) * 1000L;
        INVITES.computeIfAbsent(to.getUuid(), k -> new ConcurrentHashMap<>())
                .put(from.getUuid(), new Invite(from.getUuid(), from.getUsername(), expires));
        from.sendActionBar(Component.text("Invitation envoyée à " + to.getUsername(), NamedTextColor.GREEN));
        GroupDialogs.sendInvite(to, from);
    }

    /** Accepts the invitation of {@code inviter} (null = the most recent one). */
    public static void accept(Player player, UUID inviter) {
        Invite invite = pick(player, inviter);
        if (invite == null) {
            player.sendActionBar(Component.text("Aucune invitation en attente", NamedTextColor.GRAY));
            return;
        }
        INVITES.getOrDefault(player.getUuid(), Map.of()).remove(invite.inviter());
        Player host = MinecraftServer.getConnectionManager().getOnlinePlayerByUuid(invite.inviter());
        if (host == null) {
            player.sendActionBar(Component.text(invite.inviterName() + " n'est plus en ligne", NamedTextColor.RED));
            return;
        }
        Group g = groupOf(host);
        if (g != null && !g.isLeader(host)) {
            player.sendActionBar(Component.text(host.getUsername() + " n'est plus chef de son groupe", NamedTextColor.RED));
            return;
        }
        if (g != null && g.size() >= Math.max(2, GroupTuning.get().maxSize)) {
            player.sendActionBar(Component.text("Le groupe de " + host.getUsername() + " est complet", NamedTextColor.RED));
            return;
        }
        Group old = groupOf(player);
        if (old != null) {
            if (old.equals(g)) return;
            remove(old, player.getUuid(), player.getUsername() + " a rejoint un autre groupe.");
        }
        if (g == null) {
            g = new Group(IDS.incrementAndGet(), host);
            BY_PLAYER.put(host.getUuid(), g);
        }
        cancelCheck(g, "Le groupe a changé : l'appel est annulé.");
        g.add(player);
        BY_PLAYER.put(player.getUuid(), g);
        broadcast(g, Component.text(player.getUsername() + " rejoint le groupe.", NamedTextColor.GREEN));
        LOG.info("Group {}: {} joined ({} members)", g.id(), player.getUsername(), g.size());
    }

    public static void decline(Player player, UUID inviter) {
        Invite invite = pick(player, inviter);
        if (invite == null) {
            player.sendActionBar(Component.text("Aucune invitation en attente", NamedTextColor.GRAY));
            return;
        }
        INVITES.getOrDefault(player.getUuid(), Map.of()).remove(invite.inviter());
        player.sendActionBar(Component.text("Invitation de " + invite.inviterName() + " refusée", NamedTextColor.GRAY));
        Player host = MinecraftServer.getConnectionManager().getOnlinePlayerByUuid(invite.inviter());
        if (host != null) host.sendActionBar(Component.text(player.getUsername() + " a refusé ton invitation", NamedTextColor.GRAY));
    }

    private static Invite pick(Player player, UUID inviter) {
        List<Invite> list = invites(player);
        if (inviter == null) return list.isEmpty() ? null : list.getFirst();
        return list.stream().filter(i -> i.inviter().equals(inviter)).findFirst().orElse(null);
    }

    /* ------------------------------------------------------------------ */
    /* membership                                                         */
    /* ------------------------------------------------------------------ */

    public static void leave(Player player) {
        Group g = groupOf(player);
        if (g == null) {
            player.sendActionBar(Component.text("Tu n'es dans aucun groupe", NamedTextColor.GRAY));
            return;
        }
        player.sendMessage(prefix().append(Component.text("Tu quittes le groupe.", NamedTextColor.GRAY)));
        remove(g, player.getUuid(), player.getUsername() + " quitte le groupe.");
    }

    public static void kick(Player leader, UUID target) {
        Group g = groupOf(leader);
        if (g == null || !g.isLeader(leader)) {
            leader.sendActionBar(Component.text("Seul le chef du groupe peut exclure", NamedTextColor.RED));
            return;
        }
        if (target == null || !g.members.contains(target) || target.equals(leader.getUuid())) {
            leader.sendActionBar(Component.text("Ce joueur n'est pas dans ton groupe", NamedTextColor.RED));
            return;
        }
        String name = g.name(target);
        Player kicked = MinecraftServer.getConnectionManager().getOnlinePlayerByUuid(target);
        if (kicked != null) kicked.sendMessage(prefix().append(Component.text(leader.getUsername() + " t'a exclu du groupe.", NamedTextColor.RED)));
        remove(g, target, name + " a été exclu du groupe.");
    }

    public static void promote(Player leader, UUID target) {
        Group g = groupOf(leader);
        if (g == null || !g.isLeader(leader)) {
            leader.sendActionBar(Component.text("Seul le chef du groupe peut nommer un chef", NamedTextColor.RED));
            return;
        }
        if (target == null || !g.members.contains(target) || target.equals(leader.getUuid())) {
            leader.sendActionBar(Component.text("Ce joueur n'est pas dans ton groupe", NamedTextColor.RED));
            return;
        }
        if (g.offlineSince.containsKey(target)) {
            leader.sendActionBar(Component.text(g.name(target) + " est hors ligne", NamedTextColor.RED));
            return;
        }
        cancelCheck(g, "Le chef a changé : l'appel est annulé.");
        g.leader = target;
        broadcast(g, Component.text(g.name(target) + " devient chef du groupe.", NamedTextColor.GOLD));
    }

    /** Takes {@code member} out of {@code g}; passes the lead on, dissolves a group left alone. */
    private static void remove(Group g, UUID member, String message) {
        cancelCheck(g, "Le groupe a changé : l'appel est annulé.");
        g.members.remove(member);
        g.offlineSince.remove(member);
        BY_PLAYER.remove(member, g);
        Player gone = MinecraftServer.getConnectionManager().getOnlinePlayerByUuid(member);
        if (gone != null) GroupLocator.forget(gone);
        if (g.members.size() <= 1) {
            for (UUID last : g.members()) {
                BY_PLAYER.remove(last, g);
                Player p = MinecraftServer.getConnectionManager().getOnlinePlayerByUuid(last);
                if (p != null) {
                    p.sendMessage(prefix().append(Component.text(message + " Le groupe est dissous.", NamedTextColor.GRAY)));
                    GroupLocator.forget(p);
                }
            }
            g.members.clear();
            LOG.info("Group {} dissolved", g.id());
            return;
        }
        broadcast(g, Component.text(message, NamedTextColor.GRAY));
        if (member.equals(g.leader)) passLead(g);
    }

    /** The lead goes to the first online member (else the first member). */
    private static void passLead(Group g) {
        UUID next = g.members.stream().filter(u -> !g.offlineSince.containsKey(u)).findFirst().orElse(g.members.getFirst());
        if (next.equals(g.leader)) return;
        g.leader = next;
        broadcast(g, Component.text(g.name(next) + " devient chef du groupe.", NamedTextColor.GOLD));
    }

    private static void disconnected(Player player) {
        INVITES.remove(player.getUuid());
        GroupLocator.forget(player);
        Group g = groupOf(player);
        if (g == null) return;
        g.offlineSince.put(player.getUuid(), System.currentTimeMillis());
        int minutes = Math.max(1, GroupTuning.get().disconnectGraceSeconds / 60);
        broadcast(g, Component.text(player.getUsername() + " s'est déconnecté (sa place est gardée " + minutes + " min).", NamedTextColor.GRAY));
        if (g.isLeader(player) && !g.onlinePlayers().isEmpty()) passLead(g);
    }

    private static void reconnected(Player player) {
        Group g = groupOf(player);
        if (g == null) return;
        g.offlineSince.remove(player.getUuid());
        g.names.put(player.getUuid(), player.getUsername());
        broadcast(g, Component.text(player.getUsername() + " est de retour.", NamedTextColor.GREEN));
    }

    /* ------------------------------------------------------------------ */
    /* the appeal                                                         */
    /* ------------------------------------------------------------------ */

    /**
     * The leader calls the group for {@code what} ("partir pour la Caverne"). When every online member has
     * answered Prêt, {@code onReady} runs with them (leader first). Starts at once when nobody else is online.
     * @return false when the player is not the leader or an appeal is already running
     */
    public static boolean readyCheck(Player leader, String what, Consumer<List<Player>> onReady) {
        Group g = groupOf(leader);
        if (g == null) {
            onReady.accept(List.of(leader));
            return true;
        }
        if (!g.isLeader(leader)) {
            leader.sendActionBar(Component.text("Seul le chef du groupe peut faire l'appel", NamedTextColor.RED));
            return false;
        }
        if (g.readyCheck != null) {
            leader.sendActionBar(Component.text("Un appel est déjà en cours", NamedTextColor.GRAY));
            return false;
        }
        List<Player> online = g.onlinePlayers();
        if (online.size() <= 1) {
            onReady.accept(List.of(leader));
            return true;
        }
        long deadline = System.currentTimeMillis() + Math.max(10, GroupTuning.get().readySeconds) * 1000L;
        ReadyCheck check = new ReadyCheck(what, deadline, onReady, TOKENS.incrementAndGet());
        check.answers.put(leader.getUuid(), ReadyCheck.Answer.PRET);
        g.readyCheck = check;
        broadcast(g, Component.text(leader.getUsername() + " fait l'appel : " + what + ". Tout le monde doit être prêt ("
                + GroupTuning.get().readySeconds + " s).", NamedTextColor.GOLD));
        for (Player p : online) if (p != leader) GroupDialogs.sendReadyCheck(p, leader, check);
        return true;
    }

    /** A member answers the appeal ({@code token} guards against an old button). */
    public static void answer(Player player, long token, boolean ready) {
        Group g = groupOf(player);
        ReadyCheck check = g == null ? null : g.readyCheck;
        if (check == null || (token >= 0 && check.token != token)) {
            player.sendActionBar(Component.text("Cet appel est terminé", NamedTextColor.GRAY));
            return;
        }
        if (!ready) {
            check.answers.put(player.getUuid(), ReadyCheck.Answer.REFUS);
            cancelCheck(g, player.getUsername() + " n'est pas prêt : l'appel est annulé.");
            return;
        }
        check.answers.put(player.getUuid(), ReadyCheck.Answer.PRET);
        player.sendActionBar(Component.text("Tu es prêt", NamedTextColor.GREEN));
        settle(g);
    }

    /** Ends the appeal of {@code g}, if any, with {@code reason} to everyone. */
    public static void cancelCheck(Group g, String reason) {
        if (g == null || g.readyCheck == null) return;
        g.readyCheck = null;
        for (Player p : g.onlinePlayers()) p.closeDialog();
        broadcast(g, Component.text(reason, NamedTextColor.RED));
    }

    /** Starts the activity once everyone online is ready. */
    private static void settle(Group g) {
        ReadyCheck check = g.readyCheck;
        if (check == null) return;
        List<Player> online = g.onlinePlayers();
        Player leader = MinecraftServer.getConnectionManager().getOnlinePlayerByUuid(g.leader);
        if (leader == null || !online.contains(leader)) {
            cancelCheck(g, "Le chef n'est plus là : l'appel est annulé.");
            return;
        }
        if (!online.stream().allMatch(p -> check.answer(p.getUuid()) == ReadyCheck.Answer.PRET)) return;
        g.readyCheck = null;
        broadcast(g, Component.text("Tout le monde est prêt !", NamedTextColor.GREEN));
        List<Player> team = new ArrayList<>();
        team.add(leader);
        online.stream().filter(p -> p != leader).forEach(team::add);
        check.onReady.accept(team);
    }

    /* ------------------------------------------------------------------ */

    private static void tick() {
        long now = System.currentTimeMillis();
        INVITES.values().forEach(m -> m.values().removeIf(i -> i.expiresAtMs() <= now));
        INVITES.values().removeIf(Map::isEmpty);
        long grace = Math.max(0, GroupTuning.get().disconnectGraceSeconds) * 1000L;
        for (Group g : BY_PLAYER.values().stream().distinct().toList()) {
            for (var e : List.copyOf(g.offlineSince.entrySet())) {
                if (now - e.getValue() >= grace) remove(g, e.getKey(), g.name(e.getKey()) + " ne s'est pas reconnecté et quitte le groupe.");
            }
            ReadyCheck check = g.readyCheck;
            if (check == null) continue;
            if (now >= check.deadlineMs) cancelCheck(g, "Tout le monde n'a pas répondu à temps : l'appel est annulé.");
            else settle(g);
        }
    }

    public static void broadcast(Group g, Component message) {
        Component line = prefix().append(message);
        for (Player p : g.onlinePlayers()) p.sendMessage(line);
    }

    static Component prefix() {
        return Component.text("Groupe · ", NamedTextColor.DARK_GRAY);
    }
}
