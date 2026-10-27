package org.example.mmo.dungeon;

import net.minestom.server.coordinate.Vec;
import net.minestom.server.instance.block.Block;
import net.minestom.server.instance.block.BlockFace;
import org.example.mmo.dungeon.DungeonTuning.Box;
import org.example.mmo.dungeon.DungeonTuning.Range;
import org.example.mmo.dungeon.DungeonTuning.RoomType;
import org.example.mmo.dungeon.DungeonTuning.SizeRule;
import org.example.mmo.dungeon.RoomScan.Facing;
import org.example.mmo.dungeon.RoomTemplate.Door;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

/**
 * Assembles a run from the declared rooms (design §4). Pure logic, no instance: rooms are placed so that
 * two doors face each other, side by side; a room whose box overlaps one already placed is refused.
 *
 * <ol>
 *   <li>the Gueule at {@link DungeonRun#ORIGIN};</li>
 *   <li>the main path, room after room, ending with the Cœur (retried from scratch with a derived seed
 *       when it gets stuck);</li>
 *   <li>branches from free doors (crossroads first): they end with the organs drawn for the run (Cuves, then
 *       Estomacs, design estomac §4); extra branches are grown until each fits (if they never do, another attempt,
 *       and only after {@link #ORGAN_ATTEMPTS} the layout missing the fewest);</li>
 *   <li>free doors that happen to face each other are joined (a loop), the others get a {@code MUR}, or are
 *       filled with the wall block when none fits.</li>
 * </ol>
 * One goes down, never up, except out of an {@code ESCALIER} (climbable), whose top door may open onto floors
 * above. A {@code PUITS} (one-way drop) is only used on the main path; on a branch, a way down always leads to an
 * {@code ESCALIER}, so a dead end never traps the player. Loops are sought on purpose ({@code loopChance}): a new
 * room whose other side doors land on free doors is preferred, and free doors get bridging rooms before being
 * plugged. The same seed and rooms give the same dungeon.
 */
final class DungeonGenerator {

    enum Role { MAIN, BRANCH, WALL }

    /** A room in the run; {@code at} = where its minimum corner lands. */
    static final class Placed {
        final RoomTemplate template;
        final Vec at;
        final Box box;
        final Role role;
        final boolean[] used;
        /** The room it was attached to (null for the Gueule and the walls), and its door onto it. */
        Placed parent;
        Vec entryDoor;

        Placed(RoomTemplate template, Vec at, Role role) {
            this.template = template;
            this.at = at;
            this.role = role;
            this.box = new Box(at.blockX(), at.blockY(), at.blockZ(),
                    at.blockX() + template.sizeX() - 1, at.blockY() + template.sizeY() - 1, at.blockZ() + template.sizeZ() - 1);
            this.used = new boolean[template.doors().size()];
        }

        Vec doorPos(int i) {
            return template.doors().get(i).pos().add(at);
        }
    }

    record Layout(long seed, int attempt, List<Placed> rooms, Map<Vec, Block> fills, int mainLength,
                  int branches, int loops, int walls, int filled) {

        List<Placed> path() {
            return rooms.stream().filter(p -> p.role == Role.MAIN).toList();
        }
    }

    private static final int MIN_Y = -60, MAX_Y = 300, FILL_LIMIT = 512;
    /** Extra branches tried per missing organ when the regular ones did not place it, then attempts before giving up. */
    private static final int ORGAN_EXTRA_BRANCHES = 6, ORGAN_ATTEMPTS = 20;
    private static final List<RoomType> ORGANS = List.of(RoomType.CUVE, RoomType.ESTOMAC);
    // A list, not Set.of: its iteration order changes from one JVM to the next, and a seed must give the same run after a restart.
    private static final List<RoomType> PATH_TYPES = List.of(RoomType.COULOIR, RoomType.PUITS, RoomType.ESCALIER, RoomType.CARREFOUR, RoomType.SALLE);

    private final List<RoomTemplate> templates;
    private final Map<RoomType, List<RoomTemplate>> byType = new EnumMap<>(RoomType.class);
    private final Block wall;

    DungeonGenerator(List<RoomTemplate> templates, Block wall) {
        this.templates = templates;
        this.wall = wall;
        for (RoomTemplate t : templates) byType.computeIfAbsent(t.type(), k -> new ArrayList<>()).add(t);
    }

    boolean has(RoomType type) {
        return !byType.getOrDefault(type, List.of()).isEmpty();
    }

