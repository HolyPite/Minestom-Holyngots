package org.example.mmo.commands;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.minestom.server.MinecraftServer;
import net.minestom.server.command.builder.Command;
import net.minestom.server.command.builder.arguments.ArgumentType;
import net.minestom.server.command.builder.arguments.ArgumentWord;
import net.minestom.server.command.builder.suggestion.SuggestionEntry;
import net.minestom.server.entity.Player;
import org.example.mmo.admin.AdminRegistry;
import org.example.mmo.dungeon.DungeonService;

/**
 * {@code /donjon entrer <id>}, {@code rejoindre <joueur>}, {@code quitter}, {@code liste} (everyone, until the
 * in-world Gueules of jalon 4); {@code construire <id>} and {@code recharger} (admins).
 */
public final class DungeonCommand extends Command {

    public DungeonCommand() {
        super("donjon");

        ArgumentWord id = ArgumentType.Word("id");
        id.setSuggestionCallback((sender, ctx, suggestion) ->
                DungeonService.dungeonIds().forEach(k -> suggestion.addEntry(new SuggestionEntry(k))));
        ArgumentWord target = ArgumentType.Word("joueur");
        target.setSuggestionCallback((sender, ctx, suggestion) -> MinecraftServer.getConnectionManager().getOnlinePlayers()
                .forEach(p -> suggestion.addEntry(new SuggestionEntry(p.getUsername()))));

        setDefaultExecutor((sender, ctx) -> sender.sendMessage(Component.text(
                "/donjon entrer <id> · /donjon rejoindre <joueur> · /donjon quitter · /donjon liste"
                        + (AdminRegistry.isAdmin(sender) ? " · /donjon construire <id> · /donjon recharger" : ""),
                NamedTextColor.GRAY)));

        addSyntax((sender, ctx) -> {
            if (sender instanceof Player p) DungeonService.enter(p, ctx.get(id));
        }, ArgumentType.Literal("entrer"), id);
        addSyntax((sender, ctx) -> {
            if (sender instanceof Player p) DungeonService.join(p, MinecraftServer.getConnectionManager().findOnlinePlayer(ctx.get(target)));
        }, ArgumentType.Literal("rejoindre"), target);
        addSyntax((sender, ctx) -> {
            if (sender instanceof Player p) DungeonService.quit(p);
        }, ArgumentType.Literal("quitter"));
        addSyntax((sender, ctx) -> DungeonService.list(sender), ArgumentType.Literal("liste"));

        addConditionalSyntax((sender, cmd) -> AdminRegistry.isAdmin(sender), (sender, ctx) -> {
            if (sender instanceof Player p) DungeonService.build(p, ctx.get(id));
        }, ArgumentType.Literal("construire"), id);
        addConditionalSyntax((sender, cmd) -> AdminRegistry.isAdmin(sender), (sender, ctx) -> DungeonService.reload(sender),
                ArgumentType.Literal("recharger"));
    }
}
