package org.example.mmo.player.settings;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.minestom.server.component.DataComponents;
import net.minestom.server.entity.Player;
import net.minestom.server.event.inventory.InventoryPreClickEvent;
import net.minestom.server.inventory.Inventory;
import net.minestom.server.inventory.InventoryType;
import net.minestom.server.item.ItemStack;
import net.minestom.server.item.Material;
import org.example.bootstrap.GameContext;
import org.example.data.data_class.PlayerData;
import org.example.mmo.bag.BagToggle;
import org.example.mmo.bag.BagTuning;
import org.example.mmo.bag.DigestRank;
import org.example.mmo.item.datas.Rarity;
import org.example.mmo.loot.LootText;
import org.example.utils.TextStyles;
import org.example.utils.UiTheme;

import java.util.ArrayList;
import java.util.List;

/** Player options panel, opened from the {@code settings} player-menu entry. Choices persist on {@link PlayerData}. */
public final class SettingsGui {

    private static final int SLOT_DOUBLE_TAP = 4;
    /** Bag powers, second row (design sacs.md §4). */
    private static final int SLOT_BAG_FIRST = 10;

    private SettingsGui() {}

    public static void open(Player player) {
        PlayerData data = GameContext.get().playerDataService().get(player);
        if (data == null) return;
        Inventory inv = new Inventory(InventoryType.CHEST_2_ROW, TextStyles.titleInv("Options"));
        render(inv, data);

        inv.eventNode().addListener(InventoryPreClickEvent.class, event -> {
            event.setCancelled(true);
            if (!event.getPlayer().getUuid().equals(player.getUuid())) return;
            int slot = event.getSlot();
            if (slot == SLOT_DOUBLE_TAP) {
                data.doubleTapDodge = data.doubleTapDodge.next();
            } else {
                switch (slot - SLOT_BAG_FIRST) {
                    case 0 -> data.bagQuickOpen = data.bagQuickOpen.next();
                    case 1 -> data.bagMagnet = data.bagMagnet.next();
                    case 2 -> data.bagStore = data.bagStore.next();
                    case 3 -> data.bagSort = data.bagSort.next();
                    case 4 -> data.bagBelt = data.bagBelt.next();
                    case 5 -> data.bagQuickSearch = data.bagQuickSearch.next();
                    case 6 -> data.bagDigest = data.bagDigest.next();
                    default -> { return; }
                }
            }
            render(inv, data);
        });

        player.openInventory(inv);
    }

    private static void render(Inventory inv, PlayerData data) {
        for (int i = 0; i < inv.getSize(); i++) inv.setItemStack(i, UiTheme.FILLER);
        inv.setItemStack(SLOT_DOUBLE_TAP, doubleTapButton(data.doubleTapDodge));
        BagTuning t = BagTuning.get();
        inv.setItemStack(SLOT_BAG_FIRST, toggle(Material.BUNDLE, "Sac : ouverture rapide", data.bagQuickOpen,
                "Accroupi + F ouvre le sac porté.", null));
        inv.setItemStack(SLOT_BAG_FIRST + 1, toggle(Material.IRON_NUGGET, "Sac : aimant", data.bagMagnet,
                "Les objets proches glissent vers toi.", Rarity.UNCOMMON));
        inv.setItemStack(SLOT_BAG_FIRST + 2, toggle(Material.HOPPER, "Sac : rangement auto", data.bagStore,
                "Un objet ramassé dont une copie est dans le sac y va directement.", t.powers.store));
        inv.setItemStack(SLOT_BAG_FIRST + 3, toggle(Material.COMPARATOR, "Sac : tri à la fermeture", data.bagSort,
                "Le sac se range tout seul quand tu le fermes.", t.powers.sort));
        inv.setItemStack(SLOT_BAG_FIRST + 4, toggle(Material.POTION, "Sac : fioles de ceinture", data.bagBelt,
                "Accroupi + clic droit boit une potion de soin du sac.", t.powers.belt));
        inv.setItemStack(SLOT_BAG_FIRST + 5, toggle(Material.CHEST, "Sac : fouille rapide", data.bagQuickSearch,
                "Accroupi + clic droit sur un coffre ou un cadavre prend tout.", t.powers.quickSearch));
        inv.setItemStack(SLOT_BAG_FIRST + 6, digestButton(data.bagDigest, t.powers.digest));
    }

