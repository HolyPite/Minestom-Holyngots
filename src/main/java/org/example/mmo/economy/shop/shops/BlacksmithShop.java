package org.example.mmo.economy.shop.shops;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.example.mmo.economy.shop.ShopDefinition;
import org.example.mmo.economy.shop.ShopEntry;
import org.example.mmo.economy.shop.ShopRegistry;
import org.example.mmo.item.gear.ArmorPiece;
import org.example.mmo.item.gear.ArmorWeight;
import org.example.mmo.item.gear.WeaponFamily;

import java.util.ArrayList;
import java.util.List;

/** The Forge: the common and uncommon steps of the gear catalogue (design {@code equipement.md} §5); buys back at 25 %. */
public final class BlacksmithShop {

    public static final String ID;
    /** Buy prices in copper, by rarity step (common, uncommon). */
    private static final long[] WEAPON_PRICE = {2_000L, 6_000L};
    private static final long[] ARMOR_PRICE = {1_000L, 3_000L};

    static {
        ID = "blacksmith_shop";
        List<ShopEntry> entries = new ArrayList<>();
        for (int step = 0; step < 2; step++) {
            for (WeaponFamily family : WeaponFamily.values()) {
                entries.add(new ShopEntry(family.steps.get(step).id(), WEAPON_PRICE[step], WEAPON_PRICE[step] / 4));
            }
        }
        for (int step = 0; step < 2; step++) {
            for (ArmorWeight weight : ArmorWeight.values()) {
                for (ArmorPiece piece : ArmorPiece.values()) {
                    entries.add(new ShopEntry(org.example.mmo.item.gear.GearCatalog.armorId(weight, step, piece),
                            ARMOR_PRICE[step], ARMOR_PRICE[step] / 4));
                }
            }
        }
        // Bags are not bought back: selling one would throw away what it holds.
        entries.add(new ShopEntry("besace_recrue", 3_000L, 0L));
        entries.add(new ShopEntry("sacoche_guilde", 9_000L, 0L));
        ShopRegistry.registerShop(new ShopDefinition(ID, Component.text("Forge de la Guilde", NamedTextColor.YELLOW), entries));
    }

    private BlacksmithShop() {}
}
