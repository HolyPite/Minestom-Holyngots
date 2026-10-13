package org.example.mmo.economy;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.example.utils.UiTheme;

public final class Currency {

    public static final long SILVER_VALUE  = 100L;
    public static final long GOLD_VALUE    = 10_000L;
    public static final long VERMEIL_VALUE = 1_000_000L;

    private Currency() {}

    /** Plain-text amount with UPPERCASE units, e.g. {@code "3 PO 5 PA 20 PC"} (DA §3.5). */
    public static String format(long copper) {
        if (copper <= 0) return "0 PC";
        StringBuilder sb = new StringBuilder();
        long remaining = copper;

        long pv = remaining / VERMEIL_VALUE;
        if (pv > 0) { sb.append(pv).append(" PV "); remaining -= pv * VERMEIL_VALUE; }

        long po = remaining / GOLD_VALUE;
        if (po > 0) { sb.append(po).append(" PO "); remaining -= po * GOLD_VALUE; }

        long pa = remaining / SILVER_VALUE;
        if (pa > 0) { sb.append(pa).append(" PA "); remaining -= pa * SILVER_VALUE; }

        if (remaining > 0) sb.append(remaining).append(" PC");

        return sb.toString().trim();
    }

    /**
     * Coloured amount — each metal segment ({@code value + unit}) is painted in that metal's colour
     * (DA §3.5). Italic is disabled on every segment so it renders cleanly inside item lore.
     */
    public static Component formatComponent(long copper) {
        if (copper <= 0) {
            return segment(0, "PC", UiTheme.COPPER);
        }
        TextComponent.Builder builder = Component.text();
        long remaining = copper;
        boolean first = true;

        long pv = remaining / VERMEIL_VALUE;
        if (pv > 0) { first = append(builder, first, pv, "PV", UiTheme.VERMEIL); remaining -= pv * VERMEIL_VALUE; }

        long po = remaining / GOLD_VALUE;
        if (po > 0) { first = append(builder, first, po, "PO", UiTheme.GOLD); remaining -= po * GOLD_VALUE; }

        long pa = remaining / SILVER_VALUE;
        if (pa > 0) { first = append(builder, first, pa, "PA", UiTheme.SILVER); remaining -= pa * SILVER_VALUE; }

        if (remaining > 0) append(builder, first, remaining, "PC", UiTheme.COPPER);

        return builder.build();
    }

    private static boolean append(TextComponent.Builder builder, boolean first, long amount, String unit, TextColor color) {
        if (!first) {
            builder.append(Component.text(" ", NamedTextColor.GRAY).decoration(TextDecoration.ITALIC, false));
        }
        builder.append(segment(amount, unit, color));
        return false;
    }

    private static Component segment(long amount, String unit, TextColor color) {
        return Component.text(amount + " " + unit, color).decoration(TextDecoration.ITALIC, false);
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
