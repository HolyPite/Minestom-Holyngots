package org.example.mmo.mob.ai.goal;

import net.minestom.server.coordinate.Pos;
import net.minestom.server.coordinate.Vec;
import net.minestom.server.entity.EntityCreature;
import net.minestom.server.entity.GameMode;
import net.minestom.server.entity.Player;
import net.minestom.server.entity.ai.GoalSelector;
import net.minestom.server.instance.Instance;
import org.example.mmo.player.death.PlayerDeathService;

import java.util.function.Predicate;

/**
 * Runs away from the nearest player while {@code shouldFlee} holds. Put it first in the goal list
 * so it interrupts attack goals.
 */
public class FleeGoal extends GoalSelector {

    private static final double THREAT_RADIUS = 16.0;
    private static final int REPATH_TICKS = 10;

    private final EntityCreature creature;
    private final Predicate<EntityCreature> shouldFlee;
    private final double fleeDistance;
    private int ticks;

    public FleeGoal(EntityCreature creature, Predicate<EntityCreature> shouldFlee, double fleeDistance) {
        super(creature);
        this.creature = creature;
        this.shouldFlee = shouldFlee;
        this.fleeDistance = fleeDistance;
    }

    @Override
    public boolean shouldStart() {
        return shouldFlee.test(creature) && nearestThreat() != null;
    }

    @Override
    public void start() {
        ticks = 0;
    }

    @Override
    public void tick(long time) {
        if (ticks++ % REPATH_TICKS != 0) return;
        Player threat = nearestThreat();
        if (threat == null) return;
        Pos self = creature.getPosition();
        Vec away = self.sub(threat.getPosition()).asVec().withY(0);
        if (away.lengthSquared() < 1e-4) away = self.direction().withY(0).neg();
        Pos goal = self.add(away.normalize().mul(fleeDistance));
        creature.getNavigator().setPathTo(goal);
    }

    @Override
    public boolean shouldEnd() {
        return !shouldFlee.test(creature);
    }

    @Override
    public void end() {
        creature.getNavigator().setPathTo(null);
    }

    private Player nearestThreat() {
        Instance instance = creature.getInstance();
        if (instance == null) return null;
        Player best = null;
        double bestSq = THREAT_RADIUS * THREAT_RADIUS;
        for (Player p : instance.getPlayers()) {
            if (p.getGameMode() == GameMode.SPECTATOR || PlayerDeathService.isDying(p)) continue;
            double d = p.getPosition().distanceSquared(creature.getPosition());
            if (d < bestSq) {
                bestSq = d;
                best = p;
            }
        }
        return best;
    }
}
