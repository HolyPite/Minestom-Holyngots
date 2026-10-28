package org.example.mmo.loot;

import org.example.mmo.gem.GemRegistry;
import org.example.mmo.alchemy.ItemRefs;
import org.example.mmo.alchemy.Vials;
import org.example.mmo.item.GameItem;
import org.example.mmo.item.ItemRegistry;
import org.example.mmo.item.datas.Category;
import org.example.mmo.item.datas.Rarity;
import org.example.mmo.loot.LootTuning.Draw;
import org.example.mmo.loot.LootTuning.DrawKind;
import org.example.mmo.loot.LootTuning.LootTable;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Rolls a {@link LootTable} (design {@code docs/design/butin.md}): each draw, {@code count} times, first
 * passes its {@code chance}; money then comes from a formula with a margin, a Circle or an item from a
 * rarity drawn top-down (MYTHIC → … → UNCOMMON, else COMMON) and a random pick among the matching
 * GameItems. The roller only says what is won — the caller decides where it goes.
 */
public final class LootRoller {

    private static final Logger LOG = LoggerFactory.getLogger(LootRoller.class);

    /** Rarities of random loot, best first. USELESS and UNIC are never rolled. */
    private static final Rarity[] LADDER = {Rarity.MYTHIC, Rarity.LEGENDARY, Rarity.EPIC, Rarity.RARE, Rarity.UNCOMMON, Rarity.COMMON};

    /**
     * One launch of a draw. {@code hit} false = the draw's chance failed (or its pool is empty).
     * {@code pool} is what could have come out — the roulette shows it. {@code draw} = index in the table,
     * {@code amount} = how many copies of {@code item} (table {@code quantities}).
     */
    public record Pull(int draw, DrawKind kind, boolean hit, long copper, @Nullable GameItem item, int amount, List<GameItem> pool,
                       @Nullable String liquid) {
        /** The item as a reference ({@code id}, or {@code id@liquid} for a filled vial), null for money or a miss. */
        public @Nullable String ref() {
            return item == null ? null : ItemRefs.of(item, liquid);
        }
    }

    public record Drop(LootTable table, int tier, List<Pull> pulls) {
        public long copper() {
            long sum = 0;
            for (Pull p : pulls) sum += p.copper();
            return sum;
        }

        public List<String> items() {
            List<String> ids = new ArrayList<>();
            for (Pull p : pulls) {
                if (p.item() == null) continue;
                for (int i = 0; i < p.amount(); i++) ids.add(p.ref());
            }
            return ids;
        }

        public boolean isEmpty() {
            return copper() <= 0 && items().isEmpty();
        }
    }

    private LootRoller() {}

    /** Rolls {@code category > name}; null (and a warning) when the table does not exist. */
    public static @Nullable Drop roll(String category, String name, int tier) {
        LootTable table = LootTuning.get().table(category, name);
        if (table == null) {
            LOG.warn("Loot table '{} > {}' not found in config/butin/tables/", category, name);
            return null;
        }
        return roll(table, tier);
    }

    /** @param tier 0 for palier 1, 1 for palier 2… */
    public static Drop roll(LootTable table, int tier) {
        ThreadLocalRandom rnd = ThreadLocalRandom.current();
        double luck = luck(table, tier);
        List<Pull> pulls = new ArrayList<>();
        List<Draw> draws = table.draws == null ? List.of() : table.draws;
        for (int d = 0; d < draws.size(); d++) {
            Draw draw = draws.get(d);
            if (draw == null || draw.type == null) {
                LOG.warn("Loot table draw without a valid type (ARGENT, CERCLE, OBJET) — skipped");
                continue;
            }
            List<GameItem> pool = draw.type == DrawKind.ARGENT ? List.of() : pool(draw);
            for (int i = 0; i < Math.max(1, draw.count); i++) {
                boolean passes = rnd.nextDouble() * 100 < draw.chance;
                if (draw.type == DrawKind.ARGENT) {
                    long copper = passes ? money(draw.money != null ? draw.money : new LootTuning.Money(), tier) : 0;
                    pulls.add(new Pull(d, DrawKind.ARGENT, copper > 0, copper, null, 0, pool, null));
                } else {
                    GameItem item = passes ? sample(table, pool, luck) : null;
                    String liquid = item != null && Vials.isVial(item) ? draw.liquid : null;
                    pulls.add(new Pull(d, draw.type, item != null, 0, item, item != null ? amount(table, item, tier) : 0, pool, liquid));
                }
            }
        }
        return new Drop(table, tier, pulls);
    }

    /** A random item of the pool with the table's rarity odds — also used to fill the roulette strip. */
    public static @Nullable GameItem sample(LootTable table, List<GameItem> pool, double luck) {
        return pool.isEmpty() ? null : pick(pool, rollRarity(table, luck));
    }

