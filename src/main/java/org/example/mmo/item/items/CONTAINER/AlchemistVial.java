package org.example.mmo.item.items.CONTAINER;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.minestom.server.item.Material;
import org.example.mmo.item.GameItem;
import org.example.mmo.item.ItemRegistry;
import org.example.mmo.item.datas.Category;
import org.example.mmo.item.datas.Rarity;

/** A vial (capacity in config/alchimie/fioles.json5, contents on the stack: mmo/alchemy/Vials). */
public final class AlchemistVial {

    public static final GameItem ITEM;

    static {
        ITEM = new GameItem.Builder("fiole_alchimiste", Component.text("Fiole d'alchimiste", NamedTextColor.BLUE))
                .category(Category.CONTAINER)
                .rarity(Rarity.RARE)
                .material(Material.GLASS_BOTTLE)
                .stackSize(16)
                .story("Col étroit, panse gravée de graduations. Les alchimistes ne prêtent pas les leurs.")
                .effect("Clic droit dans le liquide d'un bassin, fiole en main : elle se remplit.")
                .build();
        ItemRegistry.register(ITEM);
    }

    private AlchemistVial() {}
}
