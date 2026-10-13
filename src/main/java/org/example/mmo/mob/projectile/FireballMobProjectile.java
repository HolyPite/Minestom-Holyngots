package org.example.mmo.mob.projectile;

import java.util.Random;
import java.util.concurrent.ThreadLocalRandom;
import net.minestom.server.MinecraftServer;
import net.minestom.server.collision.Aerodynamics;
import net.minestom.server.coordinate.Point;
import net.minestom.server.coordinate.Pos;
import net.minestom.server.coordinate.Vec;
import net.minestom.server.entity.Entity;
import net.minestom.server.entity.EntityType;
import net.minestom.server.event.EventDispatcher;
import net.minestom.server.event.entity.EntityShootEvent;
import net.minestom.server.instance.block.Block;
import org.jetbrains.annotations.NotNull;

/**
 * Fireball-like projectile (no gravity).
 */
public final class FireballMobProjectile extends AbstractMobProjectile {
    public FireballMobProjectile(EntityType type, Entity shooter) {
        super(shooter, type);
        setNoGravity(true);
    }

    @Override
    protected void launchInternal(@NotNull Point from, @NotNull Point to, double power, double spread) {
        var instance = shooter.getInstance();
        if (instance == null) {
            return;
        }

        float yaw = -shooter.getPosition().yaw();
        float pitch = -shooter.getPosition().pitch();

        double pitchDiff = pitch;
        if (pitchDiff == 0) {
            pitchDiff = 0.0001;
        }
        double pitchAdjust = pitchDiff * 0.002145329238474369D;

        double dx = to.x() - from.x();
        double dy = to.y() - from.y() + pitchAdjust;
        double dz = to.z() - from.z();
        if (!hasNoGravity()) {
            final double xzLength = Math.sqrt(dx * dx + dz * dz);
            dy += xzLength * 0.20000000298023224D;
        }

        final double length = Math.sqrt(dx * dx + dy * dy + dz * dz);
        dx /= length;
        dy /= length;
        dz /= length;

        Random random = ThreadLocalRandom.current();
        spread *= 0.007499999832361937D;
        dx += random.nextGaussian() * spread;
        dy += random.nextGaussian() * spread;
        dz += random.nextGaussian() * spread;

        EntityShootEvent shootEvent = new EntityShootEvent(this.shooter, this, from, power, spread);
        EventDispatcher.call(shootEvent);
        if (shootEvent.isCancelled()) {
            remove();
            return;
        }

        double mul = MinecraftServer.TICK_PER_SECOND * power;
        Vec velocity = new Vec(dx * mul, dy * mul * 0.9, dz * mul);

        setInstance(instance, new Pos(from.x(), from.y() - this.boundingBox.height() / 2, from.z(), yaw, pitch))
                .whenComplete((ignored, throwable) -> {
                    if (throwable != null) {
                        throwable.printStackTrace();
                        return;
                    }
                    synchronizePosition();
                    setVelocity(velocity);
                });
    }

    @Override
    protected @NotNull Vec updateVelocity(@NotNull Pos entityPosition,
                                          @NotNull Vec currentVelocity,
                                          @NotNull Block.Getter blockGetter,
                                          @NotNull Aerodynamics aerodynamics,
                                          boolean positionChanged,
                                          boolean entityFlying,
                                          boolean entityOnGround,
                                          boolean entityNoGravity) {
        double x = currentVelocity.x();
        double y = currentVelocity.y();
        double z = currentVelocity.z();
        return new Vec(Math.abs(x) < 1.0E-6 ? 0.0 : x,
                Math.abs(y) < 1.0E-6 ? 0.0 : y,
                Math.abs(z) < 1.0E-6 ? 0.0 : z);
    }
}
