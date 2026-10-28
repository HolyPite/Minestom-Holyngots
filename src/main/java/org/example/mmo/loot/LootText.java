package org.example.mmo.loot;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.JoinConfiguration;
import net.kyori.adventure.text.format.NamedTextColor;
import org.example.mmo.economy.Currency;
import org.example.mmo.alchemy.ItemRefs;
import org.example.mmo.item.GameItem;
import org.example.mmo.item.ItemRegistry;
import org.example.mmo.item.datas.Rarity;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public final class LootText {

    private LootText() {}

    /** "1 PO 20 PA, Cercle de Ruée, Os ×2" — or "rien". */
    public static Component describe(long copper, List<String> itemIds) {
        List<Component> parts = new ArrayList<>();
        if (copper > 0) parts.add(Currency.formatComponent(copper));
        Map<String, Integer> counts = new LinkedHashMap<>();
        for (String id : itemIds) counts.merge(id, 1, Integer::sum);
        counts.forEach((id, n) -> {
            if (ItemRefs.item(id) == null) return;
            Component name = ItemRefs.name(id);
            parts.add(n > 1 ? name.append(Component.text(" ×" + n, NamedTextColor.GRAY)) : name);
        });
        if (parts.isEmpty()) return Component.text("rien", NamedTextColor.GRAY);
        return Component.join(JoinConfiguration.separator(Component.text(", ", NamedTextColor.GRAY)), parts);
    }

    /** French, lower case: "peu commun", "légendaire"… */
    public static String rarityLabel(Rarity r) {
        return switch (r) {
            case USELESS -> "inutile";
            case COMMON -> "commun";
            case UNCOMMON -> "peu commun";
            case RARE -> "rare";
            case EPIC -> "épique";
            case LEGENDARY -> "légendaire";
            case MYTHIC -> "mythique";
            case UNIC -> "unique";
        };
    }

    /** "30", "2,5", "0,005" (French decimal comma). */
    public static String number(double v) {
        String pattern = v == Math.rint(v) ? "%.0f" : Math.abs(v) < 0.1 ? "%.3f" : "%.1f";
        return String.format(Locale.FRANCE, pattern, v);
    }
}
