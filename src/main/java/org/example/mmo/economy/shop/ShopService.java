package org.example.mmo.economy.shop;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.minestom.server.entity.Player;
import net.minestom.server.event.Event;
import net.minestom.server.event.EventNode;
import net.minestom.server.event.item.PickupItemEvent;
import net.minestom.server.event.player.PlayerUseItemEvent;
import net.minestom.server.inventory.PlayerInventory;
import net.minestom.server.item.ItemStack;
import org.example.bootstrap.GameContext;
import org.example.data.data_class.PlayerData;
import org.example.mmo.economy.Currency;
import org.example.mmo.item.GameItem;
import org.example.mmo.item.ItemDelivery;
import org.example.mmo.item.ItemRegistry;
import org.example.mmo.item.ItemUtils;
import org.example.utils.TKit;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class ShopService {

    private static final Logger LOGGER = LoggerFactory.getLogger(ShopService.class);
    private static final Map<UUID, ShopGui> OPEN_SHOPS = new ConcurrentHashMap<>();

    private ShopService() {}

    public static void init(EventNode<Event> eventNode) {
        // Auto-convert currency items on pickup
        eventNode.addListener(PickupItemEvent.class, event -> {
            if (!(event.getLivingEntity() instanceof Player player)) return;

            String itemId = ItemUtils.getId(event.getItemEntity().getItemStack());
            if (itemId == null) return;

            long value = Currency.itemValue(itemId);
            if (value <= 0) return;

            event.setCancelled(true);

            PlayerData data = GameContext.get().playerDataService().get(player);
            if (data == null) return;

            int amount = event.getItemEntity().getItemStack().amount();
            long total = value * amount;
            data.currency += total;
            event.getItemEntity().remove();

            player.sendActionBar(Component.text("+" + Currency.format(total), NamedTextColor.GOLD)
                    .decoration(TextDecoration.ITALIC, false));
        });

        // Manual deposit: right-click with coin in hand
        eventNode.addListener(PlayerUseItemEvent.class, event -> {
            Player player = event.getPlayer();
            String itemId = ItemUtils.getId(event.getItemStack());
            if (itemId == null || !Currency.isCurrencyItem(itemId)) return;

            event.setCancelled(true);
            PlayerData data = GameContext.get().playerDataService().get(player);
            if (data == null) return;

            depositCurrencyFromInventory(player, data);
        });
    }

    public static void depositCurrencyFromInventory(Player player, PlayerData data) {
        PlayerInventory inv = player.getInventory();
        long total = 0;

        for (int i = 0; i < inv.getSize(); i++) {
            ItemStack stack = inv.getItemStack(i);
            String id = ItemUtils.getId(stack);
            if (id == null) continue;
            long value = Currency.itemValue(id);
            if (value <= 0) continue;

            total += value * stack.amount();
            inv.setItemStack(i, ItemStack.AIR);
        }

        if (total <= 0) return;

        data.currency += total;
        player.sendActionBar(Component.text("Pièces déposées : +" + Currency.format(total), NamedTextColor.GOLD)
                .decoration(TextDecoration.ITALIC, false));
        player.playSound(net.kyori.adventure.sound.Sound.sound(
                net.kyori.adventure.key.Key.key("entity.experience_orb.pickup"),
                net.kyori.adventure.sound.Sound.Source.PLAYER, 1f, 1.2f));
    }

    public static void open(Player player, PlayerData data, String shopId) {
        ShopRegistry.byId(shopId).ifPresent(shop ->
                OPEN_SHOPS.put(player.getUuid(), new ShopGui(player, data, shop))
        );
    }

    public static void buy(Player player, PlayerData data, ShopEntry entry, int requestedQty) {
        if (!entry.isBuyable()) return;
        GameItem item = ItemRegistry.byId(entry.itemId());
        if (item == null) {
            LOGGER.warn("Shop buy: unknown item '{}'", entry.itemId());
            return;
        }

        long maxAffordable = data.currency / entry.buyPrice();
        int qty = (int) Math.min(requestedQty, Math.min(maxAffordable, 64L));

        if (qty <= 0) {
            player.sendActionBar(Component.text("Pas assez de monnaie !", NamedTextColor.RED)
                    .decoration(TextDecoration.ITALIC, false));
            return;
        }

        data.currency -= entry.buyPrice() * qty;
        ItemDelivery.giveOrDrop(player, item.toItemStack().withAmount(qty),
                player.getInstance(), player.getPosition());

        player.sendActionBar(Component.text("Acheté " + qty + "× ", NamedTextColor.GREEN)
                .decoration(TextDecoration.ITALIC, false)
                .append(item.displayName.decoration(TextDecoration.ITALIC, false))
                .append(Component.text("  (" + Currency.format(entry.buyPrice() * qty) + ")", NamedTextColor.GRAY)
                        .decoration(TextDecoration.ITALIC, false)));
    }

    public static void sell(Player player, PlayerData data, ShopEntry entry, int requestedQty) {
        if (!entry.isSellable()) return;
        GameItem item = ItemRegistry.byId(entry.itemId());
        if (item == null) {
            LOGGER.warn("Shop sell: unknown item '{}'", entry.itemId());
            return;
        }

        ItemStack ref = item.toItemStack();
        int inInventory = TKit.countItems(player, ref);
        int qty = Math.min(requestedQty, inInventory);

        if (qty <= 0) {
            player.sendActionBar(Component.text("Vous n'avez pas cet item.", NamedTextColor.RED)
                    .decoration(TextDecoration.ITALIC, false));
            return;
        }

        removeItems(player, entry.itemId(), qty);
        data.currency += entry.sellPrice() * qty;

        player.sendActionBar(Component.text("Vendu " + qty + "× ", NamedTextColor.GREEN)
                .decoration(TextDecoration.ITALIC, false)
                .append(item.displayName.decoration(TextDecoration.ITALIC, false))
                .append(Component.text("  (+" + Currency.format(entry.sellPrice() * qty) + ")", NamedTextColor.GOLD)
                        .decoration(TextDecoration.ITALIC, false)));
    }

    private static void removeItems(Player player, String itemId, int amount) {
        PlayerInventory inv = player.getInventory();
        int remaining = amount;
        for (int i = 0; i < inv.getSize() && remaining > 0; i++) {
            ItemStack slot = inv.getItemStack(i);
            if (!itemId.equals(ItemUtils.getId(slot))) continue;
            int take = Math.min(remaining, slot.amount());
            remaining -= take;
            inv.setItemStack(i, slot.amount() > take ? slot.withAmount(slot.amount() - take) : ItemStack.AIR);
        }
    }
}
