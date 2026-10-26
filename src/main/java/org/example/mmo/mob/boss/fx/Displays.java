package org.example.mmo.mob.boss.fx;

import net.minestom.server.coordinate.Pos;
import net.minestom.server.coordinate.Vec;
import net.minestom.server.entity.Entity;
import net.minestom.server.entity.EntityType;
import net.minestom.server.entity.metadata.display.AbstractDisplayMeta;
import net.minestom.server.entity.metadata.display.BlockDisplayMeta;
import net.minestom.server.instance.Instance;
import net.minestom.server.instance.block.Block;

/**
 * Display-entity helpers. A block display draws its block from its origin to (1,1,1); the client applies
 * {@code translation + leftRotation · scale · model} and interpolates a change over the given ticks, so a
 * whole animation costs one metadata packet.
 */
public final class Displays {

    public static final float[] NO_ROTATION = {0, 0, 0, 1};

    private Displays() {}

    public static Entity block(Instance instance, Pos at, Block block, boolean bright) {
        Entity e = new Entity(EntityType.BLOCK_DISPLAY);
        BlockDisplayMeta meta = (BlockDisplayMeta) e.getEntityMeta();
        meta.setBlockState(block);
        if (bright) meta.setBrightness(15, 15);
        meta.setScale(Vec.ZERO);
        e.setNoGravity(true);
        e.setInstance(instance, at);
        return e;
    }

    /** One transformation change, interpolated by the client over {@code ticks} (0 = at once). */
    public static void transform(Entity e, Vec translation, Vec scale, float[] rotation, int ticks) {
        if (e.isRemoved()) return;
        AbstractDisplayMeta meta = (AbstractDisplayMeta) e.getEntityMeta();
        meta.setNotifyAboutChanges(false);
        meta.setTransformationInterpolationStartDelta(0);
        meta.setTransformationInterpolationDuration(ticks);
        meta.setTranslation(translation);
        meta.setScale(scale);
        meta.setLeftRotation(rotation);
        meta.setNotifyAboutChanges(true);
    }

    /** A cube of side {@code size} centred on the entity's position. */
    public static void centredCube(Entity e, double size, int ticks) {
        transform(e, new Vec(-size / 2, -size / 2, -size / 2), new Vec(size, size, size), NO_ROTATION, ticks);
    }

    /** Quaternion {x, y, z, w} turning +Z onto {@code dir}. */
    public static float[] rotationTo(Vec dir) {
        Vec u = dir.normalize();
        double w = 1 + u.z();
        if (w < 1e-6) return new float[]{1, 0, 0, 0};
        double x = -u.y(), y = u.x(), z = 0;
        double n = Math.sqrt(x * x + y * y + z * z + w * w);
        return new float[]{(float) (x / n), (float) (y / n), (float) (z / n), (float) (w / n)};
    }

    /** {@code v} rotated by the quaternion {@code q}. */
    public static Vec rotate(float[] q, Vec v) {
        Vec qv = new Vec(q[0], q[1], q[2]);
        Vec t = qv.cross(v).mul(2);
        return v.add(t.mul(q[3])).add(qv.cross(t));
    }
}