    /** @return null when no Gueule is declared or every attempt failed */
    Layout generate(SizeRule rule, long seed, int attempts, double loopChance) {
        if (!has(RoomType.GUEULE)) return null;
        Random master = new Random(seed);
        Range main = Range.of(rule.mainPath, 8), branches = Range.of(rule.branches, 2), length = Range.of(rule.branchLength, 2);
        // Drawn once per seed, not per attempt: a retry must not quietly lower the count.
        int[] drawn = rule.drawOrgans(new Random(seed * 31 + 7));
        Map<RoomType, Integer> organs = new EnumMap<>(RoomType.class);
        organs.put(RoomType.CUVE, has(RoomType.CUVE) ? drawn[0] : 0);
        organs.put(RoomType.ESTOMAC, has(RoomType.ESTOMAC) ? drawn[1] : 0);
        Layout best = null;
        int bestMissing = Integer.MAX_VALUE, organTries = 0;
        for (int attempt = 0; attempt < Math.max(1, attempts); attempt++) {
            Random r = new Random(master.nextLong());
            Run run = new Run(r, Math.max(0, Math.min(1, loopChance)), organs);
            List<RoomTemplate> gueules = byType.get(RoomType.GUEULE);
            RoomTemplate gueule = gueules.get(r.nextInt(gueules.size()));
            run.add(new Placed(gueule, DungeonRun.ORIGIN, Role.MAIN));
            int mainLength = Math.max(2, main.pick(r));
            if (!run.mainPath(mainLength)) continue;
            int wanted = branches.pick(r), made = 0;
            for (int b = 0; b < wanted; b++) {
                if (run.branch(Math.max(1, length.pick(r)), run.wantedEnd())) made++;
            }
            // Every organ drawn is placed: extra strict branches until it fits.
            // Straight onto a free door first, then behind one or two rooms (no fallback room: at worst a stub, walled up).
            for (RoomType organ : ORGANS) {
                for (int extra = 0; extra < ORGAN_EXTRA_BRANCHES && run.missing(organ) > 0; extra++) {
                    int before = run.count(organ);
                    if (run.branch(extra == 0 ? 1 : 2 + extra % 2, organ, true) && run.count(organ) > before) made++;
                }
            }
            run.bridge();
            int[] closing = run.close();
            Layout layout = new Layout(seed, attempt, List.copyOf(run.rooms), Map.copyOf(run.fills), mainLength, made,
                    run.loops + closing[0], closing[1], closing[2]);
            int missing = run.missing(RoomType.CUVE) + run.missing(RoomType.ESTOMAC);
            if (missing == 0) return layout;
            // Not enough room for them here: another attempt, a few times, else the layout missing the fewest.
            if (missing < bestMissing) {
                best = layout;
                bestMissing = missing;
            }
            if (++organTries >= ORGAN_ATTEMPTS) break;
        }
        return best;
    }

    /** One attempt. */
    private final class Run {
        final Random r;
        final List<Placed> rooms = new ArrayList<>();
        final Map<RoomTemplate, Integer> uses = new HashMap<>();
        final Map<RoomType, Integer> perType = new EnumMap<>(RoomType.class);
        final Map<Vec, Block> fills = new LinkedHashMap<>();
        final double loopChance;
        final Map<RoomType, Integer> organs;
        int loops;

        Run(Random r, double loopChance, Map<RoomType, Integer> organs) {
            this.r = r;
            this.loopChance = loopChance;
            this.organs = organs;
        }

        int count(RoomType type) {
            return perType.getOrDefault(type, 0);
        }

        int max(RoomType type) {
            return switch (type) {
                case GUEULE, COEUR -> 1;
                case CUVE, ESTOMAC -> organs.getOrDefault(type, 0);
                default -> Integer.MAX_VALUE;
            };
        }

        int missing(RoomType organ) {
            return Math.max(0, max(organ) - count(organ));
        }

        /** Branches end on the Cuves until they are placed, then on the Estomacs. */
        RoomType wantedEnd() {
            for (RoomType organ : ORGANS) if (missing(organ) > 0) return organ;
            return null;
        }

        void add(Placed p) {
            rooms.add(p);
            uses.merge(p.template, 1, Integer::sum);
            perType.merge(p.template.type(), 1, Integer::sum);
        }

        boolean mainPath(int length) {
            Placed current = rooms.getFirst();
            for (int i = 1; i < length; i++) {
                boolean last = i == length - 1;
                List<RoomType> types = last && has(RoomType.COEUR) ? List.of(RoomType.COEUR) : pathTypes(current);
                Placed next = attach(List.of(current), types, Role.MAIN);
                if (next == null) return false;
                current = next;
            }
            return true;
        }

