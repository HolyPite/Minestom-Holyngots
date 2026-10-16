package org.example.mmo.arena;

import net.kyori.adventure.key.Key;
import net.kyori.adventure.nbt.CompoundBinaryTag;
import net.kyori.adventure.sound.Sound;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.title.Title;
import net.minestom.server.MinecraftServer;
import net.minestom.server.coordinate.Pos;
import net.minestom.server.dialog.Dialog;
import net.minestom.server.dialog.DialogAction;
import net.minestom.server.dialog.DialogActionButton;
import net.minestom.server.dialog.DialogAfterAction;
import net.minestom.server.dialog.DialogBody;
import net.minestom.server.dialog.DialogMetadata;
import net.minestom.server.entity.Entity;
import net.minestom.server.entity.EntityCreature;
import net.minestom.server.entity.LivingEntity;
import net.minestom.server.entity.Player;
import net.minestom.server.event.Event;
import net.minestom.server.event.EventNode;
import net.minestom.server.event.entity.EntityDeathEvent;
import net.minestom.server.event.instance.RemoveEntityFromInstanceEvent;
import net.minestom.server.event.item.ItemDropEvent;
import net.minestom.server.event.player.PlayerBlockInteractEvent;
import net.minestom.server.event.player.PlayerCustomClickEvent;
import net.minestom.server.instance.Instance;
import net.minestom.server.instance.InstanceContainer;
import net.minestom.server.instance.block.Block;
import net.minestom.server.timer.TaskSchedule;
import org.example.bootstrap.GameContext;
import org.example.bootstrap.InstanceRegistry;
import org.example.data.data_class.PlayerData;
import org.example.mmo.combat.mechanic.SouffleService;
import org.example.mmo.combat.util.HealthUtils;
import org.example.mmo.item.GameItem;
import org.example.mmo.item.ItemRegistry;
import org.example.mmo.mob.MobArchetype;
import org.example.mmo.mob.MobMetadataKeys;
import org.example.mmo.mob.MobRegistry;
import org.example.mmo.loot.LootRoller;
import org.example.mmo.loot.LootRoulette;
import org.example.mmo.player.data.PendingItemService;
import org.example.mmo.player.death.PlayerDeathService;
import org.example.mmo.player.teleport.TeleportUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Duration;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;

/**
 * The Fosse de la Guilde (design {@code docs/design-arene.md}): one shared arena instance running
 * endless waves. Players enter the gallery with {@code /arene}, start with the bell or
 * {@code /arene start}; whoever is in the gallery drops into the pit. A death sends you back to the
 * gallery until the next wave; the run ends when nobody is left in the pit.
 *
 * <p>Loot (money, Circles, items rolled by {@link LootRoller} from {@code butin.json5 -> categories.arene}, shown by
 * {@link LootRoulette}) goes into a per-player pot, lost if the run ends before it is cashed out. On cash-out
 * waves ({@code arene.json5 -> loot}) every fighter with a pot gets a choice dialog: cash out and
 * leave the pit, or keep going.</p>
 */
public final class ArenaService {

    private static final Logger LOG = LoggerFactory.getLogger(ArenaService.class);

    private enum State { IDLE, PAUSE, WAVE }

    private record ReturnPoint(Instance instance, Pos position) {}

    private static final Sound WAVE_HORN = Sound.sound(Key.key("event.raid.horn"), Sound.Source.HOSTILE, 0.8f, 1.2f);
    private static final Sound CLEARED = Sound.sound(Key.key("ui.toast.challenge_complete"), Sound.Source.MASTER, 0.6f, 1.0f);

    private static InstanceContainer arena;
    private static InstanceRegistry registry;
    private static ArenaDayCycle dayCycle;

    private static State state = State.IDLE;
    private static int wave;
    private static long runStartMs;
    private static long nextWaveAtMs;
    private static int lastAnnouncedSecond = -1;
    private static final Set<UUID> roster = ConcurrentHashMap.newKeySet();    // everyone in the current run
    private static final Set<UUID> fighters = ConcurrentHashMap.newKeySet();  // alive in the pit
    private static final Map<String, Integer> kills = new LinkedHashMap<>();
    private static final Map<UUID, ReturnPoint> returns = new ConcurrentHashMap<>();

