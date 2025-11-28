package org.example.mmo.commands;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.minestom.server.command.builder.Command;
import net.minestom.server.entity.Player;
import net.minestom.server.tag.Tag;

public final class DebugCombatCommand extends Command {

    public static final Tag<Boolean> DEBUG_COMBAT_TAG = Tag.Boolean("debug_combat");

    public DebugCombatCommand() {
        super("debugcombat", "dc");

        setDefaultExecutor((sender, context) -> {
            if (!(sender instanceof Player player)) {
                sender.sendMessage("Only players can use this command.");
                return;
            }

            boolean current = player.hasTag(DEBUG_COMBAT_TAG) ? player.getTag(DEBUG_COMBAT_TAG) : false;
            boolean newState = !current;
            
            player.setTag(DEBUG_COMBAT_TAG, newState);
            
            if (newState) {
                player.sendMessage(Component.text("Combat Debug: ON", NamedTextColor.GREEN));
            } else {
                player.sendMessage(Component.text("Combat Debug: OFF", NamedTextColor.RED));
            }
        });
    }
}
