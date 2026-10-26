package org.example.mmo.mob.boss.attack;

import net.minestom.server.coordinate.Pos;
import net.minestom.server.entity.Player;
import net.minestom.server.instance.block.Block;
import net.minestom.server.particle.Particle;
import org.example.mmo.mob.boss.BossAttack;
import org.example.mmo.mob.boss.BossFight;
import org.example.mmo.mob.boss.GardienTuning;
import org.example.mmo.mob.boss.fx.Telegraph;
import org.example.mmo.mob.boss.fx.Tendril;

import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Supplier;

/**
 * La Vrille: a circle under a player (preferably the one the fight focuses, e.g. who cuts the Nœuds), the
 * ground cracks, then a tendril of flesh shoots up and throws whoever stayed in it into the air.
 */
public final class Eruption extends BossAttack {

    private static final int HOLD = 14;
    private static final int RETRACT = 6;

    private final Supplier<GardienTuning.Tendril> settings;
    private Pos spot;
    private Tendril tendril;
    private int windup;
    private int ticks;

    public Eruption(Supplier<GardienTuning.Tendril> settings) {
        super("vrille");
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
        return true;
    }

    @Override
    public void start(BossFight f, Player target) {
        Player victim = f.focus != null && f.players().contains(f.focus) ? f.focus : pickAny(f, target);
        spot = f.floorUnder(victim.getPosition());
        windup = f.telegraph(settings.get().windupTicks);
        ticks = 0;
        tendril = null;
    }

    private static Player pickAny(BossFight f, Player fallback) {
        List<Player> players = f.players();
        return players.isEmpty() ? fallback : players.get(ThreadLocalRandom.current().nextInt(players.size()));
    }

    @Override
    public boolean tick(BossFight f) {
        GardienTuning.Tendril s = settings.get();
        ticks++;
        if (ticks < windup) {
            if (ticks % 3 == 1) {
                Telegraph.disc(f.instance(), spot, s.radius, false, f.common().telegraphHeight);
                f.particles(Particle.CRIMSON_SPORE, spot.add(0, 0.2, 0), (float) s.radius * 0.5f, 6);
            }
            if (ticks % 6 == 1) f.sound("block.rooted_dirt.break", spot, 1f, 0.6f);
            return true;
        }
        int t = ticks - windup;
        if (t == 0) {
            tendril = f.add(new Tendril(f.instance(), spot, Block.NETHER_WART_BLOCK, 5, 0.7));
            tendril.set(spot, spot.add(0, 0.05, 0), 0, 0, 0);
            Telegraph.disc(f.instance(), spot, s.radius, true, f.common().telegraphHeight);
            f.sound("block.sculk.break", spot, 1.5f, 0.5f);
            f.sound("entity.warden.attack_impact", spot, 1f, 1.2f);
            for (Player p : f.players()) {
                Pos at = p.getPosition();
                if (at.distanceSquared(spot.withY(at.y())) > s.radius * s.radius || Math.abs(at.y() - spot.y()) > 2) continue;
                if (f.strike(p, s.damageMultiplier, null, 0)) p.setVelocity(p.getVelocity().withY(s.launch));
            }
        }
        if (t == 1 && tendril != null) tendril.set(spot, spot.add(0, s.height, 0), 0, 0.25, 3);
        if (t == HOLD && tendril != null) tendril.set(spot, spot.add(0, 0.05, 0), 0, 0, RETRACT);
        if (t >= HOLD + RETRACT) {
            if (tendril != null) tendril.remove();
            return false;
        }
        return true;
    }

    @Override
    public void cancel(BossFight f) {
        if (tendril != null) tendril.remove();
    }
}
