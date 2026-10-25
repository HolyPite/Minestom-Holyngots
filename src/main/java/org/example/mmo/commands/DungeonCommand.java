package org.example.mmo.commands;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.minestom.server.MinecraftServer;
import net.minestom.server.command.builder.Command;
import net.minestom.server.command.builder.CommandExecutor;
import net.minestom.server.command.builder.arguments.ArgumentEnum;
import net.minestom.server.command.builder.condition.CommandCondition;
import net.minestom.server.command.builder.arguments.ArgumentType;
import net.minestom.server.command.builder.arguments.ArgumentWord;
import net.minestom.server.command.builder.suggestion.SuggestionEntry;
import net.minestom.server.entity.Player;
import org.example.mmo.admin.AdminRegistry;
import org.example.mmo.dungeon.DungeonService;
import org.example.mmo.dungeon.DungeonTuning.DungeonSize;
import org.example.mmo.dungeon.DungeonTuning.RoomType;
import org.example.mmo.dungeon.RoomTool;
import org.example.mmo.dungeon.RoomVisualizer;

/**
 * {@code /donjon entrer <id>}, {@code quitter}, {@code liste} (everyone, until the in-world Gueules of jalon 4; in a
 * group the leader calls the appeal); {@code rejoindre <joueur>}, {@code construire <id>}, {@code recharger} and the
 * room tool {@code salle …} (admins).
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
                "/donjon entrer <id> [taille] · /donjon quitter · /donjon liste (en groupe : le chef lance, tout le monde coche Prêt)"
                        + (AdminRegistry.isAdmin(sender) ? " · /donjon entrer <id> <taille> <graine> · /donjon rejoindre <joueur> · /donjon construire <id> · /donjon recharger · /donjon salle …" : ""),
                NamedTextColor.GRAY)));

        ArgumentEnum<DungeonSize> size = ArgumentType.Enum("taille", DungeonSize.class);
        var seed = ArgumentType.Long("graine");
        var enter = ArgumentType.Literal("entrer");
        addSyntax((sender, ctx) -> {
            if (sender instanceof Player p) DungeonService.enter(p, ctx.get(id), null, null);
        }, enter, id);
        addSyntax((sender, ctx) -> {
            if (sender instanceof Player p) DungeonService.enter(p, ctx.get(id), ctx.get(size), null);
        }, enter, id, size);
        addConditionalSyntax((sender, cmd) -> AdminRegistry.isAdmin(sender), (sender, ctx) -> {
            if (sender instanceof Player p) DungeonService.enter(p, ctx.get(id), ctx.get(size), ctx.get(seed));
        }, enter, id, size, seed);
        addConditionalSyntax((sender, cmd) -> AdminRegistry.isAdmin(sender), (sender, ctx) -> {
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
        addRoomTool();
    }

    /** {@code /donjon salle …}: the room declaration tool, inside a build world (admins). */
    private void addRoomTool() {
        CommandCondition admin = (sender, cmd) -> AdminRegistry.isAdmin(sender);
        var salle = ArgumentType.Literal("salle");
        ArgumentWord name = ArgumentType.Word("nom");
        name.setSuggestionCallback((sender, ctx, suggestion) -> {
            if (sender instanceof Player p) RoomTool.roomNames(p).forEach(n -> suggestion.addEntry(new SuggestionEntry(n)));
        });
        ArgumentWord newName = ArgumentType.Word("nouveau");
        ArgumentEnum<RoomType> type = ArgumentType.Enum("type", RoomType.class);

        addConditionalSyntax(admin, player(p -> RoomTool.corner(p, 1)), salle, ArgumentType.Literal("coin1"));
        addConditionalSyntax(admin, player(p -> RoomTool.corner(p, 2)), salle, ArgumentType.Literal("coin2"));
        addConditionalSyntax(admin, (sender, ctx) -> {
            if (sender instanceof Player p) RoomTool.add(p, ctx.get(name), ctx.get(type));
        }, salle, ArgumentType.Literal("ajouter"), name, type);
        addConditionalSyntax(admin, (sender, ctx) -> {
            if (sender instanceof Player p) RoomTool.modify(p, ctx.get(name));
        }, salle, ArgumentType.Literal("modifier"), name);
        addConditionalSyntax(admin, (sender, ctx) -> {
            if (sender instanceof Player p) RoomTool.rename(p, ctx.get(name), ctx.get(newName));
        }, salle, ArgumentType.Literal("renommer"), name, newName);
        addConditionalSyntax(admin, (sender, ctx) -> {
            if (sender instanceof Player p) RoomTool.retype(p, ctx.get(name), ctx.get(type));
        }, salle, ArgumentType.Literal("type"), name, type);
        addConditionalSyntax(admin, (sender, ctx) -> {
            if (sender instanceof Player p) RoomTool.remove(p, ctx.get(name));
        }, salle, ArgumentType.Literal("retirer"), name);
        addConditionalSyntax(admin, player(RoomTool::list), salle, ArgumentType.Literal("liste"));
        addConditionalSyntax(admin, (sender, ctx) -> {
            if (sender instanceof Player p) RoomTool.go(p, ctx.get(name));
        }, salle, ArgumentType.Literal("aller"), name);
        addConditionalSyntax(admin, player(p -> RoomTool.check(p, null)), salle, ArgumentType.Literal("verifier"));
        addConditionalSyntax(admin, (sender, ctx) -> {
            if (sender instanceof Player p) RoomTool.check(p, ctx.get(name));
        }, salle, ArgumentType.Literal("verifier"), name);
        addConditionalSyntax(admin, player(RoomVisualizer::toggle), salle, ArgumentType.Literal("visu"));
        addConditionalSyntax(admin, (sender, ctx) -> sender.sendMessage(Component.text(
                "/donjon salle coin1|coin2 · ajouter <nom> <TYPE> · modifier <nom> · renommer <nom> <nouveau> · type <nom> <TYPE>"
                        + " · retirer <nom> · liste · aller <nom> · verifier [nom] · visu", NamedTextColor.GRAY)), salle);
    }

    private static CommandExecutor player(java.util.function.Consumer<Player> action) {
        return (sender, ctx) -> {
            if (sender instanceof Player p) action.accept(p);
        };
    }
}
