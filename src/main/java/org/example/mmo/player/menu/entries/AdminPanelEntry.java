package org.example.mmo.player.menu.entries;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.minestom.server.component.DataComponents;
import net.minestom.server.entity.Player;
import net.minestom.server.item.ItemStack;
import net.minestom.server.item.Material;
import org.example.mmo.admin.AdminPanelGui;
import org.example.mmo.admin.AdminRegistry;
import org.example.mmo.player.menu.PlayerMenuEntry;
import org.example.mmo.player.menu.PlayerMenuRegistry;
import org.example.utils.TextStyles;

import java.util.List;

public final class AdminPanelEntry implements PlayerMenuEntry {

    public static final String ID;
    static {
        ID = "admin_panel";
        PlayerMenuRegistry.register(new AdminPanelEntry());
    }

    @Override
    public String id() {
        return ID;
    }

    @Override
    public ItemStack icon() {
        return ItemStack.of(Material.COMMAND_BLOCK)
                .withCustomName(TextStyles.primary("Admin Panel")
                        .decoration(TextDecoration.ITALIC, false))
                .with(DataComponents.LORE, List.of(
                        Component.text("Toggles dev : gamemode, god mode,", NamedTextColor.GRAY)
                                .decoration(TextDecoration.ITALIC, false),
                        Component.text("vanish, visu zones / IA.", NamedTextColor.GRAY)
                                .decoration(TextDecoration.ITALIC, false),
                        Component.empty(),
                        Component.text("▸ Cliquer pour ouvrir", NamedTextColor.YELLOW)
                                .decoration(TextDecoration.ITALIC, false)
                ));
    }

    @Override
    public boolean visibleTo(Player player) {
        return AdminRegistry.isAdmin(player);
    }

    @Override
    public void onClick(Player player) {
        AdminPanelGui.open(player);
    }
}
