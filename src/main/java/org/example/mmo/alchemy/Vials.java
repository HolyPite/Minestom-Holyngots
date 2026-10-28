package org.example.mmo.alchemy;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.minestom.server.color.Color;
import net.minestom.server.component.DataComponents;
import net.minestom.server.item.ItemAnimation;
import net.minestom.server.item.ItemStack;
import net.minestom.server.item.component.Consumable;
import net.minestom.server.item.component.UseCooldown;
import net.minestom.server.sound.SoundEvent;
import net.minestom.server.item.Material;
import net.minestom.server.item.component.PotionContents;
import net.minestom.server.tag.Tag;
import org.example.mmo.item.GameItem;
import org.example.mmo.item.ItemUtils;
import org.example.mmo.item.datas.Category;

import java.util.ArrayList;
import java.util.List;

/**
 * A vial is a container with a capacity in doses; what it holds is data on the stack (liquid id + doses), not
 * another item (design {@code fioles-et-ichon.md} §1). Empty: a glass bottle that stacks. Filled: a potion
 * that cannot be drunk, tinted with the liquid's colour, alone in its slot.
 */
public final class Vials {

    public static final Tag<String> LIQUID = Tag.String("holyngots:liquid");
    public static final Tag<Integer> DOSES = Tag.Integer("holyngots:doses");

    private Vials() {}

    public static boolean isVial(GameItem item) {
        return item != null && item.category == Category.CONTAINER && AlchemyTuning.get().capacity(item.id) > 0;
    }

    public static boolean isVial(ItemStack stack) {
        return isVial(ItemUtils.resolve(stack));
    }

    public static int capacity(GameItem item) {
        return item == null ? 0 : AlchemyTuning.get().capacity(item.id);
    }

    /** The liquid held, or null when empty. */
    public static String liquid(ItemStack stack) {
        String l = stack.getTag(LIQUID);
        return l == null || doses(stack) <= 0 ? null : l;
    }

    public static int doses(ItemStack stack) {
        Integer d = stack.getTag(DOSES);
        return d == null ? 0 : d;
    }

    /** {@code amount} copies of {@code item}; a vial is drawn with its contents (empty when {@code liquid} is null). */
    public static ItemStack render(GameItem item, String liquid, int doses, int amount) {
        ItemStack base = item.toItemStack().withAmount(Math.max(1, amount));
        if (!isVial(item)) return base;
        int capacity = capacity(item);
        doses = Math.max(0, Math.min(capacity, doses));
        AlchemyTuning.Liquid l = liquid == null || doses <= 0 ? null : AlchemyTuning.get().liquid(liquid);
        List<Component> lore = new ArrayList<>(base.get(DataComponents.LORE, List.of()));
        List<Component> head = new ArrayList<>();
        if (l == null) {
            head.add(Component.text("Vide · contenance " + capacity + " dose" + (capacity > 1 ? "s" : ""), NamedTextColor.GRAY)
                    .decoration(TextDecoration.ITALIC, false));
            head.add(Component.empty());
            lore.addAll(0, head);
            return base.with(DataComponents.LORE, lore);
        }
        TextColor colour = TextColor.color(l.rgb());
        head.add(Component.text(l.name + " · " + doses + "/" + capacity + " dose" + (capacity > 1 ? "s" : "") + "  ", colour)
                .decoration(TextDecoration.ITALIC, false)
                .append(gauge(doses, capacity, colour)));
        if (l.lore != null && !l.lore.isBlank()) {
            head.add(Component.text(l.lore, NamedTextColor.GRAY, TextDecoration.ITALIC));
        }
        if (l.drink != null) {
            head.add(Component.text("Clic droit maintenu : boire une gorgée (+" + Math.round(l.drink.healPerDose) + " PV)", NamedTextColor.GREEN)
                    .decoration(TextDecoration.ITALIC, false));
        }
        head.add(Component.empty());
        lore.addAll(0, head);
        Component name = base.get(DataComponents.CUSTOM_NAME, item.displayName)
                .append(Component.text(" " + (l.suffix == null ? l.name : l.suffix)));
        ItemStack filled = base.withMaterial(Material.POTION).without(DataComponents.CONSUMABLE);
        if (l.drink != null) {
            // Drinkable: the client plays the drinking animation; Drinking does the rest when it ends.
            filled = filled.with(DataComponents.CONSUMABLE, new Consumable((float) Math.max(0.1, l.drink.drinkSeconds),
                            ItemAnimation.DRINK, SoundEvent.ENTITY_GENERIC_DRINK, false, List.of()))
                    .with(DataComponents.USE_COOLDOWN, new UseCooldown((float) AlchemyTuning.get().drinking.cooldownSeconds, Drinking.COOLDOWN_GROUP));
        }
        return filled
                .with(DataComponents.POTION_CONTENTS, new PotionContents(null, new Color(l.rgb()), List.of()))
                .with(DataComponents.MAX_STACK_SIZE, 1)
                .with(DataComponents.CUSTOM_NAME, name)
                .with(DataComponents.LORE, lore)
                .withAmount(1)
                .withTag(LIQUID, liquid)
                .withTag(DOSES, doses);
    }

    /** The same stack drawn again from its item and contents (after a reload, or to show the capacity). */
    public static ItemStack refresh(ItemStack stack) {
        GameItem item = ItemUtils.resolve(stack);
        if (!isVial(item)) return stack;
        return render(item, liquid(stack), doses(stack), stack.amount());
    }

    private static Component gauge(int doses, int capacity, TextColor colour) {
        int cells = Math.min(capacity, 10);
        int full = (int) Math.round((double) doses / capacity * cells);
        return Component.text("▮".repeat(full), colour).decoration(TextDecoration.ITALIC, false)
                .append(Component.text("▯".repeat(cells - full), NamedTextColor.DARK_GRAY).decoration(TextDecoration.ITALIC, false));
    }
}
