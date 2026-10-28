package org.example.mmo.combat;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.sound.Sound;
import net.kyori.adventure.key.Key;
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
import org.example.mmo.group.GroupService;
import org.example.mmo.mob.boss.fx.HitBox;
import org.example.mmo.combat.history.DamageTracker;
import org.example.mmo.combat.mechanic.AttackSpeedManager;
import org.example.mmo.combat.ui.CombatFx;
import org.example.mmo.combat.ui.FloatingCombatText;
import org.example.mmo.combat.mechanic.DodgeService;
import org.example.mmo.combat.mechanic.RiposteBuff;
import org.example.mmo.combat.ui.HitQuality;
import org.example.mmo.combat.util.CombatFeedback;
import org.example.mmo.combat.util.HealthUtils;
import org.example.mmo.combat.util.StatUtils;
import org.example.mmo.combat.mechanic.damage.DamageElement;
import org.example.mmo.combat.mechanic.damage.DamageType;
import org.example.mmo.mob.MobRegistry;
import org.example.mmo.mob.MobMetadataKeys;
import org.example.mmo.mob.MobArchetype;
import org.example.mmo.combat.util.KnockbackUtils;
import org.example.mmo.combat.mechanic.HitImmunity;
import org.example.mmo.combat.mechanic.StabilityManager;
import org.example.mmo.commands.DebugCombatCommand;
import org.example.mmo.item.GameItem;
import org.example.mmo.item.ItemUtils;
import org.example.mmo.item.datas.StatType;
import org.example.mmo.player.death.PlayerDeathService;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

public class CombatListener {
    
    private static final double ATTACK_RANGE = 3.5;
    private static final double ATTACK_FOV = 70.0; // degrees

