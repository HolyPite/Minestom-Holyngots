package org.example.mmo.item.power.powers;

import net.minestom.server.coordinate.Pos;
import net.minestom.server.coordinate.Vec;
import net.minestom.server.entity.Entity;
import net.minestom.server.entity.LivingEntity;
import net.minestom.server.instance.Instance;
import net.minestom.server.instance.block.Block;
import org.example.mmo.item.power.PowerId;
import org.example.mmo.item.skill.Power;
import org.example.mmo.item.skill.PowerContext;
import org.example.mmo.item.skill.PowerParameters;
import org.example.mmo.item.skill.SkillTriggerData;

@PowerId(TeleportPower.ID)
public final class TeleportPower implements Power {

    public static final String ID = "core:teleport";

    /** Step (blocks) used when walking the teleport ray back toward the caster to find clearance. */
    private static final double INTERPOLATION_STEP = 0.5;

    /** Vertical wiggle (blocks, up then down) tried at each step so the spot can snap to a ledge / step. */
    private static final int VERTICAL_SEARCH = 2;

    @Override
    public void execute(PowerContext context, PowerParameters parameters) {
        LivingEntity entity = context.entity();
        double distance = Math.max(1.0, parameters.get("distance", 8.0));
        double verticalOffset = parameters.get("vertical_offset", 0.0);

        Pos current = entity.getPosition();
        Vec direction = directionFor(context, current);

        Instance instance = entity.getInstance();
        Pos safe = instance == null
                ? rawTarget(current, direction, distance, verticalOffset)
                : findSafeLanding(instance, current, direction, distance, verticalOffset);

        if (safe != null) {
            entity.teleport(safe);
        }
    }

    private static Pos rawTarget(Pos current, Vec direction, double distance, double verticalOffset) {
        return current.add(direction.mul(distance))
                .withY(current.y() + direction.y() * distance + verticalOffset);
    }

    /**
     * Walks the teleport ray from the full target distance back toward the caster, testing each
     * step for a 2-block air column. At each step we also try a small vertical wiggle so the
     * landing can snap onto a stair or a 1-block drop instead of being rejected outright.
     * Returns null if nothing fits — better to skip the teleport than to bury the entity in stone.
     */
    private static Pos findSafeLanding(Instance instance, Pos current, Vec direction,
                                       double distance, double verticalOffset) {
        for (double d = distance; d >= INTERPOLATION_STEP; d -= INTERPOLATION_STEP) {
            double tx = current.x() + direction.x() * d;
            double tz = current.z() + direction.z() * d;
            double baseY = current.y() + direction.y() * d + verticalOffset;

            for (int dy = 0; dy <= VERTICAL_SEARCH; dy++) {
                Pos up = candidate(instance, tx, baseY + dy, tz, current);
                if (up != null) return up;
                if (dy == 0) continue;
                Pos down = candidate(instance, tx, baseY - dy, tz, current);
                if (down != null) return down;
            }
        }
        return null;
    }

    private static Pos candidate(Instance instance, double x, double y, double z, Pos current) {
        int bx = (int) Math.floor(x);
        int by = (int) Math.floor(y);
        int bz = (int) Math.floor(z);
        Block feet = instance.getBlock(bx, by, bz);
        Block head = instance.getBlock(bx, by + 1, bz);
        if (feet.isSolid() || head.isSolid()) return null;
        return new Pos(x, y, z, current.yaw(), current.pitch());
    }

    private static Vec directionFor(PowerContext context, Pos current) {
        // When the skill fires from taking damage, escape AWAY from the attacker rather than
        // teleporting forward — a mob that just got hit is facing the player, so "forward"
        // would land it behind the player.
        if (context.triggerData() instanceof SkillTriggerData.DamageData damageData) {
            Entity attacker = damageData.damage().getAttacker();
            if (attacker != null && attacker != context.entity()) {
                Pos from = attacker.getPosition();
                double dx = current.x() - from.x();
                double dz = current.z() - from.z();
                double len = Math.sqrt(dx * dx + dz * dz);
                if (len > 1.0e-4) {
                    return new Vec(dx / len, 0.0, dz / len);
                }
            }
        }
        return forward(current);
    }

    private static Vec forward(Pos pos) {
        double yaw = Math.toRadians(pos.yaw());
        double pitch = Math.toRadians(pos.pitch());
        double x = -Math.sin(yaw) * Math.cos(pitch);
        double y = -Math.sin(pitch);
        double z = Math.cos(yaw) * Math.cos(pitch);
        Vec vec = new Vec(x, y, z);
        double length = Math.sqrt(vec.x() * vec.x() + vec.y() * vec.y() + vec.z() * vec.z());
        if (length == 0) {
            return new Vec(0, 0, 0);
        }
        return vec.div(length);
    }
}
