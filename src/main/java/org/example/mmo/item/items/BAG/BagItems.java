package org.example.mmo.item.items.BAG;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import net.minestom.server.component.DataComponents;
import net.minestom.server.item.Material;
import org.example.mmo.item.GameItem;
import org.example.mmo.item.ItemRegistry;
import org.example.mmo.item.datas.Category;
import org.example.mmo.item.datas.Rarity;

/** The six bags, one per rarity (design {@code sacs.md} §1): a dyed bundle without its vanilla behaviour. */
public final class BagItems {

    static {
        bag("besace_recrue", "Besace de recrue", Rarity.COMMON, Material.WHITE_BUNDLE, "Une toile épaisse, cousue à la Guilde.");
        bag("sacoche_guilde", "Sacoche de la Guilde", Rarity.UNCOMMON, Material.LIME_BUNDLE, "Le blason de la Guilde, usé par les sangles.");
        bag("sac_pisteur", "Sac de pisteur", Rarity.RARE, Material.BLUE_BUNDLE, "Chaque chose à sa place, chaque place pour une chose.");
        bag("sac_vorbace", "Sac en cuir de Vorbace", Rarity.EPIC, Material.PURPLE_BUNDLE, "Le cuir garde l'odeur. Les fioles y tiennent au chaud.");
        bag("poche_vorbace", "Poche de Sac-Vorbace", Rarity.LEGENDARY, Material.ORANGE_BUNDLE, "Arrachée d'un dos encore chaud. Elle avale ce qu'on lui tend.");
        bag("ventre_sans_fond", "Ventre sans fond", Rarity.MYTHIC, Material.RED_BUNDLE, "Il digère ce qui ne vaut rien. Il a toujours faim.");
    }

    private static void bag(String id, String name, Rarity rarity, Material material, String story) {
        Component display = Component.text(name, rarity.color).decoration(TextDecoration.ITALIC, false);
        if (rarity.ordinal() >= Rarity.LEGENDARY.ordinal()) display = display.decoration(TextDecoration.BOLD, true);
        ItemRegistry.register(new GameItem.Builder(id, display)
                .rarity(rarity)
                .category(Category.SAC)
                .material(material)
                .stackSize(1)
                .story(story)
                // No vanilla bundle: the client would try to tuck items into it.
                .look(s -> s.without(DataComponents.BUNDLE_CONTENTS))
                .build());
    }

    private BagItems() {}
}
