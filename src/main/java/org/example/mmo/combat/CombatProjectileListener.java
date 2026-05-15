package org.example.mmo.combat;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.minestom.server.entity.Entity;
import net.minestom.server.entity.LivingEntity;
import net.minestom.server.entity.Player;
import net.minestom.server.entity.damage.Damage;
import net.minestom.server.entity.metadata.projectile.AbstractArrowMeta;
import net.minestom.server.event.Event;
import net.minestom.server.event.EventNode;
import net.minestom.server.event.entity.projectile.ProjectileCollideWithEntityEvent;
import net.minestom.server.tag.Tag;
import org.example.mmo.combat.mechanic.damage.DamageElement;
import org.example.mmo.combat.mechanic.damage.DamageType;
import org.example.mmo.combat.util.CombatFeedback;
import org.example.mmo.combat.util.KnockbackUtils;
import org.example.mmo.commands.DebugCombatCommand;
import org.example.mmo.mob.projectile.AbstractMobProjectile;

public class CombatProjectileListener {

    public static void init(EventNode<Event> events) {
        events.addListener(ProjectileCollideWithEntityEvent.class, event -> {
            if (!(event.getEntity() instanceof AbstractMobProjectile projectile)) {
                return;
            }
            Entity target = event.getTarget();
            if (!(target instanceof LivingEntity victim)) {
                return;
            }

            Entity shooter = projectile.getShooter();
            if (!(shooter instanceof LivingEntity attacker)) {
                return;
            }
            
            // Prevent self-damage if the projectile hits the shooter immediately
            if (attacker == victim) return;

            // Invulnerability check
            if (victim.isInvulnerable()) return;

            double baseDamage = projectile.getBaseDamage();
            boolean isCritical = false;
            if (projectile.getEntityMeta() instanceof AbstractArrowMeta arrowMeta) {
                isCritical = arrowMeta.isCritical();
            }
            
            // Retrieve Type and Element from tags (Default to Physical/Neutral if missing)
            String typeName = projectile.getTag(Tag.String("damageType"));
            String elementName = projectile.getTag(Tag.String("damageElement"));
            
            DamageType type = DamageType.PHYSICAL;
            DamageElement element = DamageElement.NEUTRAL;
            
            if (typeName != null) {
                try { type = DamageType.valueOf(typeName); } catch (IllegalArgumentException ignored) {}
            }
            if (elementName != null) {
                try { element = DamageElement.valueOf(elementName); } catch (IllegalArgumentException ignored) {}
            }

            // Compute damage via CombatEngine — bonusStats are typically the consumed ammo's stats.
            CombatResult result = CombatEngine.calculateProjectileDamage(attacker, victim, baseDamage, isCritical, type, element, projectile.getBonusStats());
            
            // Debug Logs
            if (result.debugLogs() != null && shooter instanceof Player player) {
                if (Boolean.TRUE.equals(player.getTag(DebugCombatCommand.DEBUG_COMBAT_TAG))) {
                    for (String log : result.debugLogs()) {
                        player.sendMessage(Component.text(log, NamedTextColor.DARK_GRAY));
                    }
                }
            }
            
            if (!result.isHit()) {
                CombatFeedback.showDodge(victim);
                // Even if dodged, projectile should be removed? 
                // Usually yes, it hit but did nothing.
                projectile.remove();
                return;
            }

            if (result.isCrit()) {
                CombatFeedback.showCrit(attacker, victim);
            }

            if (result.knockbackStrength() > 0) {
                KnockbackUtils.apply(attacker, victim, result.knockbackStrength());
            }

            // Apply damage
            Damage damage = Damage.fromEntity(attacker, (float) result.damage());
            victim.damage(damage);
            
            // Remove projectile on hit (usually handled by the event, but good to ensure)
            projectile.remove();
        });
    }
}
