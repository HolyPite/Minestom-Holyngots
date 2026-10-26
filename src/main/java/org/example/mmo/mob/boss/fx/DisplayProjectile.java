package org.example.mmo.mob.boss.fx;

import net.minestom.server.coordinate.Pos;
import net.minestom.server.coordinate.Vec;
import net.minestom.server.entity.Entity;
import net.minestom.server.entity.GameMode;
import net.minestom.server.entity.Player;
import net.minestom.server.entity.metadata.display.AbstractDisplayMeta;
import net.minestom.server.instance.Instance;
import net.minestom.server.instance.block.Block;
import org.example.mmo.player.death.PlayerDeathService;

import java.util.function.BiConsumer;

/**
 * A displayed block thrown by the server: moved every tick (the client smooths it), with its own collisions —
 * a player within {@code hitRadius} or a solid block ends the flight. Displays have no physics of their own.
 */
public final class DisplayProjectile implements BossFx {

    private static final int MAX_TICKS = 100;

    private final Instance instance;
    private final Entity display;
    private final double gravity;
    private final double hitRadius;
    private final BiConsumer<Pos, Player> onEnd;
    private Pos pos;
    private Vec velocity;
    private int ticks;
    private boolean done;

    /**
     * @param velocity blocks per tick
     * @param gravity  blocks per tick², downwards
     * @param onEnd    where it stopped, and the player it struck (null when it hit the ground)
     */
    public DisplayProjectile(Instance instance, Pos from, Vec velocity, double gravity, Block block, double size,
                             double hitRadius, BiConsumer<Pos, Player> onEnd) {
        this.instance = instance;
        this.pos = from;
        this.velocity = velocity;
        this.gravity = gravity;
        this.hitRadius = hitRadius;
        this.onEnd = onEnd;
        this.display = Displays.block(instance, from, block, false);
        ((AbstractDisplayMeta) display.getEntityMeta()).setPosRotInterpolationDuration(2);
        Displays.centredCube(display, size, 0);
    }

    /** The launch velocity (blocks per tick) landing on {@code target} after {@code ticks} under {@code gravity}. */
    public static Vec lob(Pos from, Pos target, int ticks, double gravity) {
        double t = Math.max(1, ticks);
        return new Vec((target.x() - from.x()) / t, (target.y() - from.y() + 0.5 * gravity * t * t) / t, (target.z() - from.z()) / t);
    }

    @Override
    public boolean tick() {
        if (done || display.isRemoved()) return false;
        if (++ticks > MAX_TICKS) return false;
        Pos next = pos.add(velocity);
        velocity = velocity.sub(0, gravity, 0);
        for (Player p : instance.getPlayers()) {
            if (PlayerDeathService.isDying(p) || p.getGameMode() == GameMode.CREATIVE || p.getGameMode() == GameMode.SPECTATOR) continue;
            Pos c = p.getPosition().add(0, 0.9, 0);
            if (c.distanceSquared(next) <= hitRadius * hitRadius) return end(next, p);
        }
        if (instance.getBlock(next).solid()) return end(pos, null);
        pos = next;
        display.teleport(pos);
        return true;
    }

    private boolean end(Pos at, Player struck) {
        done = true;
        onEnd.accept(at, struck);
        return false;
    }

    @Override
    public void remove() {
        if (!display.isRemoved()) display.remove();
    }
}
