package org.example.mmo.item.power.powers;

import net.minestom.server.MinecraftServer;
import net.minestom.server.coordinate.Pos;
import net.minestom.server.entity.LivingEntity;
import net.minestom.server.instance.Instance;
import net.minestom.server.instance.block.Block;
import net.minestom.server.timer.TaskSchedule;
import org.example.mmo.item.power.PowerId;
import org.example.mmo.item.skill.Power;
import org.example.mmo.item.skill.PowerContext;
import org.example.mmo.item.skill.PowerParameters;

@PowerId(IgniteBurstPower.ID)
public final class IgniteBurstPower implements Power {

    public static final String ID = "core:ignite_burst";

    /** Default lifetime of a fire patch in ticks (1 s = 20 ticks). */
    private static final int DEFAULT_LIFETIME_TICKS = 160; // 8 s

    @Override
    public void execute(PowerContext context, PowerParameters parameters) {
        LivingEntity entity = context.entity();
        Instance instance = entity.getInstance();
        if (instance == null) {
            return;
        }
        double radius = Math.max(1.0, parameters.get("radius", 3.0));
        int yOffset = (int) Math.round(parameters.get("y_offset", 0.0));
        int lifetimeTicks = Math.max(20, (int) Math.round(parameters.get("lifetime_ticks", (double) DEFAULT_LIFETIME_TICKS)));

        Pos pos = entity.getPosition();
        int centerX = (int) Math.floor(pos.x());
        int centerY = (int) Math.floor(pos.y()) + yOffset;
        int centerZ = (int) Math.floor(pos.z());

        int range = (int) Math.ceil(radius);
        double radiusSq = radius * radius;

        for (int dx = -range; dx <= range; dx++) {
            for (int dy = -range; dy <= range; dy++) {
                for (int dz = -range; dz <= range; dz++) {
                    double distanceSq = dx * dx + dy * dy + dz * dz;
                    if (distanceSq > radiusSq) {
                        continue;
                    }
                    int x = centerX + dx;
                    int y = centerY + dy;
                    int z = centerZ + dz;
                    Block current = instance.getBlock(x, y, z);
                    if (!current.isAir()) {
                        continue;
                    }
                    // Only ignite over a solid block — prevents fire on water, leaves, plants, etc.
                    Block below = instance.getBlock(x, y - 1, z);
                    if (!below.isSolid()) {
                        continue;
                    }
                    instance.setBlock(x, y, z, Block.FIRE);
                    scheduleExtinguish(instance, x, y, z, lifetimeTicks);
                }
            }
        }
    }

    private static void scheduleExtinguish(Instance instance, int x, int y, int z, int delayTicks) {
        MinecraftServer.getSchedulerManager().buildTask(() -> {
            // Only remove if it's still our fire — if a player placed something here we leave it alone.
            if (instance.getBlock(x, y, z).compare(Block.FIRE)) {
                instance.setBlock(x, y, z, Block.AIR);
            }
        }).delay(TaskSchedule.tick(delayTicks)).schedule();
    }
}
