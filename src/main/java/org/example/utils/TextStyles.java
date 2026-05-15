package org.example.utils;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.util.RGBLike;

/**
 * Helpers for building modern-looking text components: bold + per-character gradient.
 *
 * <p>Each character of the input is given its own colour, interpolated between {@code start}
 * and {@code end} via {@link TextColor#lerp(float, RGBLike, RGBLike)}. Spaces are preserved
 * but kept transparent to colour shifting so multi-word strings still flow cleanly.</p>
 */
public final class TextStyles {

    // ── Dark-overlay palette (NPC dialogs, world labels) ──────────────────────────
    public static final NamedTextColor TITLE_START   = NamedTextColor.GOLD;
    public static final NamedTextColor TITLE_END     = NamedTextColor.AQUA;
    public static final NamedTextColor TALK_START    = NamedTextColor.GREEN;
    public static final NamedTextColor TALK_END      = NamedTextColor.AQUA;
    public static final NamedTextColor SHOP_START    = NamedTextColor.GOLD;
    public static final NamedTextColor SHOP_END      = NamedTextColor.LIGHT_PURPLE;
    public static final NamedTextColor QUEST_START   = NamedTextColor.LIGHT_PURPLE;
    public static final NamedTextColor QUEST_END     = NamedTextColor.AQUA;
    public static final NamedTextColor PRIMARY_START = NamedTextColor.GOLD;
    public static final NamedTextColor PRIMARY_END   = NamedTextColor.YELLOW;
    public static final NamedTextColor DANGER_START  = NamedTextColor.RED;
    public static final NamedTextColor DANGER_END    = NamedTextColor.GOLD;
    public static final NamedTextColor NPC_START     = NamedTextColor.GOLD;
    public static final NamedTextColor NPC_END       = NamedTextColor.YELLOW;
    public static final NamedTextColor MOB_START     = NamedTextColor.RED;
    public static final NamedTextColor MOB_END       = NamedTextColor.GOLD;

    // ── Light-background palette (inventory titles, custom-name labels on light slots) ──
    public static final NamedTextColor INV_TITLE_START   = NamedTextColor.DARK_PURPLE;
    public static final NamedTextColor INV_TITLE_END     = NamedTextColor.DARK_AQUA;
    public static final NamedTextColor INV_PRIMARY_START = NamedTextColor.DARK_RED;
    public static final NamedTextColor INV_PRIMARY_END   = NamedTextColor.DARK_PURPLE;
    public static final NamedTextColor INV_ACTION_START  = NamedTextColor.DARK_GREEN;
    public static final NamedTextColor INV_ACTION_END    = NamedTextColor.DARK_BLUE;
    public static final NamedTextColor INV_DANGER_START  = NamedTextColor.DARK_RED;
    public static final NamedTextColor INV_DANGER_END    = NamedTextColor.RED;

    private TextStyles() {
    }

    // ── Dark-overlay helpers ─────────────────────────────────────────────────────

    /** Bold GOLD→AQUA gradient — page/section titles in dark dialogs. */
    public static Component title(String text) {
        return gradientBold(text, TITLE_START, TITLE_END);
    }

    /** Bold GREEN→AQUA — "Parler" / talk-objective buttons. */
    public static Component talk(String text) {
        return gradientBold(text, TALK_START, TALK_END);
    }

    /** Bold GOLD→LIGHT_PURPLE — shop entry buttons inside NPC dialogs. */
    public static Component shop(String text) {
        return gradientBold(text, SHOP_START, SHOP_END);
    }

    /** Bold LIGHT_PURPLE→AQUA — quest-related buttons (dialogs, turn-in, available, list rows). */
    public static Component quest(String text) {
        return gradientBold(text, QUEST_START, QUEST_END);
    }

    /** Bold GOLD→YELLOW — neutral primary buttons (Accepter, Suivant, Terminer). */
    public static Component primary(String text) {
        return gradientBold(text, PRIMARY_START, PRIMARY_END);
    }

    // ── Inventory (light bg) helpers ─────────────────────────────────────────────

    /** Bold DARK_PURPLE→DARK_AQUA — inventory title strips (chest/hopper). */
    public static Component titleInv(String text) {
        return gradientBold(text, INV_TITLE_START, INV_TITLE_END);
    }

    /** Bold DARK_RED→DARK_PURPLE — neutral buttons inside light-bg inventories. */
    public static Component primaryInv(String text) {
        return gradientBold(text, INV_PRIMARY_START, INV_PRIMARY_END);
    }

    /** Bold DARK_GREEN→DARK_BLUE — positive action inside light-bg inventories. */
    public static Component actionInv(String text) {
        return gradientBold(text, INV_ACTION_START, INV_ACTION_END);
    }

    /** Bold DARK_RED→RED — alerts/cancel inside light-bg inventories. */
    public static Component dangerInv(String text) {
        return gradientBold(text, INV_DANGER_START, INV_DANGER_END);
    }

    /** Bold gradient component built from plain text. */
    public static Component gradientBold(String text, RGBLike start, RGBLike end) {
        return gradient(text, start, end).decorate(TextDecoration.BOLD);
    }

    /** Gradient component built from plain text (no bold). */
    public static Component gradient(String text, RGBLike start, RGBLike end) {
        if (text == null || text.isEmpty()) {
            return Component.empty();
        }
        int length = text.length();
        if (length == 1) {
            return Component.text(text).color(TextColor.color(start));
        }
        TextComponent.Builder builder = Component.text();
        for (int i = 0; i < length; i++) {
            float ratio = (float) i / (length - 1);
            TextColor color = TextColor.lerp(ratio, start, end);
            builder.append(Component.text(String.valueOf(text.charAt(i))).color(color));
        }
        return builder.build();
    }

    /**
     * Same as {@link #gradient(String, RGBLike, RGBLike)} but starts from an existing component:
     * we flatten its plain-text content and re-style it. Original colours are dropped — this is
     * the cost of applying a gradient over arbitrary input.
     */
    public static Component gradientBold(Component source, RGBLike start, RGBLike end) {
        String plain = plainText(source);
        return gradientBold(plain, start, end);
    }

    private static String plainText(Component source) {
        if (source == null) return "";
        StringBuilder sb = new StringBuilder();
        appendPlain(source, sb);
        return sb.toString();
    }

    private static void appendPlain(Component component, StringBuilder sb) {
        if (component instanceof TextComponent tc) {
            sb.append(tc.content());
        }
        for (Component child : component.children()) {
            appendPlain(child, sb);
        }
    }
}
