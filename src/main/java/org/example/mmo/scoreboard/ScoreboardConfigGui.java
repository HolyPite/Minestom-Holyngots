package org.example.mmo.scoreboard;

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
import org.example.utils.TextStyles;
import org.example.utils.UiTheme;

import java.util.List;

/**
 * Tiny container panel for picking the sidebar scoreboard tab. Opened from the {@code scoreboard_config}
 * player-menu entry. Lives in a real container (not the recipe book) so repeated clicks fire reliably —
 * the panel stays open while the sidebar updates live on the right.
 */
public final class ScoreboardConfigGui {

    private static final int SLOT_QUESTS = 1;
    private static final int SLOT_GEMS = 3;
    private static final int SLOT_GROUP = 5;
    private static final int SLOT_HIDDEN = 7;

    private static final ItemStack FILLER = UiTheme.FILLER;

    private ScoreboardConfigGui() {}

    public static void open(Player player) {
        Inventory inv = new Inventory(InventoryType.CHEST_1_ROW, TextStyles.titleInv("Scoreboard"));
        render(inv, player);

        inv.eventNode().addListener(InventoryPreClickEvent.class, event -> {
            event.setCancelled(true);
            if (!event.getPlayer().getUuid().equals(player.getUuid())) return;
            ScoreboardTab target = switch (event.getSlot()) {
                case SLOT_QUESTS -> ScoreboardTab.QUESTS;
                case SLOT_GEMS -> ScoreboardTab.GEMS;
                case SLOT_GROUP -> ScoreboardTab.GROUP;
                case SLOT_HIDDEN -> ScoreboardTab.HIDDEN;
                default -> null;
            };
            if (target != null) {
                ScoreboardService.setTab(player, target);
                render(inv, player);
            }
        });

        player.openInventory(inv);
    }

    private static void render(Inventory inv, Player player) {
        ScoreboardTab current = ScoreboardService.currentTab(player);
        for (int i = 0; i < inv.getSize(); i++) inv.setItemStack(i, FILLER);
        inv.setItemStack(SLOT_QUESTS, button(Material.WRITTEN_BOOK, ScoreboardTab.QUESTS, current));
        inv.setItemStack(SLOT_GEMS, button(Material.AMETHYST_CLUSTER, ScoreboardTab.GEMS, current));
        inv.setItemStack(SLOT_GROUP, button(Material.CAMPFIRE, ScoreboardTab.GROUP, current));
        inv.setItemStack(SLOT_HIDDEN, button(Material.BARRIER, ScoreboardTab.HIDDEN, current));
    }

    private static ItemStack button(Material material, ScoreboardTab tab, ScoreboardTab current) {
        boolean active = tab == current;
        Component name = (active ? TextStyles.actionInv(tab.label()) : TextStyles.primaryInv(tab.label()))
                .decoration(TextDecoration.ITALIC, false);
        Component lore = active
                ? Component.text("✔ Onglet affiché", NamedTextColor.GREEN).decoration(TextDecoration.ITALIC, false)
                : Component.text("▸ Cliquer pour afficher", NamedTextColor.YELLOW).decoration(TextDecoration.ITALIC, false);
        return ItemStack.of(material)
                .withCustomName(name)
                .with(DataComponents.LORE, List.of(lore));
    }
}
