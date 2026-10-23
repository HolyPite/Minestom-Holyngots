package org.example.mmo.loot;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.minestom.server.entity.Player;
import org.example.bootstrap.GameContext;
import org.example.data.data_class.PlayerData;
import org.example.mmo.item.GameItem;
import org.example.mmo.item.ItemRegistry;
import org.example.mmo.player.data.PendingItemService;

/** Hands a rolled {@link LootRoller.Drop} to a player: money to the wallet, items through {@link PendingItemService}. */
public final class LootDelivery {

    private LootDelivery() {}

    public static void give(Player player, LootRoller.Drop drop) {
        if (!player.isOnline()) return;
        PlayerData data = GameContext.get().playerDataService().get(player);
        if (data != null) data.currency += drop.copper();
        int setAside = 0;
        for (String id : drop.items()) {
            GameItem item = ItemRegistry.byId(id);
            if (item != null && !PendingItemService.give(player, item)) setAside++;
        }
        Component msg = Component.text("Tu reçois : ", NamedTextColor.GREEN).append(LootText.describe(drop.copper(), drop.items()));
        if (setAside > 0) {
            msg = msg.append(Component.text(" (inventaire plein : " + setAside + " mis de côté)", NamedTextColor.YELLOW));
        }
        player.sendMessage(msg);
    }
}
