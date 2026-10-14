package org.example.mmo.arena;

/** The four frozen times of day of the arena, in the order a run walks through them (one step per wave). */
public enum ArenaPhase {
    AURORE(23_000, "Aurore"),
    ZENITH(6_000, "Zénith"),
    CREPUSCULE(12_500, "Crépuscule"),
    MINUIT(18_000, "Minuit");

    final long time;
    final String label;

    ArenaPhase(long time, String label) {
        this.time = time;
        this.label = label;
    }

    ArenaPhase next() {
        return values()[(ordinal() + 1) % values().length];
    }
}
