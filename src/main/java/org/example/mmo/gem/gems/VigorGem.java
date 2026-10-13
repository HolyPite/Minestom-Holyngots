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

/** Passive defensive gem — flat health & armour (baked into attributes). */
public final class VigorGem {

    public static final String ID;
    static {
        ID = "gem_vigor";
        ItemRegistry.register(new GameItem.Builder(ID, Component.text("Cercle de Vigueur", NamedTextColor.WHITE))
                .material(Material.GHAST_TEAR)
                .category(Category.GEM)
                .rarity(Rarity.UNCOMMON)
                .stat(StatType.HEALTH, 20)
                .stat(StatType.ARMOR, 5)
                .story("La Lumière intriquée dans la Terre donne la Vie : le corps se raffermit.")
                .effect("Passif — actif tant que le Cercle est équipé.")
                .build());
        GemRegistry.register(GemDefinition.builder(ID, GemType.PASSIF)
                .family("vigor")
                .build());
    }

    private VigorGem() {}
}
