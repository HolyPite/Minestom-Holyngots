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
import org.example.utils.TextStyles;
import org.example.utils.UiTheme;

import java.util.ArrayList;
import java.util.List;

/** Player options panel, opened from the {@code settings} player-menu entry. Choices persist on {@link PlayerData}. */
public final class SettingsGui {

    private static final int SLOT_DOUBLE_TAP = 4;

    private SettingsGui() {}

    public static void open(Player player) {
        PlayerData data = GameContext.get().playerDataService().get(player);
        if (data == null) return;
        Inventory inv = new Inventory(InventoryType.CHEST_1_ROW, TextStyles.titleInv("Options"));
        render(inv, data);

        inv.eventNode().addListener(InventoryPreClickEvent.class, event -> {
            event.setCancelled(true);
            if (!event.getPlayer().getUuid().equals(player.getUuid())) return;
            if (event.getSlot() == SLOT_DOUBLE_TAP) {
                data.doubleTapDodge = data.doubleTapDodge.next();
                render(inv, data);
            }
        });

        player.openInventory(inv);
    }

    private static void render(Inventory inv, PlayerData data) {
        for (int i = 0; i < inv.getSize(); i++) inv.setItemStack(i, UiTheme.FILLER);
        inv.setItemStack(SLOT_DOUBLE_TAP, doubleTapButton(data.doubleTapDodge));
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
