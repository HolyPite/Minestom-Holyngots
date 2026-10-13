package org.example.mmo.commands;

import net.minestom.server.command.builder.Command;
import net.minestom.server.command.builder.arguments.ArgumentType;
import net.minestom.server.entity.Player;
import org.example.mmo.arena.ArenaService;

/** {@code /arene} (enter the gallery), {@code /arene start}, {@code /arene quitter}. Open to every player. */
public class ArenaCommand extends Command {

    public ArenaCommand() {
        super("arene");

        setDefaultExecutor((sender, context) -> {
            if (sender instanceof Player player) ArenaService.enter(player);
        });
        addSyntax((sender, context) -> {
            if (sender instanceof Player player) ArenaService.start(player);
        }, ArgumentType.Literal("start"));
        addSyntax((sender, context) -> {
            if (sender instanceof Player player) ArenaService.quit(player);
        }, ArgumentType.Literal("quitter"));
    }
}
