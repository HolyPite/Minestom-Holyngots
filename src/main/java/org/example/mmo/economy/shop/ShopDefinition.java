package org.example.mmo.economy.shop;

import net.kyori.adventure.text.Component;

import java.util.List;

public final class ShopDefinition {

    private final String id;
    private final Component title;
    private final List<ShopEntry> entries;

    public ShopDefinition(String id, Component title, List<ShopEntry> entries) {
        this.id      = id;
        this.title   = title;
        this.entries = List.copyOf(entries);
    }

    public String id()     { return id; }
    public Component title() { return title; }
    public List<ShopEntry> entries() { return entries; }

    public List<ShopEntry> buyableEntries() {
        return entries.stream().filter(ShopEntry::isBuyable).toList();
    }

    public List<ShopEntry> sellableEntries() {
        return entries.stream().filter(ShopEntry::isSellable).toList();
    }
}
