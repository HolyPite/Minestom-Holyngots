package org.example.mmo.dungeon;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.title.Title;
import net.minestom.server.MinecraftServer;
import net.minestom.server.command.CommandSender;
import net.minestom.server.coordinate.Pos;
import net.minestom.server.coordinate.Vec;
import net.minestom.server.entity.GameMode;
import net.minestom.server.entity.Player;
import net.minestom.server.event.Event;
import net.minestom.server.event.EventNode;
import net.minestom.server.event.player.PlayerBlockBreakEvent;
import net.minestom.server.event.player.PlayerDisconnectEvent;
import net.minestom.server.instance.ChunkLoader;
import net.minestom.server.instance.Instance;
import net.minestom.server.instance.InstanceContainer;
import net.minestom.server.instance.LightingChunk;
import net.minestom.server.instance.block.Block;
import net.minestom.server.timer.TaskSchedule;
import org.example.bootstrap.GameContext;
import org.example.bootstrap.InstanceRegistry;
import org.example.bootstrap.ReadOnlyAnvil;
import org.example.mmo.admin.AdminRegistry;
import org.example.mmo.dungeon.DungeonTuning.DungeonSize;
import org.example.mmo.dungeon.DungeonTuning.Dungeon;
import org.example.mmo.dungeon.DungeonTuning.Room;
import org.example.mmo.dungeon.DungeonTuning.RoomType;
import org.example.mmo.group.Group;
import org.example.mmo.group.GroupService;
import org.example.mmo.player.death.PlayerDeathService;
import org.example.mmo.player.teleport.TeleportUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Dungeon runs (design {@code docs/design/donjon.md}). Each dungeon has a hand-built world
 * {@code worlds/<world>}, loaded read-only on first use as a build instance ({@code /donjon construire}).
 * {@code /donjon entrer} lays out a run with {@link DungeonGenerator} over every declared room (or uses a
 * generated test room when no Gueule is declared) and pastes it into a fresh run instance. Death respawns at the Gueule; when the whole group is
 * down at once the run fails ({@code groupWipe}). Empty runs are closed after {@code closeEmptySeconds}.
 */
public final class DungeonService {

    private static final Logger LOG = LoggerFactory.getLogger(DungeonService.class);

    private record ReturnPoint(Instance instance, Pos position, GameMode gameMode) {}

    private static InstanceRegistry registry;
    private static final Map<String, InstanceContainer> builds = new ConcurrentHashMap<>();
    private static final Map<Instance, DungeonRun> runs = new ConcurrentHashMap<>();
    private static final Map<UUID, ReturnPoint> returns = new ConcurrentHashMap<>();
    private static final Set<UUID> loading = ConcurrentHashMap.newKeySet();

    private DungeonService() {}

    public static void init(EventNode<Event> gameNode, InstanceRegistry instances) {
        registry = instances;
        // Items may be thrown (to drop junk, to hand gear to a mate); what is left on the floor is gone when the run closes.
        // The rock is the dungeon's: only creative may break it.
        gameNode.addListener(PlayerBlockBreakEvent.class, e -> {
            if (!runs.containsKey(e.getInstance()) || e.getPlayer().getGameMode() == GameMode.CREATIVE) return;
            e.setCancelled(true);
        });
        PlayerDeathService.addDeathListener(DungeonService::onDeath);
        PlayerDeathService.addRespawnOverride(p -> {
            DungeonRun run = runs.get(p.getInstance());
            if (run == null) return null;
            if (!run.failed) return new PlayerDeathService.RespawnTarget(run.instance, run.arrival);
            ReturnPoint back = returns.remove(p.getUuid());
            if (back != null && back.instance().isRegistered()) return new PlayerDeathService.RespawnTarget(back.instance(), back.position());
            TeleportUtils.Target t = TeleportUtils.lastPositionInInstanceGroup(p, registry.gameInstances());
            return new PlayerDeathService.RespawnTarget(t.instance(), t.pos());
        });
        MinecraftServer.getGlobalEventHandler().addListener(PlayerDisconnectEvent.class, e -> {
            returns.remove(e.getPlayer().getUuid());
            loading.remove(e.getPlayer().getUuid());
        });
        MinecraftServer.getSchedulerManager().buildTask(DungeonService::tick).repeat(TaskSchedule.tick(10)).schedule();
        RoomTool.init();
        RoomVisualizer.init();
        DungeonMarkers.init(gameNode);
        DungeonChests.init(gameNode);
        DungeonTraps.init(gameNode);
        DungeonBasins.init(gameNode);
        DisplayedSource.init();
        DungeonStomach.init();
        DungeonCorpses.init(gameNode);
        GroupService.addAction(p -> {
            DungeonRun run = groupRun(p);
            return run == null ? List.of() : List.of(new GroupService.Action(
                    Component.text("Rejoindre le groupe dans " + run.dungeonName, NamedTextColor.LIGHT_PURPLE),
                    Component.text("Ton groupe y est en ce moment."), DungeonService::joinGroupRun));
        });
        GroupService.addWhereLabel(p -> {
            DungeonRun run = runs.get(p.getInstance());
            if (run != null) return "dans " + run.dungeonName;
            return builds.containsValue(p.getInstance()) ? "en construction" : null;
        });
    }

