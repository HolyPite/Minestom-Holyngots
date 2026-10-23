package org.example.mmo.world;

import net.kyori.adventure.key.Key;
import net.minestom.server.MinecraftServer;
import net.minestom.server.instance.block.BlockHandler;
import net.minestom.server.tag.Tag;

import java.util.Collection;
import java.util.List;

/**
 * Block handlers for vanilla block entities loaded from hand-built maps. Without one, the Anvil loader
 * gives them a dummy handler, and Minestom then sends the client none of their data (blank signs,
 * plain banners). Each handler lists the NBT keys the client needs to draw the block.
 * Must be registered before any world is loaded.
 */
public final class VanillaBlockHandlers {

    private VanillaBlockHandlers() {}

    public static void init() {
        register("minecraft:sign", "front_text", "back_text", "is_waxed");
        register("minecraft:hanging_sign", "front_text", "back_text", "is_waxed");
        register("minecraft:banner", "patterns", "CustomName");
        register("minecraft:skull", "profile", "note_block_sound", "custom_name");
        register("minecraft:decorated_pot", "sherds", "item");
        register("minecraft:jigsaw", "name", "target", "pool", "final_state", "joint", "placement_priority", "selection_priority");
    }

    private static void register(String id, String... keys) {
        Key key = Key.key(id);
        List<Tag<?>> tags = java.util.Arrays.stream(keys).<Tag<?>>map(Tag::NBT).toList();
        BlockHandler handler = new BlockHandler() {
            @Override
            public Key getKey() {
                return key;
            }

            @Override
            public Collection<Tag<?>> getBlockEntityTags() {
                return tags;
            }
        };
        MinecraftServer.getBlockManager().registerHandler(id, () -> handler);
    }
}
