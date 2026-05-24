package org.example.mmo.item.power.powers;

import net.minestom.server.coordinate.Pos;
import net.minestom.server.entity.LivingEntity;
import net.minestom.server.instance.Instance;
import net.minestom.server.instance.block.Block;
import org.example.mmo.item.power.PowerId;
import org.example.mmo.item.skill.Power;
import org.example.mmo.item.skill.PowerContext;
import org.example.mmo.item.skill.PowerParameters;
import org.example.mmo.world.FireDecayService;

import java.util.concurrent.ThreadLocalRandom;

@PowerId(IgniteBurstPower.ID)
public final class IgniteBurstPower implements Power {

    public static final String ID = "core:ignite_burst";

    /** Default lifetime of a fire patch in ticks (1 s = 20 ticks). */
    private static final int DEFAULT_LIFETIME_TICKS = 160; // 8 s
    /** Default ignition the fire applies to anyone walking in (ticks). */
    private static final int DEFAULT_IGNITE_TICKS = 80;    // 4 s
    /** Default fire DOT base damage per tick (pre-resistance). */
    private static final double DEFAULT_TICK_DAMAGE = 2.0;
    /** Default ticks between two DOT applications. */
    private static final int DEFAULT_TICK_INTERVAL = 20;   // every 1 s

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
        int igniteTicks = Math.max(0, (int) Math.round(parameters.get("ignite_ticks", (double) DEFAULT_IGNITE_TICKS)));
        double tickDamage = Math.max(0.0, parameters.get("tick_damage", DEFAULT_TICK_DAMAGE));
        int tickInterval = Math.max(1, (int) Math.round(parameters.get("tick_interval", (double) DEFAULT_TICK_INTERVAL)));
        double placeChance = Math.max(0.0, Math.min(1.0, parameters.get("place_chance", 1.0)));
        if (placeChance <= 0.0) return;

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
                    if (placeChance < 1.0 && ThreadLocalRandom.current().nextDouble() >= placeChance) {
                        continue;
                    }
                    FireDecayService.place(instance, x, y, z, lifetimeTicks,
                            entity, igniteTicks, tickDamage, tickInterval);
                }
            }
        }
    }
}
