package org.example.mmo.mob.boss.attack;

import net.minestom.server.coordinate.Pos;
import net.minestom.server.coordinate.Vec;
import net.minestom.server.entity.Player;
import org.example.mmo.mob.boss.BossAttack;
import org.example.mmo.mob.boss.BossFight;
import org.example.mmo.mob.boss.GardienTuning;
import org.example.mmo.mob.boss.fx.Telegraph;

import java.util.function.Supplier;

/**
 * La Fauche: a cone in front of the boss. It aims during the first two thirds of the announcement, then
 * locks; dodging sideways or back avoids it. Shorter announcement against the player it fixes.
 */
public final class Sweep extends BossAttack {

    private static final int RECOVER = 10;

    private final Supplier<GardienTuning.Sweep> settings;
    private Player target;
    private Vec dir;
    private int windup;
    private int ticks;

    public Sweep(Supplier<GardienTuning.Sweep> settings) {
        super("fauche");
        this.settings = settings;
    }

    @Override
    public double cooldownSeconds() {
        return settings.get().cooldownSeconds;
    }

    @Override
    public int weight() {
        return 3;
    }

    @Override
    public boolean usable(BossFight f, Player target) {
        return f.distance(target) <= settings.get().range + 0.5;
    }

    @Override
    public void start(BossFight f, Player target) {
        GardienTuning.Sweep s = settings.get();
        this.target = target;
        this.dir = f.towards(target.getPosition());
        this.windup = f.telegraph(f.isFixated(target) ? s.fixedWindupTicks : s.windupTicks);
        this.ticks = 0;
        f.sound("entity.warden.agitated", 1.2f, 0.6f);
    }

    @Override
    public boolean tick(BossFight f) {
        GardienTuning.Sweep s = settings.get();
        ticks++;
        if (ticks <= windup) {
            if (ticks < windup * 2 / 3 && f.fightable(target)) {
                dir = f.towards(target.getPosition());
                f.boss().lookAt(target);
            }
            if (ticks % 3 == 1) Telegraph.cone(f.instance(), f.position(), dir, s.range, s.angle, false, f.common().telegraphHeight);
            if (ticks == windup) strike(f, s);
            return true;
        }
        return ticks < windup + RECOVER;
    }

    private void strike(BossFight f, GardienTuning.Sweep s) {
        Pos o = f.position();
        Telegraph.cone(f.instance(), o, dir, s.range, s.angle, true, f.common().telegraphHeight);
        f.boss().triggerStatus((byte) 4);
        f.sound("entity.warden.attack_impact", 1.2f, 0.7f);
        double half = s.angle / 2;
        for (Player p : f.players()) {
            Vec to = p.getPosition().sub(o).asVec();
            if (Math.abs(to.y()) > 2.5) continue;
            Vec flat = to.withY(0);
            double d = flat.length();
            if (d > s.range + 0.4) continue;
            if (d > 0.6 && Math.toDegrees(Math.acos(Math.max(-1, Math.min(1, flat.normalize().dot(dir))))) > half) continue;
            f.strike(p, s.damageMultiplier, (d > 0.1 ? flat.normalize() : dir).mul(s.knockback), 5);
        }
    }
}
