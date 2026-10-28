package org.example.mmo.mob.ai.goal;

import net.kyori.adventure.key.Key;
import net.kyori.adventure.sound.Sound;
import net.minestom.server.coordinate.Pos;
import net.minestom.server.coordinate.Vec;
import net.minestom.server.entity.Entity;
import net.minestom.server.entity.EntityCreature;
import net.minestom.server.entity.Player;
import net.minestom.server.entity.ai.GoalSelector;
import net.minestom.server.entity.damage.Damage;
import net.minestom.server.instance.Instance;
import net.minestom.server.network.packet.server.play.ParticlePacket;
import net.minestom.server.particle.Particle;
import org.example.mmo.combat.CombatEngine;
import org.example.mmo.combat.CombatResult;
import org.example.mmo.combat.mechanic.StabilityManager;
import org.example.mmo.combat.mechanic.damage.DamageElement;
import org.example.mmo.combat.mechanic.damage.DamageType;
import org.example.mmo.combat.ui.FloatingCombatText;
import org.example.mmo.combat.ui.HitQuality;
import org.example.mmo.combat.util.CombatFeedback;
import org.example.mmo.player.death.PlayerDeathService;

import java.util.HashSet;
import java.util.Set;
import java.util.function.Supplier;

/**
 * Telegraphed straight-line charge: wind-up (stand, face the target, scrape + smoke), a locked
 * dash that hits players in its path once, then a recovery where the mob stands still with its
 * back exposed. Values are read from {@link Settings} at each use so config reloads apply.
 */
public class ChargeGoal extends GoalSelector {

    /** Tunable values, supplied fresh at each use (config-backed). */
    public record Settings(double minRange, double maxRange, int windupTicks, double speed, int chargeTicks,
                           int recoverTicks, long cooldownMs, double damageMultiplier, double knockback,
                           boolean wallBreach) {}

    private enum Phase { IDLE, WINDUP, CHARGE, RECOVER }

    private static final Sound WINDUP = Sound.sound(Key.key("entity.hoglin.angry"), Sound.Source.HOSTILE, 1.0f, 0.7f);
    private static final Sound IMPACT = Sound.sound(Key.key("entity.hoglin.attack"), Sound.Source.HOSTILE, 1.0f, 0.8f);
    private static final Sound WALL = Sound.sound(Key.key("block.anvil.land"), Sound.Source.HOSTILE, 1.0f, 0.5f);
    private static final double HIT_RADIUS = 1.8;

    private final EntityCreature creature;
    private final Supplier<Settings> settings;
    private Phase phase = Phase.IDLE;
    private int ticks;
    private long nextChargeMs;
    private Vec direction = Vec.ZERO;
    private final Set<Player> hit = new HashSet<>();

    public ChargeGoal(EntityCreature creature, Supplier<Settings> settings) {
        super(creature);
        this.creature = creature;
        this.settings = settings;
    }

    @Override
    public boolean shouldStart() {
        if (System.currentTimeMillis() < nextChargeMs) return false;
        if (StabilityManager.isInBreach(creature)) return false;
        Entity target = creature.getTarget();
        if (!(target instanceof Player player) || PlayerDeathService.isDying(player)) return false;
        Settings s = settings.get();
        double dist = creature.getPosition().distance(target.getPosition());
        return dist >= s.minRange() && dist <= s.maxRange();
    }

    @Override
    public void start() {
        phase = Phase.WINDUP;
        ticks = 0;
        hit.clear();
        creature.getNavigator().setPathTo(null);
    }

