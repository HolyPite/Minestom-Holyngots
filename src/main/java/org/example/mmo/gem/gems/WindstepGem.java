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

/** Passive Souffle gem — Agility (cheaper dodge) and a bigger Souffle pool. */
public final class WindstepGem {

    public static final String ID;
    static {
        ID = "gem_pas_de_vent";
        ItemRegistry.register(new GameItem.Builder(ID, Component.text("Cercle de Pas-de-Vent", NamedTextColor.GREEN))
                .material(Material.FEATHER)
                .category(Category.GEM)
                .rarity(Rarity.UNCOMMON)
                .stat(StatType.AGILITY, 30)
                .stat(StatType.STAMINA, 10)
                .story("Deux losanges d'Air liés en boucle : le pas devient léger, l'esquive coûte moins.")
                .effect("Passif — actif tant que le Cercle est équipé.")
                .build());
        GemRegistry.register(GemDefinition.builder(ID, GemType.PASSIF)
                .family("souffle")
                .build());
    }

    private WindstepGem() {}
}
