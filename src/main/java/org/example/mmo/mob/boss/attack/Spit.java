package org.example.mmo.mob.boss.attack;

import net.minestom.server.coordinate.Pos;
import net.minestom.server.entity.Player;
import net.minestom.server.instance.block.Block;
import net.minestom.server.particle.Particle;
import org.example.mmo.mob.boss.BossAttack;
import org.example.mmo.mob.boss.BossFight;
import org.example.mmo.mob.boss.GardienTuning;
import org.example.mmo.mob.boss.fx.DisplayProjectile;
import org.example.mmo.mob.boss.fx.Puddle;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Supplier;

/**
 * Le Crachat d'Ichon: lobbed globules (displayed slime blocks), one per player — several on the same one when
 * there are fewer players. Where one lands, a puddle slows and burns a little; a direct hit also hurts.
 */
public final class Spit extends BossAttack {

    private static final double GRAVITY = 0.04;

    private final Supplier<GardienTuning.Spit> settings;
    private int windup;
    private int ticks;

    public Spit(Supplier<GardienTuning.Spit> settings) {
        super("crachat");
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
        return f.distance(target) >= 3;
    }

    @Override
    public void start(BossFight f, Player target) {
        windup = f.telegraph(settings.get().windupTicks);
        ticks = 0;
    }

    @Override
    public boolean tick(BossFight f) {
        ticks++;
        Pos mouth = f.position().add(0, f.boss().getEyeHeight() + 0.4, 0);
        if (ticks < windup) {
            if (ticks % 4 == 1) {
                f.sound("entity.slime.squish", 1.2f, 0.5f);
                f.particles(Particle.ITEM_SLIME, mouth, 0.3f, 6);
            }
            return true;
        }
        GardienTuning.Spit s = settings.get();
        List<Player> players = new ArrayList<>(f.players());
        if (players.isEmpty()) return false;
        Collections.shuffle(players);
        f.sound("entity.llama.spit", 1.5f, 0.5f);
        ThreadLocalRandom r = ThreadLocalRandom.current();
        for (int i = 0; i < s.count; i++) {
            Player p = players.get(i % players.size());
            Pos aim = p.getPosition().add(r.nextDouble(-1.2, 1.2), 0, r.nextDouble(-1.2, 1.2));
            f.add(new DisplayProjectile(f.instance(), mouth, DisplayProjectile.lob(mouth, aim, s.flightTicks, GRAVITY), GRAVITY,
                    Block.SLIME_BLOCK, 0.55, 0.9, (at, struck) -> land(f, at, struck)));
        }
        return false;
    }

    private void land(BossFight f, Pos at, Player struck) {
        GardienTuning.Spit s = settings.get();
        Pos floor = f.floorUnder(at);
        f.sound("block.slime_block.break", floor, 1f, 0.6f);
        f.particles(Particle.ITEM_SLIME, floor.add(0, 0.3, 0), 0.6f, 14);
        if (struck != null) f.strike(struck, s.damageMultiplier, null, 0);
        f.add(new Puddle(f.instance(), f.boss(), floor, s.puddleRadius, (int) (s.puddleSeconds * 20), s.puddleSlow, s.puddleDamagePerSecond));
    }
}
