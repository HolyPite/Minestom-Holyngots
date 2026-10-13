package org.example.mmo.combat.mechanic;

import net.kyori.adventure.key.Key;
import net.kyori.adventure.sound.Sound;
import net.minestom.server.MinecraftServer;
import net.minestom.server.entity.GameMode;
import net.minestom.server.entity.Player;
import net.minestom.server.timer.TaskSchedule;
import org.example.bootstrap.GameContext;
import org.example.mmo.combat.util.HealthUtils;
import org.example.mmo.player.death.PlayerDeathService;

/**
 * Plays a heartbeat sound to players whose HP drops below {@link #LOW_HP_RATIO}.
 * Audible only to the affected player (psychic feedback, not broadcast).
 *
 * <p>Ticks on a slow cadence ({@link #INTERVAL_TICKS} = ~800 ms) so the beat reads as
 * a heartbeat rather than a hum. Skips dying / dead / creative / spectator players.
 * No state is tracked — when HP rises back above the threshold the next tick simply
 * stops playing.</p>
 */
public final class HeartbeatService {

    private static final double LOW_HP_RATIO = 0.25;
    private static final int INTERVAL_TICKS = 16;

    private static final Sound BEAT = Sound.sound(
            Key.key("entity.warden.heartbeat"),
            Sound.Source.MASTER,
            0.7f,
            1.0f);

    private HeartbeatService() {}

    public static void init() {
        MinecraftServer.getSchedulerManager()
                .buildTask(HeartbeatService::tick)
                .repeat(TaskSchedule.tick(INTERVAL_TICKS))
                .delay(TaskSchedule.tick(INTERVAL_TICKS))
                .schedule();
    }

    private static void tick() {
        var instances = GameContext.get().instances().gameplayInstances();
        for (var instance : instances) {
            for (var entity : instance.getEntities()) {
                if (!(entity instanceof Player player)) continue;
                tryBeat(player);
            }
        }
    }

    private static void tryBeat(Player player) {
        if (player.isDead()) return;
        if (PlayerDeathService.isDying(player)) return;
        if (player.getGameMode() == GameMode.CREATIVE || player.getGameMode() == GameMode.SPECTATOR) return;

        float max = HealthUtils.resolveMaxHealth(player);
        if (max <= 0f) return;
        float ratio = player.getHealth() / max;
        if (ratio >= LOW_HP_RATIO) return;

        player.playSound(BEAT, Sound.Emitter.self());
    }
}
