package org.example.mmo.mob.ai.pathfinding;

import net.minestom.server.collision.BoundingBox;
import net.minestom.server.collision.CollisionUtils;
import net.minestom.server.collision.PhysicsResult;
import net.minestom.server.coordinate.Point;
import net.minestom.server.coordinate.Pos;
import net.minestom.server.coordinate.Vec;
import net.minestom.server.entity.Entity;
import net.minestom.server.entity.LivingEntity;
import net.minestom.server.entity.pathfinding.followers.GroundNodeFollower;
import net.minestom.server.instance.Instance;
import net.minestom.server.utils.position.PositionUtils;
import org.example.mmo.mob.MobMetadataKeys;
import org.example.mmo.mob.WaterMovement;
import org.example.mmo.mob.bestiary.BestiaryTuning;

/**
 * Ground node follower that adds boid-style separation against other mobs on top of the
 * path direction. Mobs nudge laterally to avoid stacking, but when the lateral nudge is
 * blocked by surrounding geometry (1-wide corridor, against a wall), {@link CollisionUtils}
 * collapses the lateral component and they squeeze past each other instead.
 *
 * <p>Separation is mob-vs-mob only — entities without {@link MobMetadataKeys#ARCHETYPE_ID}
 * (players, items, projectiles) are ignored, so mobs can still close in on their target.</p>
 */
public final class CrowdAwareGroundNodeFollower extends GroundNodeFollower {

    /** XZ scan radius around the mob for separation neighbours. */
    private static final double SEPARATION_RADIUS = 1.6;
    /** Square of the radius — cached to skip a sqrt per candidate. */
    private static final double SEPARATION_RADIUS_SQ = SEPARATION_RADIUS * SEPARATION_RADIUS;
    /** How strongly separation contributes versus the raw path direction (both as unit vectors). */
    private static final double SEPARATION_WEIGHT = 1.0;

    private final Entity entity;

    public CrowdAwareGroundNodeFollower(Entity entity) {
        super(entity);
        this.entity = entity;
    }

    @Override
    public void moveTowards(Point direction, double speed, Point lookAt) {
        final Pos position = entity.getPosition();
        final double dx = direction.x() - position.x();
        final double dy = direction.y() - position.y();
        final double dz = direction.z() - position.z();

        final double dxLook = lookAt.x() - position.x();
        final double dyLook = lookAt.y() - position.y();
        final double dzLook = lookAt.z() - position.z();

        // Wading or swimming is slower than walking (bestiaire/commun.json5).
        if (WaterMovement.inWater(entity)) speed *= BestiaryTuning.get().common.waterSpeedPercent / 100.0;

        final double distSquared = dx * dx + dy * dy + dz * dz;
        if (speed > distSquared) {
            speed = distSquared;
        }

        final double horiz = Math.sqrt(dx * dx + dz * dz);
        double pathX = horiz > 1e-6 ? dx / horiz : 0;
        double pathZ = horiz > 1e-6 ? dz / horiz : 0;

        final Vec sep = computeSeparation(position);
        double finalX = pathX + sep.x() * SEPARATION_WEIGHT;
        double finalZ = pathZ + sep.z() * SEPARATION_WEIGHT;
        final double len = Math.sqrt(finalX * finalX + finalZ * finalZ);
        if (len > 1e-6) {
            finalX /= len;
            finalZ /= len;
        } else {
            finalX = pathX;
            finalZ = pathZ;
        }

        final double speedX = finalX * speed;
        final double speedZ = finalZ * speed;

        final float yaw = PositionUtils.getLookYaw(dxLook, dzLook);
        final float pitch = PositionUtils.getLookPitch(dxLook, dyLook, dzLook);

        final Vec move = new Vec(speedX, 0, speedZ);
        final PhysicsResult physicsResult = CollisionUtils.handlePhysics(entity, move);
        Pos next = physicsResult.newPosition().asPos();
        if (physicsResult.collisionX() || physicsResult.collisionZ()) {
            if (WaterMovement.swimming(entity)) WaterMovement.hop(entity); // against a bank: hop out of the water
            else {
                Pos stepped = stepUp(position, move);
                if (stepped != null && flatDistanceSq(stepped, position) > flatDistanceSq(next, position) + 1e-6) next = stepped;
            }
        }
        entity.refreshPosition(next.withView(yaw, pitch));
    }

    /**
     * Minestom has no step height: a mob walking into a carpet edge (1/16 of a block) stops dead.
     * Like vanilla: lift by up to {@link FirePermissiveGroundNodeGenerator#STEP}, move, settle back down.
     */
    private Pos stepUp(Pos position, Vec move) {
        final Instance instance = entity.getInstance();
        if (instance == null) return null;
        final BoundingBox box = entity.getBoundingBox();
        final PhysicsResult up = CollisionUtils.handlePhysics(instance, box, position,
                new Vec(0, FirePermissiveGroundNodeGenerator.STEP, 0), null, false);
        final double lifted = up.newPosition().y() - position.y();
        if (lifted < 1e-3) return null;
        final PhysicsResult along = CollisionUtils.handlePhysics(instance, box, up.newPosition().asPos(), move, null, false);
        final PhysicsResult down = CollisionUtils.handlePhysics(instance, box, along.newPosition().asPos(),
                new Vec(0, -lifted, 0), null, false);
        return down.newPosition().asPos();
    }

    private static double flatDistanceSq(Pos a, Pos b) {
        final double dx = a.x() - b.x(), dz = a.z() - b.z();
        return dx * dx + dz * dz;
    }

    @Override
    public void jump(Point point, Point target) {
        if (WaterMovement.swimming(entity)) WaterMovement.hop(entity);
        else super.jump(point, target);
    }

    /** A swimming mob floats above path points laid on the bottom: same column is enough. */
    @Override
    public boolean isAtPoint(Point point) {
        if (WaterMovement.swimming(entity)) {
            Pos p = entity.getPosition();
            return p.blockX() == point.blockX() && p.blockZ() == point.blockZ() && Math.abs(p.y() - point.y()) < 3;
        }
        return super.isAtPoint(point);
    }

    private Vec computeSeparation(Pos position) {
        final Instance instance = entity.getInstance();
        if (instance == null) return Vec.ZERO;
        double sx = 0;
        double sz = 0;
        for (Entity other : instance.getNearbyEntities(position, SEPARATION_RADIUS)) {
            if (other == entity) continue;
            if (other.getTag(MobMetadataKeys.ARCHETYPE_ID) == null) continue;
            if (!(other instanceof LivingEntity living) || living.isDead() || living.isRemoved()) continue;
            final Pos otherPos = other.getPosition();
            final double ox = position.x() - otherPos.x();
            final double oz = position.z() - otherPos.z();
            final double distSq = ox * ox + oz * oz;
            if (distSq >= SEPARATION_RADIUS_SQ || distSq < 1e-6) continue;
            final double dist = Math.sqrt(distSq);
            final double weight = (SEPARATION_RADIUS - dist) / SEPARATION_RADIUS;
            sx += (ox / dist) * weight;
            sz += (oz / dist) * weight;
        }
        return new Vec(sx, 0, sz);
    }
}
