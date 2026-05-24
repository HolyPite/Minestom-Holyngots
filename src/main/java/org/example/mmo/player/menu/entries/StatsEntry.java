package org.example.mmo.player.menu.entries;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.minestom.server.component.DataComponents;
import net.minestom.server.entity.Player;
import net.minestom.server.item.ItemStack;
import net.minestom.server.item.Material;
import org.example.mmo.player.menu.PlayerMenuEntry;
import org.example.mmo.player.menu.PlayerMenuRegistry;
import org.example.mmo.player.menu.gui.StatsGui;
import org.example.utils.TextStyles;

import java.util.List;

public final class StatsEntry implements PlayerMenuEntry {

    public static final String ID;
    static {
        ID = "stats";
        PlayerMenuRegistry.register(new StatsEntry());
    }

    @Override
    public String id() {
        return ID;
    }

    @Override
    public ItemStack icon() {
        return ItemStack.of(Material.ENCHANTED_BOOK)
                .withCustomName(TextStyles.primary("Statistiques")
                        .decoration(TextDecoration.ITALIC, false))
                .with(DataComponents.LORE, List.of(
                        Component.text("Consultez vos attributs.", NamedTextColor.GRAY)
                                .decoration(TextDecoration.ITALIC, false),
                        Component.empty(),
                        Component.text("▸ Cliquer pour ouvrir", NamedTextColor.YELLOW)
                                .decoration(TextDecoration.ITALIC, false)
                ));
    }

    @Override
    public void onClick(Player player) {
        StatsGui.open(player);
    }
}
