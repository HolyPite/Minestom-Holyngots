package org.example.mmo.economy.shop;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.minestom.server.component.DataComponents;
import net.minestom.server.entity.Player;
import net.minestom.server.event.inventory.InventoryPreClickEvent;
import net.minestom.server.inventory.Inventory;
import net.minestom.server.inventory.InventoryType;
import net.minestom.server.inventory.click.Click;
import net.minestom.server.item.ItemStack;
import net.minestom.server.item.Material;
import org.example.data.data_class.PlayerData;
import org.example.mmo.economy.Currency;
import org.example.mmo.item.GameItem;
import org.example.mmo.item.ItemRegistry;
import org.example.utils.TKit;
import org.example.utils.TextStyles;

import java.util.ArrayList;
import java.util.List;

public final class ShopGui {

    private static final int ITEMS_PER_PAGE = 45;

    // Navigation slots (row 6)
    private static final int SLOT_SEP_LEFT  = 45;
    private static final int SLOT_MODE      = 46;
    private static final int SLOT_SEP_MID1  = 47;
    private static final int SLOT_PREV      = 48;
    private static final int SLOT_PAGE      = 49;
    private static final int SLOT_NEXT      = 50;
    private static final int SLOT_SEP_MID2  = 51;
    private static final int SLOT_WALLET    = 52;
    private static final int SLOT_SEP_RIGHT = 53;

    private static final ItemStack SEPARATOR = ItemStack.of(Material.GRAY_STAINED_GLASS_PANE)
            .withCustomName(Component.empty());

    private final Player player;
    private final PlayerData data;
    private final ShopDefinition shop;
    private final Inventory inventory;
    private int     page     = 0;
    private boolean sellMode = false;

    public ShopGui(Player player, PlayerData data, ShopDefinition shop) {
        this.player    = player;
        this.data      = data;
        this.shop      = shop;
        this.inventory = new Inventory(InventoryType.CHEST_6_ROW,
                TextStyles.gradientBold(shop.title(), TextStyles.TITLE_START, TextStyles.TITLE_END));

        inventory.eventNode().addListener(InventoryPreClickEvent.class, this::handleClick);
        refresh();
        player.openInventory(inventory);
    }

    private List<ShopEntry> currentEntries() {
        List<ShopEntry> src = sellMode ? shop.sellableEntries() : shop.buyableEntries();
        int from = page * ITEMS_PER_PAGE;
        if (from >= src.size()) return List.of();
        return src.subList(from, Math.min(from + ITEMS_PER_PAGE, src.size()));
    }

    private int pageCount() {
        List<ShopEntry> src = sellMode ? shop.sellableEntries() : shop.buyableEntries();
        return Math.max(1, (int) Math.ceil(src.size() / (double) ITEMS_PER_PAGE));
    }

    private void refresh() {
        // Clear item slots
        for (int i = 0; i < ITEMS_PER_PAGE; i++) {
            inventory.setItemStack(i, ItemStack.AIR);
        }

        List<ShopEntry> entries = currentEntries();

        if (entries.isEmpty() && sellMode) {
            ItemStack msg = ItemStack.of(Material.BARRIER)
                    .withCustomName(TextStyles.gradientBold("Rien à vendre ici",
                            TextStyles.DANGER_START, TextStyles.DANGER_END)
                            .decoration(TextDecoration.ITALIC, false));
            inventory.setItemStack(22, msg);
        }

        for (int i = 0; i < entries.size(); i++) {
            ShopEntry entry = entries.get(i);
            GameItem gameItem = ItemRegistry.byId(entry.itemId());
            if (gameItem == null) continue;
            inventory.setItemStack(i, buildShopStack(gameItem, entry));
        }

        refreshNav();
    }

    private ItemStack buildShopStack(GameItem gameItem, ShopEntry entry) {
        ItemStack base = gameItem.toItemStack();

        List<Component> lore = new ArrayList<>();
        List<Component> existing = base.get(DataComponents.LORE);
        if (existing != null) lore.addAll(existing);

        lore.add(Component.empty());
        lore.add(Component.text("─────────────────────────", NamedTextColor.DARK_GRAY)
                .decoration(TextDecoration.ITALIC, false));

        if (!sellMode) {
            lore.add(Component.text("💰 Prix : ", NamedTextColor.GRAY)
                    .decoration(TextDecoration.ITALIC, false)
                    .append(Currency.formatComponent(entry.buyPrice())));
            lore.add(Component.text(" Clic gauche  → Acheter ×1", NamedTextColor.DARK_GRAY)
                    .decoration(TextDecoration.ITALIC, false));
            lore.add(Component.text(" Clic droit   → Acheter ×10", NamedTextColor.DARK_GRAY)
                    .decoration(TextDecoration.ITALIC, false));
            lore.add(Component.text(" Shift+clic   → Acheter ×64", NamedTextColor.DARK_GRAY)
                    .decoration(TextDecoration.ITALIC, false));
        } else {
            int inInventory = TKit.countItems(player, base);
            lore.add(Component.text("💰 Rachat : ", NamedTextColor.GRAY)
                    .decoration(TextDecoration.ITALIC, false)
                    .append(Currency.formatComponent(entry.sellPrice())));
            lore.add(Component.text(" En stock : " + inInventory + "×", NamedTextColor.DARK_GRAY)
                    .decoration(TextDecoration.ITALIC, false));
            lore.add(Component.text(" Clic gauche  → Vendre ×1", NamedTextColor.DARK_GRAY)
                    .decoration(TextDecoration.ITALIC, false));
            lore.add(Component.text(" Clic droit   → Vendre tout", NamedTextColor.DARK_GRAY)
                    .decoration(TextDecoration.ITALIC, false));
        }

        return base.with(DataComponents.LORE, lore);
    }

