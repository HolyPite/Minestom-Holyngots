package org.example.mmo.world;

import net.minestom.server.instance.block.Block;

import static org.example.mmo.world.BlockInteractionHintService.hint;
import static org.example.mmo.world.BlockInteractionHintService.register;

public final class WorldInteractionBootstrap {

    private WorldInteractionBootstrap() {}

    public static void init() {
        doors();
        trapdoors();
        fenceGates();
        containers();
        workstations();
        mechanisms();
    }

    // ── Portes ────────────────────────────────────────────────────────────────

    private static void doors() {
        var h = hint("Ouvrir / Fermer", "Clic droit");
        register(Block.OAK_DOOR,      h);
        register(Block.SPRUCE_DOOR,   h);
        register(Block.BIRCH_DOOR,    h);
        register(Block.JUNGLE_DOOR,   h);
        register(Block.ACACIA_DOOR,   h);
        register(Block.DARK_OAK_DOOR, h);
        register(Block.MANGROVE_DOOR, h);
        register(Block.CHERRY_DOOR,   h);
        register(Block.BAMBOO_DOOR,   h);
        register(Block.CRIMSON_DOOR,  h);
        register(Block.WARPED_DOOR,   h);
        register(Block.COPPER_DOOR,          h);
        register(Block.EXPOSED_COPPER_DOOR,  h);
        register(Block.WEATHERED_COPPER_DOOR, h);
        register(Block.OXIDIZED_COPPER_DOOR, h);
        register(Block.WAXED_COPPER_DOOR,          h);
        register(Block.WAXED_EXPOSED_COPPER_DOOR,  h);
        register(Block.WAXED_WEATHERED_COPPER_DOOR, h);
        register(Block.WAXED_OXIDIZED_COPPER_DOOR, h);
        register(Block.IRON_DOOR, hint("Interagir", "Clic droit"));
    }

    // ── Trappes ───────────────────────────────────────────────────────────────

    private static void trapdoors() {
        var h = hint("Ouvrir / Fermer", "Clic droit");
        register(Block.OAK_TRAPDOOR,      h);
        register(Block.SPRUCE_TRAPDOOR,   h);
        register(Block.BIRCH_TRAPDOOR,    h);
        register(Block.JUNGLE_TRAPDOOR,   h);
        register(Block.ACACIA_TRAPDOOR,   h);
        register(Block.DARK_OAK_TRAPDOOR, h);
        register(Block.MANGROVE_TRAPDOOR, h);
        register(Block.CHERRY_TRAPDOOR,   h);
        register(Block.BAMBOO_TRAPDOOR,   h);
        register(Block.CRIMSON_TRAPDOOR,  h);
        register(Block.WARPED_TRAPDOOR,   h);
        register(Block.COPPER_TRAPDOOR,          h);
        register(Block.EXPOSED_COPPER_TRAPDOOR,  h);
        register(Block.WEATHERED_COPPER_TRAPDOOR, h);
        register(Block.OXIDIZED_COPPER_TRAPDOOR, h);
        register(Block.WAXED_COPPER_TRAPDOOR,          h);
        register(Block.WAXED_EXPOSED_COPPER_TRAPDOOR,  h);
        register(Block.WAXED_WEATHERED_COPPER_TRAPDOOR, h);
        register(Block.WAXED_OXIDIZED_COPPER_TRAPDOOR, h);
        register(Block.IRON_TRAPDOOR, hint("Interagir", "Clic droit"));
    }

    // ── Portillons ────────────────────────────────────────────────────────────

    private static void fenceGates() {
        var h = hint("Ouvrir / Fermer", "Clic droit");
        register(Block.OAK_FENCE_GATE,      h);
        register(Block.SPRUCE_FENCE_GATE,   h);
        register(Block.BIRCH_FENCE_GATE,    h);
        register(Block.JUNGLE_FENCE_GATE,   h);
        register(Block.ACACIA_FENCE_GATE,   h);
        register(Block.DARK_OAK_FENCE_GATE, h);
        register(Block.MANGROVE_FENCE_GATE, h);
        register(Block.CHERRY_FENCE_GATE,   h);
        register(Block.BAMBOO_FENCE_GATE,   h);
        register(Block.CRIMSON_FENCE_GATE,  h);
        register(Block.WARPED_FENCE_GATE,   h);
    }

    // ── Conteneurs ────────────────────────────────────────────────────────────

