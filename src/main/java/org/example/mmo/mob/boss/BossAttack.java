package org.example.mmo.mob.boss;

import net.minestom.server.entity.Player;

/**
 * One attack of a boss: an announcement (a pose, a sound, a zone on the ground), the strike, a recovery.
 * The fight picks a usable one when idle, then ticks it until it ends; a Brèche or a new phase cancels it.
 * Values are read from the tuning at each use, so {@code /reloadconfig} changes the next attack.
 */
public abstract class BossAttack {

    private final String name;

    protected BossAttack(String name) {
        this.name = name;
    }

    public String name() {
        return name;
    }

    /** Seconds before this attack can be picked again, counted from its start. */
    public abstract double cooldownSeconds();

    /** Relative odds among the usable attacks. */
    public int weight() {
        return 1;
    }

    /** Whether it makes sense now against {@code target} (range, state). The cooldown is checked by the fight. */
    public abstract boolean usable(BossFight fight, Player target);

    public abstract void start(BossFight fight, Player target);

    /** One tick; false once the attack is over. */
    public abstract boolean tick(BossFight fight);

    /** Interrupted (Brèche, phase change, reset): stop sounds, drop pieces that must not outlive it. */
    public void cancel(BossFight fight) {}
}
