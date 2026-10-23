package org.example.mmo.combat.mechanic;

/** Exhaustion tier of a player's Souffle (see {@code docs/design/combat/souffle-esquive.md} §4). */
public enum SouffleState {
    /** Above the low threshold — no effect. */
    FRAIS,
    /** At or below the low threshold — warning only (panting sound). */
    HALETANT,
    /** Hit zero — slowed, no dodge / Volonté Circle, regen paused then halved until recovery. */
    EPUISE
}