    private static final Key CHOICE_KEY = Key.key("holyngots", "arena_choice");
    private static final Map<UUID, ArenaPot> pots = new ConcurrentHashMap<>();           // loot at stake
    private static final Map<UUID, Integer> cashedOutAt = new ConcurrentHashMap<>();     // waves cleared when cashing out
    private static final Set<UUID> offers = ConcurrentHashMap.newKeySet();              // choice dialog open
    private static volatile long offerToken;

    private ArenaService() {}

    public static void init(EventNode<Event> gameNode, InstanceRegistry instances) {
        registry = instances;
        ArenaTuning.Place place = ArenaTuning.get().place;
        ArenaWorld.Result world = ArenaWorld.create(place);
        arena = world.instance();
        instances.registerGameplayInstance(arena);
        dayCycle = new ArenaDayCycle(arena, place.centre(), Math.max(0, place.scanRadiusChunks));
        dayCycle.set(ArenaTuning.get().dayCycle.idlePhase, false);

        gameNode.addListener(PlayerBlockInteractEvent.class, e -> {
            if (e.getInstance() == arena && e.getBlock().compare(Block.BELL)) start(e.getPlayer());
        });
        // Anything left on the arena floor would be gone once the player leaves: no throwing items here.
        gameNode.addListener(ItemDropEvent.class, e -> {
            if (e.getPlayer().getInstance() != arena) return;
            e.setCancelled(true);
            e.getPlayer().sendActionBar(Component.text("Impossible de jeter un objet dans la Fosse", NamedTextColor.GRAY));
        });
        gameNode.addListener(PlayerCustomClickEvent.class, e -> {
            if (!e.getKey().equals(CHOICE_KEY) || !(e.getPayload() instanceof CompoundBinaryTag payload)) return;
            Player player = e.getPlayer();
            if (payload.getLong("token") != offerToken || !offers.remove(player.getUuid())) return;
            if ("cash".equals(payload.getString("choice"))) {
                cashOut(player);
            } else {
                player.sendActionBar(Component.text("Tu restes dans la fosse. Tiens bon !", NamedTextColor.GOLD));
            }
        });
        gameNode.addListener(EntityDeathEvent.class, e -> {
            if (state == State.IDLE || e.getEntity().getInstance() != arena) return;
            String id = e.getEntity().getTag(MobMetadataKeys.ARCHETYPE_ID);
            if (id != null) kills.merge(id, 1, Integer::sum);
        });
        MinecraftServer.getGlobalEventHandler().addListener(RemoveEntityFromInstanceEvent.class, e -> {
            if (e.getInstance() == arena && e.getEntity() instanceof Player p) leave(p);
        });
        PlayerDeathService.addDeathListener(ArenaService::onPlayerDeath);
        PlayerDeathService.addRespawnOverride(p -> p.getInstance() == arena
                ? new PlayerDeathService.RespawnTarget(arena, place().gallery()) : null);

        MinecraftServer.getSchedulerManager().buildTask(ArenaService::tick)
                .repeat(TaskSchedule.tick(5)).schedule();
        LOG.info("Arena ready ({}), {} switchable lights found", world.handBuilt()
                ? "hand-built map worlds/" + place.world.trim() : "generated", dayCycle.lightCount());
    }

    /* ------------------------------------------------------------------ */
    /* commands                                                           */
    /* ------------------------------------------------------------------ */

    public static void enter(Player player) {
        if (player.getInstance() == arena) {
            player.teleport(place().gallery());
            return;
        }
        GameContext.get().playerDataService().savePlayer(player);
        returns.put(player.getUuid(), new ReturnPoint(player.getInstance(), player.getPosition()));
        player.setInstance(arena, place().gallery());
        player.sendMessage(Component.text("Bienvenue dans la Fosse de la Guilde. ", NamedTextColor.GOLD)
                .append(Component.text("Sonne la cloche (ou /arene start) pour lâcher les monstres, /arene quitter pour partir.",
                        NamedTextColor.GRAY)));
    }

