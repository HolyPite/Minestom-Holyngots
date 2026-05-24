package org.example.mmo.item.power.powers;

import net.kyori.adventure.key.Key;
import net.minestom.server.coordinate.Pos;
import net.minestom.server.entity.LivingEntity;
import net.minestom.server.entity.attribute.Attribute;
import net.minestom.server.entity.attribute.AttributeOperation;
import net.minestom.server.instance.Instance;
import net.minestom.server.particle.Particle;
import org.example.mmo.combat.util.HealthUtils;
import org.example.mmo.gem.GemBuffs;
import org.example.mmo.item.power.PowerId;
import org.example.mmo.item.skill.Power;
import org.example.mmo.item.skill.PowerContext;
import org.example.mmo.item.skill.PowerParameters;
import org.example.utils.TKit;

/**
 * Gem active/triggered — a temporary surge: bonus {@code ATTACK} and movement speed (attribute
 * modifiers, honoured by the custom combat engine), gated on a low-HP threshold. No vanilla
 * STRENGTH/SPEED potions; rage particles for feedback.
 */
@PowerId(GemFrenzyPower.ID)
public final class GemFrenzyPower implements Power {

    public static final String ID = "gem:frenzy";
    private static final Key ATTACK_KEY = Key.key("holyngots", "gem_frenzy_attack");
    private static final Key SPEED_KEY = Key.key("holyngots", "gem_frenzy_speed");

    @Override
    public void execute(PowerContext context, PowerParameters parameters) {
        LivingEntity entity = context.entity();
        if (entity == null) return;

        double threshold = clamp(parameters.get("threshold_ratio", 0.5), 0.0, 1.0);
        float maxHealth = HealthUtils.resolveMaxHealth(entity);
        if (maxHealth <= 0f) return;
        if (entity.getHealth() / maxHealth > threshold) return;

        double attackBonus = parameters.get("attack_bonus", 8.0);
        double speedPercent = parameters.get("speed_percent", 0.20);
        int durationTicks = (int) Math.max(20, parameters.get("duration_ticks", 100));

        GemBuffs.applyTemporary(entity, Attribute.ATTACK_DAMAGE, ATTACK_KEY, attackBonus,
                AttributeOperation.ADD_VALUE, durationTicks);
        GemBuffs.applyTemporary(entity, Attribute.MOVEMENT_SPEED, SPEED_KEY, speedPercent,
                AttributeOperation.ADD_MULTIPLIED_TOTAL, durationTicks);

        Instance instance = entity.getInstance();
        if (instance != null) {
            Pos pos = entity.getPosition().add(0, 1.2, 0);
            TKit.spawnParticles(instance, Particle.ANGRY_VILLAGER, pos, 0.4f, 0.6f, 0.4f, 0.0f, 12);
        }
    }

    private static double clamp(double value, double min, double max) {
        if (Double.isNaN(value)) return min;
        return Math.max(min, Math.min(max, value));
    }
}
