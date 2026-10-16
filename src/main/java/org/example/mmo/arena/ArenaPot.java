package org.example.mmo.arena;

import net.kyori.adventure.text.Component;
import org.example.mmo.loot.LootRoller;
import org.example.mmo.loot.LootText;

import java.util.ArrayList;
import java.util.List;

/** A player's arena loot at stake: money + GameItem ids, untouchable until cashed out. */
final class ArenaPot {

    long copper;
    final List<String> items = new ArrayList<>();

    boolean isEmpty() {
        return copper <= 0 && items.isEmpty();
    }

    void add(ArenaPot other) {
        copper += other.copper;
        items.addAll(other.items);
    }

    static ArenaPot of(LootRoller.Drop drop) {
        ArenaPot pot = new ArenaPot();
        pot.copper = drop.copper();
        pot.items.addAll(drop.items());
        return pot;
    }

    Component describe() {
        return LootText.describe(copper, items);
    }
}
