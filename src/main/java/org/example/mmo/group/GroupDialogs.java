package org.example.mmo.group;

import net.kyori.adventure.key.Key;
import net.kyori.adventure.nbt.CompoundBinaryTag;
import net.kyori.adventure.nbt.api.BinaryTagHolder;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.event.HoverEvent;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import net.minestom.server.MinecraftServer;
import net.minestom.server.coordinate.Pos;
import net.minestom.server.dialog.Dialog;
import net.minestom.server.dialog.DialogAction;
import net.minestom.server.dialog.DialogActionButton;
import net.minestom.server.dialog.DialogAfterAction;
import net.minestom.server.dialog.DialogBody;
import net.minestom.server.dialog.DialogInput;
import net.minestom.server.dialog.DialogMetadata;
import net.minestom.server.entity.Player;
import net.minestom.server.entity.attribute.Attribute;
import net.minestom.server.event.GlobalEventHandler;
import net.minestom.server.event.player.PlayerCustomClickEvent;
import net.minestom.server.event.player.PlayerDisconnectEvent;
import org.example.utils.TextStyles;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The group windows (design §2): dialogs like the NPCs', every button a {@link DialogAction.Custom} with key
 * {@code holyngots:group} and a payload {@code {a: action, t: player uuid, k: appeal token}} — no chat command.
 * The invitation and the appeal also come as clickable chat lines with the same payloads.
 */
public final class GroupDialogs {

    static final Key KEY = Key.key("holyngots", "group");
    private static final int WIDTH = DialogBody.PlainMessage.DEFAULT_WIDTH;
    private static final String NAME_INPUT = "nom";
    private static final String[] ARROWS = {"↑", "↗", "→", "↘", "↓", "↙", "←", "↖"};

    /** Buttons of other systems, as last shown to each player (a click names one by its index). */
    private static final Map<UUID, List<GroupService.Action>> SHOWN_ACTIONS = new ConcurrentHashMap<>();

    private GroupDialogs() {}

    static void init(GlobalEventHandler events) {
        events.addListener(PlayerCustomClickEvent.class, e -> {
            if (!e.getKey().equals(KEY) || !(e.getPayload() instanceof CompoundBinaryTag payload)) return;
            handle(e.getPlayer(), payload);
        });
        events.addListener(PlayerDisconnectEvent.class, e -> SHOWN_ACTIONS.remove(e.getPlayer().getUuid()));
    }

    private static void handle(Player player, CompoundBinaryTag p) {
        String action = p.getString("a");
        UUID target = uuid(p.getString("t"));
        long token = p.getLong("k", -1);
        switch (action) {
            case "main" -> open(player);
            case "invite_page" -> openInvite(player);
            case "invite" -> {
                GroupService.invite(player, target == null ? null : MinecraftServer.getConnectionManager().getOnlinePlayerByUuid(target));
                open(player);
            }
            case "invite_name" -> {
                String name = p.getString(NAME_INPUT).trim();
                Player to = name.isEmpty() ? null : MinecraftServer.getConnectionManager().findOnlinePlayer(name);
                if (to == null) {
                    player.sendActionBar(Component.text(name.isEmpty() ? "Écris le nom d'un joueur" : name + " n'est pas en ligne", NamedTextColor.RED));
                    openInvite(player);
                    return;
                }
                GroupService.invite(player, to);
                open(player);
            }
            case "invites" -> openInvites(player);
            case "accept" -> {
                GroupService.accept(player, target);
                open(player);
            }
            case "decline" -> {
                GroupService.decline(player, target);
                if (GroupService.invites(player).isEmpty()) open(player);
                else openInvites(player);
            }
            case "manage" -> openManage(player);
            case "member" -> openMember(player, target);
            case "promote" -> {
                GroupService.promote(player, target);
                open(player);
            }
            case "kick" -> {
                GroupService.kick(player, target);
                open(player);
            }
            case "leave_ask" -> openLeave(player);
            case "leave" -> {
                GroupService.leave(player);
                player.closeDialog();
            }
            case "ready_yes", "ready_no" -> {
                GroupService.answer(player, token, action.equals("ready_yes"));
                player.closeDialog();
            }
            case "cancel_check" -> {
                Group g = GroupService.groupOf(player);
                if (g != null && g.isLeader(player)) GroupService.cancelCheck(g, player.getUsername() + " annule l'appel.");
                open(player);
            }
            case "ext" -> {
                List<GroupService.Action> shown = SHOWN_ACTIONS.getOrDefault(player.getUuid(), List.of());
                int i = (int) p.getLong("i", -1);
                player.closeDialog();
                if (i >= 0 && i < shown.size()) shown.get(i).run().accept(player);
            }
            default -> player.closeDialog();
        }
    }