    static java.util.Collection<DungeonRun> runs() {
        return runs.values();
    }

    /** The run whose instance this is, or null. */
    static DungeonRun runAt(Instance instance) {
        return instance == null ? null : runs.get(instance);
    }

    /** Id of the dungeon whose build world this is, or null. */
    static String dungeonAt(Instance instance) {
        if (instance == null) return null;
        for (var e : builds.entrySet()) if (e.getValue() == instance) return e.getKey();
        return null;
    }

    /* ------------------------------------------------------------------ */
    /* commands                                                           */
    /* ------------------------------------------------------------------ */

    /**
     * Opens a run. In a group with other members online, only the leader may, and only once everyone has
     * answered the appeal (design groupe §5); then the whole group enters together.
     */
    public static void enter(Player player, String id, DungeonSize size, Long seed) {
        Dungeon def = DungeonTuning.get().dungeon(id);
        if (def == null) {
            player.sendMessage(Component.text("Donjon inconnu : " + id + ". Donjons : " + ids(), NamedTextColor.RED));
            return;
        }
        if (runs.containsKey(player.getInstance())) {
            player.sendActionBar(Component.text("Tu es déjà dans un donjon (/donjon quitter)", NamedTextColor.GRAY));
            return;
        }
        String key = id.trim().toLowerCase();
        DungeonSize chosen = size != null ? size : def.defaultSize != null ? def.defaultSize : DungeonSize.MOYEN;
        Group group = GroupService.groupOf(player);
        List<Player> mates = GroupService.mates(player);
        if (group == null || mates.isEmpty()) {
            open(List.of(player), key, def, chosen, seed, group == null ? -1 : group.id());
            return;
        }
        if (!group.isLeader(player)) {
            player.sendActionBar(Component.text("Seul le chef du groupe lance un donjon", NamedTextColor.RED));
            return;
        }
        for (Player mate : mates) {
            if (runs.containsKey(mate.getInstance())) {
                player.sendActionBar(Component.text(mate.getUsername() + " est déjà dans un donjon", NamedTextColor.RED));
                return;
            }
        }
        GroupService.readyCheck(player, "partir pour " + def.name + " (" + chosen.name().toLowerCase() + ")",
                team -> open(team, key, def, chosen, seed, group.id()));
    }

