package org.example.mmo.combat.mechanic;

import net.minestom.server.coordinate.Pos;
import net.minestom.server.entity.LivingEntity;
import net.minestom.server.entity.Player;
import net.minestom.server.entity.damage.Damage;
import net.minestom.server.entity.damage.DamageType;
import net.minestom.server.event.Event;
import net.minestom.server.event.EventNode;
import net.minestom.server.event.entity.EntityTickEvent;
import net.minestom.server.instance.Instance;
import net.minestom.server.instance.block.Block;
import net.minestom.server.particle.Particle;
import org.example.mmo.combat.util.StatUtils;
import org.example.mmo.item.datas.StatType;
import org.example.mmo.player.death.PlayerDeathService;
import org.example.mmo.world.FireDecayService;
import org.example.mmo.world.FireDecayService.FireMeta;
import org.jetbrains.annotations.Nullable;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Sets entities on fire when they walk into a {@link FireDecayService}-tracked fire block,
 * then applies a periodic FIRE-element DOT routed to the original source.
 *
 * <p><b>Damage model (hybrid)</b> — the per-tick base damage is frozen at ignition time
 * (from the placing source's params), and {@link StatType#RES_FIRE} of the victim is
 * applied at each tick. The source is held by a weak reference: if it disappears (dies,
 * disconnects) the DOT continues using the frozen value and is attributed positionally
 * (no attacker entity, vanilla {@link DamageType#ON_FIRE} death message).</p>
 *
 * <p><b>Refresh policy</b> — re-walking into a tracked fire refreshes the remaining
 * ignition duration to the max of current/new, and adopts the new fire's source +
 * damage params. Vanilla untracked fire blocks are ignored.</p>
 */
public final class FireBurnService {

    /** Min interval between two DOT ticks, in ticks. */
    private static final int MIN_TICK_INTERVAL = 1;

    private static final Map<UUID, IgnitedState> IGNITED = new ConcurrentHashMap<>();

    private FireBurnService() {}

    public static void init(EventNode<Event> node) {
        node.addListener(EntityTickEvent.class, event -> {
            if (!(event.getEntity() instanceof LivingEntity living)) return;
            if (living.isRemoved() || living.isDead()) {
                IGNITED.remove(living.getUuid());
                return;
            }
            // Dying players (custom 5s death flow) are off-limits to damage and ignition.
            if (living instanceof Player p && PlayerDeathService.isDying(p)) {
                IGNITED.remove(living.getUuid());
                return;
            }
            checkWalkInFire(living);
            tickIgnition(living);
        });
    }

    /**
     * Force-ignite an entity programmatically (skill / power) without going through a fire block.
     * Same refresh semantics as walking into fire.
     */
    public static void ignite(LivingEntity victim, @Nullable LivingEntity source,
                              int igniteTicks, double tickDamage, int tickInterval) {
        if (igniteTicks <= 0) return;
        applyIgnition(victim, source, igniteTicks, tickDamage, tickInterval);
    }

    public static boolean isIgnited(LivingEntity entity) {
        return IGNITED.containsKey(entity.getUuid());
    }

    private static void checkWalkInFire(LivingEntity living) {
        Instance instance = living.getInstance();
        if (instance == null) return;
        Pos pos = living.getPosition();
        int bx = (int) Math.floor(pos.x());
        int by = (int) Math.floor(pos.y());
        int bz = (int) Math.floor(pos.z());
        int eyeY = (int) Math.floor(pos.y() + living.getEyeHeight());
        for (int y = by; y <= eyeY; y++) {
            if (!instance.getBlock(bx, y, bz).compare(Block.FIRE)) continue;
            FireMeta meta = FireDecayService.getMeta(instance, bx, y, bz);
            if (meta == null) continue;
            // Don't burn the source with its own fire.
            LivingEntity source = meta.sourceOrNull();
            if (source != null && source.getUuid().equals(living.getUuid())) continue;
            applyIgnition(living, source, meta.igniteTicks(), meta.tickDamage(), meta.tickInterval());
            return;
        }
    }

    private static void applyIgnition(LivingEntity victim, @Nullable LivingEntity source,
                                      int igniteTicks, double tickDamage, int tickInterval) {
        UUID key = victim.getUuid();
        int interval = Math.max(MIN_TICK_INTERVAL, tickInterval);
        IGNITED.compute(key, (k, prev) -> {
            int remaining = prev == null ? igniteTicks : Math.max(prev.remainingTicks, igniteTicks);
            int sinceLast = prev == null ? 0 : prev.ticksSinceLastDamage;
            return new IgnitedState(source, remaining, tickDamage, interval, sinceLast);
        });
        // Visual fire — vanilla fire ticks; matches our ignition duration so the flames go out
        // at the same time as the DOT, regardless of refresh.
        int currentFireTicks = victim.getFireTicks();
        if (currentFireTicks < igniteTicks) victim.setFireTicks(igniteTicks);
    }

    private static void tickIgnition(LivingEntity victim) {
        IgnitedState state = IGNITED.get(victim.getUuid());
        if (state == null) return;
        int remaining = state.remainingTicks - 1;
        int since = state.ticksSinceLastDamage + 1;
        if (since >= state.interval) {
            applyTickDamage(victim, state);
            since = 0;
        }
        if (remaining <= 0) {
            IGNITED.remove(victim.getUuid());
            return;
        }
        IGNITED.put(victim.getUuid(), new IgnitedState(state.source, remaining, state.dmgPerTick, state.interval, since));
    }

    private static void applyTickDamage(LivingEntity victim, IgnitedState state) {
        double resPct = StatUtils.getTotal(victim, StatType.RES_FIRE);
        double mitigated = Math.max(0.0, state.dmgPerTick * (1.0 - resPct / 100.0));
        if (mitigated <= 0.0) return;
        float amount = (float) mitigated;

        LivingEntity source = state.source == null ? null
                : (state.source.isRemoved() ? null : state.source);
        Damage damage = source != null
                ? new Damage(DamageType.ON_FIRE, null, source, victim.getPosition(), amount)
                : Damage.fromPosition(DamageType.ON_FIRE, victim.getPosition(), amount);
        victim.damage(damage);

        Instance inst = victim.getInstance();
        if (inst != null) {
            Pos p = victim.getPosition();
            inst.sendGroupedPacket(new net.minestom.server.network.packet.server.play.ParticlePacket(
                    Particle.FLAME,
                    p.x(), p.y() + victim.getEyeHeight() * 0.5, p.z(),
                    0.25f, 0.4f, 0.25f, 0f, 6));
        }
    }

    private record IgnitedState(@Nullable LivingEntity source,
                                int remainingTicks,
                                double dmgPerTick,
                                int interval,
                                int ticksSinceLastDamage) {}
}
