package org.example.mmo.dungeon;

import net.minestom.server.entity.attribute.AttributeModifier;
import net.minestom.server.entity.attribute.AttributeOperation;
import org.example.mmo.group.GroupTuning;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.sound.Sound;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.minestom.server.coordinate.Pos;
import net.minestom.server.coordinate.Vec;
import net.minestom.server.entity.EntityCreature;
import net.minestom.server.entity.EntityType;
import net.minestom.server.entity.LivingEntity;
import net.minestom.server.entity.Player;
import net.minestom.server.entity.attribute.Attribute;
import net.minestom.server.entity.metadata.cube.MagmaCubeMeta;
import net.minestom.server.entity.metadata.cube.SlimeMeta;
import net.minestom.server.event.Event;
import net.minestom.server.event.EventNode;
import net.minestom.server.event.entity.EntityDeathEvent;
import net.minestom.server.event.player.PlayerBlockInteractEvent;
import net.minestom.server.instance.Instance;
import net.minestom.server.instance.block.Block;
import net.minestom.server.network.packet.server.play.ParticlePacket;
import net.minestom.server.particle.Particle;
import net.minestom.server.tag.Tag;
import org.example.bootstrap.GameContext;
import org.example.mmo.dungeon.DungeonTuning.Box;
import org.example.mmo.dungeon.DungeonTuning.SourceKind;
import org.example.mmo.dungeon.MarkerSpec.SpawnMode;
import org.example.mmo.loot.LootDelivery;
import org.example.mmo.loot.LootRoller;
import org.example.mmo.loot.LootRoulette;
import org.example.mmo.mob.MobArchetype;
import org.example.mmo.mob.MobRegistry;
import org.example.mmo.mob.boss.BossArena;
import org.example.mmo.mob.boss.BossService;
import org.example.mmo.player.death.PlayerDeathService;
import org.example.mmo.world.BlockInteractionHintService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/**
 * The marker signs of a run come alive (design §3). A room wakes up when the first player walks into it:
 * its sources appear, its {@code UNIQUE} mobs spawn around their sign, its {@code REPETE} spawners start (they
 * pause while nobody is in the room, and stop for good once their source is destroyed), its Guardian spawns.
 * Chests are placed with the run; each player opens each chest once and gets their own roll, shown by the roulette.
 */
final class DungeonMarkers {

    private static final Logger LOG = LoggerFactory.getLogger(DungeonMarkers.class);

    static final Tag<String> SOURCE = Tag.String("holyngots:dungeon_source");
    static final Tag<Boolean> GUARDIAN = Tag.Boolean("holyngots:dungeon_guardian");
    private static final Key GROUP_HEALTH = Key.key("holyngots", "group_health");

    private static final Sound CHEST_OPEN = Sound.sound(Key.key("block.chest.open"), Sound.Source.BLOCK, 0.8f, 1f);
    private static final Sound SOURCE_BURST = Sound.sound(Key.key("block.slime_block.break"), Sound.Source.HOSTILE, 1.2f, 0.6f);

    private DungeonMarkers() {}

    static void init(EventNode<Event> gameNode) {
        // Chests are per run (all runs share coordinates): the hint asks the run, per player.
        BlockInteractionHintService.addResolver((player, instance, pos) -> {
            DungeonRun run = DungeonService.runAt(instance);
            if (run == null) return null;
            Vec at = new Vec(pos.blockX(), pos.blockY(), pos.blockZ());
            if (!run.chests.containsKey(at)) return null;
            Set<UUID> done = run.looted.get(at);
            return done != null && done.contains(player.getUuid())
                    ? Component.text("Déjà fouillé", NamedTextColor.GRAY)
                    : BlockInteractionHintService.hint("Fouiller", "Clic droit");
        });
        gameNode.addListener(PlayerBlockInteractEvent.class, e -> {
            DungeonRun run = DungeonService.runAt(e.getInstance());
            if (run == null) return;
            Vec at = new Vec(e.getBlockPosition().blockX(), e.getBlockPosition().blockY(), e.getBlockPosition().blockZ());
            MarkerSpec.Chest chest = run.chests.get(at);
            if (chest == null) return;
            e.setCancelled(true);
            e.setBlockingItemUse(true);
            openChest(e.getPlayer(), run, at, chest);
        });
        gameNode.addListener(EntityDeathEvent.class, e -> {
            if (Boolean.TRUE.equals(e.getEntity().getTag(GUARDIAN))) {
                DungeonRun run = DungeonService.runAt(e.getEntity().getInstance());
                if (run != null) DungeonVictory.win(run, e.getEntity().getPosition());
                return;
            }
            String name = e.getEntity().getTag(SOURCE);
            DungeonRun run = name == null ? null : DungeonService.runAt(e.getEntity().getInstance());
            if (run == null || !run.destroyedSources.add(name)) return;
            Pos p = e.getEntity().getPosition();
            run.instance.playSound(SOURCE_BURST, p.x(), p.y(), p.z());
            run.instance.sendGroupedPacket(new ParticlePacket(Particle.ITEM_SLIME, p.x(), p.y() + 0.5, p.z(), 1.2f, 0.8f, 1.2f, 0.2f, 80));
            String kind = e.getEntity().getTag(Tag.String("holyngots:dungeon_source_kind"));
            SourceKind k = DungeonTuning.get().source(kind);
            String message = k != null && k.destroyedMessage != null ? k.destroyedMessage : "La source est détruite.";
            run.instance.getPlayers().forEach(pl -> pl.sendMessage(Component.text(message, NamedTextColor.GREEN)));
        });
    }

