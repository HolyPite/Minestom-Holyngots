package org.example.mmo.gem;

import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.example.mmo.item.GameItem;
import org.example.mmo.item.ItemRegistry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

public final class GemRegistry {

    private static final Logger LOGGER = LoggerFactory.getLogger(GemRegistry.class);
    private static final Map<String, GemDefinition> MAP = new LinkedHashMap<>();

    private GemRegistry() {}

    public static void register(GemDefinition def) {
        Objects.requireNonNull(def, "def");
        MAP.put(def.id(), def);
        LOGGER.info("Registered gem {}", def.id());
    }

    public static GemDefinition byId(String id) {
        return MAP.get(id);
    }

    public static boolean isGem(String id) {
        return id != null && MAP.containsKey(id);
    }

    /** Name without the "Cercle de / du / d'" prefix, for compact HUDs (spell bar, sidebar). */
    public static String shortName(String id) {
        GameItem item = ItemRegistry.byId(id);
        if (item == null) return id;
        String name = PlainTextComponentSerializer.plainText().serialize(item.displayName);
        return name.replaceFirst("^Cercle (de la |de l'|du |des |de |d')", "");
    }

    public static Map<String, GemDefinition> all() {
        return Map.copyOf(MAP);
    }
}
