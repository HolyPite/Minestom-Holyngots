package org.example.mmo.economy.shop;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public final class ShopRegistry {

    private static final Map<String, ShopDefinition> SHOPS     = new HashMap<>();
    private static final Map<String, List<String>>   NPC_SHOPS = new HashMap<>();

    private ShopRegistry() {}

    public static void registerShop(ShopDefinition shop) {
        SHOPS.put(shop.id(), shop);
    }

    public static void linkNpc(String npcId, String shopId) {
        NPC_SHOPS.computeIfAbsent(npcId, k -> new ArrayList<>()).add(shopId);
    }

    public static void register(String npcId, ShopDefinition shop) {
        registerShop(shop);
        linkNpc(npcId, shop.id());
    }

    public static List<ShopDefinition> forNpc(String npcId) {
        List<String> ids = NPC_SHOPS.getOrDefault(npcId, List.of());
        return ids.stream()
                .map(SHOPS::get)
                .filter(s -> s != null)
                .toList();
    }

    public static boolean hasShop(String npcId) {
        List<String> ids = NPC_SHOPS.get(npcId);
        return ids != null && !ids.isEmpty();
    }

    public static Optional<ShopDefinition> byId(String shopId) {
        return Optional.ofNullable(SHOPS.get(shopId));
    }
}