    /** Wakes up the rooms players walk into and runs the spawners. Called every 10 ticks. */
    static void tick(DungeonRun run, long now) {
        List<Player> present = run.instance.getPlayers().stream().filter(p -> !PlayerDeathService.isDying(p)).toList();
        for (DungeonRun.RunRoom room : run.rooms) {
            if (room.active) continue;
            for (Player p : present) {
                if (inside(room.box, p.getPosition())) {
                    activate(run, room, now);
                    break;
                }
            }
        }
        for (DungeonRun.Spawner s : run.spawners) {
            if (s.stopped) continue;
            if (s.spec.source() != null && run.destroyedSources.contains(s.spec.source())) {
                s.stopped = true;
                continue;
            }
            s.alive.removeIf(e -> e.isDead() || e.isRemoved());
            if (now < s.nextAt || present.stream().noneMatch(p -> inside(s.room.box, p.getPosition()))) continue;
            int players = standing(run);
            GroupTuning.Difficulty d = GroupTuning.get().difficulty;
            double countFactor = GroupTuning.Difficulty.at(d.mobCount, players);
            int room = (int) Math.ceil(s.spec.max() * countFactor) - s.alive.size();
            int n = Math.min(room, scaled(s.spec.count().pick(ThreadLocalRandom.current()), countFactor));
            for (int i = 0; i < n; i++) {
                LivingEntity mob = spawnMob(run, s.spec.mob(), s.pos, s.spec.radius(), GroupTuning.Difficulty.at(d.mobHealth, players));
                if (mob != null) s.alive.add(mob);
            }
            s.nextAt = now + s.spec.intervalSeconds() * 1000L;
        }
    }

    private static void activate(DungeonRun run, DungeonRun.RunRoom room, long now) {
        room.active = true;
        int players = standing(run);
        GroupTuning.Difficulty d = GroupTuning.get().difficulty;
        // Sources first: the spawners they feed check them.
        for (DungeonRun.PlacedMarker m : room.markers) {
            if (m.spec() instanceof MarkerSpec.Source s) spawnSource(run, s, m.pos());
        }
        // In the Guardian's room the traps wait for its last phase (design gardien §5): learn the room first.
        boolean guarded = room.markers.stream().anyMatch(m -> m.spec() instanceof MarkerSpec.Guardian);
        List<DungeonRun.PlacedMarker> traps = new ArrayList<>();
        for (DungeonRun.PlacedMarker m : room.markers) {
            switch (m.spec()) {
                case MarkerSpec.Mob mob when mob.mode() == SpawnMode.UNIQUE -> {
                    int n = scaled(mob.count().pick(ThreadLocalRandom.current()), GroupTuning.Difficulty.at(d.mobCount, players));
                    for (int i = 0; i < n; i++) spawnMob(run, mob.mob(), m.pos(), mob.radius(), GroupTuning.Difficulty.at(d.mobHealth, players));
                }
                case MarkerSpec.Mob mob -> {
                    // A won dungeon starves: no more repeated spawns.
                    if (run.victoryAtMs < 0) run.spawners.add(new DungeonRun.Spawner(room, mob, m.pos(), now));
                }
                case MarkerSpec.Trap trap -> {
                    if (guarded) traps.add(m);
                    else DungeonTraps.arm(run, trap.kind(), m.pos());
                }
                case MarkerSpec.Guardian g -> {
                    LivingEntity boss = spawnMob(run, g.mob(), m.pos(), 0, GroupTuning.Difficulty.at(d.guardianHealth, players));
                    if (boss != null) {
                        boss.setTag(GUARDIAN, true);
                        BossService.bind(boss, arena(run, room, m.pos(), traps));
                    }
                }
                default -> {}
            }
        }
    }

