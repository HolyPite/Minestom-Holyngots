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
import org.example.mmo.item.power.powers.ShockwavePower;
import org.example.mmo.item.skill.PowerParameters;

import java.time.Duration;

/** Active Volonté gem — shockwave that shoves surrounding enemies away and shakes their Stability. */
public final class RuptureGem {

    public static final String ID;
    static {
        ID = "gem_rupture";
        int radius = 4;
        int stability = 40;
        int cooldownSec = 6;
        double souffle = 35;
        ItemRegistry.register(new GameItem.Builder(ID, Component.text("Cercle de Rupture", NamedTextColor.YELLOW))
                .material(Material.HEAVY_CORE)
                .category(Category.GEM)
                .rarity(Rarity.RARE)
                .story("Un carré de Terre brisé par l'Air : la Volonté du porteur éclate tout autour de lui.")
                .effect(
                        "Actif — onde de choc (rayon " + radius + " blocs) qui repousse les ennemis",
                        "et inflige " + stability + " dégâts de Stabilité",
                        "Recharge : " + cooldownSec + " s",
                        CircleSource.VOLONTE.loreLine(souffle))
                .build());
        GemRegistry.register(GemDefinition.builder(ID, GemType.ACTIF)
                .family("control")
                .power(ShockwavePower.ID)
                .parameters(PowerParameters.builder()
                        .put("radius", radius)
                        .put("stability_damage", stability)
                        .build())
                .cooldown(Duration.ofSeconds(cooldownSec))
                .volonte(souffle)
                .build());
    }

    private RuptureGem() {}
}