    /* ------------------------------------------------------------------ */
    /* windows                                                            */
    /* ------------------------------------------------------------------ */

    /** The group window (the Journal entry and {@code /groupe}). */
    public static void open(Player player) {
        Group g = GroupService.groupOf(player);
        List<DialogBody> body = new ArrayList<>();
        List<DialogActionButton> buttons = new ArrayList<>();
        int invites = GroupService.invites(player).size();
        GroupTuning t = GroupTuning.get();
        if (g == null) {
            body.add(plain(Component.text("Tu n'es dans aucun groupe.", NamedTextColor.GRAY)));
            body.add(plain(Component.text("Invite un joueur pour en former un : tu en seras le chef.", NamedTextColor.GRAY)));
            buttons.add(button(TextStyles.primary("Inviter un joueur"), "Choisir un joueur en ligne, ou écrire son nom.", "invite_page"));
        } else {
            long now = System.currentTimeMillis();
            body.add(plain(Component.text("Groupe de " + g.name(g.leader()) + " · " + g.size() + "/" + t.maxSize, NamedTextColor.GRAY)));
            for (UUID m : g.members()) body.add(plain(memberLine(player, g, m, now, true)));
            ReadyCheck check = g.readyCheck();
            if (check != null) body.add(plain(checkLine(g, check, now)));
            if (g.isLeader(player) && g.size() < t.maxSize) {
                buttons.add(button(TextStyles.primary("Inviter un joueur"), "Choisir un joueur en ligne, ou écrire son nom.", "invite_page"));
            }
            if (check != null && check.answer(player.getUuid()) == ReadyCheck.Answer.ATTENTE) {
                buttons.add(button(Component.text("Je suis prêt", NamedTextColor.GREEN), check.what(), "ready_yes", null, check.token));
                buttons.add(button(Component.text("Pas cette fois", NamedTextColor.RED), "Annule l'appel pour tout le groupe.", "ready_no", null, check.token));
            }
            if (check != null && g.isLeader(player)) {
                buttons.add(button(Component.text("Annuler l'appel", NamedTextColor.RED), check.what(), "cancel_check"));
            }
            if (g.isLeader(player) && g.size() > 1) {
                buttons.add(button(TextStyles.primary("Gérer un membre"), "Nommer un autre chef, ou exclure un membre.", "manage"));
            }
        }
        if (invites > 0) {
            buttons.add(button(Component.text("Invitations reçues (" + invites + ")", NamedTextColor.GOLD), "Accepter ou refuser.", "invites"));
        }
        List<GroupService.Action> extra = g == null ? List.of() : GroupService.actions(player);
        SHOWN_ACTIONS.put(player.getUuid(), extra);
        for (int i = 0; i < extra.size(); i++) {
            GroupService.Action a = extra.get(i);
            CompoundBinaryTag payload = CompoundBinaryTag.builder().putString("a", "ext").putLong("i", i).build();
            buttons.add(new DialogActionButton(a.label(), a.tooltip(), DialogActionButton.DEFAULT_WIDTH, new DialogAction.Custom(KEY, payload)));
        }
        if (g != null) buttons.add(button(Component.text("Quitter le groupe", NamedTextColor.RED), "Tu pourras être invité à nouveau.", "leave_ask"));
        show(player, TextStyles.title("Groupe"), body, List.of(), buttons, close());
    }

