package org.example.mmo.player.menu.entries;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.minestom.server.component.DataComponents;
import net.minestom.server.entity.Player;
import net.minestom.server.item.ItemStack;
import net.minestom.server.item.Material;
import org.example.mmo.bag.BagGui;
import org.example.mmo.player.menu.PlayerMenuEntry;
import org.example.mmo.player.menu.PlayerMenuRegistry;
import org.example.utils.TextStyles;

import java.util.List;

/** The Journal's « Sac » entry: the bag slot (design {@code sacs.md} §2). */
public final class BagEntry implements PlayerMenuEntry {

    public static final String ID;
    static {
        ID = "bag";
        PlayerMenuRegistry.register(new BagEntry());
    }

    @Override
    public String id() {
        return ID;
    }

    @Override
    public ItemStack icon() {
        return ItemStack.of(Material.BUNDLE)
                .without(DataComponents.BUNDLE_CONTENTS)
                .withCustomName(TextStyles.primary("Sac").decoration(TextDecoration.ITALIC, false))
                .with(DataComponents.LORE, List.of(
                        Component.text("Porter un sac, l'ouvrir, voir ses pouvoirs.", NamedTextColor.GRAY)
                                .decoration(TextDecoration.ITALIC, false),
                        Component.text("Ouverture rapide : accroupi + F.", NamedTextColor.GRAY)
                                .decoration(TextDecoration.ITALIC, false),
                        Component.empty(),
                        Component.text("▸ Cliquer pour ouvrir", NamedTextColor.YELLOW)
                                .decoration(TextDecoration.ITALIC, false)));
    }

    @Override
    public void onClick(Player player) {
        BagGui.open(player);
    }
}
