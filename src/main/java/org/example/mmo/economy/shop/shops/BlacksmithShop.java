package org.example.mmo.economy.shop.shops;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.example.mmo.economy.shop.ShopDefinition;
import org.example.mmo.economy.shop.ShopEntry;
import org.example.mmo.economy.shop.ShopRegistry;

import java.util.List;

public final class BlacksmithShop {

    public static final String ID;

    static {
        ID = "blacksmith_shop";
        ShopRegistry.registerShop(new ShopDefinition(
                ID,
                Component.text("Forgeron — Boutique", NamedTextColor.YELLOW),
                List.of(
                        new ShopEntry("copper_coin", 1,     1L,     1L),
                        new ShopEntry("silver_coin", 1,   100L,   100L),
                        new ShopEntry("gold_coin",   1, 10_000L, 10_000L),
                        new ShopEntry("copper_coin", 1,     1L,     1L),
                        new ShopEntry("silver_coin", 1,   100L,   100L),
                        new ShopEntry("gold_coin",   1, 10_000L, 10_000L),
                        new ShopEntry("copper_coin", 1,     1L,     1L),
                        new ShopEntry("silver_coin", 1,   100L,   100L),
                        new ShopEntry("gold_coin",   1, 10_000L, 10_000L),
                        new ShopEntry("copper_coin", 1,     1L,     1L),
                        new ShopEntry("silver_coin", 1,   100L,   100L),
                        new ShopEntry("gold_coin",   1, 10_000L, 10_000L)
                )
        ));
    }

    private BlacksmithShop() {}
}
