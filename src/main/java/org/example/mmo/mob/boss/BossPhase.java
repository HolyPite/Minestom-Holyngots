package org.example.mmo.mob.boss;

import net.kyori.adventure.bossbar.BossBar;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Predicate;

/**
 * A phase of a boss: its attacks, how it moves, the colour of its bar, and when it ends ({@code done} → the
 * next phase of the script). Built per fight, since attacks and hooks may keep state.
 */
public final class BossPhase {

    final String name;
    final BossBar.Color color;
    final List<BossAttack> attacks;
    final Consumer<BossFight> onEnter;
    final Consumer<BossFight> onTick;
    final Predicate<BossFight> done;
    final Predicate<BossFight> canAttack;
    final Predicate<BossFight> chase;
    final double speedBonus;
    final double telegraphFactor;

    private BossPhase(Builder b) {
        this.name = b.name;
        this.color = b.color;
        this.attacks = List.copyOf(b.attacks);
        this.onEnter = b.onEnter;
        this.onTick = b.onTick;
        this.done = b.done;
        this.canAttack = b.canAttack;
        this.chase = b.chase;
        this.speedBonus = b.speedBonus;
        this.telegraphFactor = b.telegraphFactor;
    }

    public String name() {
        return name;
    }

    public static Builder builder(String name, BossBar.Color color) {
        return new Builder(name, color);
    }

    public static final class Builder {
        private final String name;
        private final BossBar.Color color;
        private final List<BossAttack> attacks = new ArrayList<>();
        private Consumer<BossFight> onEnter = f -> {};
        private Consumer<BossFight> onTick = f -> {};
        private Predicate<BossFight> done = f -> false;
        private Predicate<BossFight> canAttack = f -> true;
        private Predicate<BossFight> chase = f -> true;
        private double speedBonus;
        private double telegraphFactor = 1;

        private Builder(String name, BossBar.Color color) {
            this.name = name;
            this.color = color;
        }

        public Builder attack(BossAttack attack) {
            attacks.add(attack);
            return this;
        }

        public Builder onEnter(Consumer<BossFight> action) {
            onEnter = onEnter.andThen(action);
            return this;
        }

        public Builder onTick(Consumer<BossFight> action) {
            onTick = onTick.andThen(action);
            return this;
        }

        /** When the phase is over: the fight moves to the next one. */
        public Builder until(Predicate<BossFight> condition) {
            done = condition;
            return this;
        }

        /** While false, no new attack starts (walking to a spot, a cutscene). */
        public Builder attackWhen(Predicate<BossFight> condition) {
            canAttack = condition;
            return this;
        }

        /** While false, the boss does not chase its target (the script moves it itself). */
        public Builder chaseWhen(Predicate<BossFight> condition) {
            chase = condition;
            return this;
        }

        /** Movement speed bonus of the phase (0.2 = +20 %). */
        public Builder speedBonus(double bonus) {
            speedBonus = bonus;
            return this;
        }

        /** Announcement durations × factor (0.75 = 25 % shorter). */
        public Builder telegraph(double factor) {
            telegraphFactor = factor;
            return this;
        }

        public BossPhase build() {
            return new BossPhase(this);
        }
    }
}
