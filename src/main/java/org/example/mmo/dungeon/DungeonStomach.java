package org.example.mmo.dungeon;

import net.kyori.adventure.key.Key;
import net.kyori.adventure.sound.Sound;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextColor;
import net.minestom.server.MinecraftServer;
import net.minestom.server.color.Color;
import net.minestom.server.coordinate.Pos;
import net.minestom.server.coordinate.Vec;
import net.minestom.server.entity.Player;
import net.minestom.server.network.packet.server.play.ParticlePacket;
import net.minestom.server.particle.Particle;
import net.minestom.server.timer.TaskSchedule;
import org.example.mmo.dungeon.DungeonTuning.RoomType;
import org.example.mmo.player.death.PlayerDeathService;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

/**
 * The Estomac gives itself away (design {@code estomac.md} §2): a smell in the last rooms of its branch (drifting
 * specks, a gurgle, a message once in the room right before it), and now and then a cloud of harmless gas that
 * leaves it and drifts up the branch, door after door, slowing and thinning until it is gone — a direction to read.
 */
final class DungeonStomach {

    private static final TextColor SMELL_TEXT = TextColor.color(0x9DB84A);
    private static final Particle SPECK = Particle.DUST.withProperties(new Color(0x9DB84A), 0.7f);
    private static final Particle GAS_DARK = Particle.DUST.withProperties(new Color(0x6E8A2A), 2.4f);
    private static final Particle GAS_LIGHT = Particle.DUST.withProperties(new Color(0xA8C65A), 1.8f);
    private static final Sound GURGLE = Sound.sound(Key.key("block.bubble_column.upwards_ambient"), Sound.Source.AMBIENT, 0.5f, 0.5f);
    private static final Sound EXHALE = Sound.sound(Key.key("entity.horse.breathe"), Sound.Source.AMBIENT, 1.2f, 0.4f);
    private static final double GAS_NEAR = 48;

    /** A cloud of gas following a line of points (Estomac → its door → the next room → …). */
    static final class Gas {
        final List<Vec> path;
        final double length;
        double travelled;

        Gas(List<Vec> path) {
            this.path = path;
            double l = 0;
            for (int i = 1; i < path.size(); i++) l += path.get(i).distance(path.get(i - 1));
            this.length = l;
        }

        Vec at(double d) {
            for (int i = 1; i < path.size(); i++) {
                double seg = path.get(i).distance(path.get(i - 1));
                if (d <= seg || i == path.size() - 1) return path.get(i - 1).lerp(path.get(i), seg <= 0 ? 1 : Math.min(1, d / seg));
                d -= seg;
            }
            return path.getLast();
        }
    }

    private DungeonStomach() {}

    static void init() {
        MinecraftServer.getSchedulerManager().buildTask(DungeonStomach::tick).repeat(TaskSchedule.tick(2)).schedule();
    }

    /** At generation: each room gets its distance to the Estomac its branch leads to (1 = right before it). */
    static void markSmell(List<DungeonRun.RunRoom> rooms) {
        int reach = Math.max(0, DungeonTuning.get().stomach.smellRooms);
        for (DungeonRun.RunRoom room : rooms) {
            if (room.type != RoomType.ESTOMAC) continue;
            DungeonRun.RunRoom r = room.parent;
            for (int k = 1; k <= reach && r != null; k++, r = r.parent) {
                if (r.smell == 0 || k < r.smell) r.smell = k;
            }
        }
    }

    private static long ticks;

    private static void tick() {
        ticks++;
        long now = System.currentTimeMillis();
        DungeonTuning.Stomach cfg = DungeonTuning.get().stomach;
        for (DungeonRun run : DungeonService.runs()) {
            if (ticks % 5 == 0) smell(run, cfg);
            gas(run, cfg, now);
        }
    }

    // ── The smell ────────────────────────────────────────────────────────────

    /** Every 10 ticks: specks around the players of smelly rooms, a gurgle now and then, the message once. */
    private static void smell(DungeonRun run, DungeonTuning.Stomach cfg) {
        ThreadLocalRandom r = ThreadLocalRandom.current();
        for (Player p : run.instance.getPlayers()) {
            if (PlayerDeathService.isDying(p)) continue;
            DungeonRun.RunRoom room = roomOf(run, p.getPosition());
            if (room == null || room.smell <= 0 && room.type != RoomType.ESTOMAC) continue;
            int level = room.type == RoomType.ESTOMAC ? 0 : room.smell;
            double perHalfSecond = Math.max(0, cfg.smellParticles) / 2.0 / Math.max(1, level);
            int count = (int) perHalfSecond + (r.nextDouble() < perHalfSecond % 1 ? 1 : 0);
            Pos at = p.getPosition();
            for (int i = 0; i < count; i++) {
                p.sendPacket(new ParticlePacket(SPECK, at.x() + r.nextDouble(-4, 4), at.y() + r.nextDouble(0.3, 2.8),
                        at.z() + r.nextDouble(-4, 4), 0f, 0f, 0f, 0f, 1));
            }
            if (r.nextDouble() < 0.05 / Math.max(1, level)) {
                p.playSound(GURGLE, at.x() + r.nextDouble(-6, 6), at.y() - 2, at.z() + r.nextDouble(-6, 6));
            }
            if (level == 1 && cfg.smellMessage != null && !cfg.smellMessage.isBlank() && run.smelled.add(p.getUuid())) {
                p.sendActionBar(Component.text(cfg.smellMessage, SMELL_TEXT));
            }
        }
    }

