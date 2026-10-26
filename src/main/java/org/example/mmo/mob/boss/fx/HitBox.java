package org.example.mmo.mob.boss.fx;

import net.minestom.server.coordinate.Pos;
import net.minestom.server.coordinate.Vec;
import net.minestom.server.entity.Entity;
import net.minestom.server.entity.EntityType;
import net.minestom.server.entity.LivingEntity;
import net.minestom.server.entity.metadata.other.InteractionMeta;
import net.minestom.server.event.Event;
import net.minestom.server.event.EventNode;
import net.minestom.server.event.entity.EntityAttackEvent;
import net.minestom.server.instance.Instance;
import net.minestom.server.entity.Player;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * A hitbox: an {@code INTERACTION} entity (an invisible box the client aims at and hits like a mob) that
 * relays the hit to a living {@code owner} with its own damage and Impact factors — a boss's weak point, a
 * displayed Nœud, the Heart. It follows its owner at an offset in the owner's frame (behind, above).
 *
 * <p>The client sends the attack on the box just before its arm swing; the swing runs the player's cleave
 * ({@code CombatListener}), which asks {@link #consumeAim} and hits the owner with the factors.</p>
 */
public final class HitBox implements BossFx {

    /** The box a player struck, waiting for the swing of the same click. */
    public record Aim(HitBox box, long atMs) {}

    private static final long AIM_MS = 150;
    private static final Map<Integer, HitBox> BOXES = new ConcurrentHashMap<>();
    private static final Map<UUID, Aim> AIMS = new ConcurrentHashMap<>();

    private final Entity entity;
    private final LivingEntity owner;
    private final double back;
    private final double up;
    private final float width;
    private final float height;
    private double damageFactor;
    private double impactFactor;
    private boolean enabled = true;
    private Pos last;

    public HitBox(Instance instance, LivingEntity owner, double back, double up, double width, double height,
                  double damageFactor, double impactFactor) {
        this.owner = owner;
        this.back = back;
        this.up = up;
        this.width = (float) width;
        this.height = (float) height;
        this.damageFactor = damageFactor;
        this.impactFactor = impactFactor;
        this.entity = new Entity(EntityType.INTERACTION);
        InteractionMeta meta = (InteractionMeta) entity.getEntityMeta();
        meta.setWidth(this.width);
        meta.setHeight(this.height);
        entity.setNoGravity(true);
        last = place();
        entity.setInstance(instance, last);
        BOXES.put(entity.getEntityId(), this);
    }

    public static void init(EventNode<Event> node) {
        node.addListener(EntityAttackEvent.class, e -> {
            if (!(e.getEntity() instanceof Player player)) return;
            HitBox box = BOXES.get(e.getTarget().getEntityId());
            if (box != null && box.enabled && !box.owner.isDead()) AIMS.put(player.getUuid(), new Aim(box, System.currentTimeMillis()));
        });
    }

    /** The box this player struck with the current click, or null (consumed). */
    public static HitBox consumeAim(Player player) {
        Aim aim = AIMS.remove(player.getUuid());
        if (aim == null || System.currentTimeMillis() - aim.atMs() > AIM_MS) return null;
        HitBox box = aim.box();
        return box.enabled && !box.owner.isDead() && !box.owner.isRemoved() ? box : null;
    }

    /** True for an interaction entity used as a hitbox (not a mob of its own). */
    public static boolean isHitBox(Entity entity) {
        return BOXES.containsKey(entity.getEntityId());
    }

    public LivingEntity owner() {
        return owner;
    }

    public double damageFactor() {
        return damageFactor;
    }

    public double impactFactor() {
        return impactFactor;
    }

    public void factors(double damage, double impact) {
        this.damageFactor = damage;
        this.impactFactor = impact;
    }

    /** A disabled box shrinks to nothing: the client can no longer aim at it. */
    public void enabled(boolean on) {
        if (enabled == on) return;
        enabled = on;
        InteractionMeta meta = (InteractionMeta) entity.getEntityMeta();
        meta.setWidth(on ? width : 0);
        meta.setHeight(on ? height : 0);
    }

    private Pos place() {
        Pos o = owner.getPosition();
        Vec forward = o.direction().withY(0);
        if (forward.lengthSquared() < 1e-6) forward = new Vec(0, 0, 1);
        forward = forward.normalize();
        return o.add(forward.mul(-back)).add(0, up, 0).withView(0, 0);
    }

    @Override
    public boolean tick() {
        if (entity.isRemoved() || owner.isRemoved() || owner.isDead()) return false;
        Pos at = place();
        if (at.distanceSquared(last) > 1e-4) {
            entity.teleport(at);
            last = at;
        }
        return true;
    }

    @Override
    public void remove() {
        BOXES.remove(entity.getEntityId());
        if (!entity.isRemoved()) entity.remove();
    }
}
