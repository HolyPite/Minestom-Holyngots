package org.example.mmo.mob.boss.fx;

import net.minestom.server.coordinate.Pos;
import net.minestom.server.entity.Entity;
import net.minestom.server.instance.Instance;
import net.minestom.server.instance.block.Block;

/**
 * A block that beats: a displayed cube which swells and shrinks back, animated by the client. Beats on its own
 * every {@code period} ticks; {@link #beat} forces a stronger one (the Heart before a Pulsation).
 */
public final class Pulse implements BossFx {

    private final Entity display;
    private final double size;
    private int period;
    private double amplitude;
    private int ticks;
    private int shrinkAt = -1;
    private int shrinkTicks;

    public Pulse(Instance instance, Pos center, Block block, double size, int period, double amplitude) {
        this.display = Displays.block(instance, center, block, true);
        this.size = size;
        this.period = period;
        this.amplitude = amplitude;
        Displays.centredCube(display, size, 0);
    }

    /** The regular beat: every {@code period} ticks, swelling by {@code amplitude} (0.1 = +10 %). */
    public void rhythm(int period, double amplitude) {
        this.period = Math.max(4, period);
        this.amplitude = amplitude;
    }

    /** One beat now: swells by {@code amplitude} over {@code ticks}, then shrinks back as fast. */
    public void beat(double amplitude, int ticks) {
        Displays.centredCube(display, size * (1 + amplitude), ticks);
        shrinkAt = this.ticks + ticks;
        shrinkTicks = Math.max(2, ticks * 2);
    }

    public Entity entity() {
        return display;
    }

    @Override
    public boolean tick() {
        if (display.isRemoved()) return false;
        ticks++;
        if (ticks == shrinkAt) {
            Displays.centredCube(display, size, shrinkTicks);
            shrinkAt = -1;
        } else if (shrinkAt < 0 && period > 0 && ticks % period == 0) {
            beat(amplitude, Math.max(2, period / 4));
        }
        return true;
    }

    @Override
    public void remove() {
        if (!display.isRemoved()) display.remove();
    }
}
