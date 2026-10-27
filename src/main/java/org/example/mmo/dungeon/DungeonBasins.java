package org.example.mmo.dungeon;

import net.kyori.adventure.key.Key;
import net.kyori.adventure.sound.Sound;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import net.minestom.server.MinecraftServer;
import net.minestom.server.color.Color;
import net.minestom.server.coordinate.Point;
import net.minestom.server.coordinate.Pos;
import net.minestom.server.coordinate.Vec;
import net.minestom.server.entity.Player;
import net.minestom.server.entity.PlayerHand;
import net.minestom.server.event.Event;
import net.minestom.server.event.EventNode;
import net.minestom.server.event.player.PlayerBlockInteractEvent;
import net.minestom.server.event.player.PlayerUseItemEvent;
import net.minestom.server.instance.Instance;
import net.minestom.server.instance.block.Block;
import net.minestom.server.item.ItemStack;
import net.minestom.server.network.packet.server.play.ParticlePacket;
import net.minestom.server.particle.Particle;
import net.minestom.server.registry.RegistryKey;
import net.minestom.server.world.biome.Biome;
import net.minestom.server.world.biome.BiomeEffects;
import org.example.mmo.alchemy.AlchemyTuning;
import org.example.mmo.alchemy.Vials;
import org.example.mmo.dungeon.DungeonTuning.BasinKind;
import org.example.mmo.dungeon.DungeonTuning.Box;
import org.example.mmo.group.GroupTuning;
import org.example.mmo.item.GameItem;
import org.example.mmo.item.ItemUtils;
import org.example.mmo.player.death.PlayerDeathService;
import org.example.mmo.world.BlockInteractionHintService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Basins of a run (design {@code fioles-et-ichon.md} §2–3): the liquid of a Cuve (or the liquid next to a
 * {@code [bassin]} sign) holds a stock of doses shared by the whole run. A player right-clicking it with a vial
 * fills the vial; the liquid drops a step at each threshold crossed and gives way to a crust when dry. While its
 * source lives the basin fills up slowly and harvesting may wake a monster; the source bursting pours a last gush.
 */
final class DungeonBasins {

    private static final Logger LOG = LoggerFactory.getLogger(DungeonBasins.class);
    private static final double REACH = 4.5;
    private static final long HARVEST_GAP_MS = 250;
    private static final Sound FILL = Sound.sound(Key.key("item.bottle.fill"), Sound.Source.PLAYER, 1f, 0.8f);
    private static final Sound SQUISH = Sound.sound(Key.key("entity.slime.squish"), Sound.Source.BLOCK, 0.7f, 0.7f);
    private static final Sound DRAIN = Sound.sound(Key.key("block.honey_block.slide"), Sound.Source.BLOCK, 1f, 0.6f);
    private static final Sound GUSH = Sound.sound(Key.key("block.slime_block.place"), Sound.Source.BLOCK, 1.4f, 0.5f);

    /** One biome per liquid (water tinted with its colour), registered at boot: clients learn the registry on login. */
    private static final Map<String, RegistryKey<Biome>> BIOMES = new ConcurrentHashMap<>();
    private static final Map<UUID, Long> LAST_HARVEST = new ConcurrentHashMap<>();

    /** A basin of a run: its cells (in the order they dry up), its stock, the source feeding it. */
    static final class Basin {
        final DungeonRun.RunRoom room;
        final String liquid;
        final String source;
        final List<Vec> cells;
        final Set<Vec> cellSet;
        final boolean[] wet;
        final int capacity;
        volatile int doses;
        long nextRechargeAt;

        Basin(DungeonRun.RunRoom room, String liquid, String source, List<Vec> cells, int capacity, int doses) {
            this.room = room;
            this.liquid = liquid;
            this.source = source;
            this.cells = List.copyOf(cells);
            this.cellSet = new HashSet<>(cells);
            this.wet = new boolean[cells.size()];
            java.util.Arrays.fill(wet, true);
            this.capacity = capacity;
            this.doses = doses;
        }

        boolean wetAt(Vec v) {
            int i = cells.indexOf(v);
            return i >= 0 && wet[i];
        }
    }

    private DungeonBasins() {}

