package org.example.mmo.player.menu.entries;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.minestom.server.component.DataComponents;
import net.minestom.server.entity.Player;
import net.minestom.server.item.ItemStack;
import net.minestom.server.item.Material;
import org.example.mmo.group.GroupDialogs;
import org.example.mmo.player.menu.PlayerMenuEntry;
import org.example.mmo.player.menu.PlayerMenuRegistry;
import org.example.utils.TextStyles;

import java.util.List;

/** Opens the group window (design {@code docs/design/groupe.md}). */
public final class GroupEntry implements PlayerMenuEntry {

    public static final String ID;
    static {
        ID = "group";
        PlayerMenuRegistry.register(new GroupEntry());
    }

    @Override
    public String id() {
        return ID;
    }

    @Override
    public ItemStack icon() {
        return ItemStack.of(Material.CAMPFIRE)
                .withCustomName(TextStyles.primary("Groupe").decoration(TextDecoration.ITALIC, false))
                .with(DataComponents.LORE, List.of(
                        Component.text("Inviter des joueurs, voir ton groupe,", NamedTextColor.GRAY).decoration(TextDecoration.ITALIC, false),
                        Component.text("partir ensemble en donjon.", NamedTextColor.GRAY).decoration(TextDecoration.ITALIC, false),
                        Component.empty(),
                        Component.text("▸ Cliquer pour ouvrir", NamedTextColor.YELLOW).decoration(TextDecoration.ITALIC, false)));
    }

    @Override
    public void onClick(Player player) {
        player.closeInventory();
        GroupDialogs.open(player);
    }
}
