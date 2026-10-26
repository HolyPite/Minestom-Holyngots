package org.example.mmo.mob.boss.attack;

import net.minestom.server.coordinate.Pos;
import net.minestom.server.coordinate.Vec;
import net.minestom.server.entity.Player;
import net.minestom.server.instance.Instance;
import net.minestom.server.particle.Particle;
import org.example.mmo.combat.mechanic.StabilityManager;
import org.example.mmo.mob.boss.BossAttack;
import org.example.mmo.mob.boss.BossFight;
import org.example.mmo.mob.boss.GardienTuning;
import org.example.mmo.mob.boss.fx.Telegraph;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * La Charge de déchirure: it scrapes the ground, a red line shows where it will run, then it rushes straight
 * on. Ramming a wall stuns it (a Brèche of its own length) — stand with your back to a wall and dodge late.
 */
public final class Charge extends BossAttack {

    private enum Step { WINDUP, RUN, RECOVER }

    private final Supplier<GardienTuning.Charge> settings;
    private final Set<UUID> hit = new HashSet<>();
    private Step step;
    private Player target;
    private Vec dir;
    private int windup;
    private int ticks;

    public Charge(Supplier<GardienTuning.Charge> settings) {
        super("charge");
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
        GardienTuning.Charge s = settings.get();
        double d = f.distance(target);
        return !f.rooted() && d >= s.minRange && d <= s.maxRange;
    }

    @Override
    public void start(BossFight f, Player target) {
        this.target = target;
        hit.clear();
        step = Step.WINDUP;
        windup = f.telegraph(settings.get().windupTicks);
        ticks = 0;
        dir = f.towards(target.getPosition());
        f.sound("entity.warden.angry", 1.5f, 0.6f);
    }

    @Override
    public boolean tick(BossFight f) {
        GardienTuning.Charge s = settings.get();
        Instance instance = f.instance();
        Pos pos = f.position();
        ticks++;
        switch (step) {
            case WINDUP -> {
                if (f.fightable(target)) {
                    dir = f.towards(target.getPosition());
                    f.boss().lookAt(target);
                }
                if (ticks % 3 == 1) {
                    Telegraph.line(instance, pos, dir, s.maxRange, 2, false, f.common().telegraphHeight);
                    f.particles(Particle.LARGE_SMOKE, pos.add(0, 0.3, 0), 0.5f, 5);
                }
                if (ticks % 6 == 1) f.sound("block.gravel.break", 1.2f, 0.5f);
                if (ticks >= windup) {
                    step = Step.RUN;
                    ticks = 0;
                    f.sound("entity.warden.roar", 1.2f, 1.3f);
                }
            }
            case RUN -> {
                if (ticks > 2 && hitsWall(f, instance, pos)) {
                    f.sound("block.anvil.land", 1.4f, 0.5f);
                    f.particles(Particle.EXPLOSION, pos.add(0, 1.2, 0), 0.4f, 3);
                    f.boss().setVelocity(dir.mul(-4).withY(3));
                    StabilityManager.forceBreach(f.boss(), (long) (s.wallBreachSeconds * 1000));
                    return false;
                }
                f.boss().setVelocity(dir.mul(s.speed));
                f.boss().lookAt(pos.add(dir.mul(4)));
                f.particles(Particle.CLOUD, pos.add(0, 0.2, 0), 0.3f, 3);
                double reach = f.boss().getBoundingBox().width() / 2 + 1.0;
                for (Player p : f.players()) {
                    if (hit.contains(p.getUuid()) || p.getPosition().distanceSquared(pos) > reach * reach) continue;
                    hit.add(p.getUuid());
                    f.strike(p, s.damageMultiplier, dir.mul(s.knockback), 7);
                }
                if (ticks >= s.chargeTicks) {
                    step = Step.RECOVER;
                    ticks = 0;
                    f.stop();
                }
            }
            case RECOVER -> {
                return ticks < s.recoverTicks;
            }
        }
        return true;
    }

    private boolean hitsWall(BossFight f, Instance instance, Pos pos) {
        Pos ahead = pos.add(dir.mul(f.boss().getBoundingBox().width() / 2 + 0.7));
        return instance.getBlock(ahead.add(0, 0.5, 0)).solid() || instance.getBlock(ahead.add(0, 1.6, 0)).solid();
    }

    @Override
    public void cancel(BossFight f) {
        f.stop();
    }
}
