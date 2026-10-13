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

/** Active defensive gem — raises a protective shield (Resistance) for a few seconds. */
public final class BulwarkGem {

    public static final String ID;
    static {
        ID = "gem_bulwark";
        int armorBonus = 30;
        int durationSec = 5;
        int cooldownSec = 12;
        ItemRegistry.register(new GameItem.Builder(ID, Component.text("Pavois Arcanique", NamedTextColor.AQUA))
                .material(Material.IRON_NUGGET)
                .category(Category.GEM)
                .rarity(Rarity.RARE)
                .story("Le disque bleu des conscrits : un carré de Terre qui fait bouclier.")
                .effect(
                        "Actif — +" + armorBonus + " armure pendant " + durationSec + " s",
                        "Recharge : " + cooldownSec + " s",
                        CircleSource.ANCRE.loreLine(0))
                .build());
        GemRegistry.register(GemDefinition.builder(ID, GemType.ACTIF)
                .family("guard")
                .power("gem:bulwark")
                .parameters(PowerParameters.builder()
                        .put("armor_bonus", armorBonus)
                        .put("duration_ticks", durationSec * 20)
                        .build())
                .cooldown(Duration.ofSeconds(cooldownSec))
                .build());
    }

    private BulwarkGem() {}
}