    private static void containers() {
        var hFouiller = hint("Fouiller", "Clic droit");
        register(Block.CHEST,         hFouiller);
        register(Block.TRAPPED_CHEST, hFouiller);
        register(Block.BARREL,        hFouiller);
        register(Block.ENDER_CHEST,   hint("Coffre de l'Éther", "Clic droit"));

        var hShulker = hint("Fouiller", "Clic droit");
        register(Block.SHULKER_BOX,             hShulker);
        register(Block.WHITE_SHULKER_BOX,       hShulker);
        register(Block.ORANGE_SHULKER_BOX,      hShulker);
        register(Block.MAGENTA_SHULKER_BOX,     hShulker);
        register(Block.LIGHT_BLUE_SHULKER_BOX,  hShulker);
        register(Block.YELLOW_SHULKER_BOX,      hShulker);
        register(Block.LIME_SHULKER_BOX,        hShulker);
        register(Block.PINK_SHULKER_BOX,        hShulker);
        register(Block.GRAY_SHULKER_BOX,        hShulker);
        register(Block.LIGHT_GRAY_SHULKER_BOX,  hShulker);
        register(Block.CYAN_SHULKER_BOX,        hShulker);
        register(Block.PURPLE_SHULKER_BOX,      hShulker);
        register(Block.BLUE_SHULKER_BOX,        hShulker);
        register(Block.BROWN_SHULKER_BOX,       hShulker);
        register(Block.GREEN_SHULKER_BOX,       hShulker);
        register(Block.RED_SHULKER_BOX,         hShulker);
        register(Block.BLACK_SHULKER_BOX,       hShulker);
    }

    // ── Établis / Métiers ─────────────────────────────────────────────────────

    private static void workstations() {
        register(Block.CRAFTING_TABLE,    hint("Fabriquer", "Clic droit"));
        register(Block.FURNACE,           hint("Fondre", "Clic droit"));
        register(Block.BLAST_FURNACE,     hint("Fondre (métal)", "Clic droit"));
        register(Block.SMOKER,            hint("Cuisiner", "Clic droit"));
        register(Block.ANVIL,             hint("Réparer / Renommer", "Clic droit"));
        register(Block.CHIPPED_ANVIL,     hint("Réparer / Renommer", "Clic droit"));
        register(Block.DAMAGED_ANVIL,     hint("Réparer / Renommer", "Clic droit"));
        register(Block.SMITHING_TABLE,    hint("Améliorer l'équipement", "Clic droit"));
        register(Block.GRINDSTONE,        hint("Désenchanter / Réparer", "Clic droit"));
        register(Block.ENCHANTING_TABLE,  hint("Enchanter", "Clic droit"));
        register(Block.BREWING_STAND,     hint("Brasser des potions", "Clic droit"));
        register(Block.STONECUTTER,       hint("Tailler la pierre", "Clic droit"));
        register(Block.LOOM,              hint("Décorer une bannière", "Clic droit"));
        register(Block.CARTOGRAPHY_TABLE, hint("Cartographier", "Clic droit"));
        register(Block.FLETCHING_TABLE,   hint("Fabriquer des flèches", "Clic droit"));
        register(Block.LECTERN,           hint("Lire", "Clic droit"));
    }

    // ── Mécanismes ────────────────────────────────────────────────────────────

    private static void mechanisms() {
        register(Block.LEVER,              hint("Actionner", "Clic droit"));
        register(Block.STONE_BUTTON,       hint("Appuyer", "Clic droit"));
        register(Block.OAK_BUTTON,         hint("Appuyer", "Clic droit"));
        register(Block.SPRUCE_BUTTON,      hint("Appuyer", "Clic droit"));
        register(Block.BIRCH_BUTTON,       hint("Appuyer", "Clic droit"));
        register(Block.JUNGLE_BUTTON,      hint("Appuyer", "Clic droit"));
        register(Block.ACACIA_BUTTON,      hint("Appuyer", "Clic droit"));
        register(Block.DARK_OAK_BUTTON,    hint("Appuyer", "Clic droit"));
        register(Block.MANGROVE_BUTTON,    hint("Appuyer", "Clic droit"));
        register(Block.CHERRY_BUTTON,      hint("Appuyer", "Clic droit"));
        register(Block.BAMBOO_BUTTON,      hint("Appuyer", "Clic droit"));
        register(Block.CRIMSON_BUTTON,     hint("Appuyer", "Clic droit"));
        register(Block.WARPED_BUTTON,      hint("Appuyer", "Clic droit"));
        register(Block.POLISHED_BLACKSTONE_BUTTON, hint("Appuyer", "Clic droit"));
        register(Block.BELL,               hint("Sonner", "Clic droit"));
    }
}
