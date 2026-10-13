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

/** Active offensive gem — an igniting burst around the caster. */
public final class EmberGem {

    public static final String ID;
    static {
        ID = "gem_ember";
        int radius = 3;
        double tickDamage = 2.0;
        int igniteSeconds = 4;
        int patchSeconds = 8;
        int cooldownSec = 6;
        ItemRegistry.register(new GameItem.Builder(ID, Component.text("Frappe de Feu", NamedTextColor.GOLD))
                .material(Material.BLAZE_POWDER)
                .category(Category.GEM)
                .rarity(Rarity.RARE)
                .story("Le disque rouge des Forges Militaires : un triangle de Feu qui embrase le sol.")
                .effect(
                        "Actif — embrase le sol (rayon " + radius + " blocs, dure " + patchSeconds + " s)",
                        "Brûle les ennemis : " + (int) tickDamage + " dégâts/s pendant " + igniteSeconds + " s",
                        "Recharge : " + cooldownSec + " s",
                        CircleSource.ANCRE.loreLine(0))
                .build());
        GemRegistry.register(GemDefinition.builder(ID, GemType.ACTIF)
                .family("fire")
                .power("core:ignite_burst")
                .parameters(PowerParameters.builder()
                        .put("radius", radius)
                        .put("tick_damage", tickDamage)
                        .put("ignite_ticks", igniteSeconds * 20)
                        .put("lifetime_ticks", patchSeconds * 20)
                        .put("tick_interval", 20)
                        .build())
                .cooldown(Duration.ofSeconds(cooldownSec))
                .build());
    }

    private EmberGem() {}
}
