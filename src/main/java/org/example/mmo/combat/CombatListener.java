package org.example.mmo.combat;

import net.minestom.server.coordinate.Pos;
import net.minestom.server.coordinate.Vec;
import net.minestom.server.entity.Entity;
import net.minestom.server.entity.LivingEntity;
import net.minestom.server.entity.Player;
import net.minestom.server.entity.damage.Damage;
import net.minestom.server.event.Event;
import net.minestom.server.event.EventNode;
import net.minestom.server.event.entity.EntityAttackEvent;
import net.minestom.server.event.player.PlayerHandAnimationEvent;
import net.minestom.server.event.trait.EntityEvent;
import net.minestom.server.event.entity.EntityDamageEvent;
import net.minestom.server.instance.Instance;
import net.minestom.server.network.packet.server.play.ParticlePacket;
import net.minestom.server.particle.Particle;
import org.example.mmo.combat.history.DamageTracker;
import org.example.mmo.combat.mechanic.AttackSpeedManager;
import org.example.mmo.combat.ui.FloatingCombatText;
import org.example.mmo.combat.util.CombatFeedback;
import org.example.mmo.combat.util.HealthUtils;
import org.example.mmo.combat.util.StatUtils;
import org.example.mmo.combat.util.KnockbackUtils;
import org.example.mmo.item.GameItem;
import org.example.mmo.item.ItemUtils;
import org.example.mmo.item.datas.StatType;

import java.util.ArrayList;
import java.util.List;

public class CombatListener {

    public static void init(EventNode<Event> events) {

        EventNode<EntityEvent> entityNode = events.findChildren("entityNode", EntityEvent.class).getFirst();

        // --- 1. Player Cleave Attack (Left Click) ---
        events.addListener(PlayerHandAnimationEvent.class, event -> {
            Player player = event.getPlayer();
            if (event.getHand() != net.minestom.server.entity.PlayerHand.MAIN) return;

            // Cooldown / Charge check
            double charge = AttackSpeedManager.getCharge(player);
            if (charge < 0.2) return; // Prevent spamming

            // Execute Attack
            AttackSpeedManager.markAttack(player);
            performCleaveAttack(player, charge);
        });

        // --- 2. Mob vs Player (Classic EntityAttack) ---
        entityNode.addListener(EntityAttackEvent.class, evt -> {
            Entity damager = evt.getEntity();
            Entity target = evt.getTarget();

            // Ignore Player attacks here because they are handled by Cleave
            if (damager instanceof Player) return;

            if (!(damager instanceof LivingEntity attacker) || !(target instanceof LivingEntity victim)) return;

            if (victim.isInvulnerable()) return;

            CombatResult result = CombatEngine.calculateDamage(attacker, victim);

            if (!result.isHit()) {
                CombatFeedback.showDodge(victim);
                return;
            }

            if (result.isCrit()) {
                CombatFeedback.showCrit(attacker, victim);
            }

            if (result.knockbackStrength() > 0) {
                KnockbackUtils.apply(attacker, victim, result.knockbackStrength());
            }

            Damage damage = Damage.fromEntity(attacker, (float) result.damage());
            victim.damage(damage);
        });

        // --- 3. Damage Application & Feedback ---
        entityNode.addListener(EntityDamageEvent.class, event -> {
            if (!(event.getEntity() instanceof LivingEntity victim)) {
                return;
            }
            Damage damage = event.getDamage();
            if (damage == null || damage.getAmount() <= 0f || event.isCancelled()) {
                return;
            }
            DamageTracker.recordDamage(victim, damage);
            Entity attackerEntity = damage.getAttacker();

            if (damage.getAmount() > 0f) {
                float maxHealth = HealthUtils.resolveMaxHealth(victim);
                float currentHealth = Math.max(0f, victim.getHealth());
                LivingEntity livingAttacker = attackerEntity instanceof LivingEntity living ? living : null;
                CombatFeedback.showHit(livingAttacker, victim, damage.getAmount(), currentHealth, maxHealth, damage.getType());
                FloatingCombatText.showDamage(victim, damage.getAmount(), damage.getType());
                if (!(victim instanceof Player)) {
                    HealthUtils.updateHealthBar(victim);
                }
            }

            if (attackerEntity instanceof LivingEntity attacker) {
                double lifesteal = StatUtils.getTotal(attacker, StatType.LIFESTEAL) / 100.0;
                if (lifesteal > 0) {
                    double heal = damage.getAmount() * lifesteal;
                    if (heal > 0) {
                        HealthUtils.heal(attacker, heal);
                        CombatFeedback.showHeal(attacker, heal);
                        FloatingCombatText.showHeal(attacker, heal);
                    }
                }
            }
        });
    }