    /** Lays out a run and sends {@code team} in (the first one is the leader: feedback, admin report). */
    private static void open(List<Player> team, String key, Dungeon def, DungeonSize chosen, Long seed, int groupId) {
        Player leader = team.getFirst();
        if (!leader.isOnline() || runs.containsKey(leader.getInstance())) return;
        if (!loading.add(leader.getUuid())) return;
        Title title = Title.title(Component.text("Le donjon s'ouvre…", NamedTextColor.DARK_PURPLE).decorate(TextDecoration.ITALIC),
                Component.text(def.name, NamedTextColor.GRAY), Title.Times.times(Duration.ofMillis(200), Duration.ofSeconds(3), Duration.ofMillis(400)));
        team.forEach(p -> p.showTitle(title));
        long runSeed = seed != null ? seed : ThreadLocalRandom.current().nextLong();
        plan(leader, key, def, chosen, runSeed).thenAccept(plan -> MinecraftServer.getSchedulerManager().scheduleNextTick(() -> {
            loading.remove(leader.getUuid());
            List<Player> going = team.stream().filter(p -> p.isOnline() && !runs.containsKey(p.getInstance())
                    && !PlayerDeathService.isDying(p)).toList();
            if (going.isEmpty()) return;
            DungeonRun run = new DungeonRun(key, def.name, chosen, plan.placements(), plan.fills(), runSeed, plan.rooms());
            run.groupId = groupId;
            runs.put(run.instance, run);
            registry.registerGameplayInstance(run.instance);
            LOG.info("Dungeon run '{}' opened for {}: {} rooms, size {}, seed {}", key,
                    String.join(", ", going.stream().map(Player::getUsername).toList()), plan.placements().size(), chosen, runSeed);
            for (Player p : going) {
                send(p, run);
                if (AdminRegistry.isAdmin(p)) plan.report().forEach(p::sendMessage);
                p.sendMessage(Component.text("Tu entres dans " + def.name + ". ", NamedTextColor.DARK_PURPLE)
                        .append(Component.text("/donjon quitter pour ressortir.", NamedTextColor.GRAY)));
            }
        })).exceptionally(err -> {
            loading.remove(leader.getUuid());
            LOG.error("Dungeon '{}': could not open a run", key, err);
            team.forEach(p -> p.sendMessage(Component.text("Le donjon n'a pas pu s'ouvrir (voir la console).", NamedTextColor.RED)));
            return null;
        });
    }

    /** The run of the player's group they could join (not finished, not where they already are), or null. */
    private static DungeonRun groupRun(Player player) {
        Group g = GroupService.groupOf(player);
        if (g == null || runs.containsKey(player.getInstance())) return null;
        for (DungeonRun run : runs.values()) {
            if (run.groupId == g.id() && !run.failed && run.victoryAtMs < 0) return run;
        }
        return null;
    }

    private static void joinGroupRun(Player player) {
        DungeonRun run = groupRun(player);
        if (run == null) {
            player.sendActionBar(Component.text("Ton groupe n'a pas de donjon à rejoindre", NamedTextColor.GRAY));
            return;
        }
        if (PlayerDeathService.isDying(player)) return;
        send(player, run);
        player.sendMessage(Component.text("Tu rejoins ton groupe dans " + run.dungeonName + ".", NamedTextColor.DARK_PURPLE));
    }

    /** Admin testing: into another player's run, group or not. */
    public static void join(Player player, Player target) {
        DungeonRun run = target == null ? null : runs.get(target.getInstance());
        if (run == null) {
            player.sendActionBar(Component.text("Ce joueur n'est pas dans un donjon", NamedTextColor.GRAY));
            return;
        }
        if (player.getInstance() == run.instance) return;
        if (runs.containsKey(player.getInstance())) {
            player.sendActionBar(Component.text("Quitte d'abord ton donjon (/donjon quitter)", NamedTextColor.GRAY));
            return;
        }
        send(player, run);
        player.sendMessage(Component.text("Tu rejoins " + target.getUsername() + " dans " + run.dungeonName + ".", NamedTextColor.DARK_PURPLE));
    }

    public static void build(Player player, String id) {
        Dungeon def = DungeonTuning.get().dungeon(id);
        if (def == null) {
            player.sendMessage(Component.text("Donjon inconnu : " + id + ". Donjons : " + ids(), NamedTextColor.RED));
            return;
        }
        InstanceContainer world = buildWorld(id.trim().toLowerCase(), def);
        if (world == null) {
            player.sendMessage(Component.text("Monde de construction introuvable : " + ReadOnlyAnvil.folder(def.world)
                    + ". Copie ton monde solo dans ce dossier.", NamedTextColor.RED));
            return;
        }
        if (player.getInstance() == world) return;
        rememberReturn(player);
        Pos at = def.rooms == null ? null : def.rooms.stream().map(Room::inner).filter(b -> b != null).findFirst()
                .map(b -> new Pos(b.minX() + b.sizeX() / 2.0, b.maxY() + 3, b.minZ() + b.sizeZ() / 2.0)).orElse(null);
        player.setInstance(world, at != null ? at : new Pos(0.5, 80, 0.5)).thenRun(() -> {
            player.setGameMode(GameMode.CREATIVE);
            player.setFlying(true);
        });
        player.sendMessage(Component.text("Monde de construction de " + def.name + " (lecture seule : rien n'est enregistré ici). ",
                NamedTextColor.AQUA).append(Component.text("/donjon quitter pour revenir.", NamedTextColor.GRAY)));
    }

