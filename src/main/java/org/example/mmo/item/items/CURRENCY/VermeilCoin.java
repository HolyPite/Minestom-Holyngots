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

public final class VermeilCoin {

    public static final GameItem ITEM;

    static {
        ITEM = new GameItem.Builder("vermeil_coin",
                Component.text("Pièce de vermeille", NamedTextColor.LIGHT_PURPLE))
                .category(Category.CURRENCY)
                .rarity(Rarity.EPIC)
                .material(Material.ECHO_SHARD)
                .stackSize(16)
                .story("Vaut 100 pièces d'or (1 000 000 pc).")
                .skill(SkillDefinition.builder(DepositCurrencyPower.ID)
                        .addTrigger(SkillTrigger.PICKUP)
                        .addTrigger(SkillTrigger.RIGHT_CLICK_AIR)
                        .build())
                .build();
        ItemRegistry.register(ITEM);
    }

    private VermeilCoin() {}
}
