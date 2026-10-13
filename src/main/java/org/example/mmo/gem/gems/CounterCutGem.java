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
import org.example.mmo.item.power.powers.GemRipostePower;
import org.example.mmo.item.skill.PowerParameters;
import org.example.mmo.item.skill.SkillTrigger;

/** Triggered passive — after a perfect dodge, the next swing hits harder and breaks Stability. */
public final class CounterCutGem {

    public static final String ID;
    static {
        ID = "gem_contre_taille";
        int damagePct = 50;
        int stability = 60;
        double windowSec = 1.5;
        ItemRegistry.register(new GameItem.Builder(ID, Component.text("Cercle de Contre-Taille", NamedTextColor.LIGHT_PURPLE))
                .material(Material.ECHO_SHARD)
                .category(Category.GEM)
                .rarity(Rarity.RARE)
                .story("Gravé par les maîtres d'armes : l'esquive parfaite ouvre la garde adverse.")
                .effect(
                        "Passif déclenché — après une esquive parfaite :",
                        "ta frappe suivante (" + windowSec + " s) inflige +" + damagePct + "% dégâts",
                        "et " + stability + " dégâts de Stabilité")
                .build());
        GemRegistry.register(GemDefinition.builder(ID, GemType.PASSIF)
                .family("riposte")
                .power(GemRipostePower.ID)
                .trigger(SkillTrigger.PERFECT_DODGE)
                .parameters(PowerParameters.builder()
                        .put("damage_multiplier", 1 + damagePct / 100.0)
                        .put("stability_damage", stability)
                        .put("window_ms", windowSec * 1000)
                        .build())
                .build());
    }

    private CounterCutGem() {}
}