    public static void quit(Player player) {
        if (player.getInstance() != arena) return;
        ReturnPoint back = returns.remove(player.getUuid());
        if (back != null && back.instance() != null) {
            player.setInstance(back.instance(), back.position());
            return;
        }
        TeleportUtils.Target target = TeleportUtils.lastPositionInInstanceGroup(player, registry.gameInstances());
        player.setInstance(target.instance(), target.pos());
    }

    public static void start(Player starter) {
        if (starter.getInstance() != arena) {
            starter.sendActionBar(Component.text("Entre d'abord dans la Fosse avec /arene", NamedTextColor.GRAY));
            return;
        }
        if (state != State.IDLE) {
            starter.sendActionBar(Component.text("Un combat est déjà en cours", NamedTextColor.GRAY));
            return;
        }
        List<Player> players = arena.getPlayers().stream().filter(p -> !PlayerDeathService.isDying(p)).toList();
        if (players.isEmpty()) return;

        roster.clear();
        fighters.clear();
        kills.clear();
        pots.clear();
        cashedOutAt.clear();
        offers.clear();
        List<Pos> drops = place().pitDrops();
        for (int i = 0; i < players.size(); i++) {
            Player p = players.get(i);
            roster.add(p.getUuid());
            fighters.add(p.getUuid());
            p.teleport(drops.get(i % drops.size()));
        }
        wave = 0;
        runStartMs = System.currentTimeMillis();
        nextWaveAtMs = runStartMs + ArenaTuning.get().firstWaveDelaySeconds * 1000L;
        lastAnnouncedSecond = -1;
        state = State.PAUSE;
        dayCycle.set(ArenaTuning.get().dayCycle.firstPhase.resolve(), true);
        showTitle(Component.text("La Fosse s'ouvre", NamedTextColor.GOLD).decorate(TextDecoration.BOLD),
                Component.text("Tenez bon, aventuriers.", NamedTextColor.GRAY));
    }

    /* ------------------------------------------------------------------ */
    /* loop                                                               */
    /* ------------------------------------------------------------------ */

    private static void tick() {
        if (state == State.PAUSE) {
            long remainingMs = nextWaveAtMs - System.currentTimeMillis();
            int seconds = (int) Math.ceil(remainingMs / 1000.0);
            if (seconds != lastAnnouncedSecond && seconds > 0) {
                lastAnnouncedSecond = seconds;
                actionBar(Component.text("Vague " + (wave + 1) + " dans " + seconds + " s", NamedTextColor.YELLOW));
            }
            if (remainingMs <= 0) spawnWave(++wave);
        } else if (state == State.WAVE && aliveMobs().isEmpty()) {
            waveCleared();
        }
    }

    private static void spawnWave(int n) {
        ArenaTuning t = ArenaTuning.get();
        if (t.waves.isEmpty()) {
            endRun();
            return;
        }
        closeOffers();
        online(roster).forEach(LootRoulette::skip);
        ArenaTuning.Wave base = t.waves.get((n - 1) % t.waves.size());
        int cycle = (n - 1) / t.waves.size();
        double factor = (1 + t.cycleGrowth * cycle) * (1 + t.extraPlayerBonus * Math.max(0, fighters.size() - 1));

        List<Pos> gates = place().gatePoints();
        Pos center = place().centre();
        ThreadLocalRandom rnd = ThreadLocalRandom.current();
        int spawned = 0;
        for (ArenaTuning.Spawn spawn : base.spawns) {
            MobArchetype archetype = MobRegistry.get(spawn.mob);
            if (archetype == null) {
                LOG.warn("Arena wave {}: unknown mob '{}'", n, spawn.mob);
                continue;
            }
            int count = Math.max(1, (int) Math.round(spawn.count * factor));
            for (int i = 0; i < count; i++) {
                Pos at = gates.get(spawned++ % gates.size()).add(rnd.nextDouble(-0.8, 0.8), 0, rnd.nextDouble(-0.8, 0.8));
                var mob = GameContext.get().mobSpawnService().spawn(archetype, arena, at);
                mob.resolveEntity().ifPresent(e -> {
                    if (e instanceof EntityCreature c) c.getNavigator().setPathTo(center);
                });
            }
        }
        state = State.WAVE;
        arena.playSound(WAVE_HORN, center.x(), center.y(), center.z());
        showTitle(Component.text("Vague " + n, NamedTextColor.RED).decorate(TextDecoration.BOLD)
                        .append(Component.text(" — " + dayCycle.phase().label, NamedTextColor.GOLD)),
                Component.text(spawned + " monstres", NamedTextColor.GRAY));
    }

