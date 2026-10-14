package org.example.mmo.item.items.TEST;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.minestom.server.item.Material;
import org.example.mmo.item.GameItem;
import org.example.mmo.item.ItemRegistry;
import org.example.mmo.item.datas.Category;
import org.example.mmo.item.datas.Rarity;

/** Placeholder so the MYTHIC rarity is not empty in loot rolls — replace with a real item. */
public final class MythicTestShard {
    public static final GameItem ITEM;

    static {
        ITEM = new GameItem.Builder("test_eclat_mythique", Component.text("Éclat d'essai (mythique)", NamedTextColor.DARK_RED))
                .material(Material.ECHO_SHARD)
                .category(Category.MATERIAL)
                .rarity(Rarity.MYTHIC)
                .story("Un objet d'essai, en attendant un vrai trésor mythique.")
                .build();
        ItemRegistry.register(ITEM);
    }

    private MythicTestShard() {}
}