    @Override
    public void tick(long time) {
        Settings s = settings.get();
        Instance instance = creature.getInstance();
        if (instance == null) return;
        Pos pos = creature.getPosition();
        ticks++;

        switch (phase) {
            case WINDUP -> {
                Entity target = creature.getTarget();
                if (target != null) creature.lookAt(target);
                if (ticks % 6 == 1) {
                    instance.playSound(WINDUP, pos.x(), pos.y(), pos.z());
                    instance.sendGroupedPacket(new ParticlePacket(Particle.LARGE_SMOKE,
                            pos.x(), pos.y() + 0.3, pos.z(), 0.5f, 0.1f, 0.5f, 0.01f, 6));
                }
                if (ticks >= s.windupTicks()) {
                    Vec toTarget = target != null ? target.getPosition().sub(pos).asVec().withY(0) : pos.direction().withY(0);
                    direction = toTarget.lengthSquared() < 1e-4 ? pos.direction().withY(0).normalize() : toTarget.normalize();
                    phase = Phase.CHARGE;
                    ticks = 0;
                }
            }
            case CHARGE -> {
                if (ticks > 2 && s.wallBreach() && hitsWall(instance, pos)) {
                    instance.playSound(WALL, pos.x(), pos.y(), pos.z());
                    instance.sendGroupedPacket(new ParticlePacket(Particle.EXPLOSION,
                            pos.x(), pos.y() + 1.0, pos.z(), 0.3f, 0.3f, 0.3f, 0f, 2));
                    creature.setVelocity(direction.mul(-4).withY(3));
                    StabilityManager.forceBreach(creature);   // shouldEnd → true, goal stops
                    return;
                }
                creature.setVelocity(direction.mul(s.speed()));
                creature.lookAt(pos.add(direction.mul(4)));
                instance.sendGroupedPacket(new ParticlePacket(Particle.CLOUD,
                        pos.x(), pos.y() + 0.2, pos.z(), 0.3f, 0.05f, 0.3f, 0.01f, 2));
                for (Player p : instance.getPlayers()) {
                    if (hit.contains(p) || PlayerDeathService.isDying(p)) continue;
                    if (p.getPosition().distanceSquared(pos) > HIT_RADIUS * HIT_RADIUS) continue;
                    strike(p, s);
                }
                if (ticks >= s.chargeTicks() || !hit.isEmpty()) {
                    phase = Phase.RECOVER;
                    ticks = 0;
                    creature.setVelocity(Vec.ZERO);
                }
            }
            case RECOVER -> {
                if (ticks >= s.recoverTicks()) finish(s);
            }
            case IDLE -> { }
        }
    }

    /** A solid block right in front of the charge, at leg or body height. */
    private boolean hitsWall(Instance instance, Pos pos) {
        Pos ahead = pos.add(direction.mul(1.3));
        return instance.getBlock(ahead.add(0, 0.5, 0)).solid() || instance.getBlock(ahead.add(0, 1.2, 0)).solid();
    }

    private void strike(Player victim, Settings s) {
        if (org.example.mmo.combat.mechanic.HitImmunity.immune(victim)) return;
        CombatResult result = CombatEngine.calculateDamage(creature, victim, DamageType.PHYSICAL, DamageElement.NEUTRAL, false);
        if (!result.isHit()) {
            CombatFeedback.showDodge(victim);
            return;
        }
        hit.add(victim);
        float amount = (float) (result.damage() * s.damageMultiplier());
        FloatingCombatText.showDamage(victim, amount, DamageType.PHYSICAL, DamageElement.NEUTRAL, HitQuality.NORMAL, result.isCrit());
        victim.damage(Damage.fromEntity(creature, amount));
        org.example.mmo.combat.mechanic.HitImmunity.hit(victim);
        victim.setVelocity(direction.mul(s.knockback()).withY(6));
        Pos p = victim.getPosition();
        if (victim.getInstance() != null) victim.getInstance().playSound(IMPACT, p.x(), p.y(), p.z());
    }

    private void finish(Settings s) {
        phase = Phase.IDLE;
        nextChargeMs = System.currentTimeMillis() + s.cooldownMs();
    }

    @Override
    public boolean shouldEnd() {
        return phase == Phase.IDLE || StabilityManager.isInBreach(creature) || creature.isDead();
    }

    @Override
    public void end() {
        if (phase != Phase.IDLE) finish(settings.get());
        creature.setVelocity(Vec.ZERO);
    }
}
