package org.example.mmo.npc.npcs;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.minestom.server.coordinate.Pos;
import org.example.mmo.economy.shop.ShopDefinition;
import org.example.mmo.economy.shop.ShopEntry;
import org.example.mmo.economy.shop.ShopRegistry;
import org.example.mmo.npc.NPC;
import org.example.mmo.npc.NpcRegistry;

import java.util.List;

public final class BlacksmithNpc {
    public static final NPC INSTANCE;

    static {
        INSTANCE = new NPC(
                "blacksmith",
                Component.text("Forgeron", NamedTextColor.YELLOW),
                new Pos(3, 40, 3, 270, 0),
                List.of(
                        Component.text("Besoin d'équipement ? J'ai ce qu'il faut."),
                        Component.text("Une bonne lame peut vous sauver la mise.")
                )
        );
        NpcRegistry.register(INSTANCE);

        ShopDefinition shop = new ShopDefinition(
                "blacksmith_shop",
                Component.text("Forgeron — Boutique", NamedTextColor.YELLOW),
                List.of(
                        new ShopEntry("copper_coin",  1, 0L,   1L),
                        new ShopEntry("silver_coin",  1, 0L, 100L),
                        new ShopEntry("gold_coin",    1, 0L, 10_000L)
                )
        );
        ShopRegistry.register("blacksmith", shop);
    }

    private BlacksmithNpc() {}
}
