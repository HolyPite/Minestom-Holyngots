package org.example.mmo.mob.ai.goal;

import net.minestom.server.entity.Entity;
import net.minestom.server.entity.EntityCreature;
import net.minestom.server.entity.LivingEntity;
import net.minestom.server.entity.Player;
import net.minestom.server.entity.ai.GoalSelector;
import net.minestom.server.entity.damage.Damage;
import net.minestom.server.instance.Instance;
import net.minestom.server.network.packet.server.play.ParticlePacket;
import net.minestom.server.particle.Particle;
import org.example.mmo.combat.CombatEngine;
import org.example.mmo.combat.CombatResult;
import org.example.mmo.combat.mechanic.damage.DamageElement;
import org.example.mmo.combat.mechanic.damage.DamageType;
import org.example.mmo.combat.util.CombatFeedback;
import org.example.mmo.combat.util.KnockbackUtils;
import org.example.mmo.combat.mechanic.StabilityManager;
import org.example.mmo.mob.MobMetadataKeys;
import org.example.mmo.mob.ai.MobAi;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

public class TelegraphedAttackGoal extends GoalSelector {

    private final EntityCreature creature;
    private final double range;
    private final int windupTicks;
    private final int cooldownTicks;
    private final double damageMultiplier;
    private final MobAi.Targets targets;
    private final MobAi.Tracking tracking;

    private long lastAttackTime;
    private int stateTicks;
    private Phase phase = Phase.READY;

    private enum Phase {
        READY,
        WINDUP,
        RECOVER
    }

    public TelegraphedAttackGoal(EntityCreature creature, double range, int windupTicks, int cooldownTicks,
                                 double damageMultiplier, MobAi.Targets targets, MobAi.Tracking tracking) {
        super(creature);
        this.creature = creature;
        this.range = range;
        this.windupTicks = windupTicks;
        this.cooldownTicks = cooldownTicks;
        this.damageMultiplier = damageMultiplier;
        this.targets = targets;
        this.tracking = tracking;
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
        creature.getNavigator().setPathTo(null);

        // Initial facing: every mode anchors direction once at wind-up start.
        Entity target = creature.getTarget();
        if (target != null) {
            creature.lookAt(target);
        }

        sendWindupParticle();
    }

    @Override
    public void tick(long time) {
        // Dead mid-windup: abort so a killed mob doesn't land its committed strike.
        if (creature.isDead() || creature.isRemoved()) {
            phase = Phase.READY;
            return;
        }

        if (StabilityManager.isInBreach(creature)) {
            // Stun cancels the wind-up — forces recovery so the mob doesn't strike after recovering.
            if (phase == Phase.WINDUP) {
                phase = Phase.RECOVER;
                stateTicks = 0;
            }
            return;
        }

        if (phase == Phase.WINDUP) {
            // Direction update during wind-up depends on tracking mode.
            if (tracking != MobAi.Tracking.LOCKED) {
                Entity target = creature.getTarget();
                if (target != null) {
                    creature.lookAt(target);
                }
            }

            stateTicks++;

            if (stateTicks % 5 == 0) {
                sendWindupParticle();
            }

            if (stateTicks >= windupTicks) {
                // STRIKE mode: one last snap to the target right before the cone is resolved.
                if (tracking == MobAi.Tracking.STRIKE) {
                    Entity target = creature.getTarget();
                    if (target != null) {
                        creature.lookAt(target);
                    }
                }
                performStrike();
                phase = Phase.RECOVER;
                stateTicks = 0;
            }
        } else if (phase == Phase.RECOVER) {
            stateTicks++;
            if (stateTicks >= 10) { // 0.5s recovery freeze before another goal can take over
                phase = Phase.READY;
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
        if (creature.isDead() || creature.isRemoved()) return;

        creature.swingMainHand();

        Instance instance = creature.getInstance();
        if (instance != null) {
            var conePoint = creature.getPosition().add(0, 1, 0).add(creature.getPosition().direction().mul(1.5));
            instance.sendGroupedPacket(new ParticlePacket(
                    Particle.SWEEP_ATTACK,
                    conePoint.x(), conePoint.y(), conePoint.z(),
                    0, 0, 0,
                    0, 1
            ));
        }

        List<LivingEntity> victims = new ArrayList<>();
        if (instance != null) {
            instance.getNearbyEntities(creature.getPosition(), range).forEach(entity -> {
                if (entity == creature) return;
                if (!(entity instanceof LivingEntity living)) return;
                if (living.isDead() || living.isRemoved()) return;
                if (!matchesTargetFilter(living)) return;

                // 120° cone in front of the mob
                double angle = Math.toDegrees(Math.acos(
                        entity.getPosition().sub(creature.getPosition()).asVec().normalize()
                                .dot(creature.getPosition().direction())));

                if (angle < 60) {
                    victims.add(living);
                }
            });
        }

        for (LivingEntity victim : victims) {
            CombatResult result = CombatEngine.calculateDamage(creature, victim, DamageType.PHYSICAL, DamageElement.NEUTRAL);

            if (!result.isHit()) {
                CombatFeedback.showDodge(victim);
                continue;
            }

            if (result.isCrit()) {
                CombatFeedback.showCrit(creature, victim);
            }

            if (org.example.mmo.combat.mechanic.HitImmunity.immune(victim)) continue;
            float finalDamageAmount = (float) (result.damage() * damageMultiplier);
            Damage damage = Damage.fromEntity(creature, finalDamageAmount);
            victim.damage(damage);
            org.example.mmo.combat.mechanic.HitImmunity.hit(victim);

            if (result.knockbackStrength() > 0) {
                KnockbackUtils.apply(creature, victim, result.knockbackStrength());
            }
        }
    }

    private boolean matchesTargetFilter(LivingEntity victim) {
        return switch (targets) {
            case PLAYERS -> victim instanceof Player;
            case ALL -> true;
            case HOSTILE -> victim instanceof Player || !sameArchetype(creature, victim);
        };
    }

    private static boolean sameArchetype(LivingEntity a, LivingEntity b) {
        String aId = a.getTag(MobMetadataKeys.ARCHETYPE_ID);
        if (aId == null) return false;
        String bId = b.getTag(MobMetadataKeys.ARCHETYPE_ID);
        return Objects.equals(aId, bId);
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
