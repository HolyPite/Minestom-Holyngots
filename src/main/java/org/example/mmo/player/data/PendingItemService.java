package org.example.mmo.player.data;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.minestom.server.MinecraftServer;
import net.minestom.server.entity.Player;
import net.minestom.server.timer.TaskSchedule;
import org.example.bootstrap.GameContext;
import org.example.data.data_class.PlayerData;
import net.minestom.server.item.ItemStack;
import org.example.mmo.alchemy.ItemRefs;
import org.example.mmo.item.GameItem;
import org.example.mmo.item.ItemRegistry;
import org.example.mmo.player.death.PlayerDeathService;

import java.util.Iterator;

/**
 * Gives items without ever dropping them on the ground: what does not fit in the inventory is kept
 * in {@link PlayerData#pendingItems} (persisted) and handed over as soon as a slot frees up.
 */
public final class PendingItemService {

    private PendingItemService() {}

    public static void init() {
        MinecraftServer.getSchedulerManager().buildTask(PendingItemService::deliverAll)
                .repeat(TaskSchedule.seconds(1)).schedule();
    }

    /** @return true if the item went straight into the inventory, false if it was set aside */
    public static boolean give(Player player, GameItem item) {
        return give(player, item.id);
    }

    /**
     * @param ref an {@link ItemRefs} reference: an item id, or {@code id@liquid} for a filled vial
     * @return true if the item went straight into the inventory, false if it was set aside (or is unknown)
     */
    public static boolean give(Player player, String ref) {
        ItemStack stack = ItemRefs.stack(ref, 1);
        if (stack == null) return false;
        if (player.getInventory().addItemStack(stack)) return true;
        PlayerData data = GameContext.get().playerDataService().get(player);
        if (data == null) return false;   // no data loaded: nowhere safe to keep it
        data.pendingItems.add(ref);
        return false;
    }

    public static int pendingCount(Player player) {
        PlayerData data = GameContext.get().playerDataService().get(player);
        return data == null ? 0 : data.pendingItems.size();
    }

    private static void deliverAll() {
        for (Player player : MinecraftServer.getConnectionManager().getOnlinePlayers()) {
            if (PlayerDeathService.isDying(player)) continue;
            PlayerData data = GameContext.get().playerDataService().get(player);
            if (data == null || data.pendingItems.isEmpty()) continue;
            int given = 0;
            for (Iterator<String> it = data.pendingItems.iterator(); it.hasNext(); ) {
                ItemStack stack = ItemRefs.stack(it.next(), 1);
                if (stack == null) {
                    it.remove();
                    continue;
                }
                if (!player.getInventory().addItemStack(stack)) break;
                it.remove();
                given++;
            }
            if (given > 0) {
                player.sendActionBar(Component.text(given + " objet(s) mis de côté rendu(s)"
                        + (data.pendingItems.isEmpty() ? "" : " — encore " + data.pendingItems.size() + " en attente"),
                        NamedTextColor.GREEN));
            }
        }
    }
}