        boolean branch(int length, RoomType end) {
            return branch(length, end, false);
        }

        /** @param strict the last room is {@code end} or nothing (no ordinary room in its place) */
        boolean branch(int length, RoomType end, boolean strict) {
            List<Placed> starts = new ArrayList<>(rooms.stream()
                    .filter(p -> p.role != Role.WALL && p.template.type() != RoomType.COEUR).toList());
            shuffle(starts);
            starts.sort(Comparator.comparingInt(p -> p.template.type() == RoomType.CARREFOUR ? 0 : 1));
            Placed current = null;
            for (int k = 0; k < length; k++) {
                boolean last = k == length - 1;
                List<RoomType> types = last ? (end != null ? List.of(end) : List.of(RoomType.SALLE)) : pathTypes(current);
                List<Placed> from = current == null ? starts : List.of(current);
                Placed next = attach(from, types, Role.BRANCH);
                if (next == null && last && !strict) next = attach(from, PATH_TYPES, Role.BRANCH);
                if (next == null) return current != null;
                current = next;
            }
            return true;
        }

        /** Rhythm: after a corridor, rather a room; after a room, rather a corridor. */
        List<RoomType> pathTypes(Placed previous) {
            boolean narrow = previous != null && (previous.template.type() == RoomType.COULOIR || previous.template.type() == RoomType.PUITS
                    || previous.template.type() == RoomType.ESCALIER);
            List<RoomType> order = new ArrayList<>();
            for (RoomType t : PATH_TYPES) {
                int weight = narrow ? (t == RoomType.SALLE ? 3 : t == RoomType.CARREFOUR ? 2 : 1)
                        : (t == RoomType.COULOIR ? 3 : 1);
                for (int i = 0; i < weight; i++) order.add(t);
            }
            shuffle(order);
            List<RoomType> distinct = new ArrayList<>();
            for (RoomType t : order) if (!distinct.contains(t)) distinct.add(t);
            return distinct;
        }

        /**
         * Tries every free door of {@code from} with every room of the wanted types. Usually the first fit wins;
         * with {@code loopChance}, a fit whose other doors land on free doors (side ones) is preferred, closing loops.
         */
        Placed attach(List<Placed> from, List<RoomType> types, Role role) {
            boolean seekLoop = r.nextDouble() < loopChance;
            Placed first = null;
            int firstSource = -1, firstExit = -1, firstEntry = -1, tried = 0;
            for (Placed source : from) {
                List<Integer> exits = new ArrayList<>();
                for (int i = 0; i < source.used.length; i++) if (!source.used[i] && canLeave(source, i)) exits.add(i);
                shuffle(exits);
                for (int exit : exits) {
                    Door out = source.template.doors().get(exit);
                    Vec target = source.doorPos(exit).add(out.facing().dx, out.facing().dy, out.facing().dz);
                    for (RoomType type : types) {
                        if (count(type) >= max(type)) continue;
                        // Off the main path the player must be able to come back: a way down leads to a stair.
                        if (role == Role.BRANCH && (type == RoomType.PUITS || out.facing() == Facing.DOWN && type != RoomType.ESCALIER)) continue;
                        // Going up a stair: the room above is entered through its floor, never a drop shaft.
                        if (out.facing() == Facing.UP && type == RoomType.PUITS) continue;
                        for (RoomTemplate t : ordered(byType.getOrDefault(type, List.of()))) {
                            List<Integer> entries = new ArrayList<>();
                            for (int j = 0; j < t.doors().size(); j++) if (out.fits(t.doors().get(j))) entries.add(j);
                            shuffle(entries);
                            for (int entry : entries) {
                                Placed p = new Placed(t, target.sub(t.doors().get(entry).pos()), role);
                                if (!free(p.box)) continue;
                                if (!seekLoop) return place(source, exit, p, entry);
                                if (!loopsOf(p, entry).isEmpty()) return place(source, exit, p, entry);
                                if (first == null) {
                                    first = p;
                                    firstSource = rooms.indexOf(source);
                                    firstExit = exit;
                                    firstEntry = entry;
                                }
                                if (++tried >= 400) return place(rooms.get(firstSource), firstExit, first, firstEntry);
                            }
                        }
                    }
                }
            }
            return first == null ? null : place(rooms.get(firstSource), firstExit, first, firstEntry);
        }