    static void init(EventNode<Event> gameNode) {
        AlchemyTuning.get().liquids.forEach((id, liquid) -> {
            try {
                Biome biome = Biome.builder().effects(BiomeEffects.builder().waterColor(new Color(liquid.rgb())).build()).build();
                BIOMES.put(id, MinecraftServer.getBiomeRegistry().register(Key.key("holyngots", "bassin_" + keyPart(id)), biome));
            } catch (RuntimeException e) {
                LOG.warn("Basin biome for liquid '{}' not registered: {}", id, e.getMessage());
            }
        });
        gameNode.addListener(PlayerUseItemEvent.class, e -> {
            if (harvest(e.getPlayer(), e.getHand())) e.setCancelled(true);
        });
        gameNode.addListener(PlayerBlockInteractEvent.class, e -> {
            if (harvest(e.getPlayer(), e.getHand())) {
                e.setCancelled(true);
                e.setBlockingItemUse(true);
            }
        });
        BlockInteractionHintService.addResolver(DungeonBasins::hint);
    }

    /** The tinted biome of a liquid, or null (unknown at boot). */
    static RegistryKey<Biome> biome(String liquid) {
        return liquid == null ? null : BIOMES.get(liquid);
    }

    /** The liquid a room is tinted with: its first {@code [bassin]} sign, else a Cuve's default liquid. */
    static String roomLiquid(DungeonTuning.RoomType type, List<DungeonRun.PlacedMarker> markers) {
        for (DungeonRun.PlacedMarker m : markers) if (m.spec() instanceof MarkerSpec.Basin b) return b.liquid();
        String cuve = DungeonTuning.get().cuveLiquid;
        return type == DungeonTuning.RoomType.CUVE && cuve != null && !cuve.isBlank() ? cuve.trim() : null;
    }

    /** The room wakes up: its basins are measured and filled for the players standing in the run. */
    static void activate(DungeonRun run, DungeonRun.RunRoom room, int players) {
        double factor = GroupTuning.Difficulty.at(GroupTuning.get().difficulty.basinCapacity, players);
        String roomSource = room.markers.stream().filter(m -> m.spec() instanceof MarkerSpec.Source)
                .map(m -> ((MarkerSpec.Source) m.spec()).name()).findFirst().orElse(null);
        boolean signed = false;
        for (DungeonRun.PlacedMarker m : room.markers) {
            if (!(m.spec() instanceof MarkerSpec.Basin b)) continue;
            signed = true;
            BasinKind kind = DungeonTuning.get().basin(b.liquid());
            if (kind == null) continue;
            List<Vec> cells = connected(run.instance, room.box, m.pos(), kind.radius);
            add(run, room, b.liquid(), b.source() != null ? b.source() : roomSource, cells, kind, factor, m.pos());
        }
        if (signed) return;
        String liquid = roomLiquid(room.type, room.markers);
        BasinKind kind = DungeonTuning.get().basin(liquid);
        if (liquid == null || kind == null) return;
        add(run, room, liquid, roomSource, allLiquid(run.instance, room.box), kind, factor, null);
    }

    private static void add(DungeonRun run, DungeonRun.RunRoom room, String liquid, String source, List<Vec> cells,
                            BasinKind kind, double factor, Vec sign) {
        if (cells.isEmpty()) {
            LOG.warn("Dungeon '{}', room '{}': basin of '{}' without any liquid{}", run.dungeonId, room.name, liquid,
                    sign == null ? "" : " next to its sign " + sign);
            return;
        }
        order(cells);
        int capacity = Math.max(1, (int) Math.round(kind.capacity * factor));
        // A basin with a source starts partly filled, the source tops it up; without one it is a fixed stock.
        int doses = source == null ? capacity : (int) Math.round(capacity * Math.max(0, Math.min(100, kind.startFillPercent)) / 100.0);
        Basin basin = new Basin(room, liquid, source, cells, capacity, doses);
        basin.nextRechargeAt = System.currentTimeMillis() + Math.max(1, kind.rechargeSeconds) * 1000L;
        run.basins.add(basin);
        show(run, basin, false);
    }

    /** Every 10 ticks: basins fed by a living source gain a dose now and then. */
    static void tick(DungeonRun run, long now) {
        if (run.victoryAtMs >= 0) return;   // a won dungeon starves
        for (Basin b : run.basins) {
            BasinKind kind = DungeonTuning.get().basin(b.liquid);
            if (kind == null || kind.rechargeSeconds <= 0 || !fed(run, b)) continue;
            if (b.doses >= b.capacity) {
                b.nextRechargeAt = now + kind.rechargeSeconds * 1000L;
                continue;
            }
            if (now < b.nextRechargeAt) continue;
            b.doses++;
            b.nextRechargeAt = now + kind.rechargeSeconds * 1000L;
            show(run, b, true);
        }
    }