    public static void quit(Player player) {
        Instance current = player.getInstance();
        if (!isDungeonInstance(current)) {
            player.sendActionBar(Component.text("Tu n'es pas dans un donjon", NamedTextColor.GRAY));
            return;
        }
        ReturnPoint back = returns.remove(player.getUuid());
        GameMode mode = back != null ? back.gameMode() : GameMode.SURVIVAL;
        if (back != null && back.instance().isRegistered()) {
            player.setInstance(back.instance(), back.position()).thenRun(() -> player.setGameMode(mode));
        } else {
            TeleportUtils.Target t = TeleportUtils.lastPositionInInstanceGroup(player, registry.gameInstances());
            player.setInstance(t.instance(), t.pos()).thenRun(() -> player.setGameMode(mode));
        }
    }

    /** Forgets the cached build worlds nobody stands in, so the next use reads the files again. */
    public static void reload(CommandSender sender) {
        int dropped = 0, kept = 0;
        for (var entry : List.copyOf(builds.entrySet())) {
            InstanceContainer world = entry.getValue();
            if (!world.getPlayers().isEmpty()) {
                kept++;
                continue;
            }
            builds.remove(entry.getKey());
            RoomTool.forget(world);
            registry.unregisterRuntimeInstance(world);
            MinecraftServer.getInstanceManager().unregisterInstance(world);
            dropped++;
        }
        // Rooms of an occupied world are scanned again too: doors and signs may have moved.
        builds.values().forEach(RoomTool::forget);
        sender.sendMessage(Component.text(dropped + " monde(s) de construction relu(s) au prochain usage"
                + (kept > 0 ? ", " + kept + " gardé(s) car occupé(s) (sors-en puis recommence)" : "") + ".", NamedTextColor.GREEN));
    }

    public static void list(CommandSender sender) {
        sender.sendMessage(Component.text("Donjons : " + ids(), NamedTextColor.GOLD));
        if (runs.isEmpty()) {
            sender.sendMessage(Component.text("Aucun run en cours.", NamedTextColor.GRAY));
            return;
        }
        for (DungeonRun run : runs.values()) {
            List<String> names = run.instance.getPlayers().stream().map(Player::getUsername).toList();
            sender.sendMessage(Component.text("· " + run.dungeonName + " : " + (names.isEmpty() ? "vide" : String.join(", ", names))
                    + (run.failed ? " (échoué)" : ""), NamedTextColor.GRAY));
        }
    }

    public static Set<String> dungeonIds() {
        Map<String, Dungeon> all = DungeonTuning.get().dungeons;
        return all == null ? Set.of() : all.keySet();
    }

    /* ------------------------------------------------------------------ */
    /* runs                                                               */
    /* ------------------------------------------------------------------ */

    private record Plan(List<DungeonRun.Placement> placements, Map<Vec, Block> fills, List<DungeonRun.RunRoom> rooms,
                        List<Component> report) {}

    private record Templates(int version, CompletableFuture<List<RoomTemplate>> rooms) {}

    private static final Map<Instance, Templates> templates = new ConcurrentHashMap<>();

