package org.example.mmo.mob.boss.attack;

import net.minestom.server.coordinate.Pos;
import net.minestom.server.coordinate.Vec;
import net.minestom.server.entity.Player;
import net.minestom.server.particle.Particle;
import org.example.mmo.mob.boss.BossAttack;
import org.example.mmo.mob.boss.BossFight;
import org.example.mmo.mob.boss.GardienTuning;
import org.example.mmo.mob.boss.fx.Telegraph;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * Le Martèlement: both fists on the ground, then a ring that widens around the boss. It hits players on the
 * ground when it passes them: jump over it or dodge through it — backing away is no use.
 */
public final class Slam extends BossAttack {

    private static final int RECOVER = 8;

    private final Supplier<GardienTuning.Slam> settings;
    private final Set<UUID> hit = new HashSet<>();
    private Pos center;
    private int windup;
    private int ticks;

    public Slam(Supplier<GardienTuning.Slam> settings) {
        super("martelement");
        this.settings = settings;
    }

    @Override
    public double cooldownSeconds() {
        return settings.get().cooldownSeconds;
    }

    @Override
    public int weight() {
        return 2;
    }

    @Override
    public boolean usable(BossFight f, Player target) {
        return f.distance(target) <= settings.get().useRange;
    }

    @Override
    public void start(BossFight f, Player target) {
        hit.clear();
        center = f.position();
        windup = f.telegraph(settings.get().windupTicks);
        ticks = 0;
        f.sound("entity.warden.sonic_charge", 1.5f, 0.5f);
    }

    @Override
    public boolean tick(BossFight f) {
        GardienTuning.Slam s = settings.get();
        double h = f.common().telegraphHeight;
        ticks++;
        if (ticks < windup) {
            if (ticks % 3 == 1) {
                Telegraph.disc(f.instance(), center, 1.5, false, h);
                Telegraph.ring(f.instance(), center, s.endRadius, false, h);
            }
            return true;
        }
        int t = ticks - windup;
        if (t == 0) {
            f.boss().triggerStatus((byte) 4);
            f.sound("entity.generic.explode", 1.4f, 0.55f);
            f.sound("block.anvil.land", 1.2f, 0.5f);
            f.particles(Particle.EXPLOSION, center.add(0, 0.3, 0), 1.2f, 4);
        }
        if (t <= s.waveTicks) {
            double r = s.startRadius + (s.endRadius - s.startRadius) * t / Math.max(1, s.waveTicks);
            Telegraph.ring(f.instance(), center, r, true, h);
            for (Player p : f.players()) {
                if (hit.contains(p.getUuid())) continue;
                Vec to = p.getPosition().sub(center).asVec();
                double d = to.withY(0).length();
                if (Math.abs(d - r) > s.ringWidth / 2 || Math.abs(to.y()) > 1.5 || !p.isOnGround()) continue;
                hit.add(p.getUuid());
                f.strike(p, s.damageMultiplier, d > 0.1 ? to.withY(0).normalize().mul(8) : null, 6);
            }
            return true;
        }
        return t < s.waveTicks + RECOVER;
    }
}