    private static void waveCleared() {
        ArenaTuning t = ArenaTuning.get();
        Pos center = place().centre();
        arena.playSound(CLEARED, center.x(), center.y(), center.z());
        actionBar(Component.text("Vague " + wave + " repoussée !", NamedTextColor.GREEN));

        // The fallen come back down first, so they share the reward and the cash-out choice.
        List<Pos> drops = place().pitDrops();
        int i = 0;
        for (Player p : online(roster)) {
            if (fighters.contains(p.getUuid()) || cashedOutAt.containsKey(p.getUuid())
                    || p.getInstance() != arena || PlayerDeathService.isDying(p)) continue;
            fighters.add(p.getUuid());
            p.teleport(drops.get(i++ % drops.size()));
            p.sendActionBar(Component.text("Tu redescends dans la fosse !", NamedTextColor.GOLD));
        }

        boolean reward = t.loot.isRewardWave(wave);
        boolean cashOutWave = t.loot.isCashOutWave(wave);
        nextWaveAtMs = System.currentTimeMillis() + (cashOutWave ? t.loot.cashOutPauseSeconds : t.pauseSeconds) * 1000L;
        lastAnnouncedSecond = -1;
        state = State.PAUSE;
        dayCycle.set(dayCycle.phase().next(), true);
        long token = ++offerToken;
        for (Player p : online(fighters)) {
            SouffleService.refund(p, SouffleService.max(p));
            HealthUtils.heal(p, HealthUtils.resolveMaxHealth(p) * t.pauseHealRatio);
            // The choice comes after the roulette, so the dialog never covers it.
            Runnable offer = cashOutWave ? () -> offerCashOut(p, token) : () -> {};
            if (reward) addToPot(p, offer);
            else offer.run();
        }
    }

    /* ------------------------------------------------------------------ */
    /* loot: pot, cash-out                                                */
    /* ------------------------------------------------------------------ */

    /** 0 for the first reward wave of the run, 1 for the next one… */
    private static int rewardTier(int n) {
        int tier = 0;
        for (int w = 1; w < n; w++) if (ArenaTuning.get().loot.isRewardWave(w)) tier++;
        return tier;
    }

    /** Rolls the reward into the pot right away, then stages it with the roulette and runs {@code then}. */
    private static void addToPot(Player player, Runnable then) {
        int tier = rewardTier(wave);
        LootRoller.Drop drop = LootRoller.roll("arene", ArenaTuning.get().loot.table, tier);
        if (drop == null || drop.isEmpty()) {
            then.run();
            return;
        }
        ArenaPot won = ArenaPot.of(drop);
        ArenaPot pot = pots.computeIfAbsent(player.getUuid(), u -> new ArenaPot());
        pot.add(won);
        Component title = Component.text("Butin — vague " + wave + " (palier " + (tier + 1) + ")");
        LootRoulette.play(player, title, drop, () -> {
            if (!player.isOnline()) return;
            player.sendMessage(Component.text("Mis dans ton butin : ", NamedTextColor.GOLD).append(won.describe())
                    .append(Component.newline())
                    .append(Component.text("Butin en jeu : ", NamedTextColor.GRAY)).append(pot.describe())
                    .append(Component.text(" — tu ne le touches qu'en encaissant.", NamedTextColor.GRAY)));
            then.run();
        });
    }

    /** No-op once the pause is over (token changed) or the player left the pit. */
    private static void offerCashOut(Player p, long token) {
        if (state != State.PAUSE || token != offerToken || !p.isOnline() || !fighters.contains(p.getUuid())) return;
        ArenaPot pot = pots.get(p.getUuid());
        if (pot == null || pot.isEmpty()) return;
        offers.add(p.getUuid());
        p.showDialog(cashOutDialog(pot, token));
    }

