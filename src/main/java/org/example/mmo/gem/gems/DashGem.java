package org.example.mmo.gem.gems;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.minestom.server.item.Material;
import org.example.mmo.gem.CircleSource;
import org.example.mmo.gem.GemDefinition;
import org.example.mmo.gem.GemRegistry;
import org.example.mmo.gem.GemType;
import org.example.mmo.item.GameItem;
import org.example.mmo.item.ItemRegistry;
import org.example.mmo.item.datas.Category;
import org.example.mmo.item.datas.Rarity;
import org.example.mmo.item.skill.PowerParameters;

import java.time.Duration;

/** Active mobility gem — a forward dash, paid in Souffle (Volonté source). */
public final class DashGem {

    public static final String ID;
    static {
        ID = "gem_dash";
        double speed = 12.0;
        int cooldownSec = 1;
        double souffle = 20;
        ItemRegistry.register(new GameItem.Builder(ID, Component.text("Cercle de Ruée", NamedTextColor.GREEN))
                .material(Material.PRISMARINE_CRYSTALS)
                .category(Category.GEM)
                .rarity(Rarity.UNCOMMON)
                .story("Un losange d'Air relié à la Main : le disque projette son porteur.")
                .effect(
                        "Actif — ruée vers l'avant (~6 blocs)",
                        "Recharge : " + cooldownSec + " s",
                        CircleSource.VOLONTE.loreLine(souffle))
                .build());
        GemRegistry.register(GemDefinition.builder(ID, GemType.ACTIF)
                .family("mobility")
                .power("core:dash")
                .parameters(PowerParameters.builder().put("speed", speed).put("vertical_scale", 0.5).build())
                .cooldown(Duration.ofSeconds(cooldownSec))
                .volonte(souffle)
                .build());
    }

    private DashGem() {}
}