    /**
     * The Guardian's room as a boss arena: the room box, the {@code [ancre] coeur} sign as its anchor (else its own
     * sign), facing the room's centre, the {@code [ancre] noeud} signs as Nœud spots. The traps of the room are
     * armed when it enters its last phase; what it summons is removed with the run.
     */
    private static BossArena arena(DungeonRun run, DungeonRun.RunRoom room, Vec guardianSign, List<DungeonRun.PlacedMarker> traps) {
        Box b = room.box;
        Vec min = new Vec(b.minX(), b.minY(), b.minZ()), max = new Vec(b.maxX() + 1, b.maxY() + 1, b.maxZ() + 1);
        Vec anchorAt = guardianSign;
        List<Pos> nodes = new ArrayList<>();
        for (DungeonRun.PlacedMarker m : room.markers) {
            if (!(m.spec() instanceof MarkerSpec.Anchor a)) continue;
            if (a.kind() == MarkerSpec.AnchorKind.COEUR) anchorAt = m.pos();
            else nodes.add(new Pos(m.pos().x() + 0.5, m.pos().y() + 0.5, m.pos().z() + 0.5));
        }
        Pos anchor = new Pos(anchorAt.x() + 0.5, anchorAt.y(), anchorAt.z() + 0.5);
        Vec centre = min.add(max).div(2);
        Vec front = centre.sub(anchor.x(), centre.y(), anchor.z()).withY(0);
        return new BossArena(min, max, anchor, front, List.copyOf(nodes), run.spawned::add, () -> {
            for (DungeonRun.PlacedMarker m : traps) {
                if (m.spec() instanceof MarkerSpec.Trap t) DungeonTraps.arm(run, t.kind(), m.pos());
            }
        });
    }

    private static LivingEntity spawnMob(DungeonRun run, String id, Vec at, double radius, double healthFactor) {
        MobArchetype archetype = MobRegistry.get(id);
        if (archetype == null) return null;
        Pos pos = spot(run.instance, at, radius);
        LivingEntity mob = GameContext.get().mobSpawnService().spawn(archetype, run.instance, pos).resolveEntity().orElse(null);
        if (mob == null) return null;
        run.spawned.add(mob);
        if (Math.abs(healthFactor - 1) > 1e-6) {
            var health = mob.getAttribute(Attribute.MAX_HEALTH);
            health.removeModifier(GROUP_HEALTH);
            health.addModifier(new AttributeModifier(GROUP_HEALTH, healthFactor - 1, AttributeOperation.ADD_MULTIPLIED_BASE));
            mob.setHealth((float) health.getValue());
        }
        return mob;
    }

    /** Players of the run standing (not dying), at least 1: the difficulty (groupe.json5 → difficulty). */
    private static int standing(DungeonRun run) {
        return (int) Math.max(1, run.instance.getPlayers().stream().filter(p -> !PlayerDeathService.isDying(p)).count());
    }

    /** {@code n × factor}, the fraction rounded at random (1.5 → 1 or 2). */
    private static int scaled(int n, double factor) {
        double v = n * factor;
        int whole = (int) Math.floor(v);
        return whole + (ThreadLocalRandom.current().nextDouble() < v - whole ? 1 : 0);
    }

    private static void spawnSource(DungeonRun run, MarkerSpec.Source spec, Vec at) {
        SourceKind kind = DungeonTuning.get().source(spec.kind());
        if (kind == null) return;
        EntityType type = EntityType.fromKey(kind.entity == null ? "minecraft:slime" : kind.entity.trim());
        EntityCreature source = new EntityCreature(type != null ? type : EntityType.SLIME);
        if (source.getEntityMeta() instanceof SlimeMeta slime) slime.setSize(Math.max(1, kind.size));
        if (source.getEntityMeta() instanceof MagmaCubeMeta cube) cube.setSize(Math.max(1, kind.size));
        source.getAttribute(Attribute.MAX_HEALTH).setBaseValue(Math.max(1, kind.health));
        source.setHealth((float) Math.max(1, kind.health));
        source.getAttribute(Attribute.KNOCKBACK_RESISTANCE).setBaseValue(1);
        source.getAttribute(Attribute.MOVEMENT_SPEED).setBaseValue(0);
        source.setCustomName(Component.text(kind.name, NamedTextColor.LIGHT_PURPLE));
        source.setCustomNameVisible(true);
        source.setTag(SOURCE, spec.name());
        source.setTag(Tag.String("holyngots:dungeon_source_kind"), spec.kind());
        source.setInstance(run.instance, new Pos(at.x() + 0.5, at.y(), at.z() + 0.5));
        run.spawned.add(source);
    }

