package org.example.mmo.combat;

import net.minestom.server.entity.Entity;
import net.minestom.server.entity.LivingEntity;
import net.minestom.server.entity.damage.Damage;
import net.minestom.server.entity.metadata.projectile.AbstractArrowMeta;
import net.minestom.server.event.Event;
import net.minestom.server.event.EventNode;
import net.minestom.server.event.entity.projectile.ProjectileCollideWithEntityEvent;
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

            // Compute damage via CombatEngine
            double finalDamage = CombatEngine.computeProjectileDamage(attacker, victim, baseDamage, isCritical);
            
            // Apply damage
            // We use a specific damage type to indicate projectile, but Minestom's Damage.fromEntity is generic.
            // Ideally we'd create a custom DamageType, but for now:
            Damage damage = Damage.fromEntity(attacker, (float) finalDamage);
            victim.damage(damage);
            
            // Remove projectile on hit (usually handled by the event, but good to ensure)
            projectile.remove();
        });
    }
}
