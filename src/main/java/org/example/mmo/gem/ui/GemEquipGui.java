package org.example.mmo.gem.ui;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.minestom.server.component.DataComponents;
import net.minestom.server.entity.Player;
import net.minestom.server.event.inventory.InventoryPreClickEvent;
import net.minestom.server.inventory.Inventory;
import net.minestom.server.inventory.InventoryType;
import net.minestom.server.inventory.PlayerInventory;
import net.minestom.server.item.ItemStack;
import net.minestom.server.item.Material;
import org.example.bootstrap.GameContext;
import org.example.data.data_class.PlayerData;
import org.example.mmo.gem.GemLoadoutService;
import org.example.mmo.gem.GemRegistry;
import org.example.mmo.gem.GemType;
import org.example.mmo.item.GameItem;
import org.example.mmo.item.ItemRegistry;
import org.example.mmo.item.ItemUtils;
import org.example.utils.TextStyles;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The gem loadout panel (a CHEST_5_ROW GUI).
 *
 * <pre>
 *  row1 (0-8)   : type headers  🟥🟥 🟦🟦 🟨🟨🟨🟨  + title
 *  row2 (9-16)  : the 8 equip slots (loadout 0-7)     + help
 *  row3 (18-26) : separator                            "Tes joyaux"
 *  row4-5 (27-44): gems available in the inventory (clic = équiper)
 * </pre>
 *
 * <p>Click model mirrors ShopGui: every click reaching the inventory node is cancelled, and we act
 * by slot — so the player can't move items, only equip via the curated list and unequip via the slots.</p>
 */
public final class GemEquipGui {

    private static final int EQUIP_SLOT_BASE = 9;   // loadout slot 0 → display slot 9
    private static final int LIST_BASE = 27;
    private static final int LIST_MAX = 18;

    private static final ItemStack FILLER = ItemStack.of(Material.BLACK_STAINED_GLASS_PANE)
            .withCustomName(Component.empty());

    private GemEquipGui() {}

    public static void open(Player player) {
        Inventory inv = new Inventory(InventoryType.CHEST_5_ROW, TextStyles.titleInv("Joyaux équipés"));
        Map<Integer, String> listing = new HashMap<>();
        refresh(inv, player, listing);

        inv.eventNode().addListener(InventoryPreClickEvent.class, event -> {
            event.setCancelled(true);
            if (!event.getPlayer().getUuid().equals(player.getUuid())) return;
            int slot = event.getSlot();
            if (slot >= EQUIP_SLOT_BASE && slot < EQUIP_SLOT_BASE + GemLoadoutService.SLOT_COUNT) {
                GemLoadoutService.unequip(player, slot - EQUIP_SLOT_BASE);
                refresh(inv, player, listing);
            } else if (listing.containsKey(slot)) {
                GemLoadoutService.equip(player, listing.get(slot));
                refresh(inv, player, listing);
            }
        });

        player.openInventory(inv);
    }

    private static void refresh(Inventory inv, Player player, Map<Integer, String> listing) {
        listing.clear();
        for (int i = 0; i < inv.getSize(); i++) inv.setItemStack(i, FILLER);

        int unlocked = unlockedSlots(player);

        // Row 1 — headers
        inv.setItemStack(0, header(Material.RED_STAINED_GLASS_PANE, "Actif"));
        inv.setItemStack(1, header(Material.RED_STAINED_GLASS_PANE, "Actif"));
        inv.setItemStack(2, header(Material.BLUE_STAINED_GLASS_PANE, "Passif"));
        inv.setItemStack(3, header(Material.BLUE_STAINED_GLASS_PANE, "Passif"));
        inv.setItemStack(4, header(Material.YELLOW_STAINED_GLASS_PANE, "Libre"));
        inv.setItemStack(5, header(Material.YELLOW_STAINED_GLASS_PANE, "Libre"));
        inv.setItemStack(6, header(Material.YELLOW_STAINED_GLASS_PANE, "Libre"));
        inv.setItemStack(7, header(Material.YELLOW_STAINED_GLASS_PANE, "Libre"));
        inv.setItemStack(8, titleItem());

        // Row 2 — equip slots
        for (int loadout = 0; loadout < GemLoadoutService.SLOT_COUNT; loadout++) {
            int display = EQUIP_SLOT_BASE + loadout;
            if (loadout >= unlocked) {
                inv.setItemStack(display, lockedSlot());
                continue;
            }
            String gemId = GemLoadoutService.equippedGemId(player, loadout);
            GameItem gi = gemId == null ? null : ItemRegistry.byId(gemId);
            if (gi != null) {
                inv.setItemStack(display, withKeyHint(gi.toItemStack(), GemLoadoutService.hotbarKeyFor(player, loadout)));
            } else {
                inv.setItemStack(display, emptySlot(loadout));
            }
        }
        inv.setItemStack(17, helpItem());

        // Row 3 — separator + label
        inv.setItemStack(22, label("Tes joyaux"));

        // Rows 4-5 — gems in inventory
        PlayerInventory playerInv = player.getInventory();
        int placed = 0;
        for (int i = 0; i < playerInv.getSize() && placed < LIST_MAX; i++) {
            ItemStack stack = playerInv.getItemStack(i);
            if (stack.isAir()) continue;
            String id = ItemUtils.getId(stack);
            if (!GemRegistry.isGem(id)) continue;
            int display = LIST_BASE + placed;
            inv.setItemStack(display, stack);
            listing.put(display, id);
            placed++;
        }
    }