    /** Lays the run out: the generator over every declared room, or the test room when there is nothing to build from. */
    private static CompletableFuture<Plan> plan(Player feedback, String id, Dungeon def, DungeonSize size, long seed) {
        boolean hasGueule = def.rooms != null && def.rooms.stream().anyMatch(r -> r != null && r.type == RoomType.GUEULE && r.inner() != null);
        if (!hasGueule) {
            feedback.sendMessage(Component.text("Aucune GUEULE déclarée dans config/donjons/liste/ : salle d'essai générée.", NamedTextColor.YELLOW));
            return CompletableFuture.completedFuture(testPlan());
        }
        InstanceContainer world = buildWorld(id, def);
        if (world == null) {
            feedback.sendMessage(Component.text("Monde " + ReadOnlyAnvil.folder(def.world) + " introuvable : salle d'essai générée.", NamedTextColor.YELLOW));
            return CompletableFuture.completedFuture(testPlan());
        }
        return templates(world, def).thenApply(rooms -> {
            DungeonGenerator generator = new DungeonGenerator(rooms, def.wall());
            DungeonGenerator.Layout layout = generator.generate(def.size(size), seed, DungeonTuning.get().generationAttempts, def.loopChance / 100.0);
            List<Component> report = new ArrayList<>();
            if (layout == null) {
                LOG.warn("Dungeon '{}': generation failed (size {}, seed {}) - missing rooms or doors? Only the Gueule is used.", id, size, seed);
                report.add(Component.text("Génération impossible (graine " + seed + ", " + size + ") : il manque des salles ou des portes"
                        + " compatibles. Le run n'a que la Gueule.", NamedTextColor.RED));
                RoomTemplate gueule = rooms.stream().filter(t -> t.type() == RoomType.GUEULE).findFirst().orElseThrow();
                Map<Vec, Block> fills = new HashMap<>();
                DungeonRun.RunRoom only = runRoom(gueule, DungeonRun.ORIGIN, fills);
                return new Plan(List.of(new DungeonRun.Placement(gueule.snapshot(), DungeonRun.ORIGIN)), fills, List.of(only), report);
            }
            List<DungeonRun.Placement> placements = layout.rooms().stream()
                    .map(p -> new DungeonRun.Placement(p.template.snapshot(), p.at)).toList();
            long realRooms = layout.rooms().stream().filter(p -> p.role != DungeonGenerator.Role.WALL).count();
            report.add(Component.text("Graine " + seed + " · " + size + " · " + realRooms + " salles : chemin de " + layout.mainLength()
                    + ", " + layout.branches() + " branche(s), " + layout.loops() + " boucle(s), " + layout.walls() + " MUR, "
                    + layout.filled() + " porte(s) murée(s) en blocs" + (layout.attempt() > 0 ? " · essai " + (layout.attempt() + 1) : ""),
                    NamedTextColor.GRAY));
            report.add(Component.text("Chemin : " + String.join(" → ", layout.path().stream().map(p -> p.template.name()).toList()),
                    NamedTextColor.DARK_GRAY));
            if (!generator.has(RoomType.COEUR)) {
                report.add(Component.text("Aucun COEUR déclaré : le chemin finit sur une salle ordinaire.", NamedTextColor.YELLOW));
            }
            if (layout.filled() > 0 && !generator.has(RoomType.MUR)) {
                report.add(Component.text("Aucun MUR déclaré : les portes inutilisées sont bouchées en " + def.wallBlock + ".", NamedTextColor.YELLOW));
            }
            Map<Vec, Block> fills = new HashMap<>(layout.fills());
            Map<DungeonGenerator.Placed, DungeonRun.RunRoom> byPlaced = new java.util.LinkedHashMap<>();
            for (DungeonGenerator.Placed p : layout.rooms()) {
                if (p.role != DungeonGenerator.Role.WALL) byPlaced.put(p, runRoom(p.template, p.at, fills));
            }
            byPlaced.forEach((p, room) -> {
                room.parent = p.parent == null ? null : byPlaced.get(p.parent);
                room.entryDoor = p.entryDoor;
            });
            List<DungeonRun.RunRoom> runRooms = List.copyOf(byPlaced.values());
            DungeonStomach.markSmell(runRooms);
            markerReport(layout.rooms().stream().map(p -> p.template).distinct().toList(), runRooms, report);
            return new Plan(placements, fills, runRooms, report);
        });
    }

    private static Plan testPlan() {
        return new Plan(List.of(new DungeonRun.Placement(RoomSnapshot.testRoom(), DungeonRun.ORIGIN)), Map.of(), List.of(), List.of());
    }

