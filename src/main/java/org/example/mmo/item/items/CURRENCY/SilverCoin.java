package org.example.mmo.item.items.CURRENCY;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.minestom.server.item.Material;
import org.example.mmo.item.GameItem;
import org.example.mmo.item.ItemRegistry;
import org.example.mmo.item.datas.Category;
import org.example.mmo.item.datas.Rarity;
import org.example.mmo.item.power.powers.DepositCurrencyPower;
import org.example.mmo.item.skill.SkillDefinition;
import org.example.mmo.item.skill.SkillTrigger;

public final class SilverCoin {

    public static final GameItem ITEM;

    static {
        ITEM = new GameItem.Builder("silver_coin",
                Component.text("Pièce d'argent", NamedTextColor.WHITE))
                .category(Category.CURRENCY)
                .rarity(Rarity.UNCOMMON)
                .material(Material.IRON_INGOT)
                .stackSize(64)
                .story("Vaut 100 pièces de cuivre.")
                .skill(SkillDefinition.builder(DepositCurrencyPower.ID)
                        .addTrigger(SkillTrigger.PICKUP)
                        .addTrigger(SkillTrigger.RIGHT_CLICK_AIR)
                        .build())
                .build();
        ItemRegistry.register(ITEM);
    }

    private SilverCoin() {}
}