    private static void openChest(Player player, DungeonRun run, Vec at, MarkerSpec.Chest chest) {
        if (!run.looted.computeIfAbsent(at, v -> java.util.concurrent.ConcurrentHashMap.newKeySet()).add(player.getUuid())) {
            player.sendActionBar(Component.text("Tu as déjà fouillé ce coffre", NamedTextColor.GRAY));
            return;
        }
        run.instance.playSound(CHEST_OPEN, at.x() + 0.5, at.y() + 0.5, at.z() + 0.5);
        int tier = Math.max(0, DungeonTuning.get().markers.chestTier - 1);
        LootRoller.Drop drop = LootRoller.roll(chest.category(), chest.table(), tier);
        if (drop == null) {
            LOG.warn("Dungeon chest: loot table {} > {} not found", chest.category(), chest.table());
            player.sendMessage(Component.text("Ce coffre n'a pas de table de butin (" + chest.category() + " > " + chest.table() + ").", NamedTextColor.RED));
            return;
        }
        if (drop.isEmpty()) {
            player.sendActionBar(Component.text("Le coffre est vide…", NamedTextColor.GRAY));
            return;
        }
        LootRoulette.play(player, Component.text("Coffre — " + run.dungeonName), drop, () -> LootDelivery.give(player, drop));
    }

    /** A free spot (floor below, two blocks of air) within {@code radius} of the sign, else the sign itself. */
    private static Pos spot(Instance instance, Vec at, double radius) {
        ThreadLocalRandom r = ThreadLocalRandom.current();
        for (int i = 0; i < 12 && radius > 0; i++) {
            double a = r.nextDouble(Math.PI * 2), d = Math.sqrt(r.nextDouble()) * radius;
            int x = (int) Math.floor(at.x() + 0.5 + Math.cos(a) * d), z = (int) Math.floor(at.z() + 0.5 + Math.sin(a) * d);
            int y = at.blockY();
            if (open(instance.getBlock(x, y, z)) && open(instance.getBlock(x, y + 1, z)) && instance.getBlock(x, y - 1, z).solid()) {
                return new Pos(x + 0.5, y, z + 0.5);
            }
        }
        return new Pos(at.x() + 0.5, at.y(), at.z() + 0.5);
    }

    private static boolean open(Block b) {
        return !b.solid() && !b.liquid();
    }

    static boolean inside(Box b, Pos p) {
        return p.x() >= b.minX() && p.x() < b.maxX() + 1 && p.y() >= b.minY() && p.y() < b.maxY() + 1
                && p.z() >= b.minZ() && p.z() < b.maxZ() + 1;
    }

    /** Removes every mob and source the run spawned (the run is closing). */
    static void clear(DungeonRun run) {
        for (LivingEntity e : run.spawned) {
            GameContext.get().mobSpawnService().remove(e.getUuid());
            if (!e.isRemoved()) e.remove();
        }
        run.spawned.clear();
    }

    /** Problems of a room's markers, for reports: unknown mob / table / source, sources named but missing. */
    static List<String> problems(RoomTemplate t) {
        List<String> out = new ArrayList<>();
        List<String> sources = t.markers().stream().filter(m -> m.spec() instanceof MarkerSpec.Source)
                .map(m -> ((MarkerSpec.Source) m.spec()).name()).toList();
        for (RoomTemplate.Marker m : t.markers()) {
            String where = t.name() + " (" + (int) m.pos().x() + " " + (int) m.pos().y() + " " + (int) m.pos().z() + ")";
            String problem = MarkerSpec.problem(m.spec());
            if (problem != null) out.add(where + " : " + problem);
            for (String w : m.warnings()) out.add(where + " : " + w);
            if (m.spec() instanceof MarkerSpec.Mob mob && mob.source() != null && !sources.contains(mob.source())) {
                out.add(where + " : la source « " + mob.source() + " » n'est pas dans cette salle");
            }
        }
        return out;
    }
}
