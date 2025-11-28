package org.example.mmo.mob.ai.goal;

import net.minestom.server.entity.Entity;
import net.minestom.server.entity.EntityCreature;
import net.minestom.server.entity.LivingEntity;
import net.minestom.server.entity.ai.GoalSelector;
import net.minestom.server.entity.damage.Damage;
import net.minestom.server.instance.Instance;
import net.minestom.server.network.packet.server.play.ParticlePacket;
import net.minestom.server.particle.Particle;
import net.minestom.server.utils.time.TimeUnit;
import org.example.mmo.combat.CombatEngine;
import org.example.mmo.combat.CombatResult;
import org.example.mmo.combat.mechanic.damage.DamageElement;
import org.example.mmo.combat.mechanic.damage.DamageType;
import org.example.mmo.combat.util.CombatFeedback;
import org.example.mmo.combat.util.KnockbackUtils;
import org.example.mmo.combat.mechanic.StabilityManager;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

public class TelegraphedAttackGoal extends GoalSelector {

    private final EntityCreature creature;
    private final double range;
    private final int windupTicks;
    private final int cooldownTicks;
    private final double damageMultiplier;

    private long lastAttackTime;
    private int stateTicks;
    private Phase phase = Phase.READY;

    private enum Phase {
        READY,
        WINDUP,
        RECOVER
    }

    public TelegraphedAttackGoal(EntityCreature creature, double range, int windupTicks, int cooldownTicks, double damageMultiplier) {
        super(creature);
        this.creature = creature;
        this.range = range;
        this.windupTicks = windupTicks;
        this.cooldownTicks = cooldownTicks;
        this.damageMultiplier = damageMultiplier;
    }

    @Override
    public boolean shouldStart() {
        if (System.currentTimeMillis() - lastAttackTime < cooldownTicks * 50L) {
            return false;
        }
        Entity target = creature.getTarget();
        if (target == null) return false;
        return creature.getDistanceSquared(target) <= range * range;
    }

    @Override
    public void start() {
        phase = Phase.WINDUP;
        stateTicks = 0;
        creature.getNavigator().setPathTo(null); // Stop moving
        
        // Visual cue for windup
        sendWindupParticle();
    }

    @Override
    public void tick(long time) {
        if (StabilityManager.isStunned(creature)) {
            // Stunned! Interrupt attack.
            if (phase == Phase.WINDUP) {
                // Maybe play interruption sound/particle?
                phase = Phase.RECOVER; // Force cooldown
                stateTicks = 0;
            }
            return;
        }

        if (phase == Phase.WINDUP) {
            // Rotate towards target
            Entity target = creature.getTarget();
            if (target != null) {
                creature.lookAt(target);
            }
            
            stateTicks++;
            
            // Continue particles?
            if (stateTicks % 5 == 0) {
                 sendWindupParticle();
            }

            if (stateTicks >= windupTicks) {
                performStrike();
                phase = Phase.RECOVER;
                stateTicks = 0;
            }
        } else if (phase == Phase.RECOVER) {
            stateTicks++;
            // Wait a bit before allowing movement again?
            // For now, we end the goal immediately after strike to let other goals (like RandomStroll or FollowTarget) take over if needed, 
            // but 'shouldStart' will prevent re-attack immediately due to cooldown.
            // Actually, let's end immediately after strike so the mob can move/chase again.
            // But typically, a heavy attack has a "recovery" period where the mob is stuck.
            if (stateTicks >= 10) { // 0.5s recovery freeze
                phase = Phase.READY; // Goal will end naturally next tick or via shouldEnd
            }
        }
    }

    @Override
    public boolean shouldEnd() {
        return phase == Phase.READY;
    }

    @Override
    public void end() {
        lastAttackTime = System.currentTimeMillis();
        phase = Phase.READY;
    }

    private void performStrike() {
        // 1. Visuals
        Instance instance = creature.getInstance();
        if (instance != null) {
            instance.sendGroupedPacket(new ParticlePacket(
                    Particle.SWEEP_ATTACK,
                    creature.getPosition().add(0, 1, 0).add(creature.getPosition().direction().mul(1.5)).x(),
                    creature.getPosition().add(0, 1, 0).add(creature.getPosition().direction().mul(1.5)).y(),
                    creature.getPosition().add(0, 1, 0).add(creature.getPosition().direction().mul(1.5)).z(),
                    0, 0, 0,
                    0, 1
            ));
        }

        // 2. Hitbox Check (Cone)
        List<LivingEntity> targets = new ArrayList<>();
        creature.getInstance().getNearbyEntities(creature.getPosition(), range).forEach(entity -> {
            if (entity == creature) return;
            if (!(entity instanceof LivingEntity living)) return;
            
            // Simple Cone
            double angle = Math.toDegrees(Math.acos(
                    entity.getPosition().sub(creature.getPosition()).asVec().normalize()
                            .dot(creature.getPosition().direction())));
            
            if (angle < 60) { // 120 degree cone
                targets.add(living);
            }
        });

        // 3. Damage
        for (LivingEntity victim : targets) {
            // Skip other mobs? Maybe not, let's have friendly fire for now or filter by faction later.
            // For now, just hit players or anything not the creature.
            
            // We need to bypass the standard attack because we are not "clicking" them.
            // Use CombatEngine to calculate damage based on mob stats.
            CombatResult result = CombatEngine.calculateDamage(creature, victim, DamageType.PHYSICAL, DamageElement.NEUTRAL);

            if (!result.isHit()) {
                CombatFeedback.showDodge(victim);
                continue;
            }

            if (result.isCrit()) {
                CombatFeedback.showCrit(creature, victim);
            }

            // Apply multiplier for this heavy attack
            float finalDamageAmount = (float) (result.damage() * damageMultiplier);
            
            Damage damage = Damage.fromEntity(creature, finalDamageAmount);
            victim.damage(damage);
            
            // Knockback
            if (result.knockbackStrength() > 0) {
                // Heavy attack might have bonus knockback? Let's stick to stats for now.
                 KnockbackUtils.apply(creature, victim, result.knockbackStrength());
            }
        }
    }

    private void sendWindupParticle() {
        Instance instance = creature.getInstance();
        if (instance != null) {
            instance.sendGroupedPacket(new ParticlePacket(
                    Particle.ANGRY_VILLAGER,
                    creature.getPosition().x(),
                    creature.getPosition().y() + 2.2,
                    creature.getPosition().z(),
                    0.5f, 0.2f, 0.5f,
                    0, 3
            ));
        }
    }
}
