package org.example.mmo.combat.ui;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.minestom.server.MinecraftServer;
import net.minestom.server.coordinate.Vec;
import net.minestom.server.entity.Entity;
import net.minestom.server.entity.EntityType;
import net.minestom.server.entity.LivingEntity;
import net.minestom.server.entity.Player;
import net.minestom.server.entity.metadata.display.AbstractDisplayMeta;
import net.minestom.server.entity.metadata.display.TextDisplayMeta;
import net.minestom.server.event.Event;
import net.minestom.server.event.EventNode;
import net.minestom.server.event.entity.EntityDamageEvent;
import net.minestom.server.event.entity.EntityDeathEvent;
import net.minestom.server.network.packet.server.play.DestroyEntitiesPacket;
import net.minestom.server.network.packet.server.play.SetPassengersPacket;
import net.minestom.server.timer.TaskSchedule;
import org.example.mmo.combat.mechanic.StabilityManager;
import org.example.mmo.combat.util.HealthUtils;
import org.example.utils.TextStyles;

import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Per-mob nameplate built from a single TextDisplay mounted as a passenger. At full HP the
 * display shows just the styled name; below max it shows {@code name\nhearts}. A mob with a
 * Garde ({@code MAX_STABILITY}) gets a Garde line between the two once it is worn, and
 * « BRÈCHE » while broken (design {@code docs/design/combat/garde.md}). The vanilla
 * {@code customName} is not used at all — it can't render newlines (single-line by design)
 * and passenger mounting would occlude it anyway. Call {@link #attach(LivingEntity)} once
 * per mob at spawn; the rest is handled by the damage listener and the periodic tick.
 *
 * <p>Predicts post-hit HP from {@link EntityDamageEvent} since the event fires before the
 * health field mutates — without that, the bar trailed by one strike.</p>
 */
public final class MobHealthBarService {

    private static final int HEART_SEGMENTS = 10;
    private static final char HEART_FULL = '❤';   // U+2764
    private static final char HEART_EMPTY = '❣';  // U+2763
    private static final int GUARD_SEGMENTS = 10;
    private static final char GUARD_FULL = '◆';
    private static final char GUARD_EMPTY = '◇';
    /** Offset above the carrier's passenger mount point (rough vanilla nameplate height). */
    private static final Vec TRANSLATION = new Vec(0, 0.5, 0);
    private static final Vec SCALE = new Vec(0.7, 0.7, 0.7);
    private static final int BACKGROUND_COLOR = 0x40000000;
    private static final int UPDATE_INTERVAL_TICKS = 2;

    private static final Map<UUID, Nameplate> NAMEPLATES = new ConcurrentHashMap<>();

    private MobHealthBarService() {
    }

    public static void init(EventNode<Event> eventNode) {
        eventNode.addListener(EntityDamageEvent.class, MobHealthBarService::onDamage);
        eventNode.addListener(EntityDeathEvent.class, MobHealthBarService::onDeath);

        MinecraftServer.getSchedulerManager()
                .buildTask(MobHealthBarService::tick)
                .repeat(TaskSchedule.tick(UPDATE_INTERVAL_TICKS))
                .schedule();
    }

    /** Mount the nameplate display on a freshly-spawned mob. Idempotent. */
    public static void attach(LivingEntity victim) {
        if (victim instanceof Player) return;
        if (victim.getInstance() == null) return;
        if (NAMEPLATES.containsKey(victim.getUuid())) return;

        Entity display = new Entity(EntityType.TEXT_DISPLAY);
        TextDisplayMeta meta = (TextDisplayMeta) display.getEntityMeta();
        meta.setBillboardRenderConstraints(AbstractDisplayMeta.BillboardConstraints.CENTER);
        meta.setShadow(true);
        meta.setSeeThrough(true);
        meta.setBackgroundColor(BACKGROUND_COLOR);
        meta.setTranslation(TRANSLATION);
        meta.setScale(SCALE);
        meta.setText(nameOnly(victim));

        display.setNoGravity(true);
        // Never shown on its own: the client must spawn it together with its mob, or the passenger link is lost
        // (the nameplate then stays frozen where it was first seen). Viewers follow the mob, see Nameplate#syncViewers.
        display.setAutoViewable(false);
        display.setInstance(victim.getInstance(), victim.getPosition())
                .thenRun(() -> {
                    if (victim.isRemoved() || victim.isDead() || display.isRemoved()) {
                        display.remove();
                        return;
                    }
                    victim.addPassenger(display);
                });

        NAMEPLATES.put(victim.getUuid(), new Nameplate(victim, display));
    }

    private static void onDamage(EntityDamageEvent event) {
        if (event.isCancelled()) return;
        var damage = event.getDamage();
        if (damage == null || damage.getAmount() <= 0f) return;
        if (!(event.getEntity() instanceof LivingEntity victim)) return;
        if (victim instanceof Player) return;

        Nameplate plate = NAMEPLATES.get(victim.getUuid());
        if (plate == null) return;

        float max = HealthUtils.resolveMaxHealth(victim);
        if (max <= 0f) return;
        float predicted = Math.max(0f, victim.getHealth() - damage.getAmount());
        plate.refresh(predicted, max);
    }

    private static void onDeath(EntityDeathEvent event) {
        Nameplate plate = NAMEPLATES.remove(event.getEntity().getUuid());
        if (plate != null) plate.dispose();
    }

    private static void tick() {
        NAMEPLATES.entrySet().removeIf(entry -> {
            Nameplate plate = entry.getValue();
            if (plate.victim.isRemoved() || plate.victim.isDead()) {
                plate.dispose();
                return true;
            }
            plate.syncViewers();
            float max = HealthUtils.resolveMaxHealth(plate.victim);
            float hp = Math.max(0f, plate.victim.getHealth());
            plate.refresh(hp, max);
            return false;
        });
    }

    private static Component nameOnly(LivingEntity victim) {
        return TextStyles.gradientBold(HealthUtils.baseDisplayName(victim),
                TextStyles.MOB_START, TextStyles.MOB_END);
    }

    /** Name, then the Garde line once it is worn, then the hearts once hurt. */
    private static Component render(LivingEntity victim, float hp, float max) {
        TextComponent.Builder builder = Component.text().append(nameOnly(victim));
        double guard = StabilityManager.guardRatio(victim);
        if (guard >= 0 && (guard < 1 || StabilityManager.isInBreach(victim))) {
            builder.append(Component.newline()).append(renderGuard(victim, guard));
        }
        if (max > 0f && hp < max) builder.append(Component.newline()).append(renderBar(hp, max));
        return builder.build();
    }

    private static Component renderGuard(LivingEntity victim, double ratio) {
        if (StabilityManager.isInBreach(victim)) {
            return Component.text("BRÈCHE", NamedTextColor.GOLD).decorate(TextDecoration.BOLD);
        }
        int filled = (int) Math.round(ratio * GUARD_SEGMENTS);
        if (ratio > 0 && filled == 0) filled = 1;
        if (ratio < 1 && filled == GUARD_SEGMENTS) filled = GUARD_SEGMENTS - 1;
        TextComponent.Builder builder = Component.text();
        if (filled > 0) builder.append(Component.text(repeat(GUARD_FULL, filled), NamedTextColor.YELLOW));
        if (filled < GUARD_SEGMENTS) builder.append(Component.text(repeat(GUARD_EMPTY, GUARD_SEGMENTS - filled), NamedTextColor.DARK_GRAY));
        return builder.append(Component.text(" Garde", NamedTextColor.YELLOW)).build();
    }

    private static Component renderBar(float hp, float max) {
        float ratio = Math.max(0f, Math.min(1f, hp / max));
        int filled = Math.round(ratio * HEART_SEGMENTS);
        if (hp > 0f && filled == 0) filled = 1;
        if (hp < max && filled == HEART_SEGMENTS) filled = HEART_SEGMENTS - 1;
        int empty = HEART_SEGMENTS - filled;

        TextColor heartColor;
        if (ratio > 0.6f) heartColor = NamedTextColor.GREEN;
        else if (ratio > 0.3f) heartColor = NamedTextColor.GOLD;
        else heartColor = NamedTextColor.RED;

        TextComponent.Builder builder = Component.text();
        if (filled > 0) builder.append(Component.text(repeat(HEART_FULL, filled), heartColor));
        if (empty > 0) builder.append(Component.text(repeat(HEART_EMPTY, empty), NamedTextColor.DARK_GRAY));
        builder.append(Component.text(" " + Math.round(hp) + "/" + Math.round(max) + " PV",
                NamedTextColor.WHITE));
        return builder.build();
    }

    private static String repeat(char c, int n) {
        char[] buf = new char[n];
        for (int i = 0; i < n; i++) buf[i] = c;
        return new String(buf);
    }

    private static final class Nameplate {
        private final LivingEntity victim;
        private final Entity display;
        private Component shown;

        private Nameplate(LivingEntity victim, Entity display) {
            this.victim = victim;
            this.display = display;
        }

        private void refresh(float hp, float max) {
            if (display.isRemoved()) return;
            Component text = render(victim, hp, max);
            if (text.equals(shown)) return;
            ((TextDisplayMeta) display.getEntityMeta()).setText(text);
            shown = text;
        }

        /** Shows the display to whoever sees its mob and does not see it yet, with the passenger link. */
        private void syncViewers() {
            if (display.isRemoved() || !victim.getPassengers().contains(display)) return;
            for (Player viewer : victim.getViewers()) {
                if (display.isViewer(viewer)) continue;
                if (!display.addViewer(viewer)) {
                    display.removeViewer(viewer);
                    if (!display.addViewer(viewer)) continue;
                }
                viewer.sendPacket(new SetPassengersPacket(victim.getEntityId(),
                        victim.getPassengers().stream().map(Entity::getEntityId).toList()));
            }
        }

        /**
         * Players who got the display along with its mob (Minestom's vehicle chain) are not manual viewers, and
         * {@code remove()} only destroys it for manual ones: without the explicit destroy, a mob killed in front of
         * a player leaves its nameplate floating where it died.
         */
        private void dispose() {
            if (display.isRemoved()) return;
            Set<Player> seen = new HashSet<>(display.getViewers());
            seen.addAll(victim.getViewers());
            if (!victim.isRemoved()) victim.removePassenger(display);
            display.remove();
            DestroyEntitiesPacket destroy = new DestroyEntitiesPacket(display.getEntityId());
            for (Player player : seen) player.sendPacket(destroy);
        }
    }
}