    /** The room in run coordinates; its chests go into {@code fills} (a chest where the sign was, facing the same way). */
    private static DungeonRun.RunRoom runRoom(RoomTemplate t, Vec at, Map<Vec, Block> fills) {
        DungeonTuning.Box box = new DungeonTuning.Box(at.blockX(), at.blockY(), at.blockZ(),
                at.blockX() + t.sizeX() - 1, at.blockY() + t.sizeY() - 1, at.blockZ() + t.sizeZ() - 1);
        List<DungeonRun.PlacedMarker> markers = new ArrayList<>();
        for (RoomTemplate.Marker m : t.markers()) {
            if (m.spec() instanceof MarkerSpec.Invalid) continue;
            Vec pos = m.pos().add(at);
            markers.add(new DungeonRun.PlacedMarker(pos, m.spec()));
            if (m.spec() instanceof MarkerSpec.Chest) fills.put(pos, Block.CHEST.withProperty("facing", m.facing()));
            if (m.spec() instanceof MarkerSpec.Trap(MarkerSpec.TrapKind kind) && kind == MarkerSpec.TrapKind.BULBE) fills.put(pos, DungeonTraps.BULBE_BLOCK);
        }
        return new DungeonRun.RunRoom(t.name(), t.type(), box, List.copyOf(markers));
    }

    /** Counts the markers of the run by kind, then lists the problems of the rooms used (admins only). */
    private static void markerReport(List<RoomTemplate> used, List<DungeonRun.RunRoom> rooms, List<Component> report) {
        int mobs = 0, chests = 0, sources = 0, guardians = 0, traps = 0, anchors = 0, basins = 0, corpses = 0;
        for (DungeonRun.RunRoom r : rooms) {
            for (DungeonRun.PlacedMarker m : r.markers) {
                switch (m.spec()) {
                    case MarkerSpec.Mob x -> mobs++;
                    case MarkerSpec.Chest x -> chests++;
                    case MarkerSpec.Source x -> sources++;
                    case MarkerSpec.Guardian x -> guardians++;
                    case MarkerSpec.Trap x -> traps++;
                    case MarkerSpec.Anchor x -> anchors++;
                    case MarkerSpec.Basin x -> basins++;
                    case MarkerSpec.Corpse x -> corpses++;
                    default -> {}
                }
            }
        }
        report.add(Component.text("Panneaux : " + mobs + " apparition(s) de monstres, " + chests + " coffre(s), " + sources
                + " source(s), " + guardians + " gardien(s), " + traps + " piège(s), " + anchors + " ancre(s), " + basins + " bassin(s), " + corpses + " cadavre(s) possible(s).", NamedTextColor.GRAY));
        List<String> problems = new ArrayList<>();
        for (RoomTemplate t : used) problems.addAll(DungeonMarkers.problems(t));
        for (String p : problems.stream().distinct().limit(8).toList()) report.add(Component.text("  ⚠ " + p, NamedTextColor.YELLOW));
        if (problems.size() > 8) report.add(Component.text("  … et " + (problems.size() - 8) + " autre(s) : /donjon salle verifier", NamedTextColor.YELLOW));
    }

    /** Every declared room of the build world, read once and kept until a room changes or the world is reloaded. */
    private static CompletableFuture<List<RoomTemplate>> templates(InstanceContainer world, Dungeon def) {
        int version = RoomTool.version.get();
        Templates cached = templates.get(world);
        if (cached != null && cached.version() == version && !cached.rooms().isCompletedExceptionally()) return cached.rooms();
        List<CompletableFuture<RoomTemplate>> loads = def.rooms.stream().filter(r -> r != null && r.inner() != null)
                .map(r -> RoomTemplate.load(world, r, def.wall())).toList();
        CompletableFuture<List<RoomTemplate>> all = CompletableFuture.allOf(loads.toArray(CompletableFuture[]::new))
                .thenApply(v -> loads.stream().map(CompletableFuture::join).toList());
        templates.put(world, new Templates(version, all));
        return all;
    }