    private static ItemStack withKeyHint(ItemStack stack, int hotbarKey) {
        if (hotbarKey <= 0) return stack;
        List<Component> existing = stack.get(DataComponents.LORE);
        List<Component> lore = existing != null ? new ArrayList<>(existing) : new ArrayList<>();
        lore.add(Component.empty());
        lore.add(Component.text("▸ Touche [" + hotbarKey + "] pour lancer", NamedTextColor.YELLOW)
                .decoration(TextDecoration.ITALIC, false));
        return stack.with(DataComponents.LORE, lore);
    }

    private static int unlockedSlots(Player player) {
        PlayerData data = GameContext.get().playerDataService().get(player);
        if (data == null) return GemLoadoutService.SLOT_COUNT;
        return Math.max(0, Math.min(GemLoadoutService.SLOT_COUNT, data.unlockedGemSlots));
    }

    private static ItemStack header(Material material, String type) {
        return ItemStack.of(material)
                .withCustomName(Component.text(type, NamedTextColor.WHITE, TextDecoration.BOLD)
                        .decoration(TextDecoration.ITALIC, false));
    }

    private static ItemStack emptySlot(int loadout) {
        GemType type = GemLoadoutService.slotType(loadout);
        Material material = switch (type == null ? GemType.PASSIF : type) {
            case ACTIF -> Material.RED_STAINED_GLASS_PANE;
            case PASSIF -> Material.BLUE_STAINED_GLASS_PANE;
        };
        if (type == null) material = Material.YELLOW_STAINED_GLASS_PANE;
        String label = type == null ? "Libre" : (type == GemType.ACTIF ? "Actif" : "Passif");
        return ItemStack.of(material)
                .withCustomName(Component.text("Slot " + label + " (vide)", NamedTextColor.GRAY)
                        .decoration(TextDecoration.ITALIC, false));
    }

    private static ItemStack lockedSlot() {
        return ItemStack.of(Material.BARRIER)
                .withCustomName(Component.text("Slot verrouillé", NamedTextColor.DARK_RED)
                        .decoration(TextDecoration.ITALIC, false))
                .with(DataComponents.LORE, List.of(
                        Component.text("Débloqué par la progression (rituels).", NamedTextColor.GRAY)
                                .decoration(TextDecoration.ITALIC, false)));
    }

    private static ItemStack titleItem() {
        return ItemStack.of(Material.AMETHYST_CLUSTER)
                .withCustomName(TextStyles.titleInv("Joyaux").decoration(TextDecoration.ITALIC, false));
    }

    private static ItemStack helpItem() {
        return ItemStack.of(Material.BOOK)
                .withCustomName(Component.text("Aide", NamedTextColor.YELLOW)
                        .decoration(TextDecoration.ITALIC, false))
                .with(DataComponents.LORE, List.of(
                        Component.text("Clic sur un joyau ci-dessous → équiper.", NamedTextColor.GRAY)
                                .decoration(TextDecoration.ITALIC, false),
                        Component.text("Clic sur un joyau équipé → retirer.", NamedTextColor.GRAY)
                                .decoration(TextDecoration.ITALIC, false),
                        Component.empty(),
                        Component.text("Actifs : les touches de droite de ta hotbar", NamedTextColor.GRAY)
                                .decoration(TextDecoration.ITALIC, false),
                        Component.text("les lancent (ton arme reste en main).", NamedTextColor.GRAY)
                                .decoration(TextDecoration.ITALIC, false),
                        Component.empty(),
                        Component.text("Impossible en combat (8s après un dégât).", NamedTextColor.RED)
                                .decoration(TextDecoration.ITALIC, false)));
    }

    private static ItemStack label(String text) {
        return ItemStack.of(Material.PAPER)
                .withCustomName(TextStyles.primaryInv(text).decoration(TextDecoration.ITALIC, false));
    }
}