        /** One only goes down, except out of a stair, which can be climbed back. */
        boolean canLeave(Placed source, int door) {
            return source.template.doors().get(door).facing() != Facing.UP || source.template.type() == RoomType.ESCALIER;
        }

        Placed place(Placed source, int exit, Placed p, int entry) {
            source.used[exit] = true;
            p.used[entry] = true;
            p.parent = source;
            p.entryDoor = p.doorPos(entry);
            for (int[] loop : loopsOf(p, entry)) {
                p.used[loop[0]] = true;
                rooms.get(loop[1]).used[loop[2]] = true;
                loops++;
            }
            add(p);
            return p;
        }

        /** Side doors of {@code p} (other than its entry) landing right against a free, fitting side door: {own, room, door}. */
        List<int[]> loopsOf(Placed p, int entry) {
            List<int[]> out = new ArrayList<>();
            for (int d = 0; d < p.used.length; d++) {
                Door door = p.template.doors().get(d);
                if (d == entry || p.used[d] || door.facing().vertical()) continue;
                Vec against = p.doorPos(d).add(door.facing().dx, 0, door.facing().dz);
                for (int i = 0; i < rooms.size(); i++) {
                    Placed q = rooms.get(i);
                    if (q.role == Role.WALL) continue;
                    for (int k = 0; k < q.used.length; k++) {
                        if (!q.used[k] && q.doorPos(k).equals(against) && door.fits(q.template.doors().get(k))) {
                            out.add(new int[]{d, i, k});
                        }
                    }
                }
            }
            return out;
        }

        /**
         * Bridges: a free side door gets a room whose other side door lands on another free side door, so two
         * parts of the dungeon join (a loop walkable both ways). Tried with {@code loopChance} per free door.
         */
        void bridge() {
            for (int i = 0; i < rooms.size(); i++) {
                Placed source = rooms.get(i);
                if (source.role == Role.WALL) continue;
                for (int exit = 0; exit < source.used.length; exit++) {
                    Door out = source.template.doors().get(exit);
                    if (source.used[exit] || out.facing().vertical() || r.nextDouble() >= loopChance) continue;
                    Vec target = source.doorPos(exit).add(out.facing().dx, 0, out.facing().dz);
                    search:
                    for (RoomType type : List.of(RoomType.COULOIR, RoomType.SALLE, RoomType.CARREFOUR, RoomType.ESCALIER)) {
                        for (RoomTemplate t : ordered(byType.getOrDefault(type, List.of()))) {
                            for (int entry = 0; entry < t.doors().size(); entry++) {
                                if (!out.fits(t.doors().get(entry))) continue;
                                Placed p = new Placed(t, target.sub(t.doors().get(entry).pos()), Role.BRANCH);
                                if (!free(p.box) || loopsOf(p, entry).isEmpty()) continue;
                                place(source, exit, p, entry);
                                break search;
                            }
                        }
                    }
                }
            }
        }

        /** Joins facing free doors, then plugs the rest with a MUR or the wall block. @return loops, walls, filled */
        int[] close() {
            int loops = 0, walls = 0, filled = 0;
            Map<Vec, int[]> freeDoors = new HashMap<>();
            for (int i = 0; i < rooms.size(); i++) {
                Placed p = rooms.get(i);
                for (int d = 0; d < p.used.length; d++) if (!p.used[d]) freeDoors.put(p.doorPos(d), new int[]{i, d});
            }
            for (int i = 0; i < rooms.size(); i++) {
                Placed p = rooms.get(i);
                for (int d = 0; d < p.used.length; d++) {
                    if (p.used[d]) continue;
                    Door door = p.template.doors().get(d);
                    int[] other = freeDoors.get(p.doorPos(d).add(door.facing().dx, door.facing().dy, door.facing().dz));
                    if (other == null) continue;
                    Placed q = rooms.get(other[0]);
                    if (q.used[other[1]] || !door.fits(q.template.doors().get(other[1]))) continue;
                    p.used[d] = true;
                    q.used[other[1]] = true;
                    loops++;
                }
            }
            List<Placed> original = List.copyOf(rooms);
            for (Placed p : original) {
                for (int d = 0; d < p.used.length; d++) {
                    if (p.used[d]) continue;
                    if (plug(p, d)) walls++;
                    else {
                        fill(p, d);
                        filled++;
                    }
                    p.used[d] = true;
                }
            }
            return new int[]{loops, walls, filled};
        }

