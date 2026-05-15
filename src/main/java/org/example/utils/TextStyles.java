package org.example.utils;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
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

    private TextStyles() {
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
