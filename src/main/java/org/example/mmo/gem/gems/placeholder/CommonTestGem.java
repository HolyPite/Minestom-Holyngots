package org.example.mmo.gem.gems.placeholder;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.minestom.server.item.Material;
import org.example.mmo.gem.GemDefinition;
import org.example.mmo.gem.GemRegistry;
import org.example.mmo.gem.GemType;
import org.example.mmo.item.GameItem;
import org.example.mmo.item.ItemRegistry;
import org.example.mmo.item.datas.Category;
import org.example.mmo.item.datas.Rarity;
import org.example.mmo.item.datas.StatType;

/** Placeholder so the COMMON rarity is not empty in loot rolls — replace with a real Circle. */
public final class CommonTestGem {

    public static final String ID;
    static {
        ID = "gem_test_commun";
        ItemRegistry.register(new GameItem.Builder(ID, Component.text("Cercle d'essai (commun)", NamedTextColor.WHITE))
                .material(Material.GRAY_DYE)
                .category(Category.GEM)
                .rarity(Rarity.COMMON)
                .stat(StatType.HEALTH, 5)
                .story("Un disque d'essai gravé à la hâte par la Guilde, en attendant le vrai.")
                .effect("Passif — actif tant que le Cercle est équipé.")
                .build());
        GemRegistry.register(GemDefinition.builder(ID, GemType.PASSIF)
                .family("gem_test_commun")
                .build());
    }

    private CommonTestGem() {}
}
