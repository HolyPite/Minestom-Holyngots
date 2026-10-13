package org.example.mmo.item.power.powers;

import net.kyori.adventure.key.Key;
import net.kyori.adventure.sound.Sound;
import net.minestom.server.coordinate.Pos;
import net.minestom.server.coordinate.Vec;
import net.minestom.server.entity.LivingEntity;
import net.minestom.server.entity.Player;
import net.minestom.server.instance.Instance;
import net.minestom.server.network.packet.server.play.ParticlePacket;
import net.minestom.server.particle.Particle;
import org.example.mmo.combat.mechanic.StabilityManager;
import org.example.mmo.item.power.PowerId;
import org.example.mmo.item.skill.Power;
import org.example.mmo.item.skill.PowerContext;
import org.example.mmo.item.skill.PowerParameters;

/**
 * Radial shockwave: pushes every non-player living entity in {@code radius} away from the caster
 * and deals Stability damage. No HP damage — it's a space-making tool.
 */
@PowerId(ShockwavePower.ID)
public final class ShockwavePower implements Power {

    public static final String ID = "core:shockwave";
    private static final Sound BOOM = Sound.sound(Key.key("item.mace.smash_ground_heavy"), Sound.Source.PLAYER, 1.0f, 0.9f);

    @Override
    public void execute(PowerContext context, PowerParameters parameters) {
        LivingEntity caster = context.entity();
        Instance instance = caster == null ? null : caster.getInstance();
        if (instance == null) return;

        double radius = parameters.get("radius", 4.0);
        double push = parameters.get("push", 14.0);          // horizontal blocks/s
        double lift = parameters.get("lift", 5.0);           // vertical blocks/s
        double stability = parameters.get("stability_damage", 40.0);

        Pos center = caster.getPosition();
        instance.getNearbyEntities(center, radius).forEach(entity -> {
            if (entity == caster || entity instanceof Player) return;
            if (!(entity instanceof LivingEntity living) || living.isDead()) return;
            Vec away = entity.getPosition().sub(center).asVec().withY(0);
            if (away.lengthSquared() < 1e-4) away = center.direction().withY(0);
            away = away.normalize();
            living.setVelocity(new Vec(away.x() * push, lift, away.z() * push));
            StabilityManager.applyStabilityDamage(living, stability);
        });

        instance.playSound(BOOM, center.x(), center.y(), center.z());
        int points = 24;
        for (int i = 0; i < points; i++) {
            double angle = 2 * Math.PI * i / points;
            instance.sendGroupedPacket(new ParticlePacket(Particle.CLOUD,
                    center.x() + Math.cos(angle) * radius * 0.6, center.y() + 0.2, center.z() + Math.sin(angle) * radius * 0.6,
                    (float) Math.cos(angle) * 0.4f, 0f, (float) Math.sin(angle) * 0.4f, 0.15f, 0));
        }
    }
}
