package org.example.mmo.commands;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.minestom.server.command.builder.Command;
import net.minestom.server.command.builder.arguments.ArgumentType;
import net.minestom.server.entity.GameMode;
import net.minestom.server.entity.Player;
import org.example.mmo.admin.AdminRegistry;
import org.example.mmo.admin.AdminToggleService;
import org.example.mmo.player.menu.PlayerMenuService;

/**
 * {@code /admin on|off} — lets a listed admin drop their rights to test the game as a normal
 * player, without editing {@code config/admins.json} or restarting. Only visible to listed admins.
 */
public class AdminCommand extends Command {

    public AdminCommand() {
        super("admin");
        setCondition((sender, commandString) -> sender instanceof Player player && AdminRegistry.isListed(player));

        setDefaultExecutor((sender, context) -> {
            if (!(sender instanceof Player player)) return;
            boolean on = AdminRegistry.isAdmin(player);
            player.sendMessage(Component.text("Droits admin : ", NamedTextColor.GRAY)
                    .append(on ? Component.text("activés", NamedTextColor.GREEN)
                            : Component.text("désactivés", NamedTextColor.RED))
                    .append(Component.text(" — /admin on|off", NamedTextColor.DARK_GRAY)));
        });

        var state = ArgumentType.Word("state").from("on", "off");
        addSyntax((sender, context) -> {
            if (!(sender instanceof Player player)) return;
            boolean enable = context.get(state).equals("on");
            if (!enable) {
                AdminToggleService.clear(player);
                if (player.getGameMode() == GameMode.CREATIVE || player.getGameMode() == GameMode.SPECTATOR) {
                    player.setGameMode(GameMode.SURVIVAL);
                }
                player.closeInventory();
            }
            AdminRegistry.setSuspended(player, !enable);
            player.refreshCommands();
            PlayerMenuService.refreshEntries(player);
            player.sendActionBar(enable
                    ? Component.text("Droits admin activés", NamedTextColor.GREEN)
                    : Component.text("Droits admin désactivés — tu joues comme un joueur normal", NamedTextColor.YELLOW));
        }, state);
    }
}
