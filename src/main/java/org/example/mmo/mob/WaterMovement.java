package org.example.mmo.mob;

import net.minestom.server.coordinate.Pos;
import net.minestom.server.coordinate.Vec;
import net.minestom.server.entity.Entity;
import net.minestom.server.instance.Instance;

/**
 * What a mob does in water (Minestom has no fluid physics: without help every mob sinks and walks the bottom,
 * stuck below the bank). Set with {@code MobArchetype.Builder.water(...)}; {@link #FLOTTE} by default.
 */
public enum WaterMovement {
    /** Rises to the surface and bobs there; may hop out of the water onto a bank. */
    FLOTTE,
    /** Sinks and walks on the bottom (drowned, golems, heavy armour…). */
    COULE;

    /** Upward speed while the feet are under water (blocks per second). */
    private static final double RISE = 4.5;
    /** Hop out of the water towards a higher path point or against a bank. */
    private static final double HOP = 7.5;

    /** Whether {@code entity} is a floating mob with its feet in water right now. */
    public static boolean swimming(Entity entity) {
        String id = entity.getTag(MobMetadataKeys.ARCHETYPE_ID);
        if (id == null) return false;
        MobArchetype archetype = MobRegistry.get(id);
        return archetype != null && archetype.water() == FLOTTE && inWater(entity);
    }

    public static boolean inWater(Entity entity) {
        Instance instance = entity.getInstance();
        if (instance == null) return false;
        Pos p = entity.getPosition();
        // A little above the feet: the mob floats with its feet just under the surface, bobbing.
        return instance.isChunkLoaded(p) && instance.getBlock(p.add(0, 0.2, 0)).liquid();
    }

    /** Buoyancy, applied every tick to floating mobs. */
    static void tick(Entity entity, MobArchetype archetype) {
        if (archetype.water() != FLOTTE || !inWater(entity)) return;
        Vec v = entity.getVelocity();
        if (v.y() < RISE) entity.setVelocity(new Vec(v.x(), RISE, v.z()));
    }

    /** A hop out of the water (called by the path follower). */
    public static void hop(Entity entity) {
        Vec v = entity.getVelocity();
        if (v.y() < HOP) entity.setVelocity(new Vec(v.x(), HOP, v.z()));
    }
}
