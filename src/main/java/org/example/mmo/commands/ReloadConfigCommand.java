package org.example.mmo.commands;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.minestom.server.MinecraftServer;
import net.minestom.server.command.builder.Command;
import net.minestom.server.entity.Player;
import org.example.config.ConfigService;
import org.example.mmo.player.menu.PlayerMenuService;

import java.util.List;

/** {@code /reloadconfig} — re-reads every {@code config/*.json} without restarting the server. */
public class ReloadConfigCommand extends Command {

    public ReloadConfigCommand() {
        super("reloadconfig");
        setDefaultExecutor((sender, context) -> {
            List<String> errors = ConfigService.reloadAll();

            // admins.json may have changed: re-send command trees and menu entries.
            for (Player player : MinecraftServer.getConnectionManager().getOnlinePlayers()) {
                player.refreshCommands();
                PlayerMenuService.refreshEntries(player);
            }

            if (errors.isEmpty()) {
                sender.sendMessage(Component.text("Config rechargée : " + String.join(", ", ConfigService.fileNames()),
                        NamedTextColor.GREEN));
            } else {
                sender.sendMessage(Component.text("Erreurs (anciennes valeurs conservées) :", NamedTextColor.RED));
                errors.forEach(e -> sender.sendMessage(Component.text("  " + e, NamedTextColor.RED)));
            }
        });
    }
}
