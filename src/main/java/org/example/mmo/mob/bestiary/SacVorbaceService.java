package org.example.mmo.mob.bestiary;

import net.kyori.adventure.key.Key;
import net.kyori.adventure.sound.Sound;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.minestom.server.coordinate.Pos;
import net.minestom.server.coordinate.Vec;
import net.minestom.server.entity.Entity;
import net.minestom.server.entity.EntityType;
import net.minestom.server.entity.LivingEntity;
import net.minestom.server.entity.Player;
import net.minestom.server.entity.attribute.Attribute;
import net.minestom.server.entity.attribute.AttributeModifier;
import net.minestom.server.entity.attribute.AttributeOperation;
import net.minestom.server.event.Event;
import net.minestom.server.event.EventNode;
import net.minestom.server.event.entity.EntityDamageEvent;
import net.minestom.server.instance.Instance;
import net.minestom.server.network.packet.server.play.ParticlePacket;
import net.minestom.server.network.packet.server.play.SetPassengersPacket;
import net.minestom.server.particle.Particle;
import net.minestom.server.tag.Tag;
import org.example.bootstrap.GameContext;
import org.example.mmo.combat.CombatTuning;
import org.example.mmo.combat.mechanic.StabilityManager;
import org.example.mmo.combat.ui.FloatingCombatText;
import org.example.mmo.combat.util.HealthUtils;
import org.example.mmo.combat.util.StatUtils;
import org.example.mmo.item.GameItem;
import org.example.mmo.item.ItemRegistry;
import org.example.mmo.item.datas.StatType;
import org.example.mmo.mob.MobMetadataKeys;
import org.example.utils.TKit;

import java.time.Duration;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Sac-Vorbace mechanics (design §2): the dorsal pocket as a weak point, the pocket burst (the mob
 * turns into a zoglin, loses armour and speed, drops its cargo), and the escape with the cargo.
 * Values: {@code BestiaryTuning.sacVorbace}.
 */
public final class SacVorbaceService {

    public static final String ARCHETYPE_ID = "sac_vorbace";

    private static final Tag<Double> POCKET_DAMAGE = Tag.Double("holyngots:pocket_damage").defaultValue(0.0);
    private static final Tag<Boolean> POCKET_BURST = Tag.Boolean("holyngots:pocket_burst").defaultValue(false);
    private static final Tag<Long> FLEE_START_MS = Tag.Long("holyngots:flee_start_ms");
    private static final Tag<Pos> FLEE_START_POS = Tag.Transient("holyngots:flee_start_pos");

    private static final Key BURST_ARMOR = Key.key("holyngots", "pocket_burst_armor");
    private static final Key BURST_SLOW = Key.key("holyngots", "pocket_burst_slow");

    private static final Sound SQUISH = Sound.sound(Key.key("entity.slime.squish"), Sound.Source.HOSTILE, 0.8f, 0.7f);
    private static final Sound BURST = Sound.sound(Key.key("entity.slime.death"), Sound.Source.HOSTILE, 1.2f, 0.5f);
    private static final Sound ESCAPE = Sound.sound(Key.key("entity.hoglin.retreat"), Sound.Source.HOSTILE, 1.0f, 1.0f);

    private SacVorbaceService() {}

    public static void init(EventNode<Event> node) {
        node.addListener(EntityDamageEvent.class, event -> {
            if (!(event.getEntity() instanceof LivingEntity victim) || !isVorbace(victim)) return;
            if (event.isCancelled() || victim.getTag(POCKET_BURST)) return;
            Entity attacker = event.getDamage().getAttacker();
            if (!(attacker instanceof LivingEntity living) || !hitsPocket(living, victim)) return;
            onPocketHit(victim, living, event.getDamage().getAmount());
        });
    }

    static BestiaryTuning.SacVorbace t() {
        return BestiaryTuning.get().sacVorbace;
    }

    public static boolean isVorbace(LivingEntity entity) {
        return ARCHETYPE_ID.equals(entity.getTag(MobMetadataKeys.ARCHETYPE_ID));
    }

