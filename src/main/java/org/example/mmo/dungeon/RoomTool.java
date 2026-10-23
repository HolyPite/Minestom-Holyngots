package org.example.mmo.dungeon;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.minestom.server.MinecraftServer;
import net.minestom.server.coordinate.Point;
import net.minestom.server.coordinate.Pos;
import net.minestom.server.coordinate.Vec;
import net.minestom.server.entity.Player;
import net.minestom.server.event.player.PlayerDisconnectEvent;
import net.minestom.server.instance.Instance;
import org.example.config.ConfigService;
import org.example.mmo.dungeon.DungeonTuning.Box;
import org.example.mmo.dungeon.DungeonTuning.Dungeon;
import org.example.mmo.dungeon.DungeonTuning.Room;
import org.example.mmo.dungeon.DungeonTuning.RoomType;
import org.example.mmo.dungeon.RoomScan.Door;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * The room declaration tool ({@code /donjon salle …}, design §2), used inside a dungeon build world:
 * select the two corners of a box (outer layer included), then add / modify / rename / retype / remove rooms
 * in {@code donjons.json5}. Doors and signs are never saved: they are scanned from the build world
 * ({@link RoomScan}), cached per room and thrown away on every change or {@code /donjon recharger}.
 */
public final class RoomTool {

    private static final int REACH = 8;

    record Selection(Instance world, Vec corner1, Vec corner2) {
        Box box() {
            if (corner1 == null || corner2 == null) return null;
            return new Box(Math.min(corner1.blockX(), corner2.blockX()), Math.min(corner1.blockY(), corner2.blockY()),
                    Math.min(corner1.blockZ(), corner2.blockZ()), Math.max(corner1.blockX(), corner2.blockX()),
                    Math.max(corner1.blockY(), corner2.blockY()), Math.max(corner1.blockZ(), corner2.blockZ()));
        }
    }

    private static final Map<UUID, Selection> selections = new ConcurrentHashMap<>();
    private static final Map<Instance, Map<String, RoomScan>> scans = new ConcurrentHashMap<>();
    private static final Map<Instance, Map<String, Boolean>> pending = new ConcurrentHashMap<>();
    /** Bumped on every room change, so the floating labels are rebuilt. */
    static final AtomicInteger version = new AtomicInteger();

    private RoomTool() {}

    static void init() {
        MinecraftServer.getGlobalEventHandler().addListener(PlayerDisconnectEvent.class,
                e -> selections.remove(e.getPlayer().getUuid()));
    }

    /* ------------------------------------------------------------------ */
    /* commands                                                           */
    /* ------------------------------------------------------------------ */

    public static void corner(Player player, int which) {
        String id = DungeonService.dungeonAt(player.getInstance());
        if (id == null) {
            notInBuild(player);
            return;
        }
        Point target = player.getTargetBlockPosition(REACH);
        Vec at = target != null ? new Vec(target.blockX(), target.blockY(), target.blockZ())
                : new Vec(player.getPosition().blockX(), player.getPosition().blockY(), player.getPosition().blockZ());
        Selection old = selections.get(player.getUuid());
        if (old != null && old.world() != player.getInstance()) old = null;
        Selection sel = which == 1 ? new Selection(player.getInstance(), at, old == null ? null : old.corner2())
                : new Selection(player.getInstance(), old == null ? null : old.corner1(), at);
        selections.put(player.getUuid(), sel);
        Component msg = Component.text("Coin " + which + " : " + text(at), NamedTextColor.AQUA)
                .append(Component.text(target == null ? " (tes pieds : aucun bloc visé à moins de " + REACH + " blocs)" : "", NamedTextColor.GRAY));
        Box box = sel.box();
        if (box != null) {
            msg = msg.append(Component.text("  ·  boîte " + size(box) + ", salle " + innerSize(box) + " sans la marge", NamedTextColor.GRAY));
        }
        player.sendMessage(msg);
    }

    public static void add(Player player, String name, RoomType type) {
        Context ctx = context(player);
        if (ctx == null) return;
        Box box = selectedBox(player);
        if (box == null) return;
        if (find(ctx.dungeon, name) != null) {
            player.sendMessage(Component.text("La salle « " + name + " » existe déjà (modifier, renommer ou retirer).", NamedTextColor.RED));
            return;
        }
        Room room = new Room();
        room.name = name;
        room.type = type;
        setCorners(room, box);
        if (room.inner() == null) {
            player.sendMessage(Component.text("Boîte trop fine : il faut au moins un bloc de salle à l'intérieur de la marge.", NamedTextColor.RED));
            return;
        }
        ctx.dungeon.rooms.add(room);
        if (!save(player)) return;
        player.sendMessage(Component.text("Salle « " + name + " » (" + type + ") ajoutée à " + ctx.id + ".", NamedTextColor.GREEN));
        changed(player.getInstance(), name);
        report(player, ctx, room);
    }

