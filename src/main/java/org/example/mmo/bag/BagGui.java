package org.example.mmo.bag;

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
import org.example.bootstrap.GameContext;
import org.example.data.data_class.PlayerData;
import org.example.mmo.item.GameItem;
import org.example.mmo.item.datas.Rarity;
import org.example.mmo.loot.LootText;
import org.example.utils.TextStyles;
import org.example.utils.UiTheme;

import java.util.ArrayList;
import java.util.List;

/**
 * The Journal's « Sac » window (design {@code sacs.md} §2): the bag slots on top (the first one usable for now), what
 * the worn bag can do in the middle, the bags of the inventory below. Click a bag below = wear it; click the worn one
 * = open it; shift-click it = take it off.
 */
public final class BagGui {

    private static final int FIRST_CELL = 2;
    private static final int CELLS = 5;
    private static final int INFO = 13;
    private static final int FIRST_BAG = 18;

    private BagGui() {}

    public static void open(Player player) {
        PlayerData data = GameContext.get().playerDataService().get(player);
        if (data == null) return;
        Inventory inv = new Inventory(InventoryType.CHEST_3_ROW, TextStyles.titleInv("Sac"));
        int[] invSlots = new int[9];
        render(player, data, inv, invSlots);
        inv.eventNode().addListener(InventoryPreClickEvent.class, event -> {
            event.setCancelled(true);
            if (!event.getPlayer().getUuid().equals(player.getUuid()) || event.getInventory() != inv) return;
            int slot = event.getSlot();
            boolean shift = event.getClick() instanceof Click.LeftShift || event.getClick() instanceof Click.RightShift;
            if (slot == FIRST_CELL && BagService.worn(player) != null) {
                if (shift) {
                    BagService.takeOff(player);
                    render(player, data, inv, invSlots);
                } else {
                    BagService.open(player);
                }
            } else if (slot >= FIRST_BAG && slot < FIRST_BAG + 9 && invSlots[slot - FIRST_BAG] >= 0) {
                BagService.wear(player, invSlots[slot - FIRST_BAG]);
                render(player, data, inv, invSlots);
            }
        });
        player.openInventory(inv);
    }

    private static void render(Player player, PlayerData data, Inventory inv, int[] invSlots) {
        for (int i = 0; i < inv.getSize(); i++) inv.setItemStack(i, UiTheme.FILLER);
        GameItem worn = BagService.worn(player);
        for (int c = 0; c < CELLS; c++) {
            if (c == 0) {
                inv.setItemStack(FIRST_CELL, worn == null ? emptyCell() : wornCell(data));
            } else if (c < data.bagSlots) {
                inv.setItemStack(FIRST_CELL + c, emptyCell());
            } else {
                inv.setItemStack(FIRST_CELL + c, lockedCell());
            }
        }
        inv.setItemStack(INFO, info(worn, data));
        java.util.Arrays.fill(invSlots, -1);
        int shown = 0;
        for (int s = 0; s < player.getInventory().getSize() && shown < 9; s++) {
            ItemStack stack = player.getInventory().getItemStack(s);
            if (!Bags.isBag(stack)) continue;
            List<Component> lore = new ArrayList<>(stack.get(DataComponents.LORE, List.of()));
            lore.add(Component.empty());
            lore.add(line("▸ Cliquer pour le porter", NamedTextColor.YELLOW));
            inv.setItemStack(FIRST_BAG + shown, stack.with(DataComponents.LORE, lore));
            invSlots[shown++] = s;
        }
    }

    private static ItemStack wornCell(PlayerData data) {
        ItemStack stack = Bags.toStack(data.bags.getFirst());
        List<Component> lore = new ArrayList<>(stack.get(DataComponents.LORE, List.of()));
        lore.add(Component.empty());
        lore.add(line("▸ Cliquer pour l'ouvrir (ou accroupi + F)", NamedTextColor.YELLOW));
        lore.add(line("▸ Maj + clic pour le retirer", NamedTextColor.YELLOW));
        return stack.with(DataComponents.LORE, lore);
    }

    private static ItemStack emptyCell() {
        return ItemStack.of(Material.LIGHT_GRAY_STAINED_GLASS_PANE)
                .withCustomName(TextStyles.primaryInv("Case Sac").decoration(TextDecoration.ITALIC, false))
                .with(DataComponents.LORE, List.of(line("Clique un sac de ton inventaire,", NamedTextColor.GRAY),
                        line("en bas, pour le porter ici.", NamedTextColor.GRAY)));
    }

    private static ItemStack lockedCell() {
        return ItemStack.of(Material.BARRIER)
                .withCustomName(line("Case verrouillée", NamedTextColor.DARK_GRAY))
                .with(DataComponents.LORE, List.of(line("D'autres cases viendront avec les rangs.", NamedTextColor.GRAY)));
    }

    private static ItemStack info(GameItem worn, PlayerData data) {
        BagTuning t = BagTuning.get();
        Rarity r = worn == null ? null : worn.rarity;
        List<Component> lore = new ArrayList<>();
        double magnet = r == null ? 0 : t.magnet(r);
        lore.add(power(magnet > 0, "Aimant" + (magnet > 0 ? " (" + LootText.number(magnet) + " blocs)" : ""), Rarity.UNCOMMON, data.bagMagnet.on()));
        lore.add(power(BagTuning.reaches(r, t.powers.store), "Rangement auto", t.powers.store, data.bagStore.on()));
        lore.add(power(BagTuning.reaches(r, t.powers.sort), "Tri à la fermeture", t.powers.sort, data.bagSort.on()));
        lore.add(power(BagTuning.reaches(r, t.powers.belt), "Fioles de ceinture (accroupi + clic droit)", t.powers.belt, data.bagBelt.on()));
        lore.add(power(BagTuning.reaches(r, t.powers.quickSearch), "Fouille rapide (accroupi + clic droit sur un coffre)", t.powers.quickSearch, data.bagQuickSearch.on()));
        lore.add(power(BagTuning.reaches(r, t.powers.digest), "Digestion (" + data.bagDigest.label.toLowerCase() + ")", t.powers.digest,
                data.bagDigest != DigestRank.AUCUNE));
        lore.add(Component.empty());
        lore.add(line("Les pouvoirs se règlent dans Options.", NamedTextColor.DARK_GRAY));
        return ItemStack.of(Material.BOOK)
                .withCustomName(TextStyles.primaryInv(worn == null ? "Aucun sac porté" : "Pouvoirs du sac").decoration(TextDecoration.ITALIC, false))
                .with(DataComponents.LORE, lore);
    }

    private static Component power(boolean has, String name, Rarity from, boolean on) {
        if (!has) return line("✘ " + name + " — sac " + LootText.rarityLabel(from), NamedTextColor.DARK_GRAY);
        return line((on ? "✔ " : "○ ") + name + (on ? "" : " (coupé)"), on ? NamedTextColor.GREEN : NamedTextColor.GRAY);
    }

    private static Component line(String text, NamedTextColor colour) {
        return Component.text(text, colour).decoration(TextDecoration.ITALIC, false);
    }
}