    /** The source {@code name} burst: the basins it fed get its last gush. */
    static void sourceDestroyed(DungeonRun run, String name) {
        for (Basin b : run.basins) {
            if (!name.equals(b.source)) continue;
            BasinKind kind = DungeonTuning.get().basin(b.liquid);
            int gush = kind == null ? 0 : Math.max(0, kind.burstDoses);
            if (gush == 0) continue;
            b.doses = Math.min(b.capacity, b.doses + gush);
            show(run, b, true);
            Vec c = b.cells.getLast();
            run.instance.playSound(GUSH, c.x() + 0.5, c.y() + 0.5, c.z() + 0.5);
            splash(run.instance, b, 40);
        }
    }

    private static boolean fed(DungeonRun run, Basin b) {
        return b.source != null && !run.destroyedSources.contains(b.source);
    }

    // ── Harvest ──────────────────────────────────────────────────────────────

    /** @return true when the click was a harvest attempt (the event is then cancelled) */
    private static boolean harvest(Player player, PlayerHand hand) {
        DungeonRun run = DungeonService.runAt(player.getInstance());
        if (run == null || run.basins.isEmpty() || PlayerDeathService.isDying(player)) return false;
        ItemStack stack = player.getItemInHand(hand);
        GameItem item = ItemUtils.resolve(stack);
        if (!Vials.isVial(item)) return false;
        Vec target = target(player);
        Basin basin = target == null ? null : basinAt(run, target);
        if (basin == null) return false;
        long now = System.currentTimeMillis();
        Long last = LAST_HARVEST.put(player.getUuid(), now);
        if (last != null && now - last < HARVEST_GAP_MS) return true;   // the same click, sent twice by the client
        AlchemyTuning.Liquid liquid = AlchemyTuning.get().liquid(basin.liquid);
        if (!basin.wetAt(target) || basin.doses <= 0) {
            player.sendActionBar(Component.text("Le bassin est à sec", NamedTextColor.GRAY));
            return true;
        }
        String held = Vials.liquid(stack);
        int current = Vials.doses(stack), capacity = Vials.capacity(item);
        if (held != null && !held.equals(basin.liquid)) {
            AlchemyTuning.Liquid other = AlchemyTuning.get().liquid(held);
            player.sendActionBar(Component.text("Cette fiole contient déjà : " + (other == null ? held : other.name) + " — on ne mélange pas", NamedTextColor.GRAY));
            return true;
        }
        if (current >= capacity) {
            player.sendActionBar(Component.text("Cette fiole est pleine", NamedTextColor.GRAY));
            return true;
        }
        int take = Math.min(capacity - current, basin.doses);
        ItemStack filled = Vials.render(item, basin.liquid, current + take, 1);
        if (stack.amount() > 1) {
            player.setItemInHand(hand, stack.withAmount(stack.amount() - 1));
            if (!player.getInventory().addItemStack(filled)) {
                player.setItemInHand(hand, stack);
                player.sendActionBar(Component.text("Inventaire plein : pas de place pour la fiole remplie", NamedTextColor.RED));
                return true;
            }
        } else {
            player.setItemInHand(hand, filled);
        }
        basin.doses -= take;
        show(run, basin, true);
        player.playSound(FILL, target.x() + 0.5, target.y() + 0.5, target.z() + 0.5);
        run.instance.playSound(SQUISH, target.x() + 0.5, target.y() + 0.5, target.z() + 0.5);
        int rgb = liquid == null ? 0x808080 : liquid.rgb();
        run.instance.sendGroupedPacket(new ParticlePacket(Particle.DUST.withProperties(new Color(rgb), 1.1f),
                target.x() + 0.5, target.y() + 1, target.z() + 0.5, 0.3f, 0.15f, 0.3f, 0f, 14));
        run.instance.sendGroupedPacket(new ParticlePacket(Particle.ITEM_SLIME, target.x() + 0.5, target.y() + 1, target.z() + 0.5,
                0.3f, 0.1f, 0.3f, 0.05f, 8));
        TextColor colour = TextColor.color(rgb);
        player.sendActionBar(Component.text("+" + take + " dose" + (take > 1 ? "s" : "") + " " + (liquid == null ? basin.liquid : liquid.suffix), colour)
                .append(Component.text("  ·  bassin : " + basin.doses + "/" + basin.capacity, NamedTextColor.GRAY)));
        disturb(run, basin, target, take);
        return true;
    }

