package org.example.mmo.alchemy;

import net.minestom.server.item.ItemStack;
import org.example.mmo.item.GameItem;
import org.example.mmo.item.ItemRegistry;
import org.example.mmo.item.ItemUtils;
import org.jetbrains.annotations.Nullable;

/**
 * An item reference as a string: a GameItem id, or {@code id@liquid} for a vial filled to the brim
 * ({@code petite_fiole@soin}). Used by loot tables, rolled drops and the items set aside for a player.
 */
public final class ItemRefs {

    private ItemRefs() {}

    public static String of(GameItem item, @Nullable String liquid) {
        return liquid == null || liquid.isBlank() ? item.id : item.id + "@" + liquid.trim();
    }

    /** The reference of a stack: a filled vial keeps its liquid (its doses are not kept: it comes back full). */
    public static @Nullable String of(ItemStack stack) {
        GameItem item = ItemUtils.resolve(stack);
        return item == null ? null : of(item, Vials.isVial(item) ? Vials.liquid(stack) : null);
    }

    public static @Nullable GameItem item(String ref) {
        if (ref == null) return null;
        int at = ref.indexOf('@');
        return ItemRegistry.byId((at < 0 ? ref : ref.substring(0, at)).trim());
    }

    public static @Nullable String liquid(String ref) {
        int at = ref == null ? -1 : ref.indexOf('@');
        return at < 0 ? null : ref.substring(at + 1).trim();
    }

    /** The name of what the reference gives: « Petite fiole de soin ». */
    public static net.kyori.adventure.text.Component name(String ref) {
        GameItem item = item(ref);
        if (item == null) return net.kyori.adventure.text.Component.text(String.valueOf(ref));
        AlchemyTuning.Liquid l = AlchemyTuning.get().liquid(liquid(ref));
        return l == null ? item.displayName
                : item.displayName.append(net.kyori.adventure.text.Component.text(" " + (l.suffix == null ? l.name : l.suffix)));
    }

    /** {@code amount} copies, a vial filled with its liquid when the reference names one; null for an unknown item. */
    public static @Nullable ItemStack stack(String ref, int amount) {
        GameItem item = item(ref);
        if (item == null) return null;
        if (org.example.mmo.bag.Bags.isBag(item)) return org.example.mmo.bag.Bags.render(item, null);
        String liquid = liquid(ref);
        return Vials.render(item, liquid, liquid == null ? 0 : Vials.capacity(item), amount);
    }
}