    private void refreshNav() {
        // Separators
        inventory.setItemStack(SLOT_SEP_LEFT,  SEPARATOR);
        inventory.setItemStack(SLOT_SEP_MID1,  SEPARATOR);
        inventory.setItemStack(SLOT_SEP_MID2,  SEPARATOR);
        inventory.setItemStack(SLOT_SEP_RIGHT, SEPARATOR);

        // Mode button — gradient name uses the action palette for buy (green→aqua) and primary for sell (gold→yellow)
        ItemStack modeBtn = sellMode
                ? ItemStack.of(Material.ORANGE_STAINED_GLASS_PANE)
                        .withCustomName(TextStyles.primary("✦ Mode : Vente")
                                .decoration(TextDecoration.ITALIC, false))
                : ItemStack.of(Material.LIME_STAINED_GLASS_PANE)
                        .withCustomName(TextStyles.action("✦ Mode : Achat")
                                .decoration(TextDecoration.ITALIC, false));
        inventory.setItemStack(SLOT_MODE, modeBtn);

        if (page > 0) {
            inventory.setItemStack(SLOT_PREV, ItemStack.of(Material.ARROW)
                    .withCustomName(TextStyles.primary("◄ Page précédente")
                            .decoration(TextDecoration.ITALIC, false)));
        } else {
            inventory.setItemStack(SLOT_PREV, SEPARATOR);
        }

        inventory.setItemStack(SLOT_PAGE, ItemStack.of(Material.PAPER)
                .withCustomName(TextStyles.title("Page " + (page + 1) + " / " + pageCount())
                        .decoration(TextDecoration.ITALIC, false)));

        if (page < pageCount() - 1) {
            inventory.setItemStack(SLOT_NEXT, ItemStack.of(Material.ARROW)
                    .withCustomName(TextStyles.primary("Page suivante ►")
                            .decoration(TextDecoration.ITALIC, false)));
        } else {
            inventory.setItemStack(SLOT_NEXT, SEPARATOR);
        }

        inventory.setItemStack(SLOT_WALLET, ItemStack.of(Material.GOLD_NUGGET)
                .withCustomName(TextStyles.primary("Bourse")
                        .decoration(TextDecoration.ITALIC, false))
                .with(DataComponents.LORE, List.of(
                        Component.text(Currency.format(data.currency), NamedTextColor.YELLOW)
                                .decoration(TextDecoration.ITALIC, false)
                )));
    }

    private void handleClick(InventoryPreClickEvent event) {
        event.setCancelled(true);
        if (event.getPlayer() != player) return;

        int slot = event.getSlot();

        if (slot < ITEMS_PER_PAGE) {
            handleItemClick(slot, event);
        } else {
            handleNavClick(slot);
        }
        refresh();
    }

    private void handleItemClick(int slot, InventoryPreClickEvent event) {
        List<ShopEntry> entries = currentEntries();
        if (slot >= entries.size()) return;

        ShopEntry entry = entries.get(slot);

        Click click = event.getClick();
        int qty;
        if (click instanceof Click.LeftShift || click instanceof Click.RightShift) {
            qty = 64;
        } else if (click instanceof Click.Right) {
            qty = sellMode ? Integer.MAX_VALUE : 10;
        } else {
            qty = 1;
        }

        if (sellMode) {
            ShopService.sell(player, data, entry, qty);
        } else {
            ShopService.buy(player, data, entry, qty);
        }
    }

    private void handleNavClick(int slot) {
        switch (slot) {
            case SLOT_MODE -> { sellMode = !sellMode; page = 0; }
            case SLOT_PREV -> { if (page > 0) page--; }
            case SLOT_NEXT -> { if (page < pageCount() - 1) page++; }
        }
    }
}
