package org.example.mmo.combat.ui;

import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.minestom.server.entity.LivingEntity;
import net.minestom.server.entity.Player;
import net.minestom.server.event.Event;
import net.minestom.server.event.EventNode;
import net.minestom.server.event.entity.EntityTickEvent;
import net.minestom.server.event.instance.RemoveEntityFromInstanceEvent;
import net.minestom.server.instance.Instance;
import org.example.mmo.combat.CombatTuning;
import org.example.mmo.combat.mechanic.StabilityManager;
import org.example.mmo.mob.MobArchetype;
import org.example.mmo.mob.MobMetadataKeys;
import org.example.mmo.mob.MobRegistry;
import org.example.mmo.mob.MobTag;

import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Boss-bar Garde display for {@link MobTag#BOSS} mobs (normal mobs show their Garde only through
 * cues — see {@code docs/design/combat/garde.md}). Shown to players within {@code garde.bossBarRadius}.
 */
public final class GuardBarService {

    private static final int REFRESH_TICKS = 5;

    private record Tracked(BossBar bar, Set<Player> viewers) {}

    private static final Map<UUID, Tracked> BARS = new ConcurrentHashMap<>();

    private GuardBarService() {}

    public static void init(EventNode<Event> node) {
        node.addListener(EntityTickEvent.class, event -> {
            if (!(event.getEntity() instanceof LivingEntity living)) return;
            if (living.getAliveTicks() % REFRESH_TICKS != 0) return;
            if (!isBoss(living)) return;
            update(living);
        });
        node.addListener(RemoveEntityFromInstanceEvent.class, event -> remove(event.getEntity().getUuid()));
    }

    private static boolean isBoss(LivingEntity entity) {
        String id = entity.getTag(MobMetadataKeys.ARCHETYPE_ID);
        if (id == null) return false;
        MobArchetype archetype = MobRegistry.get(id);
        return archetype != null && archetype.tags().contains(MobTag.BOSS);
    }

    private static void update(LivingEntity boss) {
        double ratio = StabilityManager.guardRatio(boss);
        if (ratio < 0 || boss.isDead()) {
            remove(boss.getUuid());
            return;
        }
        Tracked tracked = BARS.computeIfAbsent(boss.getUuid(), k -> new Tracked(
                BossBar.bossBar(Component.empty(), 1f, BossBar.Color.YELLOW, BossBar.Overlay.NOTCHED_10),
                new HashSet<>()));

        boolean breach = StabilityManager.isInBreach(boss);
        tracked.bar().name(breach
                ? Component.text("BRÈCHE", NamedTextColor.GOLD).decorate(TextDecoration.BOLD)
                : Component.text("Garde", NamedTextColor.YELLOW));
        tracked.bar().color(breach ? BossBar.Color.RED : BossBar.Color.YELLOW);
        tracked.bar().progress((float) Math.max(0, Math.min(1, ratio)));

        Instance instance = boss.getInstance();
        double radius = CombatTuning.get().garde.bossBarRadius;
        Set<Player> inRange = new HashSet<>();
        if (instance != null) {
            for (Player p : instance.getPlayers()) {
                if (p.getPosition().distanceSquared(boss.getPosition()) <= radius * radius) inRange.add(p);
            }
        }
        for (Player p : Set.copyOf(tracked.viewers())) {
            if (!inRange.contains(p)) {
                p.hideBossBar(tracked.bar());
                tracked.viewers().remove(p);
            }
        }
        for (Player p : inRange) {
            if (tracked.viewers().add(p)) p.showBossBar(tracked.bar());
        }
    }

    private static void remove(UUID uuid) {
        Tracked tracked = BARS.remove(uuid);
        if (tracked == null) return;
        tracked.viewers().forEach(p -> p.hideBossBar(tracked.bar()));
    }
}
