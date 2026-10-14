package org.example.mmo.arena;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.JoinConfiguration;
import net.kyori.adventure.text.format.NamedTextColor;
import org.example.mmo.economy.Currency;
import org.example.mmo.item.GameItem;
import org.example.mmo.item.ItemRegistry;
import org.example.mmo.loot.LootRoller;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** A player's arena loot at stake: money + GameItem ids, untouchable until cashed out. */
final class ArenaPot {

    long copper;
    final List<String> items = new ArrayList<>();

    boolean isEmpty() {
        return copper <= 0 && items.isEmpty();
    }

    void add(ArenaPot other) {
        copper += other.copper;
        items.addAll(other.items);
    }

    static ArenaPot of(LootRoller.Drop drop) {
        ArenaPot pot = new ArenaPot();
        pot.copper = drop.copper();
        pot.items.addAll(drop.items());
        return pot;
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
