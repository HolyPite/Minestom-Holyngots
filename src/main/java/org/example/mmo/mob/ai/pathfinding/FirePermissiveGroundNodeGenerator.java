package org.example.mmo.mob.ai.pathfinding;

import net.minestom.server.collision.BoundingBox;
import net.minestom.server.collision.CollisionUtils;
import net.minestom.server.collision.PhysicsResult;
import net.minestom.server.coordinate.Point;
import net.minestom.server.coordinate.Vec;
import net.minestom.server.entity.pathfinding.PNode;
import net.minestom.server.entity.pathfinding.generators.GroundNodeGenerator;
import net.minestom.server.instance.block.Block;
import org.example.mmo.mob.WaterMovement;

import java.util.Collection;
import java.util.OptionalDouble;
import java.util.Set;

/**
 * Ground node generator with these tweaks on top of vanilla {@link GroundNodeGenerator}:
 *
 * <ol>
 *   <li><b>Fire is walkable.</b> The vanilla {@code canMoveTowards} check rejects any
 *       non-air target block, which traps a mob surrounded by fire (every neighbour
 *       tile is fire → no valid step → mob freezes). We accept {@link Block#FIRE} and
 *       {@link Block#SOUL_FIRE} as passable.</li>
 *   <li><b>Fire is expensive.</b> Stepping onto a fire tile adds a flat G-cost penalty.
 *       A* propagates that penalty into every child node, so a path that wades through
 *       fire loses to any reasonably-close clean alternative. Mobs still cross fire when
 *       it is the only option (e.g. they spawned in it, or it blocks the only corridor).</li>
 *   <li><b>Water is passable</b> (the vanilla check only lets a path through air). For a
 *       {@link WaterMovement#FLOTTE} mob the <b>surface of the water is a floor</b>: paths run on top
 *       of lakes, where the mob floats, instead of on the bottom, from where a bank more than one
 *       block up is unreachable (the mob paced at the edge, repathing in place).</li>
 *   <li><b>Low blocks are floor.</b> Carpets (moss!), thin snow, plants: any non-solid block is
 *       passable, and a node standing in a block with a low collision shape (≤ {@value #STEP}) is
 *       raised onto it. The move check lifts the mob up such a step first, as
 *       {@link CrowdAwareGroundNodeFollower} does when it walks.</li>
 * </ol>
 *
 * <p>Fire damage is unrelated — it is applied by the normal damage event regardless of
 * the chosen path.</p>
 */
public final class FirePermissiveGroundNodeGenerator extends GroundNodeGenerator {

    /**
     * Extra G-cost added to each fire tile in the path. Tuned so a mob will accept a
     * detour of up to ~{@value FIRE_PENALTY} extra blocks per fire tile to avoid it,
     * but still wade through fire when there is no better option.
     */
    private static final double FIRE_PENALTY = 6.0;
    /** Highest step a mob walks up without jumping (vanilla step height). */
    static final double STEP = 0.6;
    private static final double LIFT = 0.01;

    private final WaterMovement water;

    public FirePermissiveGroundNodeGenerator(WaterMovement water) {
        this.water = water;
    }

    @Override
    public Collection<? extends PNode> getWalkable(Block.Getter getter, Set<PNode> visited,
                                                   PNode current, Point goal, BoundingBox boundingBox) {
        Collection<? extends PNode> walkable = super.getWalkable(getter, visited, current, goal, boundingBox);
        for (PNode node : walkable) {
            Block block = getter.getBlock(node.blockX(), node.blockY(), node.blockZ());
            if (block.compare(Block.FIRE) || block.compare(Block.SOUL_FIRE)) {
                node.setG(node.g() + FIRE_PENALTY);
            }
        }
        return walkable;
    }

    @Override
    public boolean canMoveTowards(Block.Getter getter, Point start, Point end, BoundingBox boundingBox) {
        final Block block = getter.getBlock(end);
        if (block.solid() || block.compare(Block.LAVA)) return false;
        double rise = end.y() - start.y();
        if (rise > STEP) return false;
        // Checked a hair above the higher of the two points: lifted first (a carpet is a step), then moved flat.
        // Flush with a carpet's top, Minestom's sweep still catches the edge of the next carpet.
        double lift = Math.max(0, rise) + LIFT;
        PhysicsResult up = CollisionUtils.handlePhysics(getter, boundingBox, start.asPos(), new Vec(0, lift, 0), null, false);
        if (up.collisionY()) return false;
        final Point from = start.add(0, lift, 0);
        final PhysicsResult res = CollisionUtils.handlePhysics(getter, boundingBox,
                from.asPos(), new Vec(end.x() - from.x(), 0, end.z() - from.z()), null, false);
        return !res.collisionZ() && !res.collisionY() && !res.collisionX();
    }

    @Override
    public OptionalDouble gravitySnap(Block.Getter getter, double pointX, double pointY, double pointZ,
                                      BoundingBox boundingBox, double maxFall) {
        if (water == WaterMovement.FLOTTE) {
            int x = (int) Math.floor(pointX), y = (int) Math.floor(pointY), z = (int) Math.floor(pointZ);
            // From the point's own block down: the first top water block (nothing liquid above) is the floor.
            for (int dy = 0; dy <= maxFall; dy++) {
                Block block = getter.getBlock(x, y - dy, z, Block.Getter.Condition.TYPE);
                if (block.solid()) break;
                if (block.liquid() && !getter.getBlock(x, y - dy + 1, z, Block.Getter.Condition.TYPE).liquid()) {
                    return OptionalDouble.of(y - dy + 1);
                }
            }
        }
        OptionalDouble floor = super.gravitySnap(getter, pointX, pointY, pointZ, boundingBox, maxFall);
        if (floor.isEmpty()) return floor;
        double y = floor.getAsDouble();
        Block feet = getter.getBlock((int) Math.floor(pointX), (int) Math.floor(y), (int) Math.floor(pointZ), Block.Getter.Condition.TYPE);
        if (feet.solid() || feet.air()) return floor;
        double top = feet.registry().collisionShape().relativeEnd().y();
        return top > 0 && top <= STEP ? OptionalDouble.of(Math.floor(y) + top) : floor;
    }
}
