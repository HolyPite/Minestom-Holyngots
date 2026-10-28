package org.example.mmo.mob.boss;

import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.sound.Sound;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.title.Title;
import net.minestom.server.color.Color;
import net.minestom.server.coordinate.Pos;
import net.minestom.server.coordinate.Vec;
import net.minestom.server.entity.EntityCreature;
import net.minestom.server.entity.EntityPose;
import net.minestom.server.entity.GameMode;
import net.minestom.server.entity.LivingEntity;
import net.minestom.server.entity.Player;
import net.minestom.server.entity.attribute.Attribute;
import net.minestom.server.entity.attribute.AttributeModifier;
import net.minestom.server.entity.attribute.AttributeOperation;
import net.minestom.server.entity.damage.Damage;
import net.minestom.server.instance.Instance;
import net.minestom.server.instance.block.Block;
import net.minestom.server.network.packet.server.play.ParticlePacket;
import net.minestom.server.particle.Particle;
import org.example.bootstrap.GameContext;
import org.example.mmo.combat.CombatEngine;
import org.example.mmo.combat.CombatResult;
import org.example.mmo.combat.mechanic.StabilityManager;
import org.example.mmo.combat.mechanic.damage.DamageElement;
import org.example.mmo.combat.mechanic.damage.DamageType;
import org.example.mmo.combat.ui.FloatingCombatText;
import org.example.mmo.combat.ui.HitQuality;
import org.example.mmo.combat.util.CombatFeedback;
import org.example.mmo.combat.util.HealthUtils;
import org.example.mmo.mob.MobArchetype;
import org.example.mmo.mob.MobRegistry;
import org.example.mmo.mob.boss.fx.BossFx;
import org.example.mmo.player.death.PlayerDeathService;
import org.example.utils.TextStyles;

import java.time.Duration;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/**
 * One boss fight, ticked by {@link BossService}: the boss, its arena, its script and phases, the attack in
 * progress, who it targets (threat, Fixation), its boss bar and every piece it spawned. Generic: what a given
 * Guardian does lives in its {@link BossScript} and its {@link BossAttack}s.
 */
public final class BossFight {

    private static final Key SPEED = Key.key("holyngots", "boss_speed");
    private static final Key ROOT = Key.key("holyngots", "boss_root");
    private static final Particle FIX_LINE = Particle.DUST.withProperties(new Color(0xD02020), 0.8f);

    private record Hit(long atMs, double amount) {}

    final EntityCreature boss;
    private final BossScript script;
    private BossArena arena;
    private final Pos spawn;
    private List<BossPhase> phases;
    private int phaseIndex = -1;
    private BossAttack attack;
    private final Map<String, Long> readyAt = new HashMap<>();
    private final Map<UUID, Deque<Hit>> threat = new HashMap<>();
    private final List<BossFx> fx = new ArrayList<>();
    private final List<LivingEntity> summoned = new ArrayList<>();
    private final BossBar bar;
    private final Set<UUID> barViewers = new HashSet<>();
    private Player target;
    private UUID fixated;
    private long fixatedUntilMs;
    private double fixationBonus;
    private int gap;
    private int lockTicks;
    private Runnable afterLock;
    private int poseTicks;
    private int emptyTicks;
    private int moveTicks;
    private double appliedSpeed = Double.NaN;
    private boolean rooted;
    private double damageTaken = 1;
    private boolean started;
    private boolean ended;
    private long ticks;
    /** The player the script wants some attacks to aim at (e.g. who cuts the Nœuds), or null. */
    public Player focus;

    BossFight(EntityCreature boss, BossScript script, BossArena arena) {
        this.boss = boss;
        this.script = script;
        this.arena = arena;
        this.spawn = boss.getPosition();
        this.bar = BossBar.bossBar(script.name(), 1f, BossBar.Color.YELLOW, BossBar.Overlay.NOTCHED_10);
    }

    // ------------------------------------------------------------------------------------------ queries

    public EntityCreature boss() {
        return boss;
    }

    public Instance instance() {
        return boss.getInstance();
    }

    public BossArena arena() {
        return arena;
    }

    void arena(BossArena arena) {
        this.arena = arena;
    }

    public long ticks() {
        return ticks;
    }

    public BossPhase phase() {
        return phaseIndex >= 0 && phaseIndex < phases.size() ? phases.get(phaseIndex) : null;
    }

    public double healthRatio() {
        float max = HealthUtils.resolveMaxHealth(boss);
        return max <= 0 ? 0 : boss.getHealth() / max;
    }