    private static DungeonRun.RunRoom roomOf(DungeonRun run, Pos pos) {
        for (DungeonRun.RunRoom room : run.rooms) if (DungeonMarkers.inside(room.box, pos)) return room;
        return null;
    }

    // ── The gas ──────────────────────────────────────────────────────────────

    /** Every 2 ticks: clouds move on; each Estomac breathes one out now and then while a player is near. */
    private static void gas(DungeonRun run, DungeonTuning.Stomach cfg, long now) {
        if (cfg.gasEverySeconds > 0) {
            for (DungeonRun.RunRoom room : run.rooms) {
                if (room.type != RoomType.ESTOMAC || room.parent == null) continue;
                Long next = run.nextGasAt.get(room);
                if (next == null) {
                    run.nextGasAt.put(room, now + delay(cfg));
                    continue;
                }
                if (now < next) continue;
                run.nextGasAt.put(room, now + delay(cfg));
                if (playerNear(run, room)) breathe(run, room, cfg);
            }
        }
        for (Gas g : run.gases) {
            double progress = g.length <= 0 ? 1 : g.travelled / g.length;
            g.travelled += Math.max(0.2, cfg.gasSpeed) * (1 - 0.6 * progress) * 0.1;
            if (g.travelled >= g.length) {
                run.gases.remove(g);
                continue;
            }
            draw(run, g, progress);
        }
    }

    private static long delay(DungeonTuning.Stomach cfg) {
        // Between half and one and a half times the average: a rhythm, not a clock.
        return (long) (cfg.gasEverySeconds * 1000 * ThreadLocalRandom.current().nextDouble(0.5, 1.5));
    }

    private static boolean playerNear(DungeonRun run, DungeonRun.RunRoom room) {
        Vec c = centre(room);
        for (Player p : run.instance.getPlayers()) if (p.getPosition().distanceSquared(c) <= GAS_NEAR * GAS_NEAR) return true;
        return false;
    }

    private static void breathe(DungeonRun run, DungeonRun.RunRoom estomac, DungeonTuning.Stomach cfg) {
        List<Vec> path = new ArrayList<>();
        DungeonTuning.Box b = estomac.box;
        path.add(new Vec((b.minX() + b.maxX() + 1) / 2.0, b.minY() + 2.5, (b.minZ() + b.maxZ() + 1) / 2.0));
        DungeonRun.RunRoom child = estomac;
        for (int k = 0; k < Math.max(1, cfg.gasRooms) && child.parent != null && child.entryDoor != null; k++) {
            Vec door = child.entryDoor.add(0.5, 1.5, 0.5);
            path.add(door);
            DungeonRun.RunRoom room = child.parent;
            if (room.type == RoomType.GUEULE || k == Math.max(1, cfg.gasRooms) - 1) break;
            Vec c = centre(room);
            double y = room.entryDoor == null ? door.y() : (door.y() + room.entryDoor.y() + 1.5) / 2;
            path.add(new Vec(c.x(), y, c.z()));
            child = room;
        }
        if (path.size() < 2) return;
        run.gases.add(new Gas(path));
        Vec start = path.getFirst();
        run.instance.playSound(EXHALE, start.x(), start.y(), start.z());
    }

    private static void draw(DungeonRun run, Gas g, double progress) {
        ThreadLocalRandom r = ThreadLocalRandom.current();
        Vec c = g.at(g.travelled);
        // Swells as it leaves, then thins out towards the end.
        float spread = (float) (0.8 + 1.4 * Math.min(1, progress * 2.5));
        int count = (int) Math.round(9 * (1 - progress)) + 1;
        run.instance.sendGroupedPacket(new ParticlePacket(GAS_DARK, c.x(), c.y(), c.z(), spread * 0.6f, spread * 0.35f, spread * 0.6f, 0f, count));
        if (r.nextBoolean()) {
            run.instance.sendGroupedPacket(new ParticlePacket(GAS_LIGHT, c.x(), c.y() + 0.3, c.z(), spread * 0.5f, spread * 0.3f, spread * 0.5f, 0f,
                    Math.max(1, count / 2)));
        }
    }

    private static Vec centre(DungeonRun.RunRoom room) {
        DungeonTuning.Box b = room.box;
        return new Vec((b.minX() + b.maxX() + 1) / 2.0, b.minY() + 2.5, (b.minZ() + b.maxZ() + 1) / 2.0);
    }
}
