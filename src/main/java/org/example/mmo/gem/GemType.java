package org.example.mmo.gem;

/**
 * The two kinds of skill gem.
 *
 * <ul>
 *   <li>{@link #ACTIF} — a power the player triggers manually (swap-hand key), with a cooldown.</li>
 *   <li>{@link #PASSIF} — always-on while equipped. May carry a {@code SkillTrigger} to fire a power
 *       on an event (on-hit, on-damaged…); a triggered passive is still a passive, not a third type.</li>
 * </ul>
 */
public enum GemType {
    ACTIF,
    PASSIF
}