    private static void performCleaveAttack(Player attacker, double charge) {
        Instance instance = attacker.getInstance();
        if (instance == null) return;

        // 1. Determine Attack Shape (Item + Stats)
        double range = 3.5;
        double angle = 70.0;

        GameItem item = ItemUtils.resolve(attacker.getItemInMainHand());
        if (item != null) {
            range = item.attackShape().range();
            angle = item.attackShape().angle();
        }

        // Apply Stats Bonuses
        range += StatUtils.getTotal(attacker, StatType.ATTACK_RANGE);
        angle += StatUtils.getTotal(attacker, StatType.ATTACK_ANGLE);
        
        // Clamp angle
        angle = Math.max(0, Math.min(360, angle));

        Pos eyePos = attacker.getPosition().add(0, attacker.getEyeHeight(), 0);
        Vec lookDir = attacker.getPosition().direction();

        // Visual Feedback (Swipe particle)
        // Adjust particle position based on range? Maybe later.
        spawnSwipeParticle(attacker, eyePos, lookDir);

        // Find targets in cone
        List<LivingEntity> targets = new ArrayList<>();
        final double finalRange = range;
        final double finalAngle = angle;

        instance.getNearbyEntities(attacker.getPosition(), range).forEach(entity -> {
            if (entity == attacker) return;
            if (!(entity instanceof LivingEntity living)) return;
            if (living.isDead()) return;
            
            // Cone check
            Vec toTarget = entity.getPosition().add(0, living.getEyeHeight()/2, 0).sub(eyePos).asVec();
            
            // Distance check (already done by getNearbyEntities somewhat, but let's be precise)
            // getNearbyEntities uses a bounding box, so spherical check is good
            if (toTarget.lengthSquared() > finalRange * finalRange) return;

            double angleToTarget = Math.toDegrees(Math.acos(toTarget.normalize().dot(lookDir)));
            
            if (angleToTarget <= finalAngle / 2.0) {
                targets.add(living);
            }
        });

        // Apply Damage
        for (LivingEntity victim : targets) {
            if (victim.isInvulnerable()) continue;
            
            // Compute damage with the pre-calculated charge
            CombatResult result = CombatEngine.calculateDamageWithCharge(attacker, victim, charge);

            if (!result.isHit()) {
                CombatFeedback.showDodge(victim);
                continue;
            }

            if (result.isCrit()) {
                CombatFeedback.showCrit(attacker, victim);
            }

            if (result.knockbackStrength() > 0) {
                KnockbackUtils.apply(attacker, victim, result.knockbackStrength());
            }

            Damage damage = Damage.fromEntity(attacker, (float) result.damage());
            victim.damage(damage);
        }
    }

    private static void spawnSwipeParticle(Player player, Pos origin, Vec direction) {
        // Simple sweep particle effect
        Pos particlePos = origin.add(direction.mul(1.5));
        // Minestom particle packet
         player.getInstance().sendGroupedPacket(new ParticlePacket(
                Particle.SWEEP_ATTACK,
                particlePos.x(), particlePos.y(), particlePos.z(),
                (float) direction.x(), (float) direction.y(), (float) direction.z(),
                0, 1
        ));
    }
}