    public static void modify(Player player, String name) {
        Context ctx = context(player);
        if (ctx == null) return;
        Room room = existing(player, ctx, name);
        if (room == null) return;
        Box box = selectedBox(player);
        if (box == null) return;
        String c1 = room.corner1, c2 = room.corner2;
        setCorners(room, box);
        if (room.inner() == null) {
            room.corner1 = c1;
            room.corner2 = c2;
            player.sendMessage(Component.text("Boîte trop fine : la salle n'a pas changé.", NamedTextColor.RED));
            return;
        }
        if (!save(player)) return;
        player.sendMessage(Component.text("Boîte de « " + name + " » remplacée par ta sélection.", NamedTextColor.GREEN));
        changed(player.getInstance(), name);
        report(player, ctx, room);
    }

    public static void rename(Player player, String name, String newName) {
        Context ctx = context(player);
        if (ctx == null) return;
        Room room = existing(player, ctx, name);
        if (room == null) return;
        if (find(ctx.dungeon, newName) != null) {
            player.sendMessage(Component.text("Une salle s'appelle déjà « " + newName + " ».", NamedTextColor.RED));
            return;
        }
        room.name = newName;
        if (!save(player)) return;
        changed(player.getInstance(), name);
        player.sendMessage(Component.text("« " + name + " » s'appelle maintenant « " + newName + " ».", NamedTextColor.GREEN));
    }

    public static void retype(Player player, String name, RoomType type) {
        Context ctx = context(player);
        if (ctx == null) return;
        Room room = existing(player, ctx, name);
        if (room == null) return;
        room.type = type;
        if (!save(player)) return;
        version.incrementAndGet();
        player.sendMessage(Component.text("« " + name + " » est maintenant de type " + type + ".", NamedTextColor.GREEN));
    }

    public static void remove(Player player, String name) {
        Context ctx = context(player);
        if (ctx == null) return;
        Room room = existing(player, ctx, name);
        if (room == null) return;
        ctx.dungeon.rooms.remove(room);
        if (!save(player)) return;
        changed(player.getInstance(), name);
        player.sendMessage(Component.text("Salle « " + name + " » retirée (le monde n'est pas touché).", NamedTextColor.GREEN));
    }

    public static void list(Player player) {
        Context ctx = context(player);
        if (ctx == null) return;
        if (ctx.dungeon.rooms.isEmpty()) {
            player.sendMessage(Component.text("Aucune salle déclarée dans " + ctx.id + ".", NamedTextColor.GRAY));
            return;
        }
        player.sendMessage(Component.text("Salles de " + ctx.dungeon.name + " (" + ctx.dungeon.rooms.size() + ") :", NamedTextColor.GOLD));
        for (Room r : ctx.dungeon.rooms) {
            Box inner = r.inner();
            RoomScan scan = cached(player.getInstance(), r.name);
            String doors = scan == null ? "" : " · " + scan.doors().size() + " porte(s)" + (scan.invalidDoors() > 0 ? " dont " + scan.invalidDoors() + " mal placée(s)" : "")
                    + " · " + scan.markers().size() + " panneau(x)";
            player.sendMessage(Component.text("· " + r.name + " (" + r.type + ") " + (inner == null ? "coins illisibles" : sizeOf(inner)) + doors,
                    inner == null ? NamedTextColor.RED : NamedTextColor.GRAY));
        }
    }

    public static void go(Player player, String name) {
        Context ctx = context(player);
        if (ctx == null) return;
        Room room = existing(player, ctx, name);
        if (room == null) return;
        Box b = room.inner();
        if (b == null) return;
        player.teleport(new Pos(b.minX() + b.sizeX() / 2.0, b.maxY() + 3, b.minZ() + b.sizeZ() / 2.0));
    }

    /** Scans one room (or all) again and reports doors, signs and overlaps. */
    public static void check(Player player, String name) {
        Context ctx = context(player);
        if (ctx == null) return;
        List<Room> rooms = new ArrayList<>();
        if (name == null) rooms.addAll(ctx.dungeon.rooms);
        else {
            Room r = existing(player, ctx, name);
            if (r == null) return;
            rooms.add(r);
        }
        if (rooms.isEmpty()) {
            player.sendMessage(Component.text("Aucune salle à vérifier.", NamedTextColor.GRAY));
            return;
        }
        for (Room r : rooms) {
            changed(player.getInstance(), r.name);
            report(player, ctx, r);
        }
    }

