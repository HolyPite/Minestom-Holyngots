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
import org.example.mmo.player.menu.gui.ActiveQuestsGui;
import org.example.utils.TextStyles;

import java.util.List;

public final class ActiveQuestsEntry implements PlayerMenuEntry {

    public static final String ID;
    static {
        ID = "active_quests";
        PlayerMenuRegistry.register(new ActiveQuestsEntry());
    }

    @Override
    public String id() {
        return ID;
    }

    @Override
    public ItemStack icon() {
        return ItemStack.of(Material.WRITTEN_BOOK)
                .withCustomName(TextStyles.quest("Quêtes actives")
                        .decoration(TextDecoration.ITALIC, false))
                .with(DataComponents.LORE, List.of(
                        Component.text("Aperçu de vos quêtes en cours.", NamedTextColor.GRAY)
                                .decoration(TextDecoration.ITALIC, false),
                        Component.empty(),
                        Component.text("▸ Cliquer pour ouvrir", NamedTextColor.YELLOW)
                                .decoration(TextDecoration.ITALIC, false)
                ));
    }

    @Override
    public void onClick(Player player) {
        ActiveQuestsGui.open(player);
    }
}
