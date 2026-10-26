package org.example.mmo.item.items.MISC;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.minestom.server.item.Material;
import org.example.mmo.item.GameItem;
import org.example.mmo.item.ItemRegistry;
import org.example.mmo.item.datas.Category;
import org.example.mmo.item.datas.Rarity;

/** Junk found in dungeon chests (USELESS): sells for a few coins to travelling merchants. */
public final class GnawedBone {

    public static final GameItem ITEM;

    static {
        ITEM = new GameItem.Builder("os_ronge", Component.text("Os rongé", NamedTextColor.GRAY))
                .category(Category.MISC)
                .rarity(Rarity.USELESS)
                .material(Material.BONE)
                .stackSize(64)
                .story("Un os poli par mille mâchoires. Les Rampants n'en ont rien laissé.")
                .effect("Se revend quelques sous à un marchand ambulant.")
                .build();
        ItemRegistry.register(ITEM);
    }

    private GnawedBone() {}
}
