package org.example.mmo.combat.mechanic;

import net.kyori.adventure.key.Key;
import net.kyori.adventure.sound.Sound;
import net.minestom.server.coordinate.Pos;
import net.minestom.server.entity.Entity;
import net.minestom.server.entity.EntityCreature;
import net.minestom.server.entity.LivingEntity;
import net.minestom.server.entity.attribute.Attribute;
import net.minestom.server.entity.attribute.AttributeModifier;
import net.minestom.server.entity.attribute.AttributeOperation;
import net.minestom.server.event.Event;
import net.minestom.server.event.EventNode;
import net.minestom.server.event.entity.EntityTickEvent;
import net.minestom.server.instance.Instance;
import net.minestom.server.network.packet.server.play.ParticlePacket;
import net.minestom.server.particle.Particle;
import org.example.mmo.combat.CombatTuning;
import org.example.mmo.combat.ui.FloatingCombatText;
import org.example.mmo.combat.ui.HitQuality;
import org.example.mmo.combat.util.StatUtils;
import org.example.mmo.item.datas.StatType;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * The <b>Garde</b> (stat {@code MAX_STABILITY}) — design: {@code docs/design/combat/garde.md}.
 * Impact ({@code STABILITY_BREAK}) wears it down; it is read through cues (sparks at
 * {@code sparkRatio}, stagger at {@code staggerRatio}) rather than a bar. When it breaks the mob
 * enters a <b>Brèche</b>: fully immobilised (no movement, no attack) and takes bonus damage.
 * Players have no Garde. Values: {@code CombatTuning.garde}.
 */
public final class StabilityManager {

    private static final Key BREACH_ROOT = Key.key("holyngots", "guard_breach");
    private static final AttributeModifier ROOT = new AttributeModifier(BREACH_ROOT, -1.0, AttributeOperation.ADD_MULTIPLIED_TOTAL);

    private static final Sound SPARK = Sound.sound(Key.key("block.anvil.land"), Sound.Source.HOSTILE, 0.25f, 1.9f);
    private static final Sound STAGGER = Sound.sound(Key.key("entity.iron_golem.damage"), Sound.Source.HOSTILE, 0.7f, 0.6f);
    private static final Sound BREAK = Sound.sound(Key.key("item.shield.break"), Sound.Source.HOSTILE, 1.0f, 0.8f);

    private static final int CUE_NONE = 0, CUE_SPARK = 1, CUE_STAGGER = 2;

    private static final class State {
        double current;
        long lastHitMs;
        long breachUntilMs;
        int cue;
    }

    private static final Map<UUID, State> STATES = new ConcurrentHashMap<>();

    /** Told of every Impact that wears a guard down, with who dealt it (a boss's threat, design gardien §6). */
    public interface ImpactListener {
        void onImpact(LivingEntity victim, Entity source, double amount);
    }

    private static final List<ImpactListener> IMPACT_LISTENERS = new CopyOnWriteArrayList<>();

    private StabilityManager() {}

    public static void init(EventNode<Event> node) {
        node.addListener(EntityTickEvent.class, event -> {
            if (event.getEntity() instanceof LivingEntity living) tick(living);
        });
    }

    private static CombatTuning.Garde t() {
        return CombatTuning.get().garde;
    }

    /* ------------------------------------------------------------------ */
    /* API                                                                */
    /* ------------------------------------------------------------------ */

    /**
     * Impact of a player melee hit: (weapon Impact + base Impact) × charge factor.
     * Same charge as the damage formula ({@code AttackSpeedManager}): nothing below
     * {@code minChargeForImpact}, a ramp {@code ((c - min) / (0.95 - min))^chargeExponent} up to the
     * perfect window, {@code perfectImpactFactor} inside it, ×1 when held longer.
     */
    public static double meleeImpact(LivingEntity attacker, double charge) {
        return (StatUtils.getTotal(attacker, StatType.STABILITY_BREAK) + t().baseImpact) * chargeFactor(charge);
    }

    static double chargeFactor(double charge) {
        return switch (HitQuality.fromCharge(charge)) {
            case PERFECT -> t().perfectImpactFactor;
            case NORMAL -> 1.0;
            case WEAK -> {
                double min = t().minChargeForImpact;
                if (charge <= min) yield 0.0;
                double ramp = (charge - min) / (HitQuality.PERFECT_LOWER - min);
                yield Math.pow(Math.min(1.0, ramp), t().chargeExponent);
            }
        };
    }

    public static void addImpactListener(ImpactListener listener) {
        IMPACT_LISTENERS.add(listener);
    }

    public static void applyStabilityDamage(LivingEntity victim, double amount) {
        applyStabilityDamage(victim, amount, null);
    }

