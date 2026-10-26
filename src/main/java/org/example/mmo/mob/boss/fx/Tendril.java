package org.example.mmo.mob.boss.fx;

import net.minestom.server.coordinate.Point;
import net.minestom.server.coordinate.Pos;
import net.minestom.server.coordinate.Vec;
import net.minestom.server.entity.Entity;
import net.minestom.server.instance.Instance;
import net.minestom.server.instance.block.Block;
import net.minestom.server.network.packet.server.play.ParticlePacket;
import net.minestom.server.particle.Particle;

import java.util.ArrayList;
import java.util.List;

/**
 * A chain of displayed segments between two points: the Guardian's cords, a tendril out of the floor. Each
 * segment is a thin stretched block, all anchored at the chain's first point (only their transformation
 * changes, so the client smooths every move). It sags, and wobbles while {@link #wobble} is above 0.
 */
public final class Tendril implements BossFx {

    private final Instance instance;
    private final List<Entity> segments = new ArrayList<>();
    private final double width;
    private final Pos origin;
    private Point from;
    private Point to;
    private double sag;
    private double wobble;
    private int ticks;

    public Tendril(Instance instance, Point from, Block block, int segments, double width) {
        this.instance = instance;
        this.width = width;
        this.origin = new Pos(from);
        this.from = from;
        this.to = from;
        for (int i = 0; i < segments; i++) this.segments.add(Displays.block(instance, origin, block, false));
    }

    /** Stretches the chain from {@code from} to {@code to}, the move smoothed over {@code ticks}. */
    public void set(Point from, Point to, double sag, double wobble, int ticks) {
        this.from = from;
        this.to = to;
        this.sag = sag;
        this.wobble = wobble;
        layout(ticks);
    }

    private void layout(int ticks) {
        int n = segments.size();
        Vec a = new Vec(from.x(), from.y(), from.z()), b = new Vec(to.x(), to.y(), to.z());
        Vec span = b.sub(a);
        Vec side = span.lengthSquared() < 1e-6 ? new Vec(1, 0, 0)
                : Math.abs(span.normalize().y()) > 0.9 ? new Vec(1, 0, 0) : span.cross(new Vec(0, 1, 0)).normalize();
        Vec prev = a;
        for (int i = 1; i <= n; i++) {
            double t = (double) i / n;
            double bend = Math.sin(t * Math.PI);
            Vec p = a.add(span.mul(t)).sub(0, sag * bend, 0)
                    .add(side.mul(wobble * bend * Math.sin(ticks * 0.35 + t * 5)));
            Vec seg = p.sub(prev);
            double len = Math.max(0.01, seg.length());
            float[] q = seg.lengthSquared() < 1e-8 ? Displays.NO_ROTATION : Displays.rotationTo(seg);
            Vec translation = prev.sub(new Vec(origin.x(), origin.y(), origin.z())).add(Displays.rotate(q, new Vec(-width / 2, -width / 2, 0)));
            Displays.transform(segments.get(i - 1), translation, new Vec(width, width, len), q, ticks);
            prev = p;
        }
    }

    /** Breaks apart in a burst of particles along the chain, then disappears. */
    public void snap(Particle particle) {
        Vec a = new Vec(from.x(), from.y(), from.z()), span = new Vec(to.x(), to.y(), to.z()).sub(a);
        for (int i = 0; i <= 8; i++) {
            Vec p = a.add(span.mul(i / 8.0));
            instance.sendGroupedPacket(new ParticlePacket(particle, p.x(), p.y(), p.z(), 0.2f, 0.2f, 0.2f, 0.1f, 6));
        }
        remove();
    }

    @Override
    public boolean tick() {
        if (segments.isEmpty() || segments.getFirst().isRemoved()) return false;
        ticks++;
        if (wobble > 0 && ticks % 4 == 0) layout(4);
        return true;
    }

    @Override
    public void remove() {
        for (Entity e : segments) if (!e.isRemoved()) e.remove();
    }
}