    private static ItemStack toggle(Material icon, String title, BagToggle value, String what, Rarity from) {
        List<Component> lore = new ArrayList<>();
        lore.add(line(what, NamedTextColor.GRAY));
        if (from != null) lore.add(line("À partir d'un sac " + LootText.rarityLabel(from) + ".", NamedTextColor.DARK_GRAY));
        lore.add(Component.empty());
        lore.add(line(value.on() ? "▶ Actif" : "▶ Coupé", value.on() ? NamedTextColor.GREEN : NamedTextColor.RED));
        lore.add(Component.empty());
        lore.add(line("▸ Cliquer pour changer", NamedTextColor.YELLOW));
        Component name = (value.on() ? TextStyles.actionInv(title) : TextStyles.primaryInv(title)).decoration(TextDecoration.ITALIC, false);
        return ItemStack.of(icon).withCustomName(name).with(DataComponents.LORE, lore);
    }

    private static ItemStack digestButton(DigestRank current, Rarity from) {
        List<Component> lore = new ArrayList<>();
        lore.add(line("Les objets ramassés jusqu'à ce rang", NamedTextColor.GRAY));
        lore.add(line("deviennent des pièces, sans prendre de place.", NamedTextColor.GRAY));
        lore.add(line("À partir d'un sac " + LootText.rarityLabel(from) + ".", NamedTextColor.DARK_GRAY));
        lore.add(Component.empty());
        for (DigestRank rank : DigestRank.values()) {
            boolean active = rank == current;
            lore.add(line((active ? "▶ " : "  ") + rank.label, active ? NamedTextColor.GREEN : NamedTextColor.DARK_GRAY));
        }
        lore.add(Component.empty());
        lore.add(line("▸ Cliquer pour changer", NamedTextColor.YELLOW));
        Component name = (current == DigestRank.AUCUNE ? TextStyles.primaryInv("Sac : digestion") : TextStyles.actionInv("Sac : digestion"))
                .decoration(TextDecoration.ITALIC, false);
        return ItemStack.of(Material.ROTTEN_FLESH).withCustomName(name).with(DataComponents.LORE, lore);
    }

    private static ItemStack doubleTapButton(DoubleTapDodge current) {
        List<Component> lore = new ArrayList<>();
        lore.add(line("Esquiver en tapant deux fois une touche", NamedTextColor.GRAY));
        lore.add(line("de déplacement.", NamedTextColor.GRAY));
        lore.add(Component.empty());
        for (DoubleTapDodge mode : DoubleTapDodge.values()) {
            boolean active = mode == current;
            lore.add(line((active ? "▶ " : "  ") + mode.label, active ? NamedTextColor.GREEN : NamedTextColor.DARK_GRAY));
        }
        lore.add(Component.empty());
        lore.add(line(current.description, NamedTextColor.WHITE));
        lore.add(Component.empty());
        lore.add(line("▸ Cliquer pour changer", NamedTextColor.YELLOW));
        Component name = (current == DoubleTapDodge.OFF ? TextStyles.primaryInv("Esquive double-tap")
                : TextStyles.actionInv("Esquive double-tap")).decoration(TextDecoration.ITALIC, false);
        return ItemStack.of(Material.FEATHER).withCustomName(name).with(DataComponents.LORE, lore);
    }

    private static Component line(String text, NamedTextColor color) {
        return Component.text(text, color).decoration(TextDecoration.ITALIC, false);
    }
}
