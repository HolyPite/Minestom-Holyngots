package org.example.mmo.mob.boss;

import net.minestom.server.coordinate.Pos;
import net.minestom.server.coordinate.Vec;
import net.minestom.server.entity.LivingEntity;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * Where a Guardian fights: its room (a box), the spot it anchors to and the direction it faces from there
 * ({@code front}, away from the heart), the spots for its parts (Nœuds). A dungeon builds it from the room
 * and its {@code [ancre]} signs; elsewhere ({@code /spawnmob}) {@link #around} makes a test ring.
 *
 * @param onSpawned  told about every mob the fight summons (the dungeon removes them when the run closes)
 * @param onRage     run once when the last phase starts (the dungeon arms the room's traps)
 */
public record BossArena(Vec min, Vec max, Pos anchor, Vec front, List<Pos> nodeSpots,
                        Consumer<LivingEntity> onSpawned, Runnable onRage) {

    public boolean contains(Pos p) {
        return p.x() >= min.x() && p.x() < max.x() && p.y() >= min.y() - 1 && p.y() < max.y()
                && p.z() >= min.z() && p.z() < max.z();
    }

    public Vec center() {
        return min.add(max).div(2);
    }

    /** A test arena: a circle around {@code at}, the anchor there, five floating node spots on a ring. */
    public static BossArena around(Pos at, double radius) {
        List<Pos> spots = new ArrayList<>();
        for (int i = 0; i < 5; i++) {
            double a = Math.PI * 2 * i / 5;
            spots.add(at.add(Math.cos(a) * radius * 0.5, 2, Math.sin(a) * radius * 0.5));
        }
        return new BossArena(new Vec(at.x() - radius, at.y() - 4, at.z() - radius),
                new Vec(at.x() + radius, at.y() + 12, at.z() + radius),
                at, new Vec(0, 0, 1), spots, e -> {}, () -> {});
    }
}
