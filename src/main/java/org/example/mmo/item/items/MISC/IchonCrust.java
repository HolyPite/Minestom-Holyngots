package org.example.mmo.item.items.MISC;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.minestom.server.item.Material;
import org.example.mmo.item.GameItem;
import org.example.mmo.item.ItemRegistry;
import org.example.mmo.item.datas.Category;
import org.example.mmo.item.datas.Rarity;

/** Junk found in dungeon chests (USELESS): sells for a few coins to travelling merchants. */
public final class IchonCrust {

    public static final GameItem ITEM;

    static {
        ITEM = new GameItem.Builder("croute_ichon", Component.text("Croûte d'Ichon", NamedTextColor.GRAY))
                .category(Category.MISC)
                .rarity(Rarity.USELESS)
                .material(Material.SLIME_BALL)
                .stackSize(64)
                .story("De l'Ichon séché, dur comme de la corne. Les récolteurs n'en veulent pas.")
                .effect("Se revend quelques sous à un marchand ambulant.")
                .build();
        ItemRegistry.register(ITEM);
    }

    private IchonCrust() {}
}
