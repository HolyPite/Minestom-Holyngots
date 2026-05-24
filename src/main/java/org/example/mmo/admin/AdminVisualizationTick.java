package org.example.mmo.admin;

import net.minestom.server.MinecraftServer;
import net.minestom.server.coordinate.Point;
import net.minestom.server.coordinate.Pos;
import net.minestom.server.entity.Entity;
import net.minestom.server.entity.EntityCreature;
import net.minestom.server.entity.Player;
import net.minestom.server.entity.pathfinding.PNode;
import net.minestom.server.instance.Instance;
import net.minestom.server.network.packet.server.play.ParticlePacket;
import net.minestom.server.particle.Particle;
import org.example.mmo.mob.zone.MobSpawningZone;
import org.example.mmo.mob.zone.MobSpawningZoneService;

import java.util.List;
import java.util.UUID;

/**
 * Sends particle packets only to players who opted in to the relevant visualization.
 * Runs every 5 ticks (~250 ms) — short enough to feel live, sparse enough not to spam.
 */
final class AdminVisualizationTick {

    private AdminVisualizationTick() {}

    static void tick() {
        MobSpawningZoneService zones = AdminToggleService.zoneService();

        for (UUID uuid : AdminToggleService.zoneViewers()) {
            Player viewer = MinecraftServer.getConnectionManager().getOnlinePlayerByUuid(uuid);
            if (viewer == null) continue;
            Instance instance = viewer.getInstance();
            if (instance == null || zones == null) continue;
            for (MobSpawningZone zone : zones.zones()) {
                if (zone.instance() != instance) continue;
                drawZoneRing(viewer, zone);
            }
        }

        for (UUID uuid : AdminToggleService.aiViewers()) {
            Player viewer = MinecraftServer.getConnectionManager().getOnlinePlayerByUuid(uuid);
            if (viewer == null) continue;
            Instance instance = viewer.getInstance();
            if (instance == null) continue;
            for (Entity entity : instance.getEntities()) {
                if (!(entity instanceof EntityCreature creature)) continue;
                drawAiPath(viewer, creature);
            }
        }
    }

    private static void drawZoneRing(Player viewer, MobSpawningZone zone) {
        Pos center = zone.center();
        double radius = zone.radius();
        int steps = Math.max(24, (int) (radius * 3));
        for (int i = 0; i < steps; i++) {
            double angle = (i / (double) steps) * Math.PI * 2;
            double x = center.x() + Math.cos(angle) * radius;
            double z = center.z() + Math.sin(angle) * radius;
            viewer.sendPacket(new ParticlePacket(Particle.HAPPY_VILLAGER,
                    x, center.y() + 0.5, z,
                    0f, 0f, 0f, 0f, 1));
        }
        viewer.sendPacket(new ParticlePacket(Particle.END_ROD,
                center.x(), center.y() + 0.5, center.z(),
                0f, 0f, 0f, 0f, 1));
    }

    private static void drawAiPath(Player viewer, EntityCreature mob) {
        List<PNode> nodes = mob.getNavigator().getNodes();
        if (nodes != null) {
            for (PNode node : nodes) {
                viewer.sendPacket(new ParticlePacket(Particle.END_ROD,
                        node.x(), node.y() + 0.1, node.z(),
                        0f, 0f, 0f, 0f, 1));
            }
        }
        Point goal = mob.getNavigator().getPathPosition();
        if (goal != null) {
            viewer.sendPacket(new ParticlePacket(Particle.SOUL_FIRE_FLAME,
                    goal.x(), goal.y() + 0.3, goal.z(),
                    0.1f, 0.1f, 0.1f, 0f, 3));
        }
        Entity target = mob.getTarget();
        if (target != null) {
            Pos tp = target.getPosition();
            viewer.sendPacket(new ParticlePacket(Particle.FLAME,
                    tp.x(), tp.y() + 2.2, tp.z(),
                    0.05f, 0.05f, 0.05f, 0f, 2));
        }
    }
}
