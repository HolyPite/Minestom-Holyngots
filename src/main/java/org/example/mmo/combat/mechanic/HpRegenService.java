package org.example.mmo.combat.mechanic;

import net.minestom.server.MinecraftServer;
import net.minestom.server.entity.GameMode;
import net.minestom.server.entity.Player;
import net.minestom.server.timer.TaskSchedule;
import org.example.bootstrap.GameContext;
import org.example.mmo.combat.history.DamageTracker;
import org.example.mmo.combat.util.HealthUtils;
import org.example.mmo.combat.util.StatUtils;
import org.example.mmo.item.datas.StatType;
import org.example.mmo.player.death.PlayerDeathService;

/**
 * Passive out-of-combat HP regen for players. Ticks every second; each tick
 * heals {@code 1 + HP_REGEN} HP if no damage was taken in the last 8s.
 *
 * Mobs are intentionally excluded — zone leashing already heals them.
 */
public final class HpRegenService {

    private static final long COMBAT_TIMEOUT_MS = 8_000L;
    private static final int BASE_REGEN_PER_SECOND = 1;

    private HpRegenService() {}

    public static void init() {
        MinecraftServer.getSchedulerManager()
                .buildTask(HpRegenService::tick)
                .repeat(TaskSchedule.seconds(1))
                .delay(TaskSchedule.seconds(1))
                .schedule();
    }

    private static void tick() {
        long now = System.currentTimeMillis();
        var instances = GameContext.get().instances().gameplayInstances();
        for (var instance : instances) {
            for (var entity : instance.getEntities()) {
                if (!(entity instanceof Player player)) continue;
                regen(player, now);
            }
        }
    }

    private static void regen(Player player, long now) {
        if (player.isDead()) return;
        if (PlayerDeathService.isDying(player)) return;
        if (player.getGameMode() == GameMode.CREATIVE || player.getGameMode() == GameMode.SPECTATOR) return;

        long lastDamage = DamageTracker.getLastDamageTimestamp(player);
        if (lastDamage != 0L && now - lastDamage < COMBAT_TIMEOUT_MS) return;

        float current = player.getHealth();
        float max = HealthUtils.resolveMaxHealth(player);
        if (current >= max) return;

        int regen = BASE_REGEN_PER_SECOND + StatUtils.getTotal(player, StatType.HP_REGEN);
        if (regen <= 0) return;

        HealthUtils.heal(player, regen);
    }
}
