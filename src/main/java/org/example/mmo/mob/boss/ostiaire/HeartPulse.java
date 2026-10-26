package org.example.mmo.mob.boss.ostiaire;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.minestom.server.entity.Player;
import net.minestom.server.particle.Particle;
import org.example.mmo.combat.util.HealthUtils;
import org.example.mmo.mob.boss.BossFight;
import org.example.mmo.mob.boss.GardienTuning;
import org.example.mmo.mob.boss.fx.BossFx;
import org.example.mmo.mob.boss.fx.Pulse;

/**
 * La Pulsation du Cœur (phase 3): the heart beats three times, louder each time, and on the third a wave
 * hits the whole room — a share of max HP to everyone who is not dodging at that moment.
 */
final class HeartPulse implements BossFx {

    private static final int STRIKE_DELAY = 2;
    private static final String[] BEATS = {"❤ · ·", "❤ ❤ ·", "❤ ❤ ❤"};

    private final BossFight fight;
    private final Pulse heart;
    private int ticks;

    HeartPulse(BossFight fight, Pulse heart) {
        this.fight = fight;
        this.heart = heart;
    }

    @Override
    public boolean tick() {
        GardienTuning.Pulse s = GardienTuning.get().ostiaire.pulse;
        int beat = Math.max(4, s.beatTicks);
        if (ticks % beat == 0 && ticks / beat < 3) {
            int i = ticks / beat;
            if (heart != null) heart.beat(0.15 + 0.12 * i, 3);
            fight.sound("entity.warden.heartbeat", heart != null ? heart.entity().getPosition() : fight.position(), 4f, 0.6f + 0.25f * i);
            Component bar = Component.text(BEATS[i], i == 2 ? NamedTextColor.RED : NamedTextColor.GOLD);
            for (Player p : fight.players()) p.sendActionBar(bar);
        }
        if (ticks == beat * 2 + STRIKE_DELAY) {
            fight.sound("entity.warden.sonic_boom", 2f, 0.7f);
            fight.particles(Particle.SONIC_BOOM, heart != null ? heart.entity().getPosition() : fight.position(), 1.5f, 6);
            for (Player p : fight.players()) {
                fight.particles(Particle.DAMAGE_INDICATOR, p.getPosition().add(0, 1, 0), 0.3f, 4);
                fight.strikeTrue(p, (float) (HealthUtils.resolveMaxHealth(p) * s.maxHealthRatio));
            }
            return false;
        }
        ticks++;
        return true;
    }

    @Override
    public void remove() {}
}