    /** Harvesting a fed basin may wake a monster out of the liquid (one at most per harvest). */
    private static void disturb(DungeonRun run, Basin basin, Vec at, int doses) {
        BasinKind kind = DungeonTuning.get().basin(basin.liquid);
        if (kind == null || kind.disturbChance <= 0 || kind.disturbMob == null || !fed(run, basin) || run.victoryAtMs >= 0) return;
        ThreadLocalRandom r = ThreadLocalRandom.current();
        boolean wakes = false;
        for (int i = 0; i < doses && !wakes; i++) wakes = r.nextDouble(100) < kind.disturbChance;
        if (!wakes) return;
        if (DungeonMarkers.spawnFromBasin(run, kind.disturbMob.trim(), new Vec(at.x(), at.y() + 1, at.z())) == null) return;
        run.instance.sendGroupedPacket(new ParticlePacket(Particle.SPLASH, at.x() + 0.5, at.y() + 1, at.z() + 0.5, 0.4f, 0.2f, 0.4f, 0.1f, 30));
        for (Player p : run.instance.getPlayers()) {
            if (DungeonMarkers.inside(basin.room.box, p.getPosition())) p.sendActionBar(Component.text("Le bassin s'agite !", NamedTextColor.RED));
        }
    }

    private static Component hint(Player player, Instance instance, Point pos) {
        DungeonRun run = DungeonService.runAt(instance);
        if (run == null || run.basins.isEmpty()) return null;
        Vec at = new Vec(pos.blockX(), pos.blockY(), pos.blockZ());
        Basin basin = basinAt(run, at);
        if (basin == null) return null;
        AlchemyTuning.Liquid liquid = AlchemyTuning.get().liquid(basin.liquid);
        String name = liquid == null ? basin.liquid : liquid.name;
        if (basin.doses <= 0 || !basin.wetAt(at)) return Component.text("Bassin " + nameOf(liquid, basin.liquid) + " à sec", NamedTextColor.GRAY);
        if (!Vials.isVial(player.getItemInMainHand())) {
            return Component.text("Bassin " + nameOf(liquid, basin.liquid) + " · " + basin.doses + " doses — il te faut une fiole", NamedTextColor.GRAY);
        }
        return BlockInteractionHintService.hint("Récolter : " + name + " (" + basin.doses + " doses)", "Clic droit");
    }

    private static String nameOf(AlchemyTuning.Liquid liquid, String id) {
        return liquid == null || liquid.suffix == null ? "de " + id : liquid.suffix;
    }

    private static Basin basinAt(DungeonRun run, Vec cell) {
        for (Basin b : run.basins) if (b.cellSet.contains(cell)) return b;
        return null;
    }

    /** The first block that is not air along the player's look, within reach (liquids count). */
    private static Vec target(Player player) {
        Pos eye = player.getPosition().add(0, player.getEyeHeight(), 0);
        Vec dir = player.getPosition().direction();
        Instance instance = player.getInstance();
        for (double t = 0.1; t <= REACH; t += 0.1) {
            int x = (int) Math.floor(eye.x() + dir.x() * t), y = (int) Math.floor(eye.y() + dir.y() * t), z = (int) Math.floor(eye.z() + dir.z() * t);
            if (!instance.getBlock(x, y, z).air()) return new Vec(x, y, z);
        }
        return null;
    }

    // ── The liquid on screen ─────────────────────────────────────────────────

    /** Lays the basin's cells out for its stock: one step down at each threshold crossed, a crust when dry. */
    private static void show(DungeonRun run, Basin b, boolean cue) {
        BasinKind kind = DungeonTuning.get().basin(b.liquid);
        int steps = kind == null ? 3 : Math.max(1, kind.steps);
        int n = b.cells.size();
        int visible;
        if (b.doses <= 0) visible = 0;
        else {
            int level = (int) Math.ceil((double) b.doses / b.capacity * steps);
            visible = (int) Math.ceil((double) n * Math.min(steps, level) / steps);
        }
        Block crust = crust(kind);
        boolean changed = false;
        for (int i = 0; i < n; i++) {
            boolean wet = i >= n - visible;
            if (b.wet[i] == wet) continue;
            b.wet[i] = wet;
            changed = true;
            Vec v = b.cells.get(i);
            Block dry = b.cellSet.contains(v.sub(0, 1, 0)) ? Block.AIR : crust;
            run.instance.setBlock(v, wet ? Block.WATER : dry);
        }
        if (changed && cue) {
            Vec c = b.cells.get(Math.max(0, n - Math.max(1, visible)));
            run.instance.playSound(DRAIN, c.x() + 0.5, c.y() + 0.5, c.z() + 0.5);
        }
    }

