package org.example.mmo.player.menu;

import net.minestom.server.entity.Player;
import net.minestom.server.item.ItemStack;

/**
 * One entry in the player menu (the repurposed recipe-book panel).
 *
 * <p>Each entry shows up as a single "recipe" in the recipe book. The {@link #icon()} is what
 * the player sees as the recipe result (and what they hover over for the description). When the
 * player clicks the entry, {@link #onClick(Player)} fires server-side.</p>
 */
public interface PlayerMenuEntry {

    /** Stable id (e.g. {@code "stats"}). Stamped on the icon stack so we can route clicks. */
    String id();

    /** Item shown as the recipe result in the book — material is the icon, custom name + lore are the label/tooltip. */
    ItemStack icon();

    /** Fired when the player clicks the entry in the recipe book. */
    void onClick(Player player);

    /** Whether this entry appears in the player's book (and accepts their clicks). */
    default boolean visibleTo(Player player) {
        return true;
    }
}
