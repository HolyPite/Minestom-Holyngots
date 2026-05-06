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

public final class CopperCoin {

    public static final GameItem ITEM;

    static {
        ITEM = new GameItem.Builder("copper_coin",
                Component.text("Pièce de cuivre", NamedTextColor.GOLD))
                .category(Category.CURRENCY)
                .rarity(Rarity.COMMON)
                .material(Material.COPPER_INGOT)
                .stackSize(64)
                .story("La plus petite pièce en circulation.")
                .skill(SkillDefinition.builder(DepositCurrencyPower.ID)
                        .addTrigger(SkillTrigger.PICKUP)
                        .addTrigger(SkillTrigger.RIGHT_CLICK_AIR)
                        .build())
                .build();
        ItemRegistry.register(ITEM);
    }

    private CopperCoin() {}
}
