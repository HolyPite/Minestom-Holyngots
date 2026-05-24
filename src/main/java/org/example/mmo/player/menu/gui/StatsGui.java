package org.example.mmo.player.menu.gui;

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
import org.example.mmo.combat.util.StatUtils;
import org.example.mmo.item.datas.StatType;
import org.example.utils.TextStyles;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

public final class StatsGui {

    private static final Map<StatType, Material> ICONS = new EnumMap<>(StatType.class);
    static {
        ICONS.put(StatType.HEALTH, Material.GOLDEN_APPLE);
        ICONS.put(StatType.HP_REGEN, Material.GLISTERING_MELON_SLICE);
        ICONS.put(StatType.ATTACK, Material.IRON_SWORD);
        ICONS.put(StatType.MAGIC_ATTACK, Material.BLAZE_POWDER);
        ICONS.put(StatType.ARMOR, Material.IRON_CHESTPLATE);
        ICONS.put(StatType.DEF_MAGICAL, Material.SHIELD);
        ICONS.put(StatType.STAMINA, Material.LEATHER_BOOTS);
        ICONS.put(StatType.STAMINA_REGEN, Material.SUGAR);
        ICONS.put(StatType.MANA, Material.LAPIS_LAZULI);
        ICONS.put(StatType.MANA_REGEN, Material.PRISMARINE_SHARD);
        ICONS.put(StatType.ATTACK_SPEED, Material.FEATHER);
        ICONS.put(StatType.ATTACK_RANGE, Material.SPYGLASS);
        ICONS.put(StatType.ATTACK_ANGLE, Material.RECOVERY_COMPASS);
        ICONS.put(StatType.MAX_STABILITY, Material.NETHERITE_INGOT);
        ICONS.put(StatType.STABILITY_BREAK, Material.MACE);
        ICONS.put(StatType.CRIT_CHANCE, Material.NETHER_STAR);
        ICONS.put(StatType.CRIT_VALUE, Material.FIRE_CHARGE);
        ICONS.put(StatType.DODGE, Material.RABBIT_FOOT);
        ICONS.put(StatType.LIFESTEAL, Material.GHAST_TEAR);
        ICONS.put(StatType.ARMOR_PEN, Material.ARROW);
        ICONS.put(StatType.STUN_CHANCE, Material.FIREWORK_STAR);
        ICONS.put(StatType.KNOCKBACK, Material.PISTON);
        ICONS.put(StatType.KNOCKBACK_RES, Material.OBSIDIAN);
        ICONS.put(StatType.RES_FIRE, Material.BLAZE_ROD);
        ICONS.put(StatType.RES_WATER, Material.HEART_OF_THE_SEA);
        ICONS.put(StatType.RES_EARTH, Material.DIRT);
        ICONS.put(StatType.RES_AIR, Material.PHANTOM_MEMBRANE);
        ICONS.put(StatType.RES_LIGHT, Material.GLOWSTONE_DUST);
        ICONS.put(StatType.RES_DARKNESS, Material.ECHO_SHARD);
    }

    private static final ItemStack FILLER = ItemStack.of(Material.GRAY_STAINED_GLASS_PANE)
            .withCustomName(Component.empty());

    private StatsGui() {}

    public static void open(Player player) {
        Inventory inv = new Inventory(InventoryType.CHEST_3_ROW,
                TextStyles.titleInv("Vos statistiques"));

        // Build a stable, ordered list of stats to show
        List<StatType> ordered = new ArrayList<>();
        ordered.add(StatType.HEALTH);
        ordered.add(StatType.HP_REGEN);
        ordered.add(StatType.ATTACK);
        ordered.add(StatType.MAGIC_ATTACK);
        ordered.add(StatType.ARMOR);
        ordered.add(StatType.DEF_MAGICAL);
        ordered.add(StatType.ATTACK_SPEED);
        ordered.add(StatType.ATTACK_RANGE);
        ordered.add(StatType.CRIT_CHANCE);
        ordered.add(StatType.CRIT_VALUE);
        ordered.add(StatType.ARMOR_PEN);
        ordered.add(StatType.DODGE);
        ordered.add(StatType.LIFESTEAL);
        ordered.add(StatType.STUN_CHANCE);
        ordered.add(StatType.STAMINA);
        ordered.add(StatType.MANA);
        ordered.add(StatType.MAX_STABILITY);
        ordered.add(StatType.STABILITY_BREAK);
        ordered.add(StatType.KNOCKBACK);
        ordered.add(StatType.KNOCKBACK_RES);
        ordered.add(StatType.RES_FIRE);
        ordered.add(StatType.RES_WATER);
        ordered.add(StatType.RES_EARTH);
        ordered.add(StatType.RES_AIR);
        ordered.add(StatType.RES_LIGHT);
        ordered.add(StatType.RES_DARKNESS);

        int slot = 0;
        // Place HP first with current/max for clarity
        double maxHp = StatUtils.getTotal(player, StatType.HEALTH);
        double curHp = player.getHealth();
        inv.setItemStack(slot++, statItem(StatType.HEALTH,
                String.format("%d / %d", (int) curHp, (int) maxHp)));

        for (StatType st : ordered) {
            if (st == StatType.HEALTH) continue;
            int v = StatUtils.getTotal(player, st);
            if (v == 0) continue;
            inv.setItemStack(slot++, statItem(st, formatValue(st, v)));
            if (slot >= inv.getSize()) break;
        }

        for (int i = slot; i < inv.getSize(); i++) {
            inv.setItemStack(i, FILLER);
        }

        // Lock interaction — this is a display GUI
        inv.eventNode().addListener(InventoryPreClickEvent.class, e -> e.setCancelled(true));

        player.openInventory(inv);
    }

    private static String formatValue(StatType st, int v) {
        return switch (st.kind) {
            case FLAT -> Integer.toString(v);
            case PERCENT, PROBA -> v + " %";
        };
    }

    private static ItemStack statItem(StatType st, String value) {
        Material mat = ICONS.getOrDefault(st, Material.PAPER);
        List<Component> lore = List.of(
                Component.text(value, NamedTextColor.WHITE).decoration(TextDecoration.ITALIC, false)
        );
        return ItemStack.of(mat)
                .withCustomName(TextStyles.primaryInv(st.label).decoration(TextDecoration.ITALIC, false))
                .with(DataComponents.LORE, lore);
    }
}
