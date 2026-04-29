package org.example.mmo.economy;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;

public final class Currency {

    public static final long SILVER_VALUE  = 100L;
    public static final long GOLD_VALUE    = 10_000L;
    public static final long VERMEIL_VALUE = 1_000_000L;

    private Currency() {}

    public static String format(long copper) {
        if (copper <= 0) return "0 pc";
        StringBuilder sb = new StringBuilder();
        long remaining = copper;

        long pv = remaining / VERMEIL_VALUE;
        if (pv > 0) { sb.append(pv).append(" pv "); remaining -= pv * VERMEIL_VALUE; }

        long po = remaining / GOLD_VALUE;
        if (po > 0) { sb.append(po).append(" po "); remaining -= po * GOLD_VALUE; }

        long pa = remaining / SILVER_VALUE;
        if (pa > 0) { sb.append(pa).append(" pa "); remaining -= pa * SILVER_VALUE; }

        if (remaining > 0) sb.append(remaining).append(" pc");

        return sb.toString().trim();
    }

    public static Component formatComponent(long copper) {
        return Component.text(format(copper), NamedTextColor.GOLD);
    }

    public static long itemValue(String itemId) {
        return switch (itemId) {
            case "copper_coin"  -> 1L;
            case "silver_coin"  -> SILVER_VALUE;
            case "gold_coin"    -> GOLD_VALUE;
            case "vermeil_coin" -> VERMEIL_VALUE;
            default -> 0L;
        };
    }

    public static boolean isCurrencyItem(String itemId) {
        return itemValue(itemId) > 0;
    }
}
