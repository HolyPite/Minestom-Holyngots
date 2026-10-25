package org.example.mmo.commands;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.minestom.server.MinecraftServer;
import net.minestom.server.command.builder.Command;
import net.minestom.server.command.builder.arguments.ArgumentType;
import net.minestom.server.command.builder.arguments.ArgumentWord;
import net.minestom.server.command.builder.suggestion.SuggestionEntry;
import net.minestom.server.entity.Player;
import org.example.mmo.group.Group;
import org.example.mmo.group.GroupDialogs;
import org.example.mmo.group.GroupService;

import java.util.UUID;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

/**
 * {@code /groupe}: the window; {@code inviter <joueur>}, {@code accepter [joueur]}, {@code refuser [joueur]},
 * {@code quitter}, {@code exclure <joueur>}, {@code chef <joueur>} for those who prefer typing (design groupe §2).
 */
public final class GroupCommand extends Command {

    public GroupCommand() {
        super("groupe");

        ArgumentWord online = ArgumentType.Word("joueur");
        online.setSuggestionCallback((sender, ctx, suggestion) -> MinecraftServer.getConnectionManager().getOnlinePlayers().stream()
                .filter(p -> p != sender).forEach(p -> suggestion.addEntry(new SuggestionEntry(p.getUsername()))));
        ArgumentWord inviter = ArgumentType.Word("joueur");
        inviter.setSuggestionCallback((sender, ctx, suggestion) -> {
            if (sender instanceof Player p) GroupService.invites(p).forEach(i -> suggestion.addEntry(new SuggestionEntry(i.inviterName())));
        });
        ArgumentWord member = ArgumentType.Word("joueur");
        member.setSuggestionCallback((sender, ctx, suggestion) -> {
            Group g = sender instanceof Player p ? GroupService.groupOf(p) : null;
            if (g != null) g.members().stream().filter(u -> !(sender instanceof Player p && p.getUuid().equals(u)))
                    .forEach(u -> suggestion.addEntry(new SuggestionEntry(g.name(u))));
        });

        setDefaultExecutor((sender, ctx) -> {
            if (sender instanceof Player p) GroupDialogs.open(p);
        });
        addSyntax((sender, ctx) -> run(sender, p -> GroupService.invite(p,
                MinecraftServer.getConnectionManager().findOnlinePlayer(ctx.get(online)))), ArgumentType.Literal("inviter"), online);
        addSyntax((sender, ctx) -> run(sender, p -> GroupService.accept(p, null)), ArgumentType.Literal("accepter"));
        addSyntax((sender, ctx) -> run(sender, p -> byInviter(p, ctx.get(inviter), GroupService::accept)), ArgumentType.Literal("accepter"), inviter);
        addSyntax((sender, ctx) -> run(sender, p -> GroupService.decline(p, null)), ArgumentType.Literal("refuser"));
        addSyntax((sender, ctx) -> run(sender, p -> byInviter(p, ctx.get(inviter), GroupService::decline)), ArgumentType.Literal("refuser"), inviter);
        addSyntax((sender, ctx) -> run(sender, GroupService::leave), ArgumentType.Literal("quitter"));
        addSyntax((sender, ctx) -> run(sender, p -> byMember(p, ctx.get(member), GroupService::kick)), ArgumentType.Literal("exclure"), member);
        addSyntax((sender, ctx) -> run(sender, p -> byMember(p, ctx.get(member), GroupService::promote)), ArgumentType.Literal("chef"), member);
    }

    private static void run(Object sender, Consumer<Player> action) {
        if (sender instanceof Player p) action.accept(p);
    }

    private static void byInviter(Player player, String name, BiConsumer<Player, UUID> action) {
        UUID found = GroupService.invites(player).stream().filter(i -> i.inviterName().equalsIgnoreCase(name))
                .map(GroupService.Invite::inviter).findFirst().orElse(null);
        if (found == null) {
            player.sendActionBar(Component.text("Aucune invitation de " + name, NamedTextColor.GRAY));
            return;
        }
        action.accept(player, found);
    }

    private static void byMember(Player player, String name, BiConsumer<Player, UUID> action) {
        Group g = GroupService.groupOf(player);
        UUID found = g == null ? null : g.members().stream().filter(u -> g.name(u).equalsIgnoreCase(name)).findFirst().orElse(null);
        if (found == null) {
            player.sendActionBar(Component.text(name + " n'est pas dans ton groupe", NamedTextColor.RED));
            return;
        }
        action.accept(player, found);
    }
}