    /** Names of the rooms of the build world the player stands in (tab completion). */
    public static List<String> roomNames(Player player) {
        String id = DungeonService.dungeonAt(player.getInstance());
        Dungeon d = id == null ? null : DungeonTuning.get().dungeon(id);
        if (d == null || d.rooms == null) return List.of();
        return d.rooms.stream().filter(Objects::nonNull).map(r -> r.name).toList();
    }

    /* ------------------------------------------------------------------ */
    /* scans                                                              */
    /* ------------------------------------------------------------------ */

    /** The last scan of a room, or null; a missing scan is started in the background. */
    static RoomScan cached(Instance world, String room) {
        Map<String, RoomScan> map = scans.get(world);
        RoomScan scan = map == null ? null : map.get(room);
        if (scan == null) scanAsync(world, room);
        return scan;
    }

    static CompletableFuture<RoomScan> scanAsync(Instance world, String roomName) {
        String id = DungeonService.dungeonAt(world);
        Dungeon d = id == null ? null : DungeonTuning.get().dungeon(id);
        Room room = d == null ? null : find(d, roomName);
        Box box = room == null ? null : room.inner();
        if (box == null) return CompletableFuture.completedFuture(null);
        Map<String, Boolean> busy = pending.computeIfAbsent(world, w -> new ConcurrentHashMap<>());
        if (busy.putIfAbsent(roomName, true) != null) return CompletableFuture.completedFuture(null);
        return RoomScan.scan(world, box).whenComplete((scan, err) -> {
            busy.remove(roomName);
            if (scan != null) scans.computeIfAbsent(world, w -> new ConcurrentHashMap<>()).put(roomName, scan);
        });
    }

    /** Forgets every scan of a build world (it is being reloaded). */
    static void forget(Instance world) {
        scans.remove(world);
        pending.remove(world);
        version.incrementAndGet();
    }

    static Selection selection(Player player) {
        Selection s = selections.get(player.getUuid());
        return s != null && s.world() == player.getInstance() ? s : null;
    }

    /** Rooms whose inner boxes overlap, as pairs of the overlapping parts. */
    static List<Box> overlaps(Dungeon d) {
        List<Box> out = new ArrayList<>();
        List<Room> rooms = d.rooms == null ? List.of() : d.rooms;
        for (int i = 0; i < rooms.size(); i++) {
            Box a = rooms.get(i).inner();
            if (a == null) continue;
            for (int j = i + 1; j < rooms.size(); j++) {
                Box b = rooms.get(j).inner();
                if (b == null) continue;
                Box o = new Box(Math.max(a.minX(), b.minX()), Math.max(a.minY(), b.minY()), Math.max(a.minZ(), b.minZ()),
                        Math.min(a.maxX(), b.maxX()), Math.min(a.maxY(), b.maxY()), Math.min(a.maxZ(), b.maxZ()));
                if (o.valid()) out.add(o);
            }
        }
        return out;
    }

    /* ------------------------------------------------------------------ */
    /* helpers                                                            */
    /* ------------------------------------------------------------------ */

    private record Context(String id, Dungeon dungeon) {}

    private static Context context(Player player) {
        String id = DungeonService.dungeonAt(player.getInstance());
        Dungeon d = id == null ? null : DungeonTuning.get().dungeon(id);
        if (d == null) {
            notInBuild(player);
            return null;
        }
        if (d.rooms == null) d.rooms = new ArrayList<>();
        return new Context(id, d);
    }

    private static void notInBuild(Player player) {
        player.sendMessage(Component.text("Va d'abord dans un monde de construction : /donjon construire <id>.", NamedTextColor.RED));
    }

    private static Box selectedBox(Player player) {
        Selection s = selection(player);
        Box box = s == null ? null : s.box();
        if (box == null) {
            player.sendMessage(Component.text("Sélectionne d'abord les deux coins : /donjon salle coin1 puis coin2.", NamedTextColor.RED));
        }
        return box;
    }

    static Room find(Dungeon d, String name) {
        if (d.rooms == null || name == null) return null;
        for (Room r : d.rooms) if (r != null && Objects.equals(r.name, name)) return r;
        return null;
    }

    private static Room existing(Player player, Context ctx, String name) {
        Room r = find(ctx.dungeon, name);
        if (r == null) player.sendMessage(Component.text("Pas de salle « " + name + " » dans " + ctx.id + ".", NamedTextColor.RED));
        return r;
    }

    private static void setCorners(Room room, Box box) {
        room.corner1 = box.minX() + " " + box.minY() + " " + box.minZ();
        room.corner2 = box.maxX() + " " + box.maxY() + " " + box.maxZ();
    }

    private static boolean save(Player player) {
        String error = ConfigService.save("donjons.json5", DungeonTuning.get());
        if (error != null) player.sendMessage(Component.text("Impossible d'enregistrer : " + error, NamedTextColor.RED));
        return error == null;
    }

