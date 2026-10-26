package org.example.mmo.arena;

import net.kyori.adventure.key.Key;
import net.kyori.adventure.sound.Sound;
import net.minestom.server.coordinate.Point;
import net.minestom.server.coordinate.Pos;
import net.minestom.server.coordinate.Vec;
import net.minestom.server.instance.Chunk;
import net.minestom.server.instance.Clock;
import net.minestom.server.instance.Instance;
import net.minestom.server.instance.Section;
import net.minestom.server.instance.block.Block;
import net.minestom.server.timer.Task;
import net.minestom.server.timer.TaskSchedule;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Frozen time of day + phase lighting of the arena. The instance clock stays paused; a phase change
 * resumes it at a rate that reaches the target in {@code transitionSeconds}, then pauses it again
 * and switches the {@code lit} state of every lightable block found at boot, following
 * {@code arene/cycle-jour.json5 → lights}.
 */
final class ArenaDayCycle {

    private static final Sound TOLL = Sound.sound(Key.key("block.bell.use"), Sound.Source.BLOCK, 1.2f, 0.7f);
    private static final long DAY = 24_000;

    private final Instance instance;
    private final Pos center;
    private final List<Point> lights = new ArrayList<>();
    private ArenaPhase phase;
    private Task transition;

    ArenaDayCycle(Instance instance, Pos center, int radiusChunks) {
        this.instance = instance;
        this.center = center;
        scanLights(radiusChunks);
    }

    int lightCount() {
        return lights.size();
    }

    ArenaPhase phase() {
        return phase;
    }

    void set(ArenaPhase target, boolean animate) {
        if (transition != null) {
            transition.cancel();
            transition = null;
        }
        phase = target;
        Clock clock = instance.defaultClock();
        long delta = Math.floorMod(target.time - clock.time(), DAY);
        int ticks = (int) Math.round(ArenaTuning.get().dayCycle.transitionSeconds * 20);
        if (!animate || ticks <= 0 || delta == 0) {
            settle(target, animate);
            return;
        }
        clock.rate((float) delta / ticks);
        clock.resume();
        transition = instance.scheduler().buildTask(() -> {
            transition = null;
            settle(target, true);
        }).delay(TaskSchedule.tick(ticks)).schedule();
    }

    private void settle(ArenaPhase target, boolean announce) {
        Clock clock = instance.defaultClock();
        clock.pause();
        clock.rate(1);
        clock.time(target.time);
        applyLights(target);
        if (announce) instance.playSound(TOLL, center.x(), center.y(), center.z());
    }

    private void applyLights(ArenaPhase target) {
        List<Rule> rules = new ArrayList<>();
        for (ArenaTuning.LightRule r : ArenaTuning.get().dayCycle.lights) {
            if (r != null && r.blocks != null && r.on != null) rules.add(new Rule(glob(r.blocks), r.on.contains(target)));
        }
        for (Point pos : lights) {
            Block block = instance.getBlock(pos);
            String lit = block.getProperty("lit");
            if (lit == null) continue;
            String key = block.key().asString();
            for (Rule rule : rules) {
                if (!rule.pattern.matcher(key).matches()) continue;
                String wanted = String.valueOf(rule.on);
                if (!wanted.equals(lit)) instance.setBlock(pos, block.withProperty("lit", wanted));
                break;
            }
        }
    }

    private void scanLights(int radiusChunks) {
        int ccx = center.blockX() >> 4, ccz = center.blockZ() >> 4;
        for (int cx = ccx - radiusChunks; cx <= ccx + radiusChunks; cx++) {
            for (int cz = ccz - radiusChunks; cz <= ccz + radiusChunks; cz++) {
                Chunk chunk = instance.loadChunk(cx, cz).join();
                int baseX = chunk.getChunkX() * 16, baseZ = chunk.getChunkZ() * 16;
                List<Section> sections = chunk.getSections();
                for (int i = 0; i < sections.size(); i++) {
                    var palette = sections.get(i).blockPalette();
                    if (palette.count() == 0) continue;
                    int baseY = (chunk.getMinSection() + i) * 16;
                    palette.getAllPresent((x, y, z, state) -> {
                        Block block = Block.fromStateId(state);
                        if (block != null && block.getProperty("lit") != null) {
                            lights.add(new Vec(baseX + x, baseY + y, baseZ + z));
                        }
                    });
                }
            }
        }
    }

    private static Pattern glob(String blocks) {
        String id = blocks.contains(":") ? blocks : "minecraft:" + blocks;
        List<String> parts = new ArrayList<>();
        for (String part : id.split("\\*", -1)) parts.add(Pattern.quote(part));
        return Pattern.compile(String.join(".*", parts));
    }

    private record Rule(Pattern pattern, boolean on) {}
}