    public static void applyStabilityDamage(LivingEntity victim, double amount, Entity source) {
        if (amount <= 0) return;
        double max = StatUtils.getTotal(victim, StatType.MAX_STABILITY);
        if (max <= 0) return;   // no Garde (players, most trash mobs)

        State s = STATES.computeIfAbsent(victim.getUuid(), k -> new State());
        long now = System.currentTimeMillis();
        if (now < s.breachUntilMs) return;

        s.current += amount;
        s.lastHitMs = now;
        if (source != null) for (ImpactListener l : IMPACT_LISTENERS) l.onImpact(victim, source, amount);
        double ratio = s.current / max;
        if (ratio >= 1.0) {
            breach(victim, s, now, t().breachMs);
        } else if (ratio >= t().staggerRatio && s.cue < CUE_STAGGER) {
            s.cue = CUE_STAGGER;
            cue(victim, STAGGER, Particle.LARGE_SMOKE, 12);
        } else if (ratio >= t().sparkRatio && s.cue < CUE_SPARK) {
            s.cue = CUE_SPARK;
            cue(victim, SPARK, Particle.CRIT, 10);
        }
    }

    /** Breaks the guard immediately (e.g. a charge into a wall). No-op without a Garde or during a Brèche. */
    public static void forceBreach(LivingEntity victim) {
        forceBreach(victim, t().breachMs);
    }

    /** Breaks the guard for {@code ms} (a Guardian's cords snapping, design gardien §4). */
    public static void forceBreach(LivingEntity victim, long ms) {
        if (StatUtils.getTotal(victim, StatType.MAX_STABILITY) <= 0) return;
        State s = STATES.computeIfAbsent(victim.getUuid(), k -> new State());
        long now = System.currentTimeMillis();
        if (now < s.breachUntilMs) return;
        s.lastHitMs = now;
        breach(victim, s, now, ms);
    }

    /** True while the entity's guard is broken: it must not move nor attack. */
    public static boolean isInBreach(LivingEntity entity) {
        State s = STATES.get(entity.getUuid());
        return s != null && System.currentTimeMillis() < s.breachUntilMs;
    }

    /** Damage multiplier for hits on this victim (bonus while in Brèche). */
    public static double breachDamageMultiplier(LivingEntity victim) {
        return isInBreach(victim) ? 1.0 + t().breachDamageBonus : 1.0;
    }

    /** Remaining Garde in [0,1] (0 while in Brèche), or -1 if the entity has no Garde. */
    public static double guardRatio(LivingEntity entity) {
        double max = StatUtils.getTotal(entity, StatType.MAX_STABILITY);
        if (max <= 0) return -1;
        State s = STATES.get(entity.getUuid());
        if (s == null) return 1;
        if (System.currentTimeMillis() < s.breachUntilMs) return 0;
        return Math.max(0, 1 - s.current / max);
    }

    /* ------------------------------------------------------------------ */
    /* internals                                                          */
    /* ------------------------------------------------------------------ */

    private static void breach(LivingEntity victim, State s, long now, long ms) {
        s.breachUntilMs = now + ms;
        s.current = 0;
        s.cue = CUE_NONE;
        var speed = victim.getAttribute(Attribute.MOVEMENT_SPEED);
        speed.removeModifier(BREACH_ROOT);
        speed.addModifier(ROOT);
        if (victim instanceof EntityCreature creature) creature.getNavigator().setPathTo(null);
        cue(victim, BREAK, Particle.ENCHANTED_HIT, 30);
        FloatingCombatText.showBreach(victim);
    }

    private static void cue(LivingEntity entity, Sound sound, Particle particle, int count) {
        Instance instance = entity.getInstance();
        if (instance == null) return;
        Pos p = entity.getPosition();
        instance.playSound(sound, p.x(), p.y(), p.z());
        instance.sendGroupedPacket(new ParticlePacket(particle,
                p.x(), p.y() + entity.getEyeHeight(), p.z(), 0.4f, 0.3f, 0.4f, 0.1f, count));
    }

    private static void tick(LivingEntity entity) {
        State s = STATES.get(entity.getUuid());
        if (s == null) return;
        long now = System.currentTimeMillis();

        if (s.breachUntilMs > 0) {
            if (now < s.breachUntilMs) return;
            s.breachUntilMs = 0;
            entity.getAttribute(Attribute.MOVEMENT_SPEED).removeModifier(BREACH_ROOT);
        }

        if (s.current > 0 && now - s.lastHitMs > t().regenDelayMs) {
            s.current = Math.max(0, s.current - t().regenPerSecond / 20.0);
            double max = StatUtils.getTotal(entity, StatType.MAX_STABILITY);
            double ratio = max > 0 ? s.current / max : 0;
            s.cue = ratio >= t().staggerRatio ? CUE_STAGGER : ratio >= t().sparkRatio ? CUE_SPARK : CUE_NONE;
        }

        if (s.current == 0 && now - s.lastHitMs > 10_000) STATES.remove(entity.getUuid());
    }
}
