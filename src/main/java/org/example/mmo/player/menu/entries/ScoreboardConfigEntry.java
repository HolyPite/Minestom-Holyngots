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
import org.example.mmo.scoreboard.ScoreboardConfigGui;
import org.example.utils.TextStyles;

import java.util.List;

public final class ScoreboardConfigEntry implements PlayerMenuEntry {

    public static final String ID;
    static {
        ID = "scoreboard_config";
        PlayerMenuRegistry.register(new ScoreboardConfigEntry());
    }

    @Override
    public String id() {
        return ID;
    }

    @Override
    public ItemStack icon() {
        return ItemStack.of(Material.ITEM_FRAME)
                .withCustomName(TextStyles.primary("Tableau de bord")
                        .decoration(TextDecoration.ITALIC, false))
                .with(DataComponents.LORE, List.of(
                        Component.text("Choisis l'onglet du scoreboard latéral :", NamedTextColor.GRAY)
                                .decoration(TextDecoration.ITALIC, false),
                        Component.text("Quêtes / Cercles / Masqué", NamedTextColor.DARK_GRAY)
                                .decoration(TextDecoration.ITALIC, false),
                        Component.empty(),
                        Component.text("▸ Cliquer pour ouvrir le panneau", NamedTextColor.YELLOW)
                                .decoration(TextDecoration.ITALIC, false)
                ));
    }

    @Override
    public void onClick(Player player) {
        ScoreboardConfigGui.open(player);
    }
}
