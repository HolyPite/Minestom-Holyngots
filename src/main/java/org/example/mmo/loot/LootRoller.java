package org.example.mmo.loot;

import org.example.mmo.gem.GemRegistry;
import org.example.mmo.item.GameItem;
import org.example.mmo.item.ItemRegistry;
import org.example.mmo.item.datas.Category;
import org.example.mmo.item.datas.Rarity;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Rolls a {@link LootTuning.LootProfile} (design {@code docs/design-loot.md}): money from a formula
 * with a margin, then a Circle slot and an item slot, each with a rarity drawn top-down
 * (MYTHIC → … → UNCOMMON, else COMMON) and a random pick among the matching GameItems.
 */
public final class LootRoller {

    /** Rarities of random loot, best first. USELESS and UNIC are never rolled. */
    private static final Rarity[] LADDER = {Rarity.MYTHIC, Rarity.LEGENDARY, Rarity.EPIC, Rarity.RARE, Rarity.UNCOMMON, Rarity.COMMON};

    public record Drop(long copper, List<String> items) {}

    private LootRoller() {}

    /** @param tier 0 for the first reward, 1 for the next one… */
    public static Drop roll(LootTuning.LootProfile profile, int tier) {
        ThreadLocalRandom rnd = ThreadLocalRandom.current();
        List<String> items = new ArrayList<>();

        LootTuning.Money m = profile.money;
        double margin = Math.max(0, Math.min(1, m.margin));
        long copper = Math.round(m.baseCopper * Math.pow(m.growthPerTier, tier) * (1 + rnd.nextDouble(-margin, margin + 1e-9)));

        double luck = luck(profile, tier);
        if (rnd.nextDouble() * 100 < profile.circleChance) {
            String id = pick(circlePool(), rollRarity(profile, luck));
            if (id != null) items.add(id);
        }
        if (rnd.nextDouble() * 100 < profile.itemChance) {
            String id = pick(itemPool(profile), rollRarity(profile, luck));
            if (id != null) items.add(id);
        }
        return new Drop(Math.max(0, copper), items);
    }

    static double luck(LootTuning.LootProfile profile, int tier) {
        List<Double> list = profile.luckByTier;
        if (list == null || list.isEmpty()) return 1;
        Double v = list.get(Math.min(Math.max(0, tier), list.size() - 1));
        return v == null ? 1 : v;
    }

    /** Top-down cascade: the first rarity whose (chance × luck) succeeds wins; COMMON if none does. */
    static Rarity rollRarity(LootTuning.LootProfile profile, double luck) {
        ThreadLocalRandom rnd = ThreadLocalRandom.current();
        Map<Rarity, Double> chances = profile.rarityChances;
        for (Rarity r : LADDER) {
            if (r == Rarity.COMMON) break;
            Double pct = chances == null ? null : chances.get(r);
            if (pct != null && rnd.nextDouble() * 100 < pct * luck) return r;
        }
        return Rarity.COMMON;
    }

    /** Random item of {@code rarity}; an empty rarity steps down the ladder, then up if nothing is below. */
    private static String pick(List<GameItem> pool, Rarity rarity) {
        int start = indexOf(rarity);
        for (int i = start; i < LADDER.length; i++) {
            String id = pickExact(pool, LADDER[i]);
            if (id != null) return id;
        }
        for (int i = start - 1; i >= 0; i--) {
            String id = pickExact(pool, LADDER[i]);
            if (id != null) return id;
        }
        return null;
    }

    private static String pickExact(List<GameItem> pool, Rarity rarity) {
        List<GameItem> matching = pool.stream().filter(i -> i.rarity == rarity).toList();
        return matching.isEmpty() ? null : matching.get(ThreadLocalRandom.current().nextInt(matching.size())).id;
    }

    private static int indexOf(Rarity rarity) {
        for (int i = 0; i < LADDER.length; i++) if (LADDER[i] == rarity) return i;
        return LADDER.length - 1;
    }

    private static List<GameItem> circlePool() {
        List<GameItem> pool = new ArrayList<>();
        for (String id : GemRegistry.all().keySet()) {
            GameItem item = ItemRegistry.byId(id);
            if (item != null) pool.add(item);
        }
        return pool;
    }

    private static List<GameItem> itemPool(LootTuning.LootProfile profile) {
        List<Category> categories = profile.itemCategories == null ? List.of() : profile.itemCategories;
        List<String> excluded = profile.excludedItems == null ? List.of() : profile.excludedItems;
        List<GameItem> pool = new ArrayList<>();
        for (GameItem item : ItemRegistry.all().values()) {
            if (categories.contains(item.category) && !excluded.contains(item.id)
                    && item.rarity != Rarity.USELESS && item.rarity != Rarity.UNIC) {
                pool.add(item);
            }
        }
        return pool;
    }
}