    private static void openInvite(Player player) {
        Group g = GroupService.groupOf(player);
        List<Player> candidates = new ArrayList<>(MinecraftServer.getConnectionManager().getOnlinePlayers().stream()
                .filter(p -> p != player && (g == null || !g.members.contains(p.getUuid()))).toList());
        candidates.sort(Comparator.comparingDouble((Player p) -> p.getInstance() == player.getInstance()
                ? p.getPosition().distanceSquared(player.getPosition()) : Double.MAX_VALUE).thenComparing(Player::getUsername));
        List<DialogActionButton> buttons = new ArrayList<>();
        for (Player p : candidates.stream().limit(12).toList()) {
            String where = p.getInstance() == player.getInstance()
                    ? " (" + (int) Math.round(p.getPosition().distance(player.getPosition())) + " blocs)" : "";
            boolean grouped = GroupService.groupOf(p) != null;
            buttons.add(button(Component.text(p.getUsername() + where, NamedTextColor.WHITE),
                    grouped ? "Déjà dans un groupe : il le quittera s'il accepte." : "Lui envoyer une invitation.", "invite", p.getUuid(), -1));
        }
        CompoundBinaryTag byName = CompoundBinaryTag.builder().putString("a", "invite_name").build();
        buttons.add(new DialogActionButton(TextStyles.primary("Inviter ce nom"), Component.text("Le joueur écrit dans le champ."),
                DialogActionButton.DEFAULT_WIDTH, new DialogAction.DynamicCustom(KEY, byName)));
        List<DialogBody> body = List.of(plain(Component.text(candidates.isEmpty()
                ? "Personne d'autre n'est en ligne." : "Clique sur un joueur, ou écris son nom.", NamedTextColor.GRAY)));
        List<DialogInput> inputs = List.of(new DialogInput.Text(NAME_INPUT, 200, Component.text("Nom du joueur"), true, "", 16, null));
        show(player, TextStyles.title("Inviter un joueur"), body, inputs, buttons, back());
    }

    private static void openInvites(Player player) {
        List<GroupService.Invite> invites = GroupService.invites(player);
        if (invites.isEmpty()) {
            open(player);
            return;
        }
        long now = System.currentTimeMillis();
        List<DialogActionButton> buttons = new ArrayList<>();
        List<DialogBody> body = new ArrayList<>();
        for (GroupService.Invite i : invites) {
            Group host = GroupService.groupOf(i.inviter());
            body.add(plain(Component.text(i.inviterName() + (host == null ? "" : " (groupe de " + host.size() + ")")
                    + " · expire dans " + Math.max(0, (i.expiresAtMs() - now) / 1000) + " s", NamedTextColor.GRAY)));
            buttons.add(button(Component.text("Accepter : " + i.inviterName(), NamedTextColor.GREEN),
                    GroupService.groupOf(player) != null ? "Tu quittes ton groupe actuel." : "Rejoindre son groupe.", "accept", i.inviter(), -1));
            buttons.add(button(Component.text("Refuser", NamedTextColor.RED), "", "decline", i.inviter(), -1));
        }
        show(player, TextStyles.title("Invitations"), body, List.of(), buttons, back());
    }

    private static void openManage(Player player) {
        Group g = GroupService.groupOf(player);
        if (g == null || !g.isLeader(player)) {
            open(player);
            return;
        }
        long now = System.currentTimeMillis();
        List<DialogActionButton> buttons = new ArrayList<>();
        for (UUID m : g.members()) {
            if (m.equals(player.getUuid())) continue;
            buttons.add(button(memberName(g, m), "Nommer chef ou exclure.", "member", m, -1));
        }
        List<DialogBody> body = List.of(plain(Component.text("Choisis un membre.", NamedTextColor.GRAY)));
        show(player, TextStyles.title("Gérer un membre"), body, List.of(), buttons, back());
    }

    private static void openMember(Player player, UUID member) {
        Group g = GroupService.groupOf(player);
        if (g == null || !g.isLeader(player) || member == null || !g.members.contains(member)) {
            open(player);
            return;
        }
        List<DialogBody> body = List.of(plain(memberLine(player, g, member, System.currentTimeMillis(), true)));
        List<DialogActionButton> buttons = List.of(
                button(TextStyles.primary("Nommer chef"), "Il invite, exclut et lance les donjons à ta place.", "promote", member, -1),
                button(Component.text("Exclure", NamedTextColor.RED), "Il sort du groupe.", "kick", member, -1));
        show(player, TextStyles.title(g.name(member)), body, List.of(), buttons, backTo("manage"));
    }

