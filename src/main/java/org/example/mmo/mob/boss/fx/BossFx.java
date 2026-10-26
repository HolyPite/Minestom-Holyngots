package org.example.mmo.mob.boss.fx;

/** A piece of a boss fight that lives for a while: a display, a puddle, a projectile. Ticked by its fight. */
public interface BossFx {

    /** One server tick; false once finished (the fight then calls {@link #remove()}). */
    boolean tick();

    /** Removes everything it spawned. Idempotent. */
    void remove();
}
