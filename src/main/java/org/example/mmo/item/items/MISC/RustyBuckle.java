package org.example.mmo.item.items.MISC;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.minestom.server.item.Material;
import org.example.mmo.item.GameItem;
import org.example.mmo.item.ItemRegistry;
import org.example.mmo.item.datas.Category;
import org.example.mmo.item.datas.Rarity;

/** Junk found in dungeon chests (USELESS): sells for a few coins to travelling merchants. */
public final class RustyBuckle {

    public static final GameItem ITEM;

    static {
        ITEM = new GameItem.Builder("boucle_rouillee", Component.text("Boucle rouillée", NamedTextColor.GRAY))
                .category(Category.MISC)
                .rarity(Rarity.USELESS)
                .material(Material.IRON_NUGGET)
                .stackSize(64)
                .story("Le donjon digère la chair, pas le métal : reste d'un aventurier moins chanceux.")
                .effect("Se revend quelques sous à un marchand ambulant.")
                .build();
        ItemRegistry.register(ITEM);
    }

    private RustyBuckle() {}
}
