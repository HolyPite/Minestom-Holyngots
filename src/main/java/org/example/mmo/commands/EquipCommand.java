package org.example.mmo.commands;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.minestom.server.command.builder.Command;
import net.minestom.server.command.builder.CommandExecutor;
import net.minestom.server.command.builder.arguments.ArgumentType;
import net.minestom.server.entity.Player;
import net.minestom.server.item.ItemStack;
import org.example.mmo.item.GameItem;
import org.example.mmo.item.ItemRegistry;
import org.example.mmo.item.gear.ArmorPiece;
import org.example.mmo.item.gear.ArmorWeight;
import org.example.mmo.item.gear.GearCatalog;
import org.example.mmo.item.gear.WeaponFamily;
import org.example.mmo.loot.LootText;
import org.example.mmo.player.data.PendingItemService;

import java.util.List;

/**
 * {@code /equip [rareté] [poids]} (admin): a full kit to test dungeons — the armour of that rarity step and weight
 * worn (what was worn goes to the inventory), the six weapons of the step, arrows and two healing potions
 * (weapons and potions that do not fit are set aside by {@link PendingItemService}).
 */
public final class EquipCommand extends Command {

    private static final List<String> STEPS = List.of("commun", "peu_commun", "rare", "epique", "legendaire");
    private static final List<String> WEIGHTS = List.of("leger", "moyen", "lourd");

    public EquipCommand() {
        super("equip");
        var stepArg = ArgumentType.Word("rarete").from(STEPS.toArray(String[]::new));
        var weightArg = ArgumentType.Word("poids").from(WEIGHTS.toArray(String[]::new));

        CommandExecutor executor = (sender, ctx) -> {
            if (!(sender instanceof Player player)) {
                sender.sendMessage("Commande réservée aux joueurs.");
                return;
            }
            int step = ctx.has(stepArg) ? STEPS.indexOf(ctx.get(stepArg)) : 0;
            ArmorWeight weight = ctx.has(weightArg) ? ArmorWeight.values()[WEIGHTS.indexOf(ctx.get(weightArg))] : ArmorWeight.MOYEN;
            equip(player, step, weight);
        };
        setDefaultExecutor(executor);
        addSyntax(executor, stepArg);
        addSyntax(executor, stepArg, weightArg);
    }

    private static void equip(Player player, int step, ArmorWeight weight) {
        for (ArmorPiece piece : ArmorPiece.values()) {
            GameItem item = ItemRegistry.byId(GearCatalog.armorId(weight, step, piece));
            if (item == null) continue;
            ItemStack worn = player.getEquipment(piece.slot);
            player.setEquipment(piece.slot, item.toItemStack());
            if (worn.isAir() || player.getInventory().addItemStack(worn)) continue;
            String ref = org.example.mmo.alchemy.ItemRefs.of(worn);
            if (ref != null) PendingItemService.give(player, ref);
        }
        for (WeaponFamily family : WeaponFamily.values()) {
            PendingItemService.give(player, family.steps.get(step).id());
        }
        GameItem arrows = ItemRegistry.byId("steel_arrow_bundle");
        if (arrows != null) player.getInventory().addItemStack(arrows.toItemStack().withAmount(Math.min(64, arrows.maxStack)));
        for (int i = 0; i < 2; i++) PendingItemService.give(player, "grande_fiole_cristal@soin");
        player.sendMessage(Component.text("Équipement " + LootText.rarityLabel(WeaponFamily.RARITIES.get(step))
                + " (" + weight.name().toLowerCase() + ") : armure portée, 6 armes, flèches et 2 potions de soin.", NamedTextColor.GREEN));
    }
}
