package org.example.mmo.world;

import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.minestom.server.coordinate.Point;
import net.minestom.server.coordinate.Vec;
import net.minestom.server.entity.Player;
import net.minestom.server.event.EventNode;
import net.minestom.server.event.entity.EntityTickEvent;
import net.minestom.server.event.trait.EntityEvent;
import net.minestom.server.instance.Instance;
import net.minestom.server.instance.block.Block;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Function;

public final class BlockInteractionHintService {

    private static final int MAX_DISTANCE = 4;
    private static final double STEP = 0.25;

    private static final Map<Key, Function<Player, Component>> BY_TYPE     = new HashMap<>();
    private static final Map<BlockVec, Function<Player, Component>> BY_POS = new HashMap<>();
    private static final List<Resolver> RESOLVERS = new CopyOnWriteArrayList<>();

    /** A hint that depends on the instance too (e.g. per-run dungeon chests): null when it has nothing to say. */
    @FunctionalInterface
    public interface Resolver {
        @Nullable Component hint(Player player, Instance instance, Point pos);
    }

    private BlockInteractionHintService() {}

    // ── Registration ──────────────────────────────────────────────────────────

    public static void register(Block block, Component hint) {
        BY_TYPE.put(block.key(), p -> hint);
    }

    public static void register(Block block, Function<Player, Component> hint) {
        BY_TYPE.put(block.key(), hint);
    }

    public static void registerAt(Point pos, Component hint) {
        BY_POS.put(BlockVec.of(pos), p -> hint);
    }

    public static void registerAt(Point pos, Function<Player, Component> hint) {
        BY_POS.put(BlockVec.of(pos), hint);
    }

    /** Asked before the position and type hints. */
    public static void addResolver(Resolver resolver) {
        RESOLVERS.add(resolver);
    }

    public static void unregisterAt(Point pos) {
        BY_POS.remove(BlockVec.of(pos));
    }

    // ── Convenience hint builder ───────────────────────────────────────────────

    public static Component hint(String action, String key) {
        return Component.text(action + " ", NamedTextColor.WHITE)
                .decoration(TextDecoration.ITALIC, false)
                .append(Component.text("[" + key + "]", NamedTextColor.YELLOW)
                        .decoration(TextDecoration.ITALIC, false));
    }

    // ── Init ──────────────────────────────────────────────────────────────────

    public static void init(EventNode<EntityEvent> entityNode) {
        entityNode.addListener(EntityTickEvent.class, e -> {
            if (!(e.getEntity() instanceof Player player)) return;
            if (player.getAliveTicks() % 4 != 0) return;

            Instance instance = player.getInstance();
            if (instance == null) return;

            Point target = raycast(player, instance);
            if (target == null) return;

            for (Resolver resolver : RESOLVERS) {
                Component hint = resolver.hint(player, instance, target);
                if (hint != null) {
                    player.sendActionBar(hint);
                    return;
                }
            }

            // Position hint takes priority over type hint
            Function<Player, Component> hintFn = BY_POS.get(BlockVec.of(target));
            if (hintFn == null) {
                hintFn = BY_TYPE.get(instance.getBlock(target).key());
            }

            if (hintFn != null) {
                player.sendActionBar(hintFn.apply(player));
            }
        });
    }

    // ── Raycast ───────────────────────────────────────────────────────────────

    private static @Nullable Point raycast(Player player, Instance instance) {
        double ex = player.getPosition().x();
        double ey = player.getPosition().y() + player.getEyeHeight();
        double ez = player.getPosition().z();
        Vec dir = player.getPosition().direction();

        int steps = (int) (MAX_DISTANCE / STEP);
        for (int i = 1; i <= steps; i++) {
            double t = i * STEP;
            int bx = (int) Math.floor(ex + dir.x() * t);
            int by = (int) Math.floor(ey + dir.y() * t);
            int bz = (int) Math.floor(ez + dir.z() * t);
            if (!instance.getBlock(bx, by, bz).air()) {
                return new Vec(bx, by, bz);
            }
        }
        return null;
    }

    // ── Internal key ──────────────────────────────────────────────────────────

    private record BlockVec(int x, int y, int z) {
        static BlockVec of(Point p) {
            return new BlockVec(p.blockX(), p.blockY(), p.blockZ());
        }
    }
}
