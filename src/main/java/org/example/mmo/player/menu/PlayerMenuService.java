package org.example.mmo.player.menu;

import net.minestom.server.MinecraftServer;
import net.minestom.server.entity.Player;
import net.minestom.server.event.Event;
import net.minestom.server.event.EventNode;
import net.minestom.server.event.player.PlayerPacketEvent;
import net.minestom.server.event.player.PlayerSpawnEvent;
import net.minestom.server.event.trait.PlayerEvent;
import net.minestom.server.network.packet.client.play.ClientPlaceRecipePacket;
import net.minestom.server.recipe.RecipeManager;
import net.minestom.server.recipe.display.RecipeDisplay;
import net.minestom.server.recipe.display.SlotDisplay;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class PlayerMenuService {

    private static final Logger LOG = LoggerFactory.getLogger(PlayerMenuService.class);

    private PlayerMenuService() {}

    public static void registerRecipes() {
        RecipeManager recipeManager = MinecraftServer.getRecipeManager();
        for (PlayerMenuEntry entry : PlayerMenuRegistry.all()) {
            recipeManager.addRecipe(new PlayerMenuRecipe(entry), entry::visibleTo);
        }
        LOG.info("Registered {} player menu entries as recipe book entries.", PlayerMenuRegistry.all().size());
    }

    /** Re-sends the player's recipe book so entries whose {@code visibleTo} changed appear / disappear. */
    public static void refreshEntries(Player player) {
        player.sendPacket(MinecraftServer.getRecipeManager().createRecipeBookResetPacket(player));
    }

    public static void init(EventNode<Event> gameNode, EventNode<PlayerEvent> playerNode) {
        // Push the recipe book to the player on spawn so the entries appear in their book.
        playerNode.addListener(PlayerSpawnEvent.class, event -> {
            Player player = event.getPlayer();
            player.sendPacket(MinecraftServer.getRecipeManager().getDeclareRecipesPacket());
            refreshEntries(player);
        });

        // Intercept clicks on our menu entries before Minestom's default RecipeListener sends a ghost recipe.
        // PlayerPacketEvent is fired on the global event handler, so listen there rather than on playerNode.
        MinecraftServer.getGlobalEventHandler().addListener(PlayerPacketEvent.class, event -> {
            if (!(event.getPacket() instanceof ClientPlaceRecipePacket place)) return;

            RecipeManager rm = MinecraftServer.getRecipeManager();
            RecipeDisplay display = rm.getRecipeDisplay(place.recipeDisplayId(), event.getPlayer());
            if (!(display instanceof RecipeDisplay.CraftingShapeless shapeless)) return;
            if (!(shapeless.result() instanceof SlotDisplay.ItemStack iconDisplay)) return;

            String entryId = iconDisplay.itemStack().getTag(PlayerMenuRegistry.ENTRY_TAG);
            if (entryId == null) return;

            PlayerMenuEntry entry = PlayerMenuRegistry.byId(entryId);
            if (entry == null) return;

            event.setCancelled(true);
            if (!entry.visibleTo(event.getPlayer())) return;
            try {
                entry.onClick(event.getPlayer());
            } catch (Exception e) {
                LOG.error("Menu entry {} failed", entryId, e);
            }
        });
    }
}