    /** Damage multiplier for the combat engine: bonus when the hit lands on an intact pocket. */
    public static double damageMultiplier(LivingEntity attacker, LivingEntity victim) {
        if (attacker == null || !isVorbace(victim) || victim.getTag(POCKET_BURST)) return 1.0;
        return hitsPocket(attacker, victim) ? 1.0 + t().weakPointDamageBonus : 1.0;
    }

    /** True if the attacker stands behind the mob (beyond {@code weakPointAngle} from its facing). */
    static boolean hitsPocket(LivingEntity attacker, LivingEntity victim) {
        Vec facing = victim.getPosition().direction().withY(0);
        Vec toAttacker = attacker.getPosition().sub(victim.getPosition()).asVec().withY(0);
        if (facing.lengthSquared() < 1e-4 || toAttacker.lengthSquared() < 1e-4) return false;
        double angle = Math.toDegrees(Math.acos(Math.max(-1, Math.min(1, facing.normalize().dot(toAttacker.normalize())))));
        return angle >= t().weakPointAngle;
    }

    /** Fleeing while low on HP with the pocket intact (drives the FleeGoal). */
    public static boolean shouldFlee(LivingEntity vorbace) {
        if (vorbace.getTag(POCKET_BURST)) return false;
        float max = HealthUtils.resolveMaxHealth(vorbace);
        return max > 0 && vorbace.getHealth() / max <= t().fleeHealthRatio;
    }

    /** Called every tick by the archetype: makes the mob vanish with its cargo once it has fled far or long enough. */
    public static void tickEscape(LivingEntity vorbace) {
        if (!shouldFlee(vorbace)) {
            vorbace.removeTag(FLEE_START_MS);
            return;
        }
        long now = System.currentTimeMillis();
        if (!vorbace.hasTag(FLEE_START_MS)) {
            vorbace.setTag(FLEE_START_MS, now);
            vorbace.setTag(FLEE_START_POS, vorbace.getPosition());
            return;
        }
        Pos start = vorbace.getTag(FLEE_START_POS);
        boolean far = start != null && start.distance(vorbace.getPosition()) >= t().fleeMaxDistance;
        if (far || now - vorbace.getTag(FLEE_START_MS) >= t().fleeMaxMs) escape(vorbace);
    }

    /** Cargo is dropped on death only if the pocket is still intact (otherwise it already burst). */
    public static void onDeath(LivingEntity vorbace) {
        if (!vorbace.getTag(POCKET_BURST)) dropCargo(vorbace);
        else dropPocket(vorbace);
    }

    /** Pierced then killed: now and then its pocket can be kept — a bag, epic or better (design sacs.md §5). */
    private static void dropPocket(LivingEntity vorbace) {
        org.example.mmo.bag.BagTuning t = org.example.mmo.bag.BagTuning.get();
        Instance instance = vorbace.getInstance();
        ThreadLocalRandom rnd = ThreadLocalRandom.current();
        if (instance == null || t.vorbacePocketRarities == null || rnd.nextDouble() * 100 >= t.vorbacePocketChance) return;
        double total = 0;
        for (double w : t.vorbacePocketRarities.values()) total += Math.max(0, w);
        double roll = rnd.nextDouble() * total;
        org.example.mmo.item.datas.Rarity rarity = null;
        for (var entry : t.vorbacePocketRarities.entrySet()) {
            roll -= Math.max(0, entry.getValue());
            if (roll < 0) {
                rarity = entry.getKey();
                break;
            }
        }
        if (rarity == null) return;
        for (GameItem item : ItemRegistry.all().values()) {
            if (org.example.mmo.bag.Bags.isBag(item) && item.rarity == rarity) {
                drop(instance, vorbace.getPosition().add(0, 0.8, 0), item.id, 1);
                return;
            }
        }
    }