    private static Dialog cashOutDialog(ArenaPot pot, long token) {
        ArenaTuning.Loot loot = ArenaTuning.get().loot;
        List<DialogBody> body = new ArrayList<>();
        body.add(plain(Component.text("Ton butin :", NamedTextColor.GOLD)));
        body.add(plain(pot.describe()));
        int next = loot.nextCashOut(wave);
        if (next > 0) {
            int ahead = 0;
            for (int w = wave + 1; w <= next; w++) if (loot.isRewardWave(w)) ahead++;
            body.add(plain(Component.text("Prochaine occasion d'encaisser : vague " + next
                    + (ahead > 0 ? " — d'ici là, " + ahead + " récompense(s)." : " — sans récompense d'ici là."), NamedTextColor.WHITE)));
        } else {
            body.add(plain(Component.text("C'est ta dernière occasion d'encaisser.", NamedTextColor.WHITE)));
        }
        body.add(plain(Component.text("Si le groupe tombe avant, tout le butin est perdu.", NamedTextColor.RED)));
        body.add(plain(Component.text("Sans réponse, tu continues.", NamedTextColor.GRAY)));

        DialogMetadata metadata = new DialogMetadata(
                Component.text("Vague " + wave + " repoussée", NamedTextColor.GOLD).decorate(TextDecoration.BOLD),
                Component.empty(), true, false, DialogAfterAction.CLOSE, body, List.of());
        return new Dialog.Confirmation(metadata,
                choiceButton(Component.text("Encaisser et sortir", NamedTextColor.GREEN),
                        Component.text("Le butin passe dans ton inventaire, tu remontes dans la galerie."), "cash", token),
                choiceButton(Component.text("Continuer", NamedTextColor.GOLD),
                        Component.text("Tu gardes ton butin en jeu et tu restes dans la fosse."), "continue", token));
    }

    private static DialogBody plain(Component text) {
        return new DialogBody.PlainMessage(text, DialogBody.PlainMessage.DEFAULT_WIDTH);
    }

    private static DialogActionButton choiceButton(Component label, Component tooltip, String choice, long token) {
        CompoundBinaryTag payload = CompoundBinaryTag.builder().putLong("token", token).putString("choice", choice).build();
        return new DialogActionButton(label, tooltip, DialogActionButton.DEFAULT_WIDTH, new DialogAction.Custom(CHOICE_KEY, payload));
    }

    private static void closeOffers() {
        offerToken++;
        for (Player p : online(offers)) p.closeDialog();
        offers.clear();
    }

    private static void cashOut(Player player) {
        if (state != State.PAUSE || !fighters.remove(player.getUuid())) return;
        ArenaPot pot = pots.remove(player.getUuid());
        int setAside = 0;
        if (pot != null) {
            PlayerData data = GameContext.get().playerDataService().get(player);
            if (data != null) data.currency += pot.copper;
            for (String id : pot.items) {
                GameItem item = ItemRegistry.byId(id);
                if (item != null && !PendingItemService.give(player, item)) setAside++;
            }
        }
        cashedOutAt.put(player.getUuid(), wave);
        player.teleport(place().gallery());
        Component msg = Component.text("Tu encaisses : ", NamedTextColor.GREEN)
                .append(pot != null ? pot.describe() : Component.text("rien", NamedTextColor.GRAY))
                .append(Component.text(". Tu remontes dans la galerie.", NamedTextColor.GREEN));
        if (setAside > 0) {
            msg = msg.append(Component.text(" Inventaire plein : " + setAside
                    + " mis de côté, rendu(s) dès qu'une place se libère.", NamedTextColor.YELLOW));
        }
        player.sendMessage(msg);
        for (Player p : online(fighters)) {
            p.sendActionBar(Component.text(player.getUsername() + " encaisse et quitte la fosse.", NamedTextColor.GRAY));
        }
        if (fighters.isEmpty()) endRun();
    }

    private static void onPlayerDeath(Player player) {
        if (state == State.IDLE || !fighters.remove(player.getUuid())) return;
        player.sendActionBar(Component.text("Tu reviendras à la prochaine vague si ton groupe tient.", NamedTextColor.GRAY));
        if (fighters.isEmpty()) endRun();
    }

