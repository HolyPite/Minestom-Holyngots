package org.example.mmo.dungeon;

import net.kyori.adventure.key.Key;
import net.kyori.adventure.sound.Sound;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.title.Title;
import net.minestom.server.coordinate.Pos;
import net.minestom.server.coordinate.Vec;
import net.minestom.server.entity.Entity;
import net.minestom.server.entity.EntityType;
import net.minestom.server.entity.LivingEntity;
import net.minestom.server.entity.Player;
import net.minestom.server.entity.metadata.display.AbstractDisplayMeta;
import net.minestom.server.entity.metadata.display.TextDisplayMeta;
import net.minestom.server.network.packet.server.play.ParticlePacket;
import net.minestom.server.particle.Particle;
import org.example.bootstrap.GameContext;
import org.example.mmo.loot.LootDelivery;
import org.example.mmo.mob.MobMetadataKeys;
import org.example.mmo.mob.boss.BossService;
import org.example.mmo.loot.LootRoller;
import org.example.mmo.loot.LootRoulette;
import org.example.mmo.player.death.PlayerDeathService;
import org.example.utils.TextStyles;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Duration;
import java.util.List;

/**
 * The end of a run (design §5): the Guardian falls → title, the repeated spawns stop everywhere and every monster
 * left collapses (the dungeon dies), each player of the run gets a roll of the Cœur's table with the roulette (once they are not dying),
 * a column of light opens where the Guardian fell (walk in to leave), and the run closes {@code victory.closeSeconds}
 * later, sending back whoever is still inside.
 */
final class DungeonVictory {

    private static final Logger LOG = LoggerFactory.getLogger(DungeonVictory.class);
    private static final Sound HEART = Sound.sound(Key.key("entity.warden.heartbeat"), Sound.Source.HOSTILE, 2f, 0.5f);
    private static final Sound TRIUMPH = Sound.sound(Key.key("ui.toast.challenge_complete"), Sound.Source.MASTER, 1f, 1f);
    private static final Sound COLLAPSE = Sound.sound(Key.key("block.sculk.break"), Sound.Source.HOSTILE, 0.8f, 0.6f);
    private static final List<Integer> REMINDERS = List.of(60, 30, 10);

    private DungeonVictory() {}

    /** The Guardian of {@code run} died at {@code at}. */
    static void win(DungeonRun run, Pos at) {
        if (run.victoryAtMs >= 0 || run.failed) return;
        run.victoryAtMs = System.currentTimeMillis();
        run.exit = new Vec(at.blockX() + 0.5, at.blockY(), at.blockZ() + 0.5);
        for (DungeonRun.Spawner s : run.spawners) s.stopped = true;
        calm(run);

        Title title = Title.title(TextStyles.title("Le Cœur est à découvert"),
                Component.text("Le Gardien est tombé. La lumière mène dehors.", NamedTextColor.GRAY),
                Title.Times.times(Duration.ofMillis(300), Duration.ofSeconds(4), Duration.ofMillis(800)));
        for (Player p : run.instance.getPlayers()) {
            p.showTitle(title);
            p.playSound(TRIUMPH);
            run.heartLoot.add(p.getUuid());
        }
        run.instance.playSound(HEART, at.x(), at.y(), at.z());

        Entity label = new Entity(EntityType.TEXT_DISPLAY);
        TextDisplayMeta meta = (TextDisplayMeta) label.getEntityMeta();
        meta.setText(Component.text("Sortie", NamedTextColor.WHITE).decorate(TextDecoration.BOLD)
                .append(Component.newline()).append(Component.text("entre dans la lumière", NamedTextColor.GRAY)));
        meta.setBillboardRenderConstraints(AbstractDisplayMeta.BillboardConstraints.CENTER);
        meta.setBackgroundColor(0x40000000);
        label.setNoGravity(true);
        label.setInstance(run.instance, new Pos(run.exit.x(), run.exit.y() + 3.2, run.exit.z()));
        run.exitLabel = label;
        LOG.info("Dungeon run '{}' won (seed {}, {} s)", run.dungeonId, run.seed, (run.victoryAtMs - run.openedAtMs) / 1000);
    }

