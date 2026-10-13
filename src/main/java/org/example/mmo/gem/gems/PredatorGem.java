package org.example.mmo.gem.gems;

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

/**
 * Passive offensive gem — mixes an attribute-backed stat (ATTACK) with non-attribute ones
 * (CRIT_CHANCE, LIFESTEAL), exercising both the AttributeModifier and the gem-stats-tag paths.
 */
public final class PredatorGem {

    public static final String ID;
    static {
        ID = "gem_predator";
        ItemRegistry.register(new GameItem.Builder(ID, Component.text("Cercle du Prédateur", NamedTextColor.DARK_RED))
                .material(Material.REDSTONE)
                .category(Category.GEM)
                .rarity(Rarity.RARE)
                .stat(StatType.ATTACK, 5)
                .stat(StatType.CRIT_CHANCE, 10)
                .stat(StatType.LIFESTEAL, 5)
                .story("Ténèbre et Eau entrelacées, un pacte de sang : chaque coup nourrit le porteur.")
                .effect("Passif — actif tant que le Cercle est équipé.")
                .build());
        GemRegistry.register(GemDefinition.builder(ID, GemType.PASSIF)
                .family("predator")
                .build());
    }

    private PredatorGem() {}
}
