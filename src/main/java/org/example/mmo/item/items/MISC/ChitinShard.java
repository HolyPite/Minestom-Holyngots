package org.example.mmo.item.items.MISC;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.minestom.server.item.Material;
import org.example.mmo.item.GameItem;
import org.example.mmo.item.ItemRegistry;
import org.example.mmo.item.datas.Category;
import org.example.mmo.item.datas.Rarity;

/** Junk found in dungeon chests (USELESS): sells for a few coins to travelling merchants. */
public final class ChitinShard {

    public static final GameItem ITEM;

    static {
        ITEM = new GameItem.Builder("fragment_chitine", Component.text("Fragment de chitine", NamedTextColor.GRAY))
                .category(Category.MISC)
                .rarity(Rarity.USELESS)
                .material(Material.FLINT)
                .stackSize(64)
                .story("Un éclat de carapace blanche, tranchant sur un bord, inutile sur l'autre.")
                .effect("Se revend quelques sous à un marchand ambulant.")
                .build();
        ItemRegistry.register(ITEM);
    }

    private ChitinShard() {}
}