        boolean plug(Placed p, int d) {
            Door out = p.template.doors().get(d);
            Vec target = p.doorPos(d).add(out.facing().dx, out.facing().dy, out.facing().dz);
            for (RoomTemplate t : ordered(byType.getOrDefault(RoomType.MUR, List.of()))) {
                if (t.doors().size() != 1 || !out.fits(t.doors().getFirst())) continue;
                Placed wallPiece = new Placed(t, target.sub(t.doors().getFirst().pos()), Role.WALL);
                if (!free(wallPiece.box)) continue;
                wallPiece.used[0] = true;
                add(wallPiece);
                return true;
            }
            return false;
        }

        /**
         * Fills the opening around a door, in the plane of the room's face (no room for a MUR: a neighbour is right
         * behind). Each cell copies the nearest plain rock of the face around the opening, so the patch blends into
         * the wall; the wall block only when there is none.
         */
        void fill(Placed p, int d) {
            Door door = p.template.doors().get(d);
            Facing f = door.facing();
            Vec start = f.vertical() ? door.pos() : door.pos().add(0, 1, 0);
            RoomTemplate t = p.template;
            ArrayDeque<Vec> queue = new ArrayDeque<>();
            Set<Vec> seen = new HashSet<>();
            List<Vec> open = new ArrayList<>();
            List<Vec> rock = new ArrayList<>();
            queue.add(start);
            seen.add(start);
            while (!queue.isEmpty() && seen.size() <= FILL_LIMIT) {
                Vec c = queue.poll();
                if (t.solidAt(c.blockX(), c.blockY(), c.blockZ())) {
                    if (plainRock(t.snapshot().get(c.blockX(), c.blockY(), c.blockZ()))) rock.add(c);
                    continue;
                }
                open.add(c);
                for (Vec n : planeNeighbours(c, f)) {
                    if (n.blockX() < 0 || n.blockY() < 0 || n.blockZ() < 0
                            || n.blockX() >= t.sizeX() || n.blockY() >= t.sizeY() || n.blockZ() >= t.sizeZ()) continue;
                    if (seen.add(n)) queue.add(n);
                }
            }
            for (Vec c : open) {
                Block block = wall;
                double best = Double.MAX_VALUE;
                for (Vec k : rock) {
                    // Ties broken by a hash of both cells: a speckle, not stripes; deterministic.
                    double dist = k.distanceSquared(c) + ((k.hashCode() * 31 + c.hashCode()) & 0xff) / 1024.0;
                    if (dist < best) {
                        best = dist;
                        block = t.snapshot().get(k.blockX(), k.blockY(), k.blockZ());
                    }
                }
                fills.put(c.add(p.at), block);
            }
        }

        boolean free(Box b) {
            if (b.minY() < MIN_Y || b.maxY() > MAX_Y) return false;
            for (Placed p : rooms) {
                Box o = p.box;
                if (b.minX() <= o.maxX() && o.minX() <= b.maxX() && b.minY() <= o.maxY() && o.minY() <= b.maxY()
                        && b.minZ() <= o.maxZ() && o.minZ() <= b.maxZ()) return false;
            }
            return true;
        }

        /** Templates in random order, the least used in this run first (rooms repeat only when they must). */
        List<RoomTemplate> ordered(List<RoomTemplate> list) {
            List<RoomTemplate> copy = new ArrayList<>(list);
            shuffle(copy);
            copy.sort(Comparator.comparingInt(t -> uses.getOrDefault(t, 0)));
            return copy;
        }

        <T> void shuffle(List<T> list) {
            java.util.Collections.shuffle(list, r);
        }
    }

    /** A full rock block worth copying: solid, no state (no stairs, slabs, logs), no block entity. */
    private static boolean plainRock(Block b) {
        return b.solid() && !b.liquid() && b.properties().isEmpty() && !b.hasNbt() && b.registry().collisionShape().isFaceFull(BlockFace.TOP);
    }

    private static List<Vec> planeNeighbours(Vec c, Facing f) {
        if (f.vertical()) return List.of(c.add(1, 0, 0), c.add(-1, 0, 0), c.add(0, 0, 1), c.add(0, 0, -1));
        if (f.dx != 0) return List.of(c.add(0, 1, 0), c.add(0, -1, 0), c.add(0, 0, 1), c.add(0, 0, -1));
        return List.of(c.add(0, 1, 0), c.add(0, -1, 0), c.add(1, 0, 0), c.add(-1, 0, 0));
    }
}
