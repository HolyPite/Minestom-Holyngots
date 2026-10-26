package org.example.mmo.mob.boss;

import net.kyori.adventure.text.Component;

import java.util.List;

/**
 * What makes one boss: its name on the bar, its phases (built per fight), and its hooks. One instance per
 * fight, so it may keep the fight's own pieces (Nœuds, heart). A new Guardian = a new script with attacks
 * taken from {@code mob/boss/attack/}.
 */
public interface BossScript {

    Component name();

    /** The phases in order, built once when the fight starts. */
    List<BossPhase> phases(BossFight fight);

    /** Text after the name on the boss bar (« Cordons 3/5 »), or null. */
    default String barExtra(BossFight fight) {
        return null;
    }

    /** First tick, before the first phase. */
    default void onStart(BossFight fight) {}

    /** Every tick, whatever the phase. */
    default void onTick(BossFight fight) {}

    /** Everybody left (reset mode REINITIALISE): drop the fight's pieces, the fight restarts at phase 1. */
    default void onReset(BossFight fight) {}

    /** The boss died or was removed. */
    default void onEnd(BossFight fight) {}
}
