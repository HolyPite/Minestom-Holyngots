package org.example.mmo.economy.shop.shops;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.example.mmo.economy.shop.ShopDefinition;
import org.example.mmo.economy.shop.ShopEntry;
import org.example.mmo.economy.shop.ShopRegistry;

import java.util.List;

/** The Priest's healing potions (design {@code equipement.md} §6): filled vials, and empty ones to keep. */
public final class PriestShop {

    public static final String ID;

    static {
        ID = "priest_shop";
        ShopRegistry.registerShop(new ShopDefinition(ID, Component.text("Prêtre — Soins", NamedTextColor.AQUA), List.of(
                new ShopEntry("petite_fiole@soin", 800L, 0L),
                new ShopEntry("grande_fiole@soin", 1_500L, 0L),
                new ShopEntry("petite_fiole", 200L, 50L),
                new ShopEntry("grande_fiole", 400L, 100L))));
    }

    private PriestShop() {}
}