    private static void onPocketHit(LivingEntity victim, LivingEntity attacker, float amount) {
        double extraImpact = (StatUtils.getTotal(attacker, StatType.STABILITY_BREAK) + CombatTuning.get().garde.baseImpact)
                * t().weakPointExtraImpact;
        StabilityManager.applyStabilityDamage(victim, extraImpact);

        double pocket = victim.getTag(POCKET_DAMAGE) + amount;
        victim.setTag(POCKET_DAMAGE, pocket);
        Instance instance = victim.getInstance();
        if (instance != null) {
            Pos p = victim.getPosition();
            instance.playSound(SQUISH, p.x(), p.y(), p.z());
            instance.sendGroupedPacket(new ParticlePacket(Particle.ITEM_SLIME,
                    p.x(), p.y() + 1.0, p.z(), 0.4f, 0.3f, 0.4f, 0.05f, 8));
        }
        if (pocket >= t().pocketHealth) burst(victim);
    }

    private static void burst(LivingEntity victim) {
        victim.setTag(POCKET_BURST, true);
        victim.switchEntityType(EntityType.ZOGLIN);
        // switchEntityType respawns the mob for viewers but skips the passenger link (handled by
        // EntityView on normal spawns): re-send it so the nameplate TextDisplay stays mounted.
        if (victim.hasPassenger()) {
            victim.sendPacketToViewers(new SetPassengersPacket(victim.getEntityId(),
                    victim.getPassengers().stream().map(Entity::getEntityId).toList()));
        }
        victim.getAttribute(Attribute.ARMOR).addModifier(
                new AttributeModifier(BURST_ARMOR, -t().burstArmorMalus, AttributeOperation.ADD_MULTIPLIED_TOTAL));
        victim.getAttribute(Attribute.MOVEMENT_SPEED).addModifier(
                new AttributeModifier(BURST_SLOW, -t().burstSlow, AttributeOperation.ADD_MULTIPLIED_TOTAL));
        Instance instance = victim.getInstance();
        if (instance != null) {
            Pos p = victim.getPosition();
            instance.playSound(BURST, p.x(), p.y(), p.z());
            instance.sendGroupedPacket(new ParticlePacket(Particle.ITEM_SLIME,
                    p.x(), p.y() + 1.0, p.z(), 0.8f, 0.6f, 0.8f, 0.2f, 40));
        }
        FloatingCombatText.showLabel(victim, Component.text("POCHE PERCÉE", NamedTextColor.GREEN).decorate(TextDecoration.BOLD));
        dropCargo(victim);
    }

    private static void escape(LivingEntity vorbace) {
        Instance instance = vorbace.getInstance();
        if (instance != null) {
            Pos p = vorbace.getPosition();
            instance.playSound(ESCAPE, p.x(), p.y(), p.z());
            instance.sendGroupedPacket(new ParticlePacket(Particle.POOF, p.x(), p.y() + 0.8, p.z(), 0.6f, 0.6f, 0.6f, 0.05f, 25));
            for (Player player : instance.getPlayers()) {
                if (player.getPosition().distanceSquared(p) <= 48 * 48) {
                    player.sendActionBar(Component.text("Le Sac-Vorbace s'est enfui avec sa cargaison…", NamedTextColor.GRAY));
                }
            }
        }
        GameContext.get().mobSpawnService().remove(vorbace.getUuid());
        vorbace.remove();
    }

    private static void dropCargo(LivingEntity vorbace) {
        Instance instance = vorbace.getInstance();
        if (instance == null) return;
        ThreadLocalRandom rnd = ThreadLocalRandom.current();
        Pos at = vorbace.getPosition().add(0, 0.8, 0);
        drop(instance, at, "bone", rnd.nextInt(2, 5));
        drop(instance, at, "copper_coin", rnd.nextInt(15, 31));
    }

    private static void drop(Instance instance, Pos at, String itemId, int amount) {
        GameItem item = ItemRegistry.byId(itemId);
        if (item == null || amount <= 0) return;
        ThreadLocalRandom rnd = ThreadLocalRandom.current();
        Vec velocity = new Vec(rnd.nextDouble(-3, 3), 5, rnd.nextDouble(-3, 3));
        TKit.drop(instance, item.toItemStack().withAmount(amount), at, Duration.ofMillis(800), velocity);
    }
}
