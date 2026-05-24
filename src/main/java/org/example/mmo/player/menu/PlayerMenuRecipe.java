package org.example.mmo.player.menu;

import net.minestom.server.item.ItemStack;
import net.minestom.server.item.Material;
import net.minestom.server.recipe.Recipe;
import net.minestom.server.recipe.RecipeBookCategory;
import net.minestom.server.recipe.display.RecipeDisplay;
import net.minestom.server.recipe.display.SlotDisplay;

import java.util.List;

/**
 * A fake shapeless "recipe" used to materialise a menu entry in the player's recipe book.
 *
 * <p>Both the ingredient and the result are the entry's icon stack — the layout looks neutral
 * (icon → icon) and the icon's custom name + lore act as the entry's label and hover tooltip.
 * The icon carries {@link PlayerMenuRegistry#ENTRY_TAG} so that clicks routed via
 * {@code ClientPlaceRecipePacket} can be resolved back to a {@link PlayerMenuEntry}.</p>
 */
public record PlayerMenuRecipe(PlayerMenuEntry entry) implements Recipe {

    @Override
    public List<RecipeDisplay> createRecipeDisplays() {
        ItemStack icon = entry.icon().withTag(PlayerMenuRegistry.ENTRY_TAG, entry.id());
        SlotDisplay iconDisplay = new SlotDisplay.ItemStack(icon);
        return List.of(new RecipeDisplay.CraftingShapeless(
                List.of(iconDisplay),
                iconDisplay,
                new SlotDisplay.Item(Material.CRAFTING_TABLE)
        ));
    }

    @Override
    public RecipeBookCategory recipeBookCategory() {
        return RecipeBookCategory.CRAFTING_MISC;
    }
}
