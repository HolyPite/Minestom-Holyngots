package org.example.mmo.mob.boss.fx;

import net.minestom.server.color.Color;
import net.minestom.server.coordinate.Pos;
import net.minestom.server.coordinate.Vec;
import net.minestom.server.instance.Instance;
import net.minestom.server.network.packet.server.play.ParticlePacket;
import net.minestom.server.particle.Particle;

/**
 * Zones drawn on the ground (design gardien §7): dark red while an attack is announced, bright red when it
 * strikes. Shapes: cone, disc, ring, line. Called every few ticks by the attacks.
 */
public final class Telegraph {

    private static final Particle WARN = Particle.DUST.withProperties(new Color(0x8A1414), 1.3f);
    private static final Particle STRIKE = Particle.DUST.withProperties(new Color(0xFF3B30), 1.7f);
    private static final double STEP = 0.7;

    private Telegraph() {}

    /** A cone from {@code origin} along {@code dir} (horizontal), {@code angle} degrees wide. */
    public static void cone(Instance instance, Pos origin, Vec dir, double range, double angle, boolean strike, double h) {
        Vec d = dir.withY(0).normalize();
        double half = Math.toRadians(angle / 2);
        double base = Math.atan2(d.z(), d.x());
        for (double r = 0.8; r <= range; r += STEP) {
            int n = Math.max(2, (int) Math.ceil(2 * half * r / STEP));
            for (int i = 0; i <= n; i++) {
                double a = base - half + 2 * half * i / n;
                dot(instance, origin.x() + Math.cos(a) * r, origin.y() + h, origin.z() + Math.sin(a) * r, strike);
            }
        }
    }

    /** A filled disc. */
    public static void disc(Instance instance, Pos center, double radius, boolean strike, double h) {
        for (double r = 0; r <= radius; r += STEP) {
            int n = Math.max(1, (int) Math.ceil(Math.PI * 2 * r / STEP));
            for (int i = 0; i < n; i++) {
                double a = Math.PI * 2 * i / n;
                dot(instance, center.x() + Math.cos(a) * r, center.y() + h, center.z() + Math.sin(a) * r, strike);
            }
        }
    }

    /** A circle outline. */
    public static void ring(Instance instance, Pos center, double radius, boolean strike, double h) {
        int n = Math.max(8, (int) Math.ceil(Math.PI * 2 * radius / (STEP * 0.8)));
        for (int i = 0; i < n; i++) {
            double a = Math.PI * 2 * i / n;
            dot(instance, center.x() + Math.cos(a) * radius, center.y() + h, center.z() + Math.sin(a) * radius, strike);
        }
    }

    /** A band {@code width} wide from {@code from} along {@code dir}. */
    public static void line(Instance instance, Pos from, Vec dir, double length, double width, boolean strike, double h) {
        Vec d = dir.withY(0).normalize();
        Vec side = new Vec(-d.z(), 0, d.x());
        for (double l = 0.5; l <= length; l += STEP) {
            for (double w = -width / 2; w <= width / 2 + 1e-6; w += STEP) {
                dot(instance, from.x() + d.x() * l + side.x() * w, from.y() + h, from.z() + d.z() * l + side.z() * w, strike);
            }
        }
    }

    private static void dot(Instance instance, double x, double y, double z, boolean strike) {
        instance.sendGroupedPacket(new ParticlePacket(strike ? STRIKE : WARN, true, false, x, y, z, 0, 0, 0, 0, 1));
    }
}
