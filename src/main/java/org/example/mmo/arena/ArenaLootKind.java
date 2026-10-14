package org.example.mmo.arena;

/** What one line of an arena loot table puts in the pot. */
public enum ArenaLootKind {
    /** Money, {@code min..max} copper, scaled by {@code loot.moneyGrowthPerCycle}. */
    ARGENT,
    /** {@code min..max} random Circles. */
    CERCLE,
    /** {@code min..max} copies of the GameItem {@code item}. */
    OBJET
}
