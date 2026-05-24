package org.example.mmo.player.menu;

import net.minestom.server.tag.Tag;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

public final class PlayerMenuRegistry {

    public static final Tag<String> ENTRY_TAG = Tag.String("mmo:menu_entry_id");

    private static final Map<String, PlayerMenuEntry> ENTRIES = new LinkedHashMap<>();

    private PlayerMenuRegistry() {}

    public static void register(PlayerMenuEntry entry) {
        Objects.requireNonNull(entry, "entry");
        if (ENTRIES.putIfAbsent(entry.id(), entry) != null) {
            throw new IllegalStateException("Menu entry already registered: " + entry.id());
        }
    }

    public static PlayerMenuEntry byId(String id) {
        return ENTRIES.get(id);
    }

    public static Collection<PlayerMenuEntry> all() {
        return ENTRIES.values();
    }
}
