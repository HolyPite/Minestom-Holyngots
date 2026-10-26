package org.example.mmo.mob.boss.attack;

import net.kyori.adventure.key.Key;
import net.kyori.adventure.sound.Sound;
import net.minestom.server.entity.EntityPose;
import net.minestom.server.entity.Player;
import org.example.mmo.mob.boss.BossAttack;
import org.example.mmo.mob.boss.BossFight;
import org.example.mmo.mob.boss.GardienTuning;

import java.util.List;
import java.util.function.Supplier;

/**
 * La Fixation: the boss sniffs, then picks the most threatening player and chases only them for a while,
 * faster (a line of particles ties them, they are told in the action bar). The others get its back.
 */
public final class Fixate extends BossAttack {

    private final Supplier<GardienTuning.Fixation> settings;
    private int ticks;
    private int sniff;

    public Fixate(Supplier<GardienTuning.Fixation> settings) {
        super("fixation");
        this.settings = settings;
    }

    @Override
    public double cooldownSeconds() {
        return settings.get().cooldownSeconds;
    }

    @Override
    public boolean usable(BossFight f, Player target) {
        return !f.isFixated(target);
    }

    @Override
    public void start(BossFight f, Player target) {
        sniff = f.telegraph(settings.get().sniffTicks);
        ticks = 0;
        f.pose(EntityPose.SNIFFING, sniff);
        f.sound("entity.warden.sniff", 1.5f, 0.8f);
    }

    @Override
    public boolean tick(BossFight f) {
        if (++ticks < sniff) return true;
        List<Player> players = f.players();
        Player chosen = f.mostThreatening(players);
        if (chosen != null) {
            GardienTuning.Fixation s = settings.get();
            f.fixate(chosen, s.durationSeconds, s.speedBonus);
            chosen.playSound(Sound.sound(Key.key("entity.warden.listening_angry"), Sound.Source.HOSTILE, 1f, 0.8f));
        }
        return false;
    }
}