    private static void openLeave(Player player) {
        DialogMetadata metadata = metadata(TextStyles.title("Quitter le groupe ?"),
                List.of(plain(Component.text("Tu pourras être invité à nouveau.", NamedTextColor.GRAY))), List.of());
        player.showDialog(new Dialog.Confirmation(metadata,
                button(Component.text("Quitter", NamedTextColor.RED), "", "leave"),
                button(TextStyles.primary("Rester"), "", "main")));
    }

    /* ------------------------------------------------------------------ */
    /* invitation & appeal                                                */
    /* ------------------------------------------------------------------ */

    static void sendInvite(Player to, Player from) {
        Component line = GroupService.prefix()
                .append(Component.text(from.getUsername() + " t'invite dans son groupe. ", NamedTextColor.GOLD))
                .append(chatButton("[Accepter]", NamedTextColor.GREEN, "Rejoindre le groupe de " + from.getUsername(),
                        "{a:\"accept\",t:\"" + from.getUuid() + "\"}"))
                .append(Component.text(" "))
                .append(chatButton("[Refuser]", NamedTextColor.RED, "Refuser l'invitation",
                        "{a:\"decline\",t:\"" + from.getUuid() + "\"}"));
        to.sendMessage(line);
        to.sendActionBar(Component.text(from.getUsername() + " t'invite dans son groupe", NamedTextColor.GOLD));
    }

    static void sendReadyCheck(Player member, Player leader, ReadyCheck check) {
        long seconds = check.secondsLeft(System.currentTimeMillis());
        member.sendMessage(GroupService.prefix()
                .append(Component.text("Appel : " + check.what() + ". ", NamedTextColor.GOLD))
                .append(chatButton("[Prêt]", NamedTextColor.GREEN, check.what(), "{a:\"ready_yes\",k:" + check.token + "L}"))
                .append(Component.text(" "))
                .append(chatButton("[Pas cette fois]", NamedTextColor.RED, "Annule l'appel pour tout le groupe", "{a:\"ready_no\",k:" + check.token + "L}")));
        DialogMetadata metadata = metadata(TextStyles.title("Appel du groupe"), List.of(
                plain(Component.text(leader.getUsername() + " fait l'appel : " + check.what() + ".", NamedTextColor.WHITE)),
                plain(Component.text("Tout le groupe doit être prêt. Tu as " + seconds + " s.", NamedTextColor.GRAY))), List.of());
        member.showDialog(new Dialog.Confirmation(metadata,
                button(Component.text("Prêt", NamedTextColor.GREEN), check.what(), "ready_yes", null, check.token),
                button(Component.text("Pas cette fois", NamedTextColor.RED), "Annule l'appel pour tout le groupe.", "ready_no", null, check.token)));
    }

    /* ------------------------------------------------------------------ */
    /* lines shared with the sidebar                                      */
    /* ------------------------------------------------------------------ */

    /** {@code ★ Paul — ❤ 18/20 — 12 blocs ↗}, {@code Ami — dans la Caverne}, {@code Bob — hors ligne (4:12)}. */
    public static Component memberLine(Player viewer, Group g, UUID member, long now, boolean longForm) {
        Component line = memberName(g, member);
        Component status = status(viewer, g, member, now, longForm);
        return status == null ? line : line.append(Component.text(longForm ? " — " : " ", NamedTextColor.DARK_GRAY)).append(status);
    }

    static Component memberName(Group g, UUID member) {
        TextColor color = TextColor.color(GroupTuning.get().color(g.index(member)));
        TextComponent name = Component.text(g.name(member), color);
        return member.equals(g.leader()) ? Component.text("★ ", NamedTextColor.GOLD).append(name) : name;
    }