    public GardienTuning.Common common() {
        return GardienTuning.get().common;
    }

    /** Players who can be fought: in the arena, standing, in survival or adventure. */
    public List<Player> players() {
        Instance instance = instance();
        if (instance == null) return List.of();
        List<Player> out = new ArrayList<>();
        for (Player p : instance.getPlayers()) {
            if (fightable(p) && arena.contains(p.getPosition())) out.add(p);
        }
        return out;
    }

    public boolean fightable(Player p) {
        return p.getInstance() == instance() && !PlayerDeathService.isDying(p) && !p.isDead()
                && p.getGameMode() != GameMode.CREATIVE && p.getGameMode() != GameMode.SPECTATOR;
    }

    public Player target() {
        return target;
    }

    public boolean isFixated(Player p) {
        return p != null && p.getUuid().equals(fixated) && System.currentTimeMillis() < fixatedUntilMs;
    }

    public boolean inBreach() {
        return StabilityManager.isInBreach(boss);
    }

    public boolean rooted() {
        return rooted;
    }

    public boolean locked() {
        return lockTicks > 0;
    }

    double damageTaken() {
        return damageTaken;
    }

    /** Announcement ticks scaled by the phase (shorter in a rage). */
    public int telegraph(int ticks) {
        BossPhase p = phase();
        return Math.max(4, (int) Math.round(ticks * (p == null ? 1 : p.telegraphFactor)));
    }

    public Pos position() {
        return boss.getPosition();
    }

    /** Horizontal unit vector from the boss to {@code p}. */
    public Vec towards(Pos p) {
        Vec v = p.sub(boss.getPosition()).asVec().withY(0);
        return v.lengthSquared() < 1e-6 ? boss.getPosition().direction().withY(0).normalize() : v.normalize();
    }

    public double distance(Player p) {
        return p.getPosition().distance(boss.getPosition());
    }

    public List<LivingEntity> summoned() {
        summoned.removeIf(e -> e.isDead() || e.isRemoved());
        return summoned;
    }

    // ------------------------------------------------------------------------------------------ actions

    public <T extends BossFx> T add(T piece) {
        fx.add(piece);
        return piece;
    }

    /** Freezes the boss (invulnerable, no attack, no move) for {@code ticks}, then runs {@code after}. */
    public void lock(int ticks, Runnable after) {
        lockTicks = Math.max(1, ticks);
        afterLock = after;
        cancelAttack();
        stop();
        boss.setInvulnerable(true);
    }

    /** Shows a pose (Warden: EMERGING, ROARING, SNIFFING, DIGGING) for {@code ticks}, then back to standing. */
    public void pose(EntityPose pose, int ticks) {
        boss.setPose(pose);
        poseTicks = ticks;
    }

    public void root(boolean on) {
        rooted = on;
        var speed = boss.getAttribute(Attribute.MOVEMENT_SPEED);
        speed.removeModifier(ROOT);
        if (on) {
            speed.addModifier(new AttributeModifier(ROOT, -1, AttributeOperation.ADD_MULTIPLIED_TOTAL));
            stop();
        }
    }

    /** Share of the damage the boss takes (0.25 while its cords hold it). */
    public void damageTaken(double factor) {
        damageTaken = factor;
    }

    public void stop() {
        boss.getNavigator().setPathTo(null);
        boss.setVelocity(Vec.ZERO);
    }

    public void fixate(Player p, double seconds, double speedBonus) {
        fixated = p.getUuid();
        fixatedUntilMs = System.currentTimeMillis() + (long) (seconds * 1000);
        fixationBonus = speedBonus;
        target = p;
    }

    /** Same multiplier of the boss's own attack as a melee hit, through the combat engine (dodge i-frames apply). */
    public boolean strike(Player victim, double multiplier, Vec push, double up) {
        if (!fightable(victim) || victim.isInvulnerable() || org.example.mmo.combat.mechanic.HitImmunity.immune(victim)) return false;
        CombatResult result = CombatEngine.calculateDamage(boss, victim, DamageType.PHYSICAL, DamageElement.NEUTRAL, false);
        if (!result.isHit()) {
            CombatFeedback.showDodge(victim);
            return false;
        }
        float amount = (float) (result.damage() * multiplier);
        FloatingCombatText.showDamage(victim, amount, DamageType.PHYSICAL, DamageElement.NEUTRAL, HitQuality.NORMAL, result.isCrit());
        victim.damage(Damage.fromEntity(boss, amount));
        org.example.mmo.combat.mechanic.HitImmunity.hit(victim);
        if (push != null) victim.setVelocity(push.withY(up));
        return true;
    }

