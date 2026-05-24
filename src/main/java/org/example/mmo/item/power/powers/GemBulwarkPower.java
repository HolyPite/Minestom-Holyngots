package org.example.mmo.item.power.powers;

import net.kyori.adventure.key.Key;
import net.minestom.server.coordinate.Pos;
import net.minestom.server.entity.LivingEntity;
import net.minestom.server.entity.attribute.Attribute;
import net.minestom.server.entity.attribute.AttributeOperation;
import net.minestom.server.instance.Instance;
import net.minestom.server.particle.Particle;
import org.example.mmo.gem.GemBuffs;
import org.example.mmo.item.power.PowerId;
import org.example.mmo.item.skill.Power;
import org.example.mmo.item.skill.PowerContext;
import org.example.mmo.item.skill.PowerParameters;
import org.example.utils.TKit;

/**
 * Gem active — a temporary {@code ARMOR} boost (read by the custom combat engine via StatUtils),
 * plus a protective particle shimmer. No vanilla RESISTANCE potion.
 */
@PowerId(GemBulwarkPower.ID)
public final class GemBulwarkPower implements Power {

    public static final String ID = "gem:bulwark";
    private static final Key MODIFIER_KEY = Key.key("holyngots", "gem_bulwark_armor");

    @Override
    public void execute(PowerContext context, PowerParameters parameters) {
        LivingEntity entity = context.entity();
        if (entity == null) return;

        double armorBonus = parameters.get("armor_bonus", 30.0);
        int durationTicks = (int) Math.max(20, parameters.get("duration_ticks", 100));

        GemBuffs.applyTemporary(entity, Attribute.ARMOR, MODIFIER_KEY, armorBonus,
                AttributeOperation.ADD_VALUE, durationTicks);

        Instance instance = entity.getInstance();
        if (instance != null) {
            Pos pos = entity.getPosition().add(0, 1.0, 0);
            TKit.spawnParticles(instance, Particle.END_ROD, pos, 0.5f, 0.9f, 0.5f, 0.02f, 35);
        }
    }
}
