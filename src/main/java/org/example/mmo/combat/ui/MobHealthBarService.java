package org.example.mmo.combat.ui;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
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
import net.minestom.server.timer.TaskSchedule;
import org.example.mmo.combat.util.HealthUtils;
import org.example.utils.TextStyles;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Per-mob nameplate built from a single TextDisplay mounted as a passenger. At full HP the
 * display shows just the styled name; below max it shows {@code name\nhearts}. The vanilla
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

    private static Component nameWithBar(LivingEntity victim, float hp, float max) {
        return Component.text()
                .append(nameOnly(victim))
                .append(Component.newline())
                .append(renderBar(hp, max))
                .build();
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
        private boolean showingBar;

        private Nameplate(LivingEntity victim, Entity display) {
            this.victim = victim;
            this.display = display;
        }

        private void refresh(float hp, float max) {
            if (display.isRemoved()) return;
            boolean wantBar = max > 0f && hp < max;
            TextDisplayMeta meta = (TextDisplayMeta) display.getEntityMeta();
            if (wantBar) {
                meta.setText(nameWithBar(victim, hp, max));
                showingBar = true;
            } else if (showingBar) {
                meta.setText(nameOnly(victim));
                showingBar = false;
            }
        }

        private void dispose() {
            if (display.isRemoved()) return;
            if (!victim.isRemoved()) victim.removePassenger(display);
            display.remove();
        }
    }
}
