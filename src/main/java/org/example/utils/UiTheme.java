package org.example.utils;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextColor;
import net.minestom.server.item.ItemStack;
import net.minestom.server.item.Material;

/**
 * Project-wide UI constants — the single source of truth for inventory chrome and currency colours.
 *
 * <p>Change a value here and every HUD that references it updates. GUIs alias the shared {@link #FILLER}
 * (e.g. {@code private static final ItemStack FILLER = UiTheme.FILLER;}) rather than building their own,
 * so the whole server's filler can be re-skinned from this one file.</p>
 */
public final class UiTheme {

    private UiTheme() {}

    // ── Inventory filler ──────────────────────────────────────────────────────────
    /** Material of the inert "filler" panes that pad empty GUI slots. Change once → all GUIs follow. */
    public static final Material FILLER_MATERIAL = Material.GRAY_STAINED_GLASS_PANE;

    /** Shared empty-named filler stack. ItemStacks are immutable, so this single instance is reused safely. */
    public static final ItemStack FILLER = ItemStack.of(FILLER_MATERIAL).withCustomName(Component.empty());

    // ── Currency metal colours (DA §3.5) ──────────────────────────────────────────
    /** Cuivre — unit {@code PC}. */
    public static final TextColor COPPER  = TextColor.color(0xB5651D);
    /** Argent — unit {@code PA}. */
    public static final TextColor SILVER  = TextColor.color(0xC8D2DC);
    /** Or — unit {@code PO}. */
    public static final TextColor GOLD    = TextColor.color(0xFFC83D);
    /** Vermeil — unit {@code PV}. */
    public static final TextColor VERMEIL = TextColor.color(0xE34B6A);
}