    private static InstanceContainer buildWorld(String id, Dungeon def) {
        InstanceContainer cached = builds.get(id);
        if (cached != null) return cached;
        ChunkLoader loader = def.world == null || def.world.isBlank() ? null : ReadOnlyAnvil.open(def.world.trim());
        if (loader == null) return null;
        InstanceContainer world = MinecraftServer.getInstanceManager().createInstanceContainer();
        world.setChunkSupplier(LightingChunk::new);
        world.setChunkLoader(loader);
        world.enableAutoChunkLoad(true);
        registry.registerBuildInstance(world);
        builds.put(id, world);
        LOG.info("Dungeon '{}': build world worlds/{} loaded (read-only)", id, def.world.trim());
        return world;
    }

    private static void send(Player player, DungeonRun run) {
        boolean fromBuild = builds.containsValue(player.getInstance());
        rememberReturn(player);
        run.players.add(player.getUuid());
        player.setInstance(run.instance, run.arrival).thenRun(() -> {
            if (fromBuild) {
                ReturnPoint back = returns.get(player.getUuid());
                player.setGameMode(back != null ? back.gameMode() : GameMode.SURVIVAL);
            }
        });
    }

    /** Remembers where to send the player back, unless they are already in a dungeon world (kept from before). */
    private static void rememberReturn(Player player) {
        if (isDungeonInstance(player.getInstance())) return;
        GameContext.get().playerDataService().savePlayer(player);
        returns.put(player.getUuid(), new ReturnPoint(player.getInstance(), player.getPosition(), player.getGameMode()));
    }

    private static boolean isDungeonInstance(Instance instance) {
        return instance != null && (runs.containsKey(instance) || builds.containsValue(instance));
    }

    private static void onDeath(Player player) {
        DungeonRun run = runs.get(player.getInstance());
        if (run == null || run.failed || DungeonTuning.get().groupWipe != DungeonTuning.GroupWipe.ECHEC) return;
        // Listeners run before the player is flagged as dying: everyone else must already be down.
        boolean wiped = run.instance.getPlayers().stream().allMatch(p -> p == player || PlayerDeathService.isDying(p));
        if (!wiped) return;
        run.failed = true;
        for (Player p : run.instance.getPlayers()) {
            p.sendMessage(Component.text("Tout le groupe est tombé : le donjon vous recrache.", NamedTextColor.RED));
        }
    }

    private static void tick() {
        long now = System.currentTimeMillis();
        DungeonTuning t = DungeonTuning.get();
        DungeonBasins.tickSlows(now);
        for (DungeonRun run : List.copyOf(runs.values())) {
            DungeonMarkers.tick(run, now);
            DungeonBasins.tick(run, now);
            DungeonVictory.tick(run, now);
            if (run.instance.getPlayers().isEmpty()) {
                if (run.emptySinceMs < 0) run.emptySinceMs = now;
                long closeAfterMs = run.failed || run.victoryAtMs >= 0 ? 0 : Math.max(0, t.closeEmptySeconds) * 1000L;
                if (now - run.emptySinceMs >= closeAfterMs) close(run);
                continue;
            }
            run.emptySinceMs = -1;
            double floor = run.lowestY - Math.max(4, t.voidFallDepth);
            for (Player p : run.instance.getPlayers()) {
                if (p.getPosition().y() < floor && !PlayerDeathService.isDying(p)) {
                    p.teleport(run.arrival);
                    p.sendActionBar(Component.text("Le vide te recrache à la Gueule", NamedTextColor.GRAY));
                }
            }
        }
    }

    private static void close(DungeonRun run) {
        runs.remove(run.instance);
        DungeonMarkers.clear(run);
        DungeonVictory.clear(run);
        registry.unregisterRuntimeInstance(run.instance);
        MinecraftServer.getInstanceManager().unregisterInstance(run.instance);
        LOG.info("Dungeon run '{}' closed{}", run.dungeonId, run.failed ? " (failed)" : run.victoryAtMs >= 0 ? " (won)" : "");
    }

    private static String ids() {
        Set<String> ids = dungeonIds();
        return ids.isEmpty() ? "aucun" : String.join(", ", ids);
    }
}