    /**
     * The dungeon dies with its Guardian: every monster and source left collapses (no loot, no corpse for the
     * Rampants) and the traps fall silent, so the Cœur's loot is rolled in peace.
     */
    private static void calm(DungeonRun run) {
        run.traps.clear();
        for (Entity e : List.copyOf(run.instance.getEntities())) {
            if (!(e instanceof LivingEntity mob) || e instanceof Player || mob.isDead() || mob.isRemoved()) continue;
            if (!mob.hasTag(MobMetadataKeys.ARCHETYPE_ID) && !mob.hasTag(DungeonMarkers.SOURCE) && !mob.hasTag(BossService.PART)) continue;
            Pos p = mob.getPosition();
            run.instance.sendGroupedPacket(new ParticlePacket(Particle.POOF, p.x(), p.y() + 0.6, p.z(), 0.3f, 0.4f, 0.3f, 0.02f, 12));
            run.instance.playSound(COLLAPSE, p.x(), p.y(), p.z());
            GameContext.get().mobSpawnService().remove(mob.getUuid());
            mob.remove();
        }
    }

    /** Every 10 ticks, once won: the column of light, the Cœur's loot, the way out, the countdown. */
    static void tick(DungeonRun run, long now) {
        if (run.victoryAtMs < 0) return;
        DungeonTuning.Victory t = DungeonTuning.get().victory;
        Vec exit = run.exit;
        run.instance.sendGroupedPacket(new ParticlePacket(Particle.END_ROD, exit.x(), exit.y() + 1.5, exit.z(), 0.15f, 1.2f, 0.15f, 0.01f, 14));
        run.instance.sendGroupedPacket(new ParticlePacket(Particle.ENCHANT, exit.x(), exit.y() + 0.5, exit.z(), 0.6f, 0.2f, 0.6f, 0.5f, 10));

        for (Player p : run.instance.getPlayers()) {
            if (run.heartLoot.contains(p.getUuid()) && !PlayerDeathService.isDying(p)) {
                run.heartLoot.remove(p.getUuid());
                heartLoot(run, p);
            }
        }
        double radius = Math.max(0.5, t.exitRadius);
        for (Player p : run.instance.getPlayers()) {
            Pos pos = p.getPosition();
            double dx = pos.x() - exit.x(), dz = pos.z() - exit.z(), dy = pos.y() - exit.y();
            if (dx * dx + dz * dz <= radius * radius && dy > -1.5 && dy < 3 && !PlayerDeathService.isDying(p)) {
                p.sendMessage(Component.text("Tu ressors du donjon, victorieux.", NamedTextColor.GREEN));
                DungeonService.quit(p);
            }
        }

        long left = Math.max(0, t.closeSeconds) - (now - run.victoryAtMs) / 1000;
        for (int r : REMINDERS) {
            if (left <= r && run.lastReminder > r) {
                run.lastReminder = r;
                run.instance.getPlayers().forEach(p -> p.sendMessage(Component.text("Le donjon se referme dans " + r + " s.", NamedTextColor.GOLD)));
            }
        }
        if (left <= 0) {
            for (Player p : run.instance.getPlayers()) {
                p.sendMessage(Component.text("Le donjon se referme et te recrache dehors.", NamedTextColor.GRAY));
                DungeonService.quit(p);
            }
        }
    }

    private static void heartLoot(DungeonRun run, Player player) {
        DungeonTuning tuning = DungeonTuning.get();
        DungeonTuning.Dungeon def = tuning.dungeon(run.dungeonId);
        String table = def != null && def.heartTable != null ? def.heartTable.trim() : "caverne_coeur";
        String category = tuning.markers.chestCategory;
        LootRoller.Drop drop = LootRoller.roll(category, table, run.size.ordinal());
        if (drop == null) {
            LOG.warn("Dungeon '{}': heart loot table {} > {} not found", run.dungeonId, category, table);
            player.sendMessage(Component.text("Le Cœur n'a pas de table de butin (" + category + " > " + table + ").", NamedTextColor.RED));
            return;
        }
        if (drop.isEmpty()) return;
        LootRoulette.play(player, Component.text("Le Cœur — " + run.dungeonName), drop, () -> LootDelivery.give(player, drop));
    }

    static void clear(DungeonRun run) {
        if (run.exitLabel != null) run.exitLabel.remove();
    }
}