    private static void leave(Player player) {
        returns.remove(player.getUuid());
        offers.remove(player.getUuid());
        if (!roster.remove(player.getUuid())) return;
        fighters.remove(player.getUuid());
        cashedOutAt.remove(player.getUuid());
        ArenaPot lost = pots.remove(player.getUuid());
        if (lost != null && !lost.isEmpty() && player.isOnline()) {
            player.sendMessage(Component.text("Butin perdu : ", NamedTextColor.RED).append(lost.describe())
                    .append(Component.text(". Il fallait encaisser !", NamedTextColor.RED)));
        }
        if (state != State.IDLE && fighters.isEmpty()) endRun();
    }

    private static void endRun() {
        int cleared = state == State.PAUSE ? wave : Math.max(0, wave - 1);
        state = State.IDLE;
        closeOffers();
        online(roster).forEach(LootRoulette::skip);
        dayCycle.set(ArenaTuning.get().dayCycle.idlePhase, true);
        for (LivingEntity mob : aliveMobs()) {
            GameContext.get().mobSpawnService().remove(mob.getUuid());
            mob.remove();
        }

        long seconds = (System.currentTimeMillis() - runStartMs) / 1000;
        Component recap = Component.text("— Fosse de la Guilde —", NamedTextColor.GOLD).decorate(TextDecoration.BOLD)
                .append(Component.newline())
                .append(Component.text("Vagues repoussées : " + cleared, NamedTextColor.WHITE))
                .append(Component.text("  ·  Durée : " + seconds / 60 + " min " + seconds % 60 + " s", NamedTextColor.GRAY))
                .append(Component.newline())
                .append(Component.text(killsLine(), NamedTextColor.GRAY));
        for (Player p : online(roster)) {
            p.sendMessage(recap);
            Integer cashed = cashedOutAt.get(p.getUuid());
            ArenaPot lost = pots.get(p.getUuid());
            if (cashed != null) {
                p.sendMessage(Component.text("Tu as encaissé après la vague " + cashed + ".", NamedTextColor.GREEN));
            } else if (lost != null && !lost.isEmpty()) {
                p.sendMessage(Component.text("Butin perdu : ", NamedTextColor.RED).append(lost.describe()));
            }
            int best = cashed != null ? cashed : cleared;
            PlayerData data = GameContext.get().playerDataService().get(p);
            if (data != null && best > data.arenaBestWave) {
                data.arenaBestWave = best;
                p.sendMessage(Component.text("Nouveau record : " + best + " vagues !", NamedTextColor.GREEN));
            }
        }
        roster.clear();
        fighters.clear();
        pots.clear();
        cashedOutAt.clear();
    }

    /* ------------------------------------------------------------------ */
    /* helpers                                                            */
    /* ------------------------------------------------------------------ */

    private static ArenaTuning.Place place() {
        return ArenaTuning.get().place;
    }

    private static List<LivingEntity> aliveMobs() {
        List<LivingEntity> mobs = new ArrayList<>();
        for (Entity e : arena.getEntities()) {
            if (e instanceof LivingEntity l && !(e instanceof Player) && !l.isDead()
                    && e.getTag(MobMetadataKeys.ARCHETYPE_ID) != null) {
                mobs.add(l);
            }
        }
        return mobs;
    }

    private static String killsLine() {
        if (kills.isEmpty()) return "Aucun monstre abattu.";
        StringBuilder line = new StringBuilder("Abattus : ");
        kills.forEach((id, n) -> {
            MobArchetype a = MobRegistry.get(id);
            line.append(a != null ? a.name() : id).append(" ×").append(n).append("  ");
        });
        return line.toString().trim();
    }

    private static List<Player> online(Set<UUID> ids) {
        List<Player> players = new ArrayList<>();
        for (UUID id : new HashSet<>(ids)) {
            Player p = MinecraftServer.getConnectionManager().getOnlinePlayerByUuid(id);
            if (p != null) players.add(p);
        }
        return players;
    }

    private static void showTitle(Component title, Component subtitle) {
        Title t = Title.title(title, subtitle, Title.Times.times(Duration.ofMillis(200), Duration.ofMillis(1500), Duration.ofMillis(400)));
        arena.getPlayers().forEach(p -> p.showTitle(t));
    }

    private static void actionBar(Component message) {
        arena.getPlayers().forEach(p -> p.sendActionBar(message));
    }
}
