package org.example.mmo.arena;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.JoinConfiguration;
import net.kyori.adventure.text.format.NamedTextColor;
import org.example.mmo.economy.Currency;
import org.example.mmo.gem.GemRegistry;
import org.example.mmo.item.GameItem;
import org.example.mmo.item.ItemRegistry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;

/** A player's arena loot at stake: money + GameItem ids, untouchable until cashed out. */
final class ArenaPot {

    private static final Logger LOG = LoggerFactory.getLogger(ArenaPot.class);

    long copper;
    final List<String> items = new ArrayList<>();

    boolean isEmpty() {
        return copper <= 0 && items.isEmpty();
    }

    void add(ArenaPot other) {
        copper += other.copper;
        items.addAll(other.items);
    }

    /** Rolls every line of {@code table}; money is scaled by {@code 1 + moneyGrowth × cycle}. */
    static ArenaPot roll(ArenaTuning.LootTable table, int cycle, double moneyGrowth) {
        ArenaPot won = new ArenaPot();
        if (table == null || table.lines == null) return won;
        ThreadLocalRandom rnd = ThreadLocalRandom.current();
        for (ArenaTuning.LootLine line : table.lines) {
            if (line == null || line.kind == null || rnd.nextDouble() >= line.chance) continue;
            long lo = Math.max(0, Math.min(line.min, line.max)), hi = Math.max(line.min, line.max);
            long amount = lo + (hi > lo ? rnd.nextLong(hi - lo + 1) : 0);
            switch (line.kind) {
                case ARGENT -> won.copper += Math.round(amount * (1 + moneyGrowth * cycle));
                case CERCLE -> {
                    List<String> gems = new ArrayList<>(GemRegistry.all().keySet());
                    for (int i = 0; i < amount && !gems.isEmpty(); i++) won.items.add(gems.get(rnd.nextInt(gems.size())));
                }
                case OBJET -> {
                    if (line.item == null || ItemRegistry.byId(line.item) == null) {
                        LOG.warn("arene.json5: unknown loot item '{}'", line.item);
                        continue;
                    }
                    for (int i = 0; i < amount; i++) won.items.add(line.item);
                }
            }
        }
        return won;
    }

    /** "1 PO 20 PA, Cercle de Ruée, Os ×2" — or "rien". */
    Component describe() {
        List<Component> parts = new ArrayList<>();
        if (copper > 0) parts.add(Currency.formatComponent(copper));
        Map<String, Integer> counts = new LinkedHashMap<>();
        for (String id : items) counts.merge(id, 1, Integer::sum);
        counts.forEach((id, n) -> {
            GameItem item = ItemRegistry.byId(id);
            if (item == null) return;
            parts.add(n > 1 ? item.displayName.append(Component.text(" ×" + n, NamedTextColor.GRAY)) : item.displayName);
        });
        if (parts.isEmpty()) return Component.text("rien", NamedTextColor.GRAY);
        return Component.join(JoinConfiguration.separator(Component.text(", ", NamedTextColor.GRAY)), parts);
    }
}