    private static void changed(Instance world, String room) {
        Map<String, RoomScan> map = scans.get(world);
        if (map != null) map.remove(room);
        version.incrementAndGet();
    }

    /** Scans the room, then tells the player what was found and what is wrong. */
    private static void report(Player player, Context ctx, Room room) {
        Instance world = player.getInstance();
        scanAsync(world, room.name).thenAccept(scan -> {
            if (scan == null || !player.isOnline()) return;
            Box inner = room.inner();
            player.sendMessage(Component.text("« " + room.name + " » (" + room.type + ") " + sizeOf(inner) + " : "
                    + scan.doors().size() + " porte(s), " + scan.markers().size() + " panneau(x).", NamedTextColor.AQUA));
            for (Door d : scan.doors()) {
                if (d.valid()) continue;
                player.sendMessage(Component.text("  ⚠ Jigsaw en " + text(d.pos()) + " tourné vers " + facing(d.facing())
                        + " : il n'est pas sur le bord " + side(d.facing()) + " de la salle (juste à l'intérieur de la marge).", NamedTextColor.YELLOW));
            }
            List<String> sourceNames = new ArrayList<>();
            for (RoomScan.Marker m : scan.markers()) {
                MarkerSpec.Parsed p = MarkerSpec.parse(m.lines());
                if (p != null && p.spec() instanceof MarkerSpec.Source s) sourceNames.add(s.name());
            }
            for (RoomScan.Marker m : scan.markers()) {
                MarkerSpec.Parsed parsed = MarkerSpec.parse(m.lines());
                if (parsed == null) continue;
                String problem = MarkerSpec.problem(parsed.spec());
                if (parsed.spec() instanceof MarkerSpec.Mob mob && mob.source() != null && !sourceNames.contains(mob.source())) {
                    problem = "la source « " + mob.source() + " » n'est pas dans cette salle";
                }
                boolean bad = problem != null || !parsed.warnings().isEmpty();
                Component line = Component.text("  " + (bad ? "⚠ " : "✔ ") + "Panneau en " + text(m.pos()) + " : " + MarkerSpec.describe(parsed.spec()),
                        bad ? NamedTextColor.YELLOW : NamedTextColor.GRAY);
                if (problem != null) line = line.append(Component.text(" — " + problem, NamedTextColor.YELLOW));
                for (String w : parsed.warnings()) line = line.append(Component.text(" — " + w, NamedTextColor.YELLOW));
                player.sendMessage(line);
            }
            if (scan.doors().isEmpty() && room.type != RoomType.MUR) {
                player.sendMessage(Component.text("  ⚠ Aucune porte : pose un Jigsaw dans le sol de chaque ouverture, tourné vers la sortie.", NamedTextColor.YELLOW));
            }
            if (room.type == RoomType.MUR && scan.doors().size() != 1) {
                player.sendMessage(Component.text("  ⚠ Un MUR a exactement un Jigsaw (il en a " + scan.doors().size() + ").", NamedTextColor.YELLOW));
            }
            for (Room other : ctx.dungeon.rooms) {
                if (other == room || other.inner() == null || inner == null) continue;
                Box a = inner, b = other.inner();
                boolean overlap = a.minX() <= b.maxX() && b.minX() <= a.maxX() && a.minY() <= b.maxY() && b.minY() <= a.maxY()
                        && a.minZ() <= b.maxZ() && b.minZ() <= a.maxZ();
                if (overlap) {
                    player.sendMessage(Component.text("  ⚠ Chevauche la salle « " + other.name + " ».", NamedTextColor.YELLOW));
                }
            }
        });
    }

    static String facing(RoomScan.Facing f) {
        return switch (f) {
            case NORTH -> "le nord";
            case SOUTH -> "le sud";
            case WEST -> "l'ouest";
            case EAST -> "l'est";
            case UP -> "le haut";
            case DOWN -> "le bas";
        };
    }

    private static String side(RoomScan.Facing f) {
        return switch (f) {
            case NORTH -> "nord";
            case SOUTH -> "sud";
            case WEST -> "ouest";
            case EAST -> "est";
            case UP -> "du plafond";
            case DOWN -> "du sol";
        };
    }

    private static String text(Point p) {
        return p.blockX() + " " + p.blockY() + " " + p.blockZ();
    }

    private static String size(Box b) {
        return b.sizeX() + "×" + b.sizeY() + "×" + b.sizeZ();
    }

    private static String innerSize(Box b) {
        return Math.max(0, b.sizeX() - 2) + "×" + Math.max(0, b.sizeY() - 2) + "×" + Math.max(0, b.sizeZ() - 2);
    }

    private static String sizeOf(Box inner) {
        return inner == null ? "?" : size(inner);
    }
}
