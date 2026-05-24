package org.example.mmo.mob.ai.pathfinding;

import net.minestom.server.collision.BoundingBox;
import net.minestom.server.collision.CollisionUtils;
import net.minestom.server.collision.PhysicsResult;
import net.minestom.server.coordinate.Point;
import net.minestom.server.entity.pathfinding.PNode;
import net.minestom.server.entity.pathfinding.generators.GroundNodeGenerator;
import net.minestom.server.instance.block.Block;

import java.util.Collection;
import java.util.Set;

/**
 * Ground node generator with two tweaks on top of vanilla {@link GroundNodeGenerator}:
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
        if (!block.isAir() && !block.compare(Block.FIRE) && !block.compare(Block.SOUL_FIRE)) return false;
        final Point diff = end.sub(start);
        final PhysicsResult res = CollisionUtils.handlePhysics(getter, boundingBox,
                start.asPos(), diff.asVec(), null, false);
        return !res.collisionZ() && !res.collisionY() && !res.collisionX();
    }
}
