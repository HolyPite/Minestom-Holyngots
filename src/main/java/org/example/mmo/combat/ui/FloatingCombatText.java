package org.example.mmo.combat.ui;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.minestom.server.MinecraftServer;
import net.minestom.server.coordinate.Pos;
import net.minestom.server.coordinate.Vec;
import net.minestom.server.entity.Entity;
import net.minestom.server.entity.EntityType;
import net.minestom.server.entity.LivingEntity;
import net.minestom.server.entity.metadata.display.AbstractDisplayMeta;
import net.minestom.server.entity.metadata.display.TextDisplayMeta;
import net.minestom.server.instance.Instance;
import net.minestom.server.timer.TaskSchedule;
import org.example.mmo.combat.mechanic.damage.DamageElement;
import org.example.mmo.combat.mechanic.damage.DamageType;
import org.jetbrains.annotations.NotNull;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Spawns short-lived floating text indicators for combat events.
 *
 * <p><b>Damage visual</b> is two-axis:
 * <ul>
 *   <li><b>Timing</b> ({@link HitQuality}) drives scale + decoration —
 *       WEAK = small italic, NORMAL = medium, PERFECT = large bold.</li>
 *   <li><b>Crit</b> overlays a {@code ✦} marker on each side of the number, painted
 *       gold. The number itself keeps the {@linkplain DamageElement element/type}
 *       colour so a PERFECT crit still reads as "fire" rather than "gold".</li>
 * </ul>
 *
 * <p><b>Trajectory</b> — each indicator gets a random horizontal vector + an upward
 * kick, decaying with simulated gravity + air friction so successive numbers scatter
 * into a small arc instead of stacking on top of each other.</p>
 *
 * <p><b>Combo stacking</b> — hits arriving on the same victim within
 * {@link #STACK_WINDOW_MS} re-use the existing indicator: total damage is summed,
 * a {@code ×N} suffix is appended, and the visual properties follow the latest hit.
 * The lifetime is extended on each stack so DOT / multi-hit bursts read as a single
 * accumulating number.</p>
 *
 * <p><b>Killing blow</b> — {@link #showKill(LivingEntity)} is a separate, non-stacked
 * flourish ("☠ ÉLIMINÉ") spawned when a damage event would bring the victim's HP
 * to zero. Independent from the regular damage number, so a fatal hit shows both.</p>
 */
public final class FloatingCombatText {

    private static final int LIFETIME_TICKS = 25;
    private static final long LIFETIME_MS = LIFETIME_TICKS * 50L;
    private static final long STACK_WINDOW_MS = 300L;

    private static final double GRAVITY = 0.006;
    private static final double H_FRICTION = 0.92;
    private static final double INITIAL_VY = 0.10;
    private static final double H_SPREAD = 0.05;

    private static final double SCALE_WEAK = 0.7;
    private static final double SCALE_NORMAL = 1.0;
    private static final double SCALE_PERFECT = 1.4;
    private static final double SCALE_FLOURISH = 1.8;

    private static final String CRIT_MARKER = "✦";

    private static final Map<UUID, Indicator> ACTIVE = new ConcurrentHashMap<>();

    private FloatingCombatText() {}

    /** Combat damage with full visual encoding (timing + crit). */
    public static void showDamage(@NotNull LivingEntity target, float amount,
                                  @NotNull DamageType type, @NotNull DamageElement element,
                                  @NotNull HitQuality quality, boolean isCrit) {
        Instance instance = target.getInstance();
        if (instance == null) return;

        int rounded = Math.max(1, Math.round(amount));
        UUID id = target.getUuid();
        long now = System.currentTimeMillis();

        Indicator existing = ACTIVE.get(id);
        if (existing != null && !existing.entity.isRemoved()
                && now - existing.lastHitTime <= STACK_WINDOW_MS) {
            existing.count++;
            existing.totalDamage += rounded;
            existing.type = type;
            existing.element = element;
            existing.quality = quality;
            existing.isCrit = existing.isCrit || isCrit;
            existing.lastHitTime = now;
            existing.firstHitTime = now;
            applyVisual(existing);
            return;
        }

        Indicator ind = new Indicator(instance, target.getPosition(), target.getEyeHeight(),
                type, element, quality, isCrit, rounded);
        ACTIVE.put(id, ind);
        startAnimation(id, ind);
    }

    /** Environmental / DOT damage — no charge concept, no crit. */
    public static void showDamage(@NotNull LivingEntity target, float amount,
                                  @NotNull DamageType type, @NotNull DamageElement element) {
        showDamage(target, amount, type, element, HitQuality.NORMAL, false);
    }

    public static void showHeal(@NotNull LivingEntity target, double amount) {
        Instance instance = target.getInstance();
        if (instance == null) return;
        int rounded = Math.max(1, (int) Math.round(amount));
        Component text = Component.text("+" + rounded, NamedTextColor.GREEN);
        spawnStandalone(instance, target, text, SCALE_NORMAL, 0.0);
    }

    /** Flourish for the killing blow — separate from the damage number. */
    public static void showKill(@NotNull LivingEntity victim) {
        Instance instance = victim.getInstance();
        if (instance == null) return;
        Component text = Component.text("☠ ÉLIMINÉ", NamedTextColor.DARK_RED)
                .decorate(TextDecoration.BOLD);
        spawnStandalone(instance, victim, text, SCALE_FLOURISH, 0.45);
    }

    /** Guard-break flourish ("BRÈCHE"), not stacked with damage numbers. */
    public static void showBreach(@NotNull LivingEntity victim) {
        showLabel(victim, Component.text("BRÈCHE", NamedTextColor.GOLD).decorate(TextDecoration.BOLD));
    }

    /** Standalone event flourish above an entity (not stacked with damage numbers). */
    public static void showLabel(@NotNull LivingEntity victim, @NotNull Component text) {
        Instance instance = victim.getInstance();
        if (instance == null) return;
        spawnStandalone(instance, victim, text, SCALE_FLOURISH, 0.45);
    }

    private static double scaleFor(HitQuality quality) {
        return switch (quality) {
            case WEAK -> SCALE_WEAK;
            case NORMAL -> SCALE_NORMAL;
            case PERFECT -> SCALE_PERFECT;
        };
    }

    private static NamedTextColor numberColor(DamageType type, DamageElement element) {
        if (element != DamageElement.NEUTRAL) {
            return element.getColor();
        }
        return switch (type) {
            case MAGICAL     -> NamedTextColor.LIGHT_PURPLE;
            case TRUE_DAMAGE -> NamedTextColor.DARK_GRAY;
            case PHYSICAL    -> NamedTextColor.WHITE;
        };
    }

    private static Component renderText(Indicator ind) {
        int rounded = (int) Math.round(ind.totalDamage);
        NamedTextColor numColor = numberColor(ind.type, ind.element);

        Component body = Component.text(rounded, numColor);
        if (ind.count > 1) {
            body = body.append(Component.text(" ×" + ind.count, numColor));
        }
        if (ind.quality == HitQuality.PERFECT) {
            body = body.decorate(TextDecoration.BOLD);
        } else if (ind.quality == HitQuality.WEAK) {
            body = body.decorate(TextDecoration.ITALIC);
        }

        if (ind.isCrit) {
            Component star = Component.text(CRIT_MARKER, NamedTextColor.GOLD);
            return Component.text()
                    .append(star).append(Component.text(" "))
                    .append(body)
                    .append(Component.text(" ")).append(star)
                    .build();
        }
        return body;
    }

    private static void applyVisual(Indicator ind) {
        TextDisplayMeta meta = (TextDisplayMeta) ind.entity.getEntityMeta();
        meta.setText(renderText(ind));
        double s = scaleFor(ind.quality);
        meta.setScale(new Vec(s, s, s));
    }

    private static void startAnimation(UUID id, Indicator ind) {
        MinecraftServer.getSchedulerManager().buildTask(() -> {
            if (ind.entity.isRemoved()) {
                ACTIVE.remove(id, ind);
                return;
            }
            long age = System.currentTimeMillis() - ind.firstHitTime;
            if (age > LIFETIME_MS) {
                ind.entity.remove();
                ACTIVE.remove(id, ind);
                return;
            }
            ind.position = ind.position.add(ind.velocity.x(), ind.velocity.y(), ind.velocity.z());
            ind.velocity = new Vec(
                    ind.velocity.x() * H_FRICTION,
                    ind.velocity.y() - GRAVITY,
                    ind.velocity.z() * H_FRICTION);
            ind.entity.teleport(ind.position);
        }).repeat(TaskSchedule.tick(1)).schedule();
    }

    private static void spawnStandalone(Instance instance, LivingEntity target,
                                        Component text, double scale, double yBonus) {
        Pos base = target.getPosition();
        double y = base.y() + target.getEyeHeight() + 0.3 + yBonus;

        ThreadLocalRandom rnd = ThreadLocalRandom.current();
        double angle = rnd.nextDouble() * Math.PI * 2;
        Vec velocity = new Vec(
                Math.cos(angle) * H_SPREAD,
                INITIAL_VY,
                Math.sin(angle) * H_SPREAD);

        Entity entity = new Entity(EntityType.TEXT_DISPLAY);
        TextDisplayMeta meta = (TextDisplayMeta) entity.getEntityMeta();
        meta.setBillboardRenderConstraints(AbstractDisplayMeta.BillboardConstraints.CENTER);
        meta.setShadow(true);
        meta.setBackgroundColor(0x00000000);
        meta.setText(text);
        meta.setScale(new Vec(scale, scale, scale));
        entity.setNoGravity(true);
        entity.setInstance(instance, new Pos(base.x(), y, base.z()));

        long spawnTime = System.currentTimeMillis();
        final Pos[] pos = { new Pos(base.x(), y, base.z()) };
        final Vec[] vel = { velocity };
        MinecraftServer.getSchedulerManager().buildTask(() -> {
            if (entity.isRemoved()) return;
            long age = System.currentTimeMillis() - spawnTime;
            if (age > LIFETIME_MS) {
                entity.remove();
                return;
            }
            pos[0] = pos[0].add(vel[0].x(), vel[0].y(), vel[0].z());
            vel[0] = new Vec(vel[0].x() * H_FRICTION, vel[0].y() - GRAVITY, vel[0].z() * H_FRICTION);
            entity.teleport(pos[0]);
        }).repeat(TaskSchedule.tick(1)).schedule();
    }

    private static final class Indicator {
        final Entity entity;
        Pos position;
        Vec velocity;
        long firstHitTime;
        long lastHitTime;
        int count = 1;
        double totalDamage;
        DamageType type;
        DamageElement element;
        HitQuality quality;
        boolean isCrit;

        Indicator(Instance instance, Pos base, double eyeHeight,
                  DamageType type, DamageElement element, HitQuality quality,
                  boolean isCrit, double damage) {
            this.type = type;
            this.element = element;
            this.quality = quality;
            this.isCrit = isCrit;
            this.totalDamage = damage;
            this.firstHitTime = System.currentTimeMillis();
            this.lastHitTime = this.firstHitTime;

            ThreadLocalRandom rnd = ThreadLocalRandom.current();
            double angle = rnd.nextDouble() * Math.PI * 2;
            this.velocity = new Vec(
                    Math.cos(angle) * H_SPREAD,
                    INITIAL_VY,
                    Math.sin(angle) * H_SPREAD);
            this.position = new Pos(base.x(), base.y() + eyeHeight + 0.3, base.z());

            this.entity = new Entity(EntityType.TEXT_DISPLAY);
            TextDisplayMeta meta = (TextDisplayMeta) this.entity.getEntityMeta();
            meta.setBillboardRenderConstraints(AbstractDisplayMeta.BillboardConstraints.CENTER);
            meta.setShadow(true);
            meta.setBackgroundColor(0x00000000);
            this.entity.setNoGravity(true);
            this.entity.setInstance(instance, this.position);
            applyVisual(this);
        }
    }
}
