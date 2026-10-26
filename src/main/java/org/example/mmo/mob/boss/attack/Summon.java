package org.example.mmo.mob.boss.attack;

import net.minestom.server.coordinate.Pos;
import net.minestom.server.entity.Player;
import net.minestom.server.particle.Particle;
import org.example.mmo.mob.boss.BossAttack;
import org.example.mmo.mob.boss.BossFight;
import org.example.mmo.mob.boss.GardienTuning;

import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * L'Appel: during a loud heartbeat, mobs crawl out at random spots of the room, away from the boss.
 * {@code tell} plays the announcement each beat (the Ostiaire's heart swells).
 */
public final class Summon extends BossAttack {

    private final Supplier<GardienTuning.Summon> settings;
    private final Consumer<BossFight> tell;
    private int windup;
    private int ticks;

    public Summon(Supplier<GardienTuning.Summon> settings, Consumer<BossFight> tell) {
        super("appel");
        this.settings = settings;
        this.tell = tell;
    }

    @Override
    public double cooldownSeconds() {
        return settings.get().cooldownSeconds;
    }

    @Override
    public boolean usable(BossFight f, Player target) {
        return f.summoned().size() < settings.get().maxAlive;
    }

    @Override
    public void start(BossFight f, Player target) {
        windup = f.telegraph(settings.get().windupTicks);
        ticks = 0;
    }

    @Override
    public boolean tick(BossFight f) {
        ticks++;
        if (ticks < windup) {
            if (ticks % 10 == 1) {
                f.sound("entity.warden.heartbeat", 3f, 0.6f);
                tell.accept(f);
            }
            return true;
        }
        GardienTuning.Summon s = settings.get();
        int n = Math.min(s.count, s.maxAlive - f.summoned().size());
        for (int i = 0; i < n; i++) {
            Pos at = f.randomFloorSpot(4);
            f.particles(Particle.CRIMSON_SPORE, at.add(0, 0.5, 0), 0.4f, 10);
            f.sound("block.sculk.break", at, 1f, 1.4f);
            f.summon(s.mob, at);
        }
        return false;
    }
}
