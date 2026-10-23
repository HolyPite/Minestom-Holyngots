package org.example.mmo.admin;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.minestom.server.component.DataComponents;
import net.minestom.server.entity.GameMode;
import net.minestom.server.entity.Player;
import net.minestom.server.event.inventory.InventoryPreClickEvent;
import net.minestom.server.inventory.Inventory;
import net.minestom.server.inventory.InventoryType;
import net.minestom.server.item.ItemStack;
import net.minestom.server.item.Material;
import org.example.mmo.dungeon.RoomVisualizer;
import org.example.utils.TextStyles;

import java.util.List;

public final class AdminPanelGui {

    private static final int SLOT_GAMEMODE = 1;
    private static final int SLOT_GOD = 2;
    private static final int SLOT_VANISH = 3;
    private static final int SLOT_ZONES = 5;
    private static final int SLOT_AI = 6;
    private static final int SLOT_ROOMS = 7;

    private static final ItemStack FILLER = ItemStack.of(Material.BLACK_STAINED_GLASS_PANE)
            .withCustomName(Component.empty());

    private AdminPanelGui() {}

    public static void open(Player player) {
        if (!AdminRegistry.isAdmin(player)) return;
        Inventory inv = new Inventory(InventoryType.CHEST_1_ROW,
                TextStyles.titleInv("Admin Panel"));
        refresh(inv, player);

        inv.eventNode().addListener(InventoryPreClickEvent.class, event -> {
            event.setCancelled(true);
            if (!event.getPlayer().getUuid().equals(player.getUuid())) return;
            switch (event.getSlot()) {
                case SLOT_GAMEMODE -> {
                    boolean creative = player.getGameMode() == GameMode.CREATIVE;
                    player.setGameMode(creative ? GameMode.SURVIVAL : GameMode.CREATIVE);
                }
                case SLOT_GOD -> AdminToggleService.setGod(player, !AdminToggleService.isGod(player));
                case SLOT_VANISH -> AdminToggleService.setVanish(player, !AdminToggleService.isVanished(player));
                case SLOT_ZONES -> AdminToggleService.setShowZones(player, !AdminToggleService.isShowingZones(player));
                case SLOT_AI -> AdminToggleService.setShowAi(player, !AdminToggleService.isShowingAi(player));
                case SLOT_ROOMS -> RoomVisualizer.set(player, !RoomVisualizer.isOn(player));
                default -> { return; }
            }
            refresh(inv, player);
        });

        player.openInventory(inv);
    }

    private static void refresh(Inventory inv, Player player) {
        boolean creative = player.getGameMode() == GameMode.CREATIVE;
        inv.setItemStack(SLOT_GAMEMODE, gamemodeItem(creative));
        inv.setItemStack(SLOT_GOD, toggleItem(
                Material.TOTEM_OF_UNDYING,
                "God Mode",
                "Annule tous les dégâts entrants.",
                AdminToggleService.isGod(player)));
        inv.setItemStack(SLOT_VANISH, toggleItem(
                Material.GHAST_TEAR,
                "Vanish",
                "Devient invisible et imperceptible pour les autres joueurs.",
                AdminToggleService.isVanished(player)));
        inv.setItemStack(SLOT_ZONES, toggleItem(
                Material.SPAWNER,
                "Visu zones de mob",
                "Affiche en particules le périmètre des zones de spawn.",
                AdminToggleService.isShowingZones(player)));
        inv.setItemStack(SLOT_AI, toggleItem(
                Material.COMPASS,
                "Visu IA / pathfinding",
                "Affiche les chemins, la destination et la cible des mobs.",
                AdminToggleService.isShowingAi(player)));
        inv.setItemStack(SLOT_ROOMS, toggleItem(
                Material.JIGSAW,
                "Visu salles de donjon",
                "Dans un monde de construction : boîtes, portes et noms des salles (aussi /donjon salle visu).",
                RoomVisualizer.isOn(player)));

        for (int i = 0; i < inv.getSize(); i++) {
            if (inv.getItemStack(i).isAir()) inv.setItemStack(i, FILLER);
        }
    }

    private static ItemStack gamemodeItem(boolean creative) {
        Material mat = creative ? Material.GRASS_BLOCK : Material.COMMAND_BLOCK;
        Component name = TextStyles.titleInv(creative ? "Passer en Survie" : "Passer en Créatif")
                .decoration(TextDecoration.ITALIC, false);
        List<Component> lore = List.of(
                Component.text("Mode actuel : " + (creative ? "Créatif" : "Survie"),
                                creative ? NamedTextColor.AQUA : NamedTextColor.GREEN)
                        .decoration(TextDecoration.ITALIC, false),
                Component.empty(),
                Component.text("▸ Cliquer pour basculer", NamedTextColor.YELLOW)
                        .decoration(TextDecoration.ITALIC, false)
        );
        return ItemStack.of(mat).withCustomName(name).with(DataComponents.LORE, lore);
    }

    private static ItemStack toggleItem(Material material, String label, String description, boolean on) {
        Component name = (on ? TextStyles.actionInv(label) : TextStyles.dangerInv(label))
                .decoration(TextDecoration.ITALIC, false);
        List<Component> lore = List.of(
                Component.text(description, NamedTextColor.GRAY)
                        .decoration(TextDecoration.ITALIC, false),
                Component.empty(),
                Component.text("État : ", NamedTextColor.WHITE)
                        .decoration(TextDecoration.ITALIC, false)
                        .append(on
                                ? Component.text("activé", NamedTextColor.GREEN)
                                : Component.text("désactivé", NamedTextColor.RED)),
                Component.text("▸ Cliquer pour basculer", NamedTextColor.YELLOW)
                        .decoration(TextDecoration.ITALIC, false)
        );
        return ItemStack.of(material).withCustomName(name).with(DataComponents.LORE, lore);
    }
}