    private static Component status(Player viewer, Group g, UUID member, long now, boolean longForm) {
        long off = g.offlineFor(member, now);
        if (off >= 0) {
            long left = Math.max(0, GroupTuning.get().disconnectGraceSeconds * 1000L - off) / 1000;
            return Component.text("hors ligne" + (longForm ? String.format(" (%d:%02d)", left / 60, left % 60) : ""), NamedTextColor.DARK_GRAY);
        }
        Player p = MinecraftServer.getConnectionManager().getOnlinePlayerByUuid(member);
        if (p == null) return null;
        double max = p.getAttribute(Attribute.MAX_HEALTH).getValue();
        Component hp = Component.text("❤ " + (int) Math.ceil(p.getHealth()) + "/" + (int) Math.round(max),
                p.getHealth() / Math.max(1, max) < 0.25 ? NamedTextColor.RED : NamedTextColor.WHITE);
        if (p == viewer) return hp;
        Component where;
        if (p.getInstance() == viewer.getInstance()) {
            int dist = (int) Math.round(p.getPosition().distance(viewer.getPosition()));
            where = Component.text(dist + (longForm ? " blocs " : " ") + arrow(viewer.getPosition(), p.getPosition()), NamedTextColor.GRAY);
        } else {
            String label = GroupService.whereLabel(p);
            where = Component.text(label != null ? label : "ailleurs", NamedTextColor.GRAY);
        }
        return hp.append(Component.text(longForm ? " — " : " ", NamedTextColor.DARK_GRAY)).append(where);
    }

    /** The arrow towards {@code target}, relative to where {@code from} looks. */
    static String arrow(Pos from, Pos target) {
        double dx = target.x() - from.x(), dz = target.z() - from.z();
        double towards = Math.toDegrees(Math.atan2(-dx, dz));
        double rel = ((towards - from.yaw()) % 360 + 540) % 360 - 180;
        return ARROWS[Math.floorMod((int) Math.round(rel / 45), 8)];
    }

    static Component checkLine(Group g, ReadyCheck check, long now) {
        Component line = Component.text("Appel : " + check.what() + " — ", NamedTextColor.GOLD);
        for (Player p : g.onlinePlayers()) {
            ReadyCheck.Answer a = check.answer(p.getUuid());
            line = line.append(switch (a) {
                case PRET -> Component.text("✔ ", NamedTextColor.GREEN);
                case REFUS -> Component.text("✘ ", NamedTextColor.RED);
                case ATTENTE -> Component.text("⌛ ", NamedTextColor.YELLOW);
            }).append(Component.text(p.getUsername() + " ", NamedTextColor.WHITE));
        }
        return line.append(Component.text("(" + check.secondsLeft(now) + " s)", NamedTextColor.GOLD));
    }

    /* ------------------------------------------------------------------ */

    private static void show(Player player, Component title, List<DialogBody> body, List<DialogInput> inputs,
                             List<DialogActionButton> buttons, DialogActionButton exit) {
        DialogMetadata metadata = metadata(title, body, inputs);
        player.showDialog(new Dialog.MultiAction(metadata, buttons, exit, buttons.size() > 3 ? 2 : 1));
    }

    private static DialogMetadata metadata(Component title, List<DialogBody> body, List<DialogInput> inputs) {
        return new DialogMetadata(title, Component.empty(), true, false, DialogAfterAction.NONE, body, inputs);
    }

    private static DialogBody plain(Component text) {
        return new DialogBody.PlainMessage(text, WIDTH);
    }

    private static DialogActionButton button(Component label, String tooltip, String action) {
        return button(label, tooltip, action, null, -1);
    }

    private static DialogActionButton button(Component label, String tooltip, String action, UUID target, long token) {
        CompoundBinaryTag.Builder payload = CompoundBinaryTag.builder().putString("a", action);
        if (target != null) payload.putString("t", target.toString());
        if (token >= 0) payload.putLong("k", token);
        return new DialogActionButton(label, tooltip == null || tooltip.isEmpty() ? null : Component.text(tooltip),
                DialogActionButton.DEFAULT_WIDTH, new DialogAction.Custom(KEY, payload.build()));
    }

    private static DialogActionButton close() {
        return new DialogActionButton(Component.text("Fermer", NamedTextColor.GRAY), null, DialogActionButton.DEFAULT_WIDTH, null);
    }

    private static DialogActionButton back() {
        return backTo("main");
    }

    private static DialogActionButton backTo(String action) {
        return button(Component.text("◄ Retour", NamedTextColor.GRAY), "", action);
    }

    private static Component chatButton(String label, NamedTextColor color, String hover, String snbt) {
        return Component.text(label, color)
                .hoverEvent(HoverEvent.showText(Component.text(hover, NamedTextColor.GRAY)))
                .clickEvent(ClickEvent.custom(KEY, BinaryTagHolder.binaryTagHolder(snbt)));
    }

    private static UUID uuid(String s) {
        if (s == null || s.isEmpty()) return null;
        try {
            return UUID.fromString(s);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
}
