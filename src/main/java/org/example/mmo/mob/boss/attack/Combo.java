package org.example.mmo.mob.boss.attack;

import net.minestom.server.entity.Player;
import org.example.mmo.mob.boss.BossAttack;
import org.example.mmo.mob.boss.BossFight;

import java.util.List;
import java.util.function.DoubleSupplier;
import java.util.function.Predicate;

/**
 * L'Enchaînement: several attacks in a row with almost no pause (Fauche, Fauche, Martèlement): read each
 * announcement and keep enough Souffle for two dodges. Each step is started directly, ignoring its own cooldown.
 */
public final class Combo extends BossAttack {

    private static final int STEP_GAP = 3;

    private final List<BossAttack> steps;
    private final DoubleSupplier cooldown;
    private final Predicate<Double> inRange;
    private Player target;
    private int index;
    private int gap;

    /** @param inRange distance to the target → whether the combo may start */
    public Combo(String name, List<BossAttack> steps, DoubleSupplier cooldownSeconds, Predicate<Double> inRange) {
        super(name);
        this.steps = List.copyOf(steps);
        this.cooldown = cooldownSeconds;
        this.inRange = inRange;
    }

    @Override
    public double cooldownSeconds() {
        return cooldown.getAsDouble();
    }

    @Override
    public boolean usable(BossFight f, Player target) {
        return inRange.test(f.distance(target));
    }

    @Override
    public void start(BossFight f, Player target) {
        this.target = target;
        index = 0;
        gap = 0;
        steps.getFirst().start(f, target);
    }

    @Override
    public boolean tick(BossFight f) {
        if (gap > 0) {
            if (--gap == 0) {
                Player t = f.target() != null ? f.target() : target;
                steps.get(index).start(f, t);
            }
            return true;
        }
        if (steps.get(index).tick(f)) return true;
        if (++index >= steps.size()) return false;
        gap = STEP_GAP;
        return true;
    }

    @Override
    public void cancel(BossFight f) {
        if (index < steps.size()) steps.get(index).cancel(f);
    }
}