    private static Block crust(BasinKind kind) {
        Block b = kind == null || kind.crust == null ? null : Block.fromKey(kind.crust.trim());
        return b == null ? Block.MUD : b;
    }

    private static void splash(Instance instance, Basin b, int count) {
        ThreadLocalRandom r = ThreadLocalRandom.current();
        for (int i = 0; i < 6; i++) {
            Vec v = b.cells.get(r.nextInt(b.cells.size()));
            instance.sendGroupedPacket(new ParticlePacket(Particle.ITEM_SLIME, v.x() + 0.5, v.y() + 1, v.z() + 0.5, 0.5f, 0.3f, 0.5f, 0.2f, count / 6));
        }
    }

    // ── Measuring the liquid ─────────────────────────────────────────────────

    private static List<Vec> allLiquid(Instance instance, Box box) {
        List<Vec> out = new ArrayList<>();
        for (int y = box.minY(); y <= box.maxY(); y++) {
            for (int z = box.minZ(); z <= box.maxZ(); z++) {
                for (int x = box.minX(); x <= box.maxX(); x++) {
                    if (instance.isChunkLoaded(x >> 4, z >> 4) && isLiquid(instance.getBlock(x, y, z))) out.add(new Vec(x, y, z));
                }
            }
        }
        return out;
    }

    /** The liquid connected to the sign (seeds within 2 blocks of it), up to {@code radius} away, inside the room. */
    private static List<Vec> connected(Instance instance, Box box, Vec sign, double radius) {
        Set<Vec> seen = new HashSet<>();
        ArrayDeque<Vec> queue = new ArrayDeque<>();
        for (int dy = -2; dy <= 2; dy++) {
            for (int dz = -2; dz <= 2; dz++) {
                for (int dx = -2; dx <= 2; dx++) {
                    Vec v = new Vec(sign.blockX() + dx, sign.blockY() + dy, sign.blockZ() + dz);
                    if (liquidAt(instance, box, v) && seen.add(v)) queue.add(v);
                }
            }
        }
        double r2 = radius * radius;
        List<Vec> out = new ArrayList<>();
        while (!queue.isEmpty()) {
            Vec v = queue.poll();
            out.add(v);
            for (Vec d : List.of(new Vec(1, 0, 0), new Vec(-1, 0, 0), new Vec(0, 1, 0), new Vec(0, -1, 0), new Vec(0, 0, 1), new Vec(0, 0, -1))) {
                Vec w = v.add(d);
                if (w.distanceSquared(sign) > r2 || seen.contains(w) || !liquidAt(instance, box, w)) continue;
                seen.add(w);
                queue.add(w);
            }
        }
        return out;
    }

    private static boolean liquidAt(Instance instance, Box box, Vec v) {
        if (v.blockX() < box.minX() || v.blockX() > box.maxX() || v.blockY() < box.minY() || v.blockY() > box.maxY()
                || v.blockZ() < box.minZ() || v.blockZ() > box.maxZ()) return false;
        return instance.isChunkLoaded(v.blockX() >> 4, v.blockZ() >> 4) && isLiquid(instance.getBlock(v));
    }

    private static boolean isLiquid(Block b) {
        return b.compare(Block.WATER);
    }

    /** Drying order: top layer first, and within a layer from the rim inwards (the centre stays wet the longest). */
    private static void order(List<Vec> cells) {
        double cx = cells.stream().mapToDouble(Vec::x).average().orElse(0);
        double cz = cells.stream().mapToDouble(Vec::z).average().orElse(0);
        cells.sort(Comparator.<Vec>comparingDouble(v -> -v.y())
                .thenComparingDouble(v -> -((v.x() - cx) * (v.x() - cx) + (v.z() - cz) * (v.z() - cz)))
                .thenComparingDouble(Vec::x).thenComparingDouble(Vec::z));
    }

    private static String keyPart(String id) {
        return id.toLowerCase(java.util.Locale.ROOT).replaceAll("[^a-z0-9_.-]", "_");
    }
}
