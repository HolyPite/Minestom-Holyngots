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
import org.example.mmo.item.skill.PowerParameters;
import org.example.mmo.item.skill.SkillTrigger;

import java.time.Duration;

/**
 * Triggered passive — when the bearer takes damage while low on HP, surges into a frenzy
 * (Strength + Speed). Triggered passives are still passives; the {@link SkillTrigger} is just an
 * activation condition, and the cooldown is the internal cooldown so it can't fire every hit.
 */
public final class SecondWindGem {

    public static final String ID;
    static {
        ID = "gem_second_wind";
        int thresholdPct = 50;
        int attackBonus = 8;
        int speedPct = 20;
        int buffSeconds = 5;
        int internalCdSec = 20;
        ItemRegistry.register(new GameItem.Builder(ID, Component.text("Cercle du Second Souffle", NamedTextColor.LIGHT_PURPLE))
                .material(Material.PHANTOM_MEMBRANE)
                .category(Category.GEM)
                .rarity(Rarity.EPIC)
                .story("Gravé pour les dernières lignes : quand le corps flanche, le Souffle revient.")
                .effect(
                        "Passif déclenché — quand tu es touché sous " + thresholdPct + "% PV :",
                        "+" + attackBonus + " attaque et +" + speedPct + "% vitesse pendant " + buffSeconds + " s",
                        "Recharge interne : " + internalCdSec + " s")
                .build());
        GemRegistry.register(GemDefinition.builder(ID, GemType.PASSIF)
                .family("trigger")
                .power("gem:frenzy")
                .trigger(SkillTrigger.ENTITY_DAMAGED)
                .parameters(PowerParameters.builder()
                        .put("threshold_ratio", thresholdPct / 100.0)
                        .put("attack_bonus", attackBonus)
                        .put("speed_percent", speedPct / 100.0)
                        .put("duration_ticks", buffSeconds * 20)
                        .build())
                .cooldown(Duration.ofSeconds(internalCdSec))
                .build());
    }

    private SecondWindGem() {}
}
