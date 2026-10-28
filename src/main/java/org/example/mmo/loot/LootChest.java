package org.example.mmo.loot;

import net.kyori.adventure.key.Key;
import net.kyori.adventure.sound.Sound;
import net.minestom.server.item.ItemStack;
import org.example.mmo.alchemy.ItemRefs;
import org.example.mmo.item.GameItem;
import org.example.mmo.item.ItemRegistry;
import org.example.mmo.item.datas.Rarity;
import org.example.mmo.loot.LootTuning.Filler;
import org.example.mmo.loot.LootTuning.FillerItem;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;

/**
 * A searched chest (design {@code butin.md} §9 bis): a roll laid out in a real chest, real loot and money (as
 * coins) mixed at random with the table's {@code filler}. Pure layout: the caller opens the inventory.
 */
public final class LootChest {

    private static final Logger LOG = LoggerFactory.getLogger(LootChest.class);
    public static final int SLOTS = 27;
    /** A stack of real loot is cut into at most this many piles… */
    private static final int MAX_PILES = 3;
    /** …as long as the real loot keeps to this many slots (the rest is for the filler); else it stays whole. */
    private static final int MAX_SCATTERED = 18;

    /** Coin ids and their value in copper, largest first. */
    private static final List<Map.Entry<String, Long>> COINS = List.of(
            Map.entry("vermeil_coin", 1_000_000L), Map.entry("gold_coin", 10_000L),
            Map.entry("silver_coin", 100L), Map.entry("copper_coin", 1L));

    /**
     * The 27 slots of the chest (empty = {@link ItemStack#AIR}). Real loot always fits first; filler takes what is
     * left. Real loot beyond 27 stacks is returned in {@code overflow} (to hand over another way).
     */
    public static ItemStack[] layout(LootRoller.Drop drop, List<ItemStack> overflow) {
        List<ItemStack> whole = new ArrayList<>(coins(drop.copper()));
        Map<String, Integer> counts = new LinkedHashMap<>();
        for (String id : drop.items()) counts.merge(id, 1, Integer::sum);
        counts.forEach((id, n) -> whole.addAll(stacks(id, n)));
        List<ItemStack> scattered = scatter(whole);
        List<ItemStack> loot = scattered.size() <= MAX_SCATTERED ? scattered : whole;
        List<ItemStack> filler = filler(drop.table() == null ? null : drop.table().filler);

        ItemStack[] slots = new ItemStack[SLOTS];
        java.util.Arrays.fill(slots, ItemStack.AIR);
        List<Integer> free = new ArrayList<>();
        for (int i = 0; i < SLOTS; i++) free.add(i);
        Collections.shuffle(free);
        int next = 0;
        for (ItemStack stack : loot) {
            if (next < SLOTS) slots[free.get(next++)] = stack;
            else overflow.add(stack);
        }
        for (ItemStack stack : filler) {
            if (next >= SLOTS) break;
            slots[free.get(next++)] = stack;
        }
        return slots;
    }

    /** Each stack cut into 1 to {@link #MAX_PILES} smaller piles of random sizes, so a chest feels searched. */
    private static List<ItemStack> scatter(List<ItemStack> stacks) {
        ThreadLocalRandom r = ThreadLocalRandom.current();
        List<ItemStack> out = new ArrayList<>();
        for (ItemStack stack : stacks) {
            int n = stack.amount();
            int piles = n <= 1 ? 1 : r.nextInt(1, Math.min(MAX_PILES, n) + 1);
            // piles - 1 distinct cut points in 1..n-1 give piles parts of at least one each.
            List<Integer> cuts = new ArrayList<>();
            for (int i = 1; i < n; i++) cuts.add(i);
            Collections.shuffle(cuts);
            List<Integer> chosen = new ArrayList<>(cuts.subList(0, piles - 1));
            Collections.sort(chosen);
            int previous = 0;
            for (int cut : chosen) {
                out.add(stack.withAmount(cut - previous));
                previous = cut;
            }
            out.add(stack.withAmount(n - previous));
        }
        return out;
    }