    /** Damage that ignores the combat engine (a share of max HP, true damage), unless the victim dodges. */
    public boolean strikeTrue(Player victim, float amount) {
        if (!fightable(victim) || victim.isInvulnerable() || org.example.mmo.combat.mechanic.HitImmunity.immune(victim)) return false;
        if (org.example.mmo.combat.mechanic.DodgeService.absorbs(victim)) {
            CombatFeedback.showDodge(victim);
            return false;
        }
        FloatingCombatText.showDamage(victim, amount, DamageType.TRUE_DAMAGE, DamageElement.NEUTRAL, HitQuality.NORMAL, false);
        victim.damage(Damage.fromEntity(boss, amount));
        org.example.mmo.combat.mechanic.HitImmunity.hit(victim);
        return true;
    }

    public LivingEntity summon(String archetypeId, Pos at) {
        MobArchetype archetype = MobRegistry.get(archetypeId);
        if (archetype == null || instance() == null) return null;
        LivingEntity mob = GameContext.get().mobSpawnService().spawn(archetype, instance(), at).resolveEntity().orElse(null);
        if (mob == null) return null;
        summoned.add(mob);
        arena.onSpawned().accept(mob);
        if (mob instanceof EntityCreature c && target != null) c.setTarget(target);
        return mob;
    }

    /** A random floor spot of the arena (two free blocks above a solid one), at least {@code minDist} from the boss. */
    public Pos randomFloorSpot(double minDist) {
        ThreadLocalRandom r = ThreadLocalRandom.current();
        Instance instance = instance();
        Vec min = arena.min(), max = arena.max();
        for (int i = 0; i < 40; i++) {
            int x = (int) Math.floor(r.nextDouble(min.x() + 1, max.x() - 1));
            int z = (int) Math.floor(r.nextDouble(min.z() + 1, max.z() - 1));
            for (int y = (int) Math.floor(max.y()) - 1; y > min.y(); y--) {
                Block below = instance.getBlock(x, y - 1, z);
                if (below.solid() && !instance.getBlock(x, y, z).solid() && !instance.getBlock(x, y + 1, z).solid()) {
                    Pos p = new Pos(x + 0.5, y, z + 0.5);
                    if (p.distance(boss.getPosition()) >= minDist) return p;
                    break;
                }
            }
        }
        return boss.getPosition();
    }

    /** The floor under {@code p} (first solid block below, within 6). */
    public Pos floorUnder(Pos p) {
        Instance instance = instance();
        for (int dy = 0; dy < 6; dy++) {
            int y = (int) Math.floor(p.y()) - dy;
            if (instance.getBlock((int) Math.floor(p.x()), y - 1, (int) Math.floor(p.z())).solid()) return p.withY(y);
        }
        return p;
    }

    public void sound(String key, float volume, float pitch) {
        Pos p = boss.getPosition();
        if (instance() != null) instance().playSound(Sound.sound(Key.key(key), Sound.Source.HOSTILE, volume, pitch), p.x(), p.y(), p.z());
    }

    public void sound(String key, Pos at, float volume, float pitch) {
        if (instance() != null) instance().playSound(Sound.sound(Key.key(key), Sound.Source.HOSTILE, volume, pitch), at.x(), at.y(), at.z());
    }

    public void particles(Particle particle, Pos at, float spread, int count) {
        if (instance() != null) instance().sendGroupedPacket(new ParticlePacket(particle, at.x(), at.y(), at.z(), spread, spread, spread, 0.05f, count));
    }

    /** A title for every player of the arena — kept for the three big moments of a fight (design gardien §7). */
    public void title(String main, String sub) {
        Title title = Title.title(TextStyles.title(main), Component.text(sub == null ? "" : sub, NamedTextColor.GRAY),
                Title.Times.times(Duration.ofMillis(200), Duration.ofMillis(2200), Duration.ofMillis(600)));
        for (Player p : players()) p.showTitle(title);
    }

    // ------------------------------------------------------------------------------------------ threat

    void addThreat(Player p, double amount) {
        if (amount <= 0) return;
        threat.computeIfAbsent(p.getUuid(), k -> new ArrayDeque<>()).add(new Hit(System.currentTimeMillis(), amount));
    }

    public double threat(Player p) {
        Deque<Hit> hits = threat.get(p.getUuid());
        if (hits == null) return 0;
        long horizon = System.currentTimeMillis() - common().threatSeconds * 1000L;
        while (!hits.isEmpty() && hits.peekFirst().atMs() < horizon) hits.pollFirst();
        double sum = 0;
        for (Hit h : hits) sum += h.amount();
        return sum;
    }

