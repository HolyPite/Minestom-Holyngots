package org.example.mmo.dungeon;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import net.minestom.server.MinecraftServer;
import net.minestom.server.color.Color;
import net.minestom.server.coordinate.Pos;
import net.minestom.server.coordinate.Vec;
import net.minestom.server.entity.Entity;
import net.minestom.server.entity.EntityType;
import net.minestom.server.entity.Player;
import net.minestom.server.entity.metadata.display.AbstractDisplayMeta;
import net.minestom.server.entity.metadata.display.TextDisplayMeta;
import net.minestom.server.event.player.PlayerDisconnectEvent;
import net.minestom.server.instance.Instance;
import net.minestom.server.network.packet.server.play.ParticlePacket;
import net.minestom.server.particle.Particle;
import net.minestom.server.timer.TaskSchedule;
import org.example.mmo.dungeon.DungeonTuning.Box;
import org.example.mmo.dungeon.DungeonTuning.Dungeon;
import org.example.mmo.dungeon.DungeonTuning.Room;
import org.example.mmo.dungeon.DungeonTuning.RoomType;
import org.example.mmo.dungeon.RoomScan.Door;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * « Visu salles » (design §2): for opted-in players in a build world, the 12 edges of every declared box
 * within {@link #RANGE} blocks in its type colour, doors as a column + arrow (green, red when misplaced),
 * the current selection in white, overlaps in flames, a floating name per room and, in the action bar,
 * the room you stand in. Long-distance particles, refreshed every half second, sent only to the viewer.
 */
public final class RoomVisualizer {

    private static final double RANGE = 64;
    private static final Set<UUID> viewers = ConcurrentHashMap.newKeySet();
    private static final Map<Instance, List<Entity>> labels = new ConcurrentHashMap<>();
    private static final Map<Instance, Integer> labelVersion = new ConcurrentHashMap<>();

    private static final Particle WHITE = dust(0xFFFFFF, 1.0f);
    private static final Particle DOOR_OK = dust(0x33FF33, 1.3f);
    private static final Particle DOOR_BAD = dust(0xFF2222, 1.6f);

    private RoomVisualizer() {}

    static void init() {
        MinecraftServer.getGlobalEventHandler().addListener(PlayerDisconnectEvent.class,
                e -> viewers.remove(e.getPlayer().getUuid()));
        MinecraftServer.getSchedulerManager().buildTask(RoomVisualizer::tick).repeat(TaskSchedule.tick(10)).schedule();
    }

    public static boolean isOn(Player player) {
        return viewers.contains(player.getUuid());
    }

    public static void set(Player player, boolean on) {
        if (on) viewers.add(player.getUuid());
        else viewers.remove(player.getUuid());
        labels.values().forEach(list -> list.forEach(Entity::updateViewableRule));
    }

    public static void toggle(Player player) {
        boolean on = !isOn(player);
        set(player, on);
        player.sendActionBar(Component.text("Visu salles " + (on ? "activée" : "désactivée"), on ? NamedTextColor.GREEN : NamedTextColor.GRAY));
    }

    private static void tick() {
        for (Instance world : List.copyOf(labels.keySet())) {
            if (DungeonService.dungeonAt(world) == null) clearLabels(world);
        }
        for (UUID id : viewers) {
            Player viewer = MinecraftServer.getConnectionManager().getOnlinePlayerByUuid(id);
            if (viewer == null) continue;
            Instance world = viewer.getInstance();
            String dungeonId = DungeonService.dungeonAt(world);
            Dungeon d = dungeonId == null ? null : DungeonTuning.get().dungeon(dungeonId);
            if (d == null) continue;
            syncLabels(world, d);
            draw(viewer, world, d);
        }
    }

    private static void draw(Player viewer, Instance world, Dungeon d) {
        Pos eye = viewer.getPosition();
        Room inside = null;
        for (Room r : d.rooms == null ? List.<Room>of() : d.rooms) {
            Box inner = r == null ? null : r.inner();
            if (inner == null) continue;
            Box outer = new Box(inner.minX() - 1, inner.minY() - 1, inner.minZ() - 1, inner.maxX() + 1, inner.maxY() + 1, inner.maxZ() + 1);
            if (distance(eye, outer) > RANGE) continue;
            edges(viewer, outer, dust(colour(r.type), 1.0f));
            if (contains(inner, eye)) inside = r;
            RoomScan scan = RoomTool.cached(world, r.name);
            if (scan != null) for (Door door : scan.doors()) door(viewer, door);
        }
        for (Box o : RoomTool.overlaps(d)) {
            if (distance(eye, o) <= RANGE) edges(viewer, o, Particle.FLAME);
        }
        RoomTool.Selection sel = RoomTool.selection(viewer);
        if (sel != null) {
            Box box = sel.box();
            if (box != null) edges(viewer, box, WHITE);
            else {
                Vec c = sel.corner1() != null ? sel.corner1() : sel.corner2();
                if (c != null) edges(viewer, new Box(c.blockX(), c.blockY(), c.blockZ(), c.blockX(), c.blockY(), c.blockZ()), WHITE);
            }
        }
        if (inside != null) {
            RoomScan scan = RoomTool.cached(world, inside.name);
            String extra = scan == null ? "" : " · " + scan.doors().size() + " porte(s)" + (scan.invalidDoors() > 0 ? " (" + scan.invalidDoors() + " mal placée(s))" : "")
                    + " · " + scan.markers().size() + " panneau(x)";
            viewer.sendActionBar(Component.text(inside.name, TextColor.color(colour(inside.type)))
                    .append(Component.text(" · " + inside.type + extra, NamedTextColor.GRAY)));
        }
    }

    /** Edges of a block box (inclusive), drawn on the block borders, one point per block. */
    private static void edges(Player viewer, Box b, Particle particle) {
        Pos eye = viewer.getPosition();
        double x0 = b.minX(), y0 = b.minY(), z0 = b.minZ(), x1 = b.maxX() + 1, y1 = b.maxY() + 1, z1 = b.maxZ() + 1;
        for (double y : new double[]{y0, y1}) {
            for (double z : new double[]{z0, z1}) line(viewer, eye, particle, x0, y, z, x1, y, z);
            for (double x : new double[]{x0, x1}) line(viewer, eye, particle, x, y, z0, x, y, z1);
        }
        for (double x : new double[]{x0, x1}) {
            for (double z : new double[]{z0, z1}) line(viewer, eye, particle, x, y0, z, x, y1, z);
        }
    }

    private static void line(Player viewer, Pos eye, Particle particle, double ax, double ay, double az, double bx, double by, double bz) {
        double len = Math.max(Math.abs(bx - ax), Math.max(Math.abs(by - ay), Math.abs(bz - az)));
        int steps = Math.max(1, (int) Math.ceil(len));
        for (int i = 0; i <= steps; i++) {
            double t = i / (double) steps;
            double x = ax + (bx - ax) * t, y = ay + (by - ay) * t, z = az + (bz - az) * t;
            double dx = x - eye.x(), dy = y - eye.y(), dz = z - eye.z();
            if (dx * dx + dy * dy + dz * dz > RANGE * RANGE) continue;
            point(viewer, particle, x, y, z);
        }
    }

    private static void door(Player viewer, Door door) {
        Particle p = door.valid() ? DOOR_OK : DOOR_BAD;
        double cx = door.pos().x() + 0.5, cy = door.pos().y() + 0.5, cz = door.pos().z() + 0.5;
        if (door.facing().vertical()) {
            for (int i = 0; i <= 4; i++) point(viewer, p, cx, cy + door.facing().dy * i * 0.5, cz);
            point(viewer, p, cx + 0.4, cy + door.facing().dy * 1.5, cz);
            point(viewer, p, cx - 0.4, cy + door.facing().dy * 1.5, cz);
            return;
        }
        for (int i = 0; i <= 5; i++) point(viewer, p, cx, cy + i * 0.5, cz);
        double ay = cy + 1.5;
        for (int i = 1; i <= 4; i++) point(viewer, p, cx + door.facing().dx * i * 0.4, ay, cz + door.facing().dz * i * 0.4);
        // arrow head
        double hx = cx + door.facing().dx * 1.2, hz = cz + door.facing().dz * 1.2;
        point(viewer, p, hx - door.facing().dz * 0.4 - door.facing().dx * 0.4, ay, hz + door.facing().dx * 0.4 - door.facing().dz * 0.4);
        point(viewer, p, hx + door.facing().dz * 0.4 - door.facing().dx * 0.4, ay, hz - door.facing().dx * 0.4 - door.facing().dz * 0.4);
    }

    private static void point(Player viewer, Particle particle, double x, double y, double z) {
        viewer.sendPacket(new ParticlePacket(particle, true, true, x, y, z, 0f, 0f, 0f, 0f, 1));
    }

    /* ------------------------------------------------------------------ */
    /* floating names                                                     */
    /* ------------------------------------------------------------------ */

    private static void syncLabels(Instance world, Dungeon d) {
        int v = RoomTool.version.get();
        Integer current = labelVersion.get(world);
        if (current != null && current == v) return;
        clearLabels(world);
        labelVersion.put(world, v);
        List<Entity> list = new ArrayList<>();
        for (Room r : d.rooms == null ? List.<Room>of() : d.rooms) {
            Box b = r == null ? null : r.inner();
            if (b == null) continue;
            Entity label = new Entity(EntityType.TEXT_DISPLAY);
            TextDisplayMeta meta = (TextDisplayMeta) label.getEntityMeta();
            meta.setBillboardRenderConstraints(AbstractDisplayMeta.BillboardConstraints.CENTER);
            meta.setShadow(true);
            meta.setText(Component.text(r.name, TextColor.color(colour(r.type)))
                    .append(Component.newline())
                    .append(Component.text(r.type.name(), NamedTextColor.GRAY)));
            meta.setScale(new Vec(1.5, 1.5, 1.5));
            label.setNoGravity(true);
            label.updateViewableRule(RoomVisualizer::isOn);
            label.setInstance(world, new Pos(b.minX() + b.sizeX() / 2.0, b.minY() + Math.min(b.sizeY(), 4) * 0.5 + 0.5, b.minZ() + b.sizeZ() / 2.0));
            list.add(label);
        }
        labels.put(world, list);
    }

    private static void clearLabels(Instance world) {
        List<Entity> old = labels.remove(world);
        labelVersion.remove(world);
        if (old != null) old.forEach(Entity::remove);
    }

    /* ------------------------------------------------------------------ */
    /* helpers                                                            */
    /* ------------------------------------------------------------------ */

    static int colour(RoomType type) {
        return switch (type) {
            case GUEULE -> 0x55FF55;
            case COULOIR -> 0xAAAAAA;
            case PUITS -> 0x00AAAA;
            case ESCALIER -> 0x3355DD;
            case CARREFOUR -> 0xFFFF55;
            case SALLE -> 0x5599FF;
            case CUVE -> 0xFF55FF;
            case ESTOMAC -> 0xFFAA00;
            case COEUR -> 0xCC0000;
            case MUR -> 0x8B5A2B;
        };
    }

    private static Particle dust(int rgb, float scale) {
        return Particle.DUST.withProperties(new Color(rgb), scale);
    }

    private static boolean contains(Box b, Pos p) {
        return p.x() >= b.minX() && p.x() < b.maxX() + 1 && p.y() >= b.minY() && p.y() < b.maxY() + 1
                && p.z() >= b.minZ() && p.z() < b.maxZ() + 1;
    }

    private static double distance(Pos p, Box b) {
        double dx = Math.max(Math.max(b.minX() - p.x(), 0), p.x() - (b.maxX() + 1));
        double dy = Math.max(Math.max(b.minY() - p.y(), 0), p.y() - (b.maxY() + 1));
        double dz = Math.max(Math.max(b.minZ() - p.z(), 0), p.z() - (b.maxZ() + 1));
        return Math.sqrt(dx * dx + dy * dy + dz * dz);
    }
}