    /**
     * Copies of {@code item} for one pull: the item's own rule in {@code quantities}, else its category's, else 1;
     * then × {@code quantityGrowthPerTier^tier}. Also used for the roulette strip.
     */
    public static int amount(LootTable table, GameItem item, int tier) {
        Map<String, String> rules = table.quantities;
        String rule = rules == null ? null : rules.get(item.id);
        if (rule == null && rules != null && item.category != null) rule = rules.get(item.category.name());
        if (rule == null) return 1;
        int min, max;
        try {
            String[] parts = rule.trim().split("\\s*-\\s*");
            min = Integer.parseInt(parts[0].trim());
            max = parts.length > 1 ? Integer.parseInt(parts[1].trim()) : min;
        } catch (RuntimeException e) {
            LOG.warn("Loot table: unreadable quantity '{}' for {} (expected \"min-max\" or a number)", rule, item.id);
            return 1;
        }
        if (max < min) max = min;
        int base = ThreadLocalRandom.current().nextInt(Math.max(1, min), Math.max(1, max) + 1);
        double growth = table.quantityGrowthPerTier > 0 ? table.quantityGrowthPerTier : 1;
        return Math.max(1, (int) Math.round(base * Math.pow(growth, Math.max(0, tier))));
    }

    public static double luck(LootTable table, int tier) {
        double growth = table.luckGrowthPerTier > 0 ? table.luckGrowthPerTier : 1;
        return Math.pow(growth, Math.max(0, tier));
    }

    private static long money(LootTuning.Money m, int tier) {
        double margin = Math.max(0, Math.min(1, m.margin));
        double factor = 1 + ThreadLocalRandom.current().nextDouble(-margin, margin + 1e-9);
        return Math.max(0, Math.round(m.baseCopper * Math.pow(m.growthPerTier, tier) * factor));
    }

    /** Top-down cascade: the first rarity whose (chance × luck) succeeds wins; COMMON if none does. */
    static Rarity rollRarity(LootTable table, double luck) {
        ThreadLocalRandom rnd = ThreadLocalRandom.current();
        Map<Rarity, Double> chances = table.rarityChances;
        for (Rarity r : LADDER) {
            if (r == Rarity.COMMON) break;
            Double pct = chances == null ? null : chances.get(r);
            if (pct != null && rnd.nextDouble() * 100 < pct * luck) return r;
        }
        return Rarity.COMMON;
    }

    /** Random item of {@code rarity}; an empty rarity steps down the ladder, then up if nothing is below. */
    private static GameItem pick(List<GameItem> pool, Rarity rarity) {
        int start = indexOf(rarity);
        for (int i = start; i < LADDER.length; i++) {
            GameItem item = pickExact(pool, LADDER[i]);
            if (item != null) return item;
        }
        for (int i = start - 1; i >= 0; i--) {
            GameItem item = pickExact(pool, LADDER[i]);
            if (item != null) return item;
        }
        // Only USELESS / UNIC left (possible with an explicit list): take any.
        return pool.get(ThreadLocalRandom.current().nextInt(pool.size()));
    }

    private static GameItem pickExact(List<GameItem> pool, Rarity rarity) {
        List<GameItem> matching = pool.stream().filter(i -> i.rarity == rarity).toList();
        return matching.isEmpty() ? null : matching.get(ThreadLocalRandom.current().nextInt(matching.size()));
    }

    private static int indexOf(Rarity rarity) {
        for (int i = 0; i < LADDER.length; i++) if (LADDER[i] == rarity) return i;
        return LADDER.length - 1;
    }

    /**
     * The items a draw can give: its explicit {@code items} list if any (any rarity, even USELESS / UNIC),
     * else every Circle (CERCLE) or every item of {@code itemCategories} (OBJET) — minus {@code excluded}.
     */
    public static List<GameItem> pool(Draw draw) {
        List<String> excluded = draw.excluded == null ? List.of() : draw.excluded;
        List<GameItem> pool = new ArrayList<>();
        if (draw.items != null && !draw.items.isEmpty()) {
            for (String id : draw.items) {
                GameItem item = ItemRegistry.byId(id);
                if (item == null) LOG.warn("Loot table: unknown item '{}'", id);
                else if (!excluded.contains(id)) pool.add(item);
            }
            return pool;
        }
        if (draw.type == DrawKind.CERCLE) {
            for (String id : GemRegistry.all().keySet()) {
                GameItem item = ItemRegistry.byId(id);
                if (item != null && !excluded.contains(id) && rollable(item)) pool.add(item);
            }
        } else {
            List<Category> categories = draw.itemCategories == null ? List.of() : draw.itemCategories;
            for (GameItem item : ItemRegistry.all().values()) {
                if (categories.contains(item.category) && !excluded.contains(item.id)
                        && !GemRegistry.isGem(item.id) && rollable(item)) {
                    pool.add(item);
                }
            }
        }
        return pool;
    }

    private static boolean rollable(GameItem item) {
        return item.rarity != Rarity.USELESS && item.rarity != Rarity.UNIC;
    }
}