    /** The most threatening player (ties at random), else the nearest. */
    public Player mostThreatening(List<Player> players) {
        Player best = null;
        double bestThreat = 0;
        List<Player> ties = new ArrayList<>();
        for (Player p : players) {
            double t = threat(p);
            if (t > bestThreat + 1e-6) {
                bestThreat = t;
                ties.clear();
                ties.add(p);
            } else if (Math.abs(t - bestThreat) <= 1e-6) {
                ties.add(p);
            }
        }
        if (bestThreat > 0 && !ties.isEmpty()) best = ties.get(ThreadLocalRandom.current().nextInt(ties.size()));
        if (best != null) return best;
        return players.stream().min((a, b) -> Double.compare(distance(a), distance(b))).orElse(null);
    }

    private Player chooseTarget(List<Player> players) {
        if (players.isEmpty()) return null;
        if (fixated != null && System.currentTimeMillis() < fixatedUntilMs) {
            for (Player p : players) if (p.getUuid().equals(fixated)) return p;
        }
        fixated = null;
        Player best = null;
        double bestThreat = -1;
        for (Player p : players) {
            double t = threat(p);
            if (p == target) t *= 1.1;   // no flip-flop between two close values
            if (t > bestThreat) {
                bestThreat = t;
                best = p;
            }
        }
        if (bestThreat <= 0) {
            if (target != null && players.contains(target)) return target;
            return players.stream().min((a, b) -> Double.compare(distance(a), distance(b))).orElse(null);
        }
        return best;
    }

    // ------------------------------------------------------------------------------------------ ticking

    void tick() {
        if (ended) return;
        if (boss.isRemoved() || boss.isDead()) {
            end();
            return;
        }
        ticks++;
        if (!started) {
            started = true;
            phases = script.phases(this);
            script.onStart(this);
            enterPhase(0);
        }
        fx.removeIf(piece -> {
            if (piece.tick()) return false;
            piece.remove();
            return true;
        });
        if (poseTicks > 0 && --poseTicks == 0) boss.setPose(EntityPose.STANDING);

        List<Player> players = players();
        updateBar(players);

        if (players.isEmpty()) {
            if (++emptyTicks >= common().resetSeconds * 20 && common().reset == GardienTuning.ResetMode.REINITIALISE
                    && (phaseIndex > 0 || healthRatio() < 0.999)) {
                reset();
            }
            if (!locked()) stop();
            return;
        }
        emptyTicks = 0;

        if (lockTicks > 0) {
            if (--lockTicks == 0) {
                boss.setInvulnerable(false);
                Runnable after = afterLock;
                afterLock = null;
                if (after != null) after.run();
            }
            return;
        }

        BossPhase phase = phase();
        if (phase != null && phase.done.test(this) && phaseIndex + 1 < phases.size()) {
            enterPhase(phaseIndex + 1);
            return;
        }
        script.onTick(this);
        if (phase != null) phase.onTick.accept(this);
        if (lockTicks > 0) return;
        applySpeed();

        if (inBreach()) {
            cancelAttack();
            return;
        }

        target = chooseTarget(players);
        if (target == null) return;
        if (isFixated(target) && ticks % 5 == 0) drawFixation(target);

        if (attack != null) {
            if (!attack.tick(this)) {
                attack = null;
                gap = common().attackGapTicks;
            }
            return;
        }
        if (gap > 0) {
            gap--;
            move(target);
            return;
        }
        if (phase != null && phase.canAttack.test(this)) {
            BossAttack next = pick(phase, target);
            if (next != null) {
                attack = next;
                readyAt.put(next.name(), System.currentTimeMillis() + (long) (next.cooldownSeconds() * 1000));
                stop();
                next.start(this, target);
                return;
            }
        }
        move(target);
    }

    private BossAttack pick(BossPhase phase, Player target) {
        long now = System.currentTimeMillis();
        List<BossAttack> usable = new ArrayList<>();
        int total = 0;
        for (BossAttack a : phase.attacks) {
            if (now < readyAt.getOrDefault(a.name(), 0L) || !a.usable(this, target)) continue;
            usable.add(a);
            total += Math.max(1, a.weight());
        }
        if (usable.isEmpty()) return null;
        int roll = ThreadLocalRandom.current().nextInt(total);
        for (BossAttack a : usable) {
            roll -= Math.max(1, a.weight());
            if (roll < 0) return a;
        }
        return usable.getLast();
    }

