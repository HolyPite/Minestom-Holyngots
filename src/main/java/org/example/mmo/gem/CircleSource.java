package org.example.mmo.gem;

/**
 * Where an active Circle draws its energy (Aetheidos, Grimoire des Cercles, step 1: the Source).
 * Decides whether casting costs the bearer's Souffle — see {@code docs/design/combat/souffle-esquive.md} §3.
 */
public enum CircleSource {
    /** Yod — the bearer's own vital force: costs Souffle. */
    VOLONTE("Volonté", "𐤉"),
    /** Tet — energy stored in the engraving: free in Souffle, limited by the cooldown. */
    ANCRE("Ancre", "𐤈"),
    /** Qoph — drawn from the surroundings: free, context-bound (not used yet). */
    AMBIANT("Ambiant", "𐤒");

    public final String label;
    /** Phoenician glyph engraved at the Circle's centre. */
    public final String symbol;

    CircleSource(String label, String symbol) {
        this.label = label;
        this.symbol = symbol;
    }

    /** Lore line for a gem's effect section, e.g. "Source : 𐤉 Volonté — 20 Souffle". */
    public String loreLine(double souffleCost) {
        String line = "Source : " + symbol + " " + label;
        if (this == VOLONTE && souffleCost > 0) line += " — " + (int) Math.round(souffleCost) + " Souffle";
        return line;
    }
}
