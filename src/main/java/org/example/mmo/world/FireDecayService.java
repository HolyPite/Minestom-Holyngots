package org.example.mmo.world;

import net.minestom.server.MinecraftServer;
import net.minestom.server.entity.LivingEntity;
import net.minestom.server.instance.Instance;
import net.minestom.server.instance.block.Block;
import net.minestom.server.timer.TaskSchedule;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.lang.ref.WeakReference;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Tracks fire blocks placed by gameplay sources (e.g. {@code core:ignite_burst}) so they
 * can be force-extinguished on server shutdown. Without this, a server stopping inside
 * the decay window leaves the fire baked into the chunk save and the world reloads with
 * permanent fire.
 *
 * <p>The shutdown hook is scheduled via {@link net.minestom.server.timer.SchedulerManager#buildShutdownTask}
 * which runs BEFORE {@code InstancesSaving}'s save task, so the cleared blocks are what
 * gets persisted.</p>
 *
 * <p>Each tracked fire can optionally carry {@link FireMeta} — the source entity that lit
 * it plus the DOT parameters (ignition duration, damage per tick, tick interval). Consumed
 * by {@code FireBurnService} when an entity walks in.</p>
 */
public final class FireDecayService {

    private static final Logger LOGGER = LoggerFactory.getLogger(FireDecayService.class);
    private static final Set<TrackedFire> TRACKED = ConcurrentHashMap.newKeySet();
    private static final ConcurrentHashMap<BlockKey, FireMeta> META = new ConcurrentHashMap<>();

    private FireDecayService() {}

    public static void init() {
        MinecraftServer.getSchedulerManager().buildShutdownTask(FireDecayService::extinguishAll);
    }

    /**
     * Place {@link Block#FIRE} at {@code (x,y,z)} in {@code instance} and schedule its removal
     * after {@code delayTicks}. The block is also added to the shutdown-tracked set so it is
     * cleared if the server stops before the timer fires.
     */
    public static void place(Instance instance, int x, int y, int z, int delayTicks) {
        place(instance, x, y, z, delayTicks, null, 0, 0.0, 20);
    }

    /**
     * Overload that attaches DOT metadata so {@code FireBurnService} can ignite anything
     * walking in. Pass {@code source = null} or {@code igniteTicks <= 0} for a purely
     * cosmetic fire (no entity ignition).
     *
     * @param igniteTicks  how long victims stay on fire after touching this block (ticks)
     * @param tickDamage   base damage per DOT tick (pre-resistance)
     * @param tickInterval ticks between two DOT applications (clamped to ≥ 1)
     */
    public static void place(Instance instance, int x, int y, int z, int delayTicks,
                             @Nullable LivingEntity source, int igniteTicks,
                             double tickDamage, int tickInterval) {
        instance.setBlock(x, y, z, Block.FIRE);
        TrackedFire entry = new TrackedFire(instance, x, y, z);
        TRACKED.add(entry);
        BlockKey key = new BlockKey(instance.getUuid(), x, y, z);
        if (source != null && igniteTicks > 0) {
            META.put(key, new FireMeta(new WeakReference<>(source), source.getUuid(),
                    igniteTicks, tickDamage, Math.max(1, tickInterval)));
        }
        MinecraftServer.getSchedulerManager().buildTask(() -> {
            if (!TRACKED.remove(entry)) return; // already cleared by shutdown
            META.remove(key);
            if (instance.getBlock(x, y, z).compare(Block.FIRE)) {
                instance.setBlock(x, y, z, Block.AIR);
            }
        }).delay(TaskSchedule.tick(delayTicks)).schedule();
    }

    /** @return DOT metadata for the fire at {@code (x,y,z)} in {@code instance}, or {@code null}. */
    public static @Nullable FireMeta getMeta(Instance instance, int x, int y, int z) {
        return META.get(new BlockKey(instance.getUuid(), x, y, z));
    }

    private static void extinguishAll() {
        if (TRACKED.isEmpty()) return;
        LOGGER.info("Extinguishing {} tracked fire block(s) before shutdown", TRACKED.size());
        for (TrackedFire entry : TRACKED) {
            try {
                if (entry.instance.getBlock(entry.x, entry.y, entry.z).compare(Block.FIRE)) {
                    entry.instance.setBlock(entry.x, entry.y, entry.z, Block.AIR);
                }
            } catch (Throwable t) {
                LOGGER.warn("Failed to extinguish fire at {},{},{}", entry.x, entry.y, entry.z, t);
            }
        }
        TRACKED.clear();
        META.clear();
    }

    private record TrackedFire(Instance instance, int x, int y, int z) {}

    private record BlockKey(UUID instanceId, int x, int y, int z) {}

    public record FireMeta(WeakReference<LivingEntity> source, UUID sourceUuid,
                           int igniteTicks, double tickDamage, int tickInterval) {
        public @Nullable LivingEntity sourceOrNull() {
            LivingEntity ent = source.get();
            return (ent == null || ent.isRemoved()) ? null : ent;
        }
    }
}