    private void move(Player target) {
        boss.lookAt(target);
        BossPhase phase = phase();
        if (rooted || phase != null && !phase.chase.test(this)) return;
        if (distance(target) <= 2.4) {
            boss.getNavigator().setPathTo(null);
            return;
        }
        if (++moveTicks % 10 == 1) boss.getNavigator().setPathTo(target.getPosition());
    }

    /** Walks towards {@code to}; true once within {@code reach}. */
    public boolean walkTo(Pos to, double reach) {
        if (boss.getPosition().distance(to) <= reach) {
            boss.getNavigator().setPathTo(null);
            return true;
        }
        if (++moveTicks % 10 == 1) boss.getNavigator().setPathTo(to);
        return false;
    }

    private void applySpeed() {
        BossPhase p = phase();
        double bonus = (p == null ? 0 : p.speedBonus) + (fixated != null && System.currentTimeMillis() < fixatedUntilMs ? fixationBonus : 0);
        if (bonus == appliedSpeed) return;
        appliedSpeed = bonus;
        var speed = boss.getAttribute(Attribute.MOVEMENT_SPEED);
        speed.removeModifier(SPEED);
        if (bonus != 0) speed.addModifier(new AttributeModifier(SPEED, bonus, AttributeOperation.ADD_MULTIPLIED_BASE));
    }

    private void drawFixation(Player p) {
        Pos a = boss.getPosition().add(0, boss.getEyeHeight(), 0), b = p.getPosition().add(0, 1.2, 0);
        Vec d = b.sub(a).asVec();
        int n = (int) Math.min(30, d.length() / 0.6);
        for (int i = 1; i < n; i++) {
            Pos at = a.add(d.mul((double) i / n));
            instance().sendGroupedPacket(new ParticlePacket(FIX_LINE, at.x(), at.y(), at.z(), 0, 0, 0, 0, 1));
        }
        p.sendActionBar(Component.text().append(script.name()).append(Component.text(" te fixe", NamedTextColor.RED)).build());
    }

    private void enterPhase(int index) {
        cancelAttack();
        phaseIndex = index;
        BossPhase p = phase();
        if (p == null) return;
        bar.color(p.color);
        appliedSpeed = Double.NaN;
        p.onEnter.accept(this);
    }

    private void cancelAttack() {
        if (attack != null) {
            attack.cancel(this);
            attack = null;
            gap = common().attackGapTicks;
        }
    }

    private void updateBar(List<Player> players) {
        if (ticks % 5 != 0) return;
        bar.progress((float) Math.max(0, Math.min(1, healthRatio())));
        String extra = script.barExtra(this);
        bar.name(extra == null ? script.name() : script.name().append(Component.text("  " + extra, NamedTextColor.GRAY)));
        Set<UUID> now = new HashSet<>();
        for (Player p : players) {
            now.add(p.getUuid());
            if (barViewers.add(p.getUuid())) p.showBossBar(bar);
        }
        Instance instance = instance();
        for (UUID id : Set.copyOf(barViewers)) {
            if (now.contains(id)) continue;
            Player p = instance == null ? null : instance.getPlayerByUuid(id);
            boolean nearby = p != null && !p.isRemoved() && p.getPosition().distance(boss.getPosition()) < 48 && p.getInstance() == instance;
            if (nearby) continue;   // a fallen player waiting nearby keeps the bar
            barViewers.remove(id);
            if (p != null) p.hideBossBar(bar);
        }
    }

    private void hideBar() {
        for (UUID id : barViewers) {
            Player p = net.minestom.server.MinecraftServer.getConnectionManager().getOnlinePlayerByUuid(id);
            if (p != null) p.hideBossBar(bar);
        }
        barViewers.clear();
    }

    private void clearPieces() {
        cancelAttack();
        for (BossFx piece : fx) piece.remove();
        fx.clear();
    }

    private void reset() {
        clearPieces();
        script.onReset(this);
        for (LivingEntity e : summoned()) if (!e.isRemoved()) e.remove();
        summoned.clear();
        threat.clear();
        fixated = null;
        root(false);
        damageTaken = 1;
        boss.setHealth(HealthUtils.resolveMaxHealth(boss));
        boss.teleport(spawn);
        hideBar();
        readyAt.clear();
        enterPhase(0);
    }

    void end() {
        if (ended) return;
        ended = true;
        clearPieces();
        script.onEnd(this);
        hideBar();
    }

    boolean ended() {
        return ended;
    }
}
