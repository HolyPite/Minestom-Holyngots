package org.example.mmo.bag;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.minestom.server.component.DataComponents;
import net.minestom.server.item.ItemStack;
import net.minestom.server.tag.Tag;
import org.example.data.data_class.ItemData;
import org.example.mmo.alchemy.Vials;
import org.example.mmo.item.GameItem;
import org.example.mmo.item.ItemRegistry;
import org.example.mmo.item.ItemUtils;
import org.example.mmo.item.datas.Category;
import org.example.mmo.item.datas.Rarity;

import java.util.ArrayList;
import java.util.List;

/**
 * A bag is a {@link Category#SAC} item; what it holds is data on the stack (design {@code sacs.md} §1): the
 * {@link #CONTENTS} tag, a JSON list of {@link ItemData} (slot = place in the bag). Also converts stacks to and from
 * {@link ItemData}, vials and bags included, for the player's save and the bags' contents.
 */
public final class Bags {

    public static final Tag<String> CONTENTS = Tag.String("holyngots:bag");
    private static final Gson GSON = new Gson();
    private static final java.lang.reflect.Type LIST = new TypeToken<List<ItemData>>() {}.getType();

    private Bags() {}

    public static boolean isBag(GameItem item) {
        return item != null && item.category == Category.SAC;
    }

    public static boolean isBag(ItemStack stack) {
        return isBag(ItemUtils.resolve(stack));
    }

    /** The bag's rarity (its size and powers), null when not a bag. */
    public static Rarity rarity(GameItem item) {
        return isBag(item) ? item.rarity : null;
    }

    public static int slots(GameItem item) {
        return BagTuning.get().rows(item.rarity) * 9;
    }

    /** What a bag stack holds (empty list for an empty bag or another item). */
    public static List<ItemData> contents(ItemStack stack) {
        String json = stack == null ? null : stack.getTag(CONTENTS);
        if (json == null || json.isBlank()) return new ArrayList<>();
        try {
            List<ItemData> list = GSON.fromJson(json, LIST);
            return list == null ? new ArrayList<>() : new ArrayList<>(list);
        } catch (RuntimeException e) {
            return new ArrayList<>();
        }
    }

    /** A bag stack holding {@code contents}. */
    public static ItemStack render(GameItem item, List<ItemData> contents) {
        ItemStack base = item.toItemStack();
        int count = 0;
        if (contents != null) for (ItemData d : contents) if (d != null && d.amount > 0) count++;
        List<Component> lore = new ArrayList<>(base.get(DataComponents.LORE, List.of()));
        List<Component> head = new ArrayList<>();
        head.add(line((BagTuning.get().rows(item.rarity)) + "×9 cases · " + (count == 0 ? "vide" : count + " pile" + (count > 1 ? "s" : "")),
                NamedTextColor.GRAY));
        head.add(line("À glisser dans la case Sac du Journal", NamedTextColor.DARK_GRAY));
        head.add(Component.empty());
        lore.addAll(0, head);
        ItemStack out = base.with(DataComponents.LORE, lore);
        return count == 0 ? out : out.withTag(CONTENTS, GSON.toJson(contents));
    }

    /** One stack as data (vials keep their liquid, bags their contents). */
    public static ItemData toData(ItemStack stack, int slot) {
        String gameItemId = ItemUtils.getId(stack);
        String identifier = gameItemId != null ? gameItemId : stack.material().name();
        ItemData data = new ItemData(identifier, stack.amount(), slot);
        data.liquid = Vials.liquid(stack);
        data.doses = data.liquid == null ? 0 : Vials.doses(stack);
        if (isBag(stack)) data.contents = contents(stack);
        return data;
    }

    /** The stack back from its data; null when the item no longer exists. */
    public static ItemStack toStack(ItemData data) {
        GameItem item = ItemRegistry.byId(data.itemId);
        if (item == null) return null;
        if (isBag(item)) return render(item, data.contents);
        if (Vials.isVial(item)) return Vials.render(item, data.liquid, data.doses, data.amount);
        return item.toItemStack().withAmount(data.amount);
    }

    private static Component line(String text, NamedTextColor colour) {
        return Component.text(text, colour).decoration(TextDecoration.ITALIC, false);
    }
}
