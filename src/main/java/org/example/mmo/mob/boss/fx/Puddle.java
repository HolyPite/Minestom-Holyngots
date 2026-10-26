package org.example.mmo.mob.boss.fx;

import net.kyori.adventure.key.Key;
import net.minestom.server.color.Color;
import net.minestom.server.coordinate.Pos;
import net.minestom.server.entity.LivingEntity;
import net.minestom.server.entity.Player;
import net.minestom.server.entity.attribute.Attribute;
import net.minestom.server.entity.attribute.AttributeModifier;
import net.minestom.server.entity.attribute.AttributeOperation;
import net.minestom.server.entity.damage.Damage;
import net.minestom.server.instance.Instance;
import net.minestom.server.network.packet.server.play.ParticlePacket;
import net.minestom.server.particle.Particle;
import org.example.mmo.combat.mechanic.damage.DamageElement;
import org.example.mmo.combat.mechanic.damage.DamageType;
import org.example.mmo.combat.ui.FloatingCombatText;
import org.example.mmo.combat.ui.HitQuality;
import org.example.mmo.player.death.PlayerDeathService;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/** A puddle of Ichon on the ground: players standing in it are slowed and take a little damage every second. */
public final class Puddle implements BossFx {

    private static final Key SLOW = Key.key("holyngots", "ichon_puddle");
    private static final Particle GOO = Particle.DUST.withProperties(new Color(0x9BC53D), 1.4f);

    private final Instance instance;
    private final LivingEntity source;
    private final Pos center;
    private final double radius;
    private final int lifeTicks;
    private final double slow;
    private final double damagePerSecond;
    private final Set<UUID> slowed = new HashSet<>();
    private int ticks;

    public Puddle(Instance instance, LivingEntity source, Pos center, double radius, int lifeTicks, double slow, double damagePerSecond) {
        this.instance = instance;
        this.source = source;
        this.center = center;
        this.radius = radius;
        this.lifeTicks = lifeTicks;
        this.slow = slow;
        this.damagePerSecond = damagePerSecond;
    }

    @Override
    public boolean tick() {
        if (++ticks > lifeTicks) return false;
        if (ticks % 5 == 1) {
            instance.sendGroupedPacket(new ParticlePacket(GOO, center.x(), center.y() + 0.1, center.z(),
                    (float) radius * 0.5f, 0.02f, (float) radius * 0.5f, 0, (int) (radius * radius * 4)));
        }
        for (Player p : instance.getPlayers()) {
            boolean in = !PlayerDeathService.isDying(p) && p.getPosition().distanceSquared(center) <= radius * radius
                    && Math.abs(p.getPosition().y() - center.y()) < 1.2;
            var speed = p.getAttribute(Attribute.MOVEMENT_SPEED);
            if (in && slowed.add(p.getUuid())) {
                speed.removeModifier(SLOW);
                speed.addModifier(new AttributeModifier(SLOW, -slow, AttributeOperation.ADD_MULTIPLIED_TOTAL));
            } else if (!in && slowed.remove(p.getUuid())) {
                speed.removeModifier(SLOW);
            }
            if (in && ticks % 20 == 0 && damagePerSecond > 0 && !p.isInvulnerable()) {
                FloatingCombatText.showDamage(p, (float) damagePerSecond, DamageType.MAGICAL, DamageElement.NEUTRAL, HitQuality.NORMAL, false);
                p.damage(Damage.fromEntity(source, (float) damagePerSecond));
            }
        }
        return true;
    }

    @Override
    public void remove() {
        for (Player p : instance.getPlayers()) {
            if (slowed.remove(p.getUuid())) p.getAttribute(Attribute.MOVEMENT_SPEED).removeModifier(SLOW);
        }
        slowed.clear();
    }
}