    /** The best rarity among the real items of the roll (money counts as COMMON), or null for an empty roll. */
    public static Rarity bestRarity(LootRoller.Drop drop) {
        Rarity best = drop.copper() > 0 ? Rarity.COMMON : null;
        for (String id : drop.items()) {
            GameItem item = ItemRefs.item(id);
            if (item == null || item.rarity == null) continue;
            if (best == null || item.rarity.ordinal() > best.ordinal()) best = item.rarity;
        }
        return best;
    }

    /** The sounds of a find, growing with its rarity (shared with the roulette's reveal). */
    public static List<Sound> findSounds(Rarity rarity) {
        if (rarity == null || rarity.ordinal() <= Rarity.COMMON.ordinal()) {
            return List.of(Sound.sound(Key.key("block.chest.open"), Sound.Source.BLOCK, 0.6f, 1f));
        }
        List<Sound> out = new ArrayList<>();
        out.add(Sound.sound(Key.key("block.chest.open"), Sound.Source.BLOCK, 0.6f, 1f));
        out.addAll(LootRoulette.revealSounds(rarity));
        return out;
    }

    private static List<ItemStack> coins(long copper) {
        List<ItemStack> out = new ArrayList<>();
        long left = copper;
        for (Map.Entry<String, Long> coin : COINS) {
            long n = left / coin.getValue();
            left -= n * coin.getValue();
            if (n > 0) out.addAll(stacks(coin.getKey(), (int) Math.min(n, 64L * SLOTS)));
        }
        return out;
    }

    /** {@code n} copies of {@code id} (an {@link ItemRefs} reference), split into stacks no bigger than the item allows. */
    private static List<ItemStack> stacks(String id, int n) {
        GameItem item = ItemRefs.item(id);
        if (item == null) {
            LOG.warn("Loot chest: unknown item '{}'", id);
            return List.of();
        }
        List<ItemStack> out = new ArrayList<>();
        int max = Math.max(1, item.maxStack);
        for (int left = n; left > 0; left -= max) out.add(ItemRefs.stack(id, Math.min(max, left)));
        return out;
    }

    private static List<ItemStack> filler(Filler filler) {
        if (filler == null || filler.items == null || filler.items.isEmpty()) return List.of();
        ThreadLocalRandom r = ThreadLocalRandom.current();
        double total = 0;
        for (FillerItem f : filler.items) total += Math.max(0, f.weight);
        if (total <= 0) return List.of();
        int count = pick(filler.stacks, 0);
        List<ItemStack> out = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            double roll = r.nextDouble(total);
            for (FillerItem f : filler.items) {
                roll -= Math.max(0, f.weight);
                if (roll >= 0) continue;
                GameItem item = f.id == null ? null : ItemRefs.item(f.id.trim());
                if (item == null) {
                    LOG.warn("Loot chest filler: unknown item '{}'", f.id);
                } else {
                    out.add(ItemRefs.stack(f.id.trim(), Math.max(1, Math.min(item.maxStack, pick(f.amount, 1)))));
                }
                break;
            }
        }
        return out;
    }

    /** A number from {@code "min-max"} or {@code "n"}; {@code fallback} when unreadable. */
    private static int pick(String rule, int fallback) {
        if (rule == null || rule.isBlank()) return fallback;
        try {
            String[] parts = rule.trim().split("\\s*-\\s*");
            int min = Integer.parseInt(parts[0].trim());
            int max = parts.length > 1 ? Integer.parseInt(parts[1].trim()) : min;
            return max <= min ? min : ThreadLocalRandom.current().nextInt(min, max + 1);
        } catch (RuntimeException e) {
            LOG.warn("Loot chest: unreadable range '{}' (expected \"min-max\" or a number)", rule);
            return fallback;
        }
    }

    private LootChest() {}
}