    public static void init(EventNode<Event> events) {

        EventNode<EntityEvent> entityNode = events.findChildren("entityNode", EntityEvent.class).getFirst();

        // --- 1. Player Cleave Attack (Left Click) ---
        events.addListener(PlayerHandAnimationEvent.class, event -> {
            Player player = event.getPlayer();
            if (event.getHand() != net.minestom.server.entity.PlayerHand.MAIN) return;
            if (PlayerDeathService.isDying(player)) return;

            // Cooldown / Charge check
            double charge = AttackSpeedManager.getCharge(player);
            if (charge < 0.2) return; // Prevent spamming
            if (DodgeService.consumeRiposte(player)) charge = 1.0; // perfect-dodge riposte → PERFECT band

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
            if (StabilityManager.isInBreach(attacker)) return;   // guard broken: no attacks

            // Skip attacks fired in the same tick the attacker died — prevents post-mortem hits.
            if (attacker.isDead() || attacker.isRemoved()) return;
            if (victim.isDead() || victim.isRemoved()) return;
            // Dying player (death-countdown state) is untouchable.
            if (victim instanceof Player p && PlayerDeathService.isDying(p)) return;

            // Visible swing — Minestom's MeleeAttackGoal doesn't send the animation by default.
            attacker.swingMainHand();

            if (victim.isInvulnerable() || HitImmunity.immune(victim)) return;

            MobArchetype archetype = MobRegistry.get(attacker.getTag(MobMetadataKeys.ARCHETYPE_ID));
            DamageType meleeType = archetype != null ? archetype.meleeDamageType() : DamageType.PHYSICAL;
            DamageElement meleeElement = archetype != null ? archetype.meleeElement() : DamageElement.NEUTRAL;
            CombatResult result = CombatEngine.calculateDamage(attacker, victim, meleeType, meleeElement);
            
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

            // Mob attacks surface NORMAL timing — the mob's attack-speed cycle doesn't reflect player skill.
            FloatingCombatText.showDamage(victim, (float) result.damage(),
                    meleeType, meleeElement, HitQuality.NORMAL, result.isCrit());
            CombatFx.playImpact(victim.getInstance(), victim.getPosition(),
                    meleeType, meleeElement, result.isCrit());

            victim.damage(damage);
            HitImmunity.hit(victim);
            if (archetype != null) archetype.onMeleeHit().ifPresent(hook -> hook.accept(attacker, victim));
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

            // Killing-blow flourish — event fires before HP mutates, so subtract here.
            if (victim.getHealth() - damage.getAmount() <= 0f) {
                FloatingCombatText.showKill(victim);
            }

            if (attackerEntity instanceof LivingEntity attacker) {
                // Garde: player melee Impact is applied in performCleaveAttack (timing-scaled);
                // here only mobs and projectiles.
                boolean playerMelee = attacker instanceof Player && damage.getSource() == attacker;
                double stabilityBreak = playerMelee ? 0 : StatUtils.getTotal(attacker, StatType.STABILITY_BREAK);
                if (stabilityBreak > 0) {
                    StabilityManager.applyStabilityDamage(victim, stabilityBreak, attacker);
                }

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

        // 0. Interaction Check (Prevent attacking when looking at NPC)
        // Raycast to check if we are looking at an interactive entity
        Entity target = attacker.getLineOfSightEntity(3.5, entity -> entity != attacker);
        if (target != null) {
            // Check for NPC tag
            if (target.hasTag(net.minestom.server.tag.Tag.String("quest_npc_id"))) {
                return;
            }
        }

        // 1. Determine Attack Shape & Type (Item + Stats)
        double range = 3.5;
        double angle = 70.0;
        DamageType type = DamageType.PHYSICAL;
        DamageElement element = DamageElement.NEUTRAL;

        GameItem item = ItemUtils.resolve(attacker.getItemInMainHand());
        if (item != null) {
            range = item.attackShape().range();
            angle = item.attackShape().angle();
            type = item.damageType;
            element = item.damageElement;
        }

        // Apply Stats Bonuses
        range += StatUtils.getTotal(attacker, StatType.ATTACK_RANGE);
        angle += StatUtils.getTotal(attacker, StatType.ATTACK_ANGLE);
        
        // Clamp angle
        angle = Math.max(0, Math.min(360, angle));

        Pos eyePos = attacker.getPosition().add(0, attacker.getEyeHeight(), 0);
        Vec lookDir = attacker.getPosition().direction();

        // Find targets in cone — done BEFORE feedback so empty swings (void / block break / block place)
        // don't trigger the sweep particle + sound.
        List<LivingEntity> targets = new ArrayList<>();
        final double finalRange = range;
        final double finalAngle = angle;

        instance.getNearbyEntities(attacker.getPosition(), range).forEach(entity -> {
            if (entity == attacker) return;
            if (!(entity instanceof LivingEntity living)) return;
            if (GroupService.areMates(attacker, entity)) return;
            if (living.isDead()) return;

            Vec toTarget = entity.getPosition().add(0, living.getEyeHeight()/2, 0).sub(eyePos).asVec();
            if (toTarget.lengthSquared() > finalRange * finalRange) return;

            double angleToTarget = Math.toDegrees(Math.acos(toTarget.normalize().dot(lookDir)));
            if (angleToTarget <= finalAngle / 2.0) {
                targets.add(living);
            }
        });

        // A struck hitbox (a boss's weak point, a Nœud) relays the hit to its owner, with its factors.
        HitBox aimed = HitBox.consumeAim(attacker);
        if (aimed != null && !targets.contains(aimed.owner()) && !GroupService.areMates(attacker, aimed.owner())) {
            targets.add(aimed.owner());
        }

        if (targets.isEmpty()) {
            return;
        }

        // Sweep feedback — only when the swing actually has someone to hit.
        spawnSwipeParticle(attacker, eyePos, lookDir, element.getParticle());

        String swingSound = "entity.player.attack.sweep";
        float swingPitch = 1.0f;
        if (item != null && item.attackSounds != null) {
            swingSound = item.attackSounds.swingId();
            swingPitch = item.attackSounds.swingPitch();
        }
        playSoundWithVariation(instance, eyePos, swingSound, swingPitch, 1.0f);

        // Contre-Taille: one armed bonus applies to every victim of this swing.
        RiposteBuff.Bonus riposte = RiposteBuff.consume(attacker);

        // Apply Damage
        for (LivingEntity victim : targets) {
            if (victim.isInvulnerable()) continue;
            
            // Compute damage with the pre-calculated charge and item properties
            CombatResult result = CombatEngine.calculateDamageWithCharge(attacker, victim, type, element, charge);

            // Debug Logs
            if (result.debugLogs() != null) {
                if (attacker instanceof Player p && Boolean.TRUE.equals(p.getTag(DebugCombatCommand.DEBUG_COMBAT_TAG))) {
                    for (String log : result.debugLogs()) {
                        attacker.sendMessage(Component.text(log, NamedTextColor.DARK_GRAY));
                    }
                }
            }

            if (!result.isHit()) {
                CombatFeedback.showDodge(victim);
                continue;
            }
            
            // Hit Sound
            String hitSound = "entity.player.attack.strong";
            float hitPitch = 1.0f;
            if (item != null && item.attackSounds != null) {
                hitSound = item.attackSounds.hitId();
                hitPitch = item.attackSounds.hitPitch();
            }
            playSoundWithVariation(instance, victim.getPosition(), hitSound, hitPitch, 1.0f);

            if (result.isCrit()) {
                CombatFeedback.showCrit(attacker, victim);
            }

            if (result.knockbackStrength() > 0) {
                KnockbackUtils.apply(attacker, victim, result.knockbackStrength());
            }

            boolean weakPoint = aimed != null && victim == aimed.owner();
            StabilityManager.applyStabilityDamage(victim,
                    StabilityManager.meleeImpact(attacker, charge) * (weakPoint ? aimed.impactFactor() : 1), attacker);
            double dealt = result.damage() * (weakPoint ? aimed.damageFactor() : 1);
            if (riposte != null) {
                dealt *= riposte.damageMultiplier();
                StabilityManager.applyStabilityDamage(victim, riposte.stabilityDamage());
            }
            Damage damage = Damage.fromEntity(attacker, (float) dealt);

            FloatingCombatText.showDamage(victim, (float) dealt,
                    type, element, result.hitQuality(), result.isCrit());
            CombatFx.playImpact(instance, victim.getPosition(), type, element, result.isCrit());

            victim.damage(damage);
        }
    }

    private static void spawnSwipeParticle(Player player, Pos origin, Vec direction, Particle particle) {
        // Simple sweep particle effect
        Pos particlePos = origin.add(direction.mul(1.5));
        // Minestom particle packet
         player.getInstance().sendGroupedPacket(new ParticlePacket(
                particle,
                particlePos.x(), particlePos.y(), particlePos.z(),
                (float) direction.x(), (float) direction.y(), (float) direction.z(),
                0, 1
        ));
    }
    
    private static void playSoundWithVariation(Instance instance, Pos pos, String id, float pitch, float volume) {
        float finalPitch = pitch * (0.9f + ThreadLocalRandom.current().nextFloat() * 0.2f);
        instance.playSound(Sound.sound(Key.key(id), Sound.Source.PLAYER, volume, finalPitch), pos.x(), pos.y(), pos.z());
    }
}