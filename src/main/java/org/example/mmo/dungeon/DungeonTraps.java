package org.example.mmo.dungeon;

import net.kyori.adventure.key.Key;
import net.kyori.adventure.sound.Sound;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.minestom.server.MinecraftServer;
import net.minestom.server.color.Color;
import net.minestom.server.coordinate.Pos;
import net.minestom.server.coordinate.Vec;
import net.minestom.server.entity.Entity;
import net.minestom.server.entity.EntityType;
import net.minestom.server.entity.GameMode;
import net.minestom.server.entity.Player;
import net.minestom.server.entity.attribute.Attribute;
import net.minestom.server.entity.attribute.AttributeModifier;
import net.minestom.server.entity.attribute.AttributeOperation;
import net.minestom.server.entity.damage.Damage;
import net.minestom.server.entity.damage.DamageType;
import net.minestom.server.event.Event;
import net.minestom.server.event.EventNode;
import net.minestom.server.event.player.PlayerDisconnectEvent;
import net.minestom.server.event.player.PlayerStartDiggingEvent;
import net.minestom.server.instance.block.Block;
import net.minestom.server.network.packet.server.play.ParticlePacket;
import net.minestom.server.particle.Particle;
import net.minestom.server.timer.TaskSchedule;
import org.example.mmo.combat.mechanic.DodgeService;
import org.example.mmo.dungeon.MarkerSpec.TrapKind;
import org.example.mmo.player.death.PlayerDeathService;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;

/**
 * The symbiote traps of {@code [piege]} signs (lore: Bestiaire/Symbiotes), armed when their room wakes up.
 * Players only: the dungeon's own monsters never trigger them and are immune to them.
 * <ul>
 *   <li><b>Claqueur</b> — the floor cell of the sign. Stepping on it: jaws (evoker fangs), damage, rooted for a moment
 *   (any dodge breaks free, like the Grégane's grab), rearmed later. A little dust escapes now and then: the tell.</li>
 *   <li><b>Bulbe Aigre</b> — a honey block where the sign was. A player close by makes it swell, then burst into an
 *   acid cloud that hurts players inside; single use. Hitting it bursts it at once.</li>
 * </ul>
 * Values: {@code donjons/pieges.json5}.
 */
final class DungeonTraps {

    static final Block BULBE_BLOCK = Block.HONEY_BLOCK;

    private static final Key ROOT = Key.key("holyngots", "claqueur_root");
    private static final Sound SNAP = Sound.sound(Key.key("entity.evoker_fangs.attack"), Sound.Source.HOSTILE, 1.2f, 0.8f);
    private static final Sound SWELL = Sound.sound(Key.key("entity.puffer_fish.blow_up"), Sound.Source.HOSTILE, 1.2f, 0.6f);
    private static final Sound BURST = Sound.sound(Key.key("entity.puffer_fish.blow_out"), Sound.Source.HOSTILE, 1.5f, 0.5f);
    private static final Sound SPLASH = Sound.sound(Key.key("block.honey_block.break"), Sound.Source.HOSTILE, 1.2f, 0.7f);
    private static final Particle ACID = Particle.DUST.withProperties(new Color(0xB5C83A), 1.6f);
    private static final Particle PUS = Particle.DUST.withProperties(new Color(0xE8B23A), 1.0f);

    enum State { ARMED, FUSE, CLOUD, SPENT }

    static final class Trap {
        final TrapKind kind;
        final Vec pos;
        State state = State.ARMED;
        long untilMs;
        long lastHurtMs;
        /** Players a Claqueur already bit (ignored when it bites again, unless {@code bites = TOUJOURS}). */
        final java.util.Set<UUID> bitten = ConcurrentHashMap.newKeySet();

        Trap(TrapKind kind, Vec pos) {
            this.kind = kind;
            this.pos = pos;
        }
    }

    /** Rooted players → end of the root. */
    private static final Map<UUID, Long> ROOTED = new ConcurrentHashMap<>();

    private DungeonTraps() {}

    static void init(EventNode<Event> gameNode) {
        MinecraftServer.getSchedulerManager().buildTask(DungeonTraps::tick).repeat(TaskSchedule.tick(2)).schedule();
        DodgeService.addDodgeListener(p -> {
            if (release(p)) p.sendActionBar(Component.text("Dégagé !", NamedTextColor.GREEN));
        });
        gameNode.addListener(PlayerDisconnectEvent.class, e -> release(e.getPlayer()));
        gameNode.addListener(PlayerStartDiggingEvent.class, e -> {
            DungeonRun run = DungeonService.runAt(e.getInstance());
            if (run == null) return;
            Vec at = new Vec(e.getBlockPosition().blockX(), e.getBlockPosition().blockY(), e.getBlockPosition().blockZ());
            for (Trap t : run.traps) {
                if (t.kind == TrapKind.BULBE && t.pos.equals(at) && (t.state == State.ARMED || t.state == State.FUSE)) {
                    e.setCancelled(true);
                    burst(run, t, System.currentTimeMillis());
                }
            }
        });
    }

    static void arm(DungeonRun run, TrapKind kind, Vec pos) {
        run.traps.add(new Trap(kind, pos));
    }

    private static void tick() {
        long now = System.currentTimeMillis();
        ROOTED.entrySet().removeIf(e -> {
            if (now < e.getValue()) return false;
            Player p = MinecraftServer.getConnectionManager().getOnlinePlayerByUuid(e.getKey());
            if (p != null) p.getAttribute(Attribute.MOVEMENT_SPEED).removeModifier(ROOT);
            return true;
        });
        for (DungeonRun run : DungeonService.runs()) {
            if (run.traps.isEmpty()) continue;
            for (Trap t : run.traps) {
                switch (t.kind) {
                    case CLAQUEUR -> claqueur(run, t, now);
                    case BULBE -> bulbe(run, t, now);
                }
            }
        }
    }

    static boolean targetable(Player p) {
        return !PlayerDeathService.isDying(p) && (p.getGameMode() == GameMode.SURVIVAL || p.getGameMode() == GameMode.ADVENTURE);
    }

    // ---- Claqueur ----

    private static void claqueur(DungeonRun run, Trap t, long now) {
        DungeonTuning.Claqueur cfg = DungeonTuning.get().traps.claqueur;
        if (t.state == State.SPENT) {
            if (now < t.untilMs) return;
            t.state = State.ARMED;
        }
        // The tell: a puff of dust from the floor block, every few seconds on average (this runs every 0.1 s).
        if (cfg.dustEverySeconds > 0 && ThreadLocalRandom.current().nextDouble() < 0.1 / cfg.dustEverySeconds) {
            Block floor = run.instance.getBlock(t.pos.sub(0, 1, 0));
            if (!floor.air()) {
                run.instance.sendGroupedPacket(new ParticlePacket(Particle.BLOCK.withBlock(floor),
                        t.pos.x() + 0.5, t.pos.y() + 0.05, t.pos.z() + 0.5, 0.2f, 0.02f, 0.2f, 0f, 4));
            }
        }
        for (Player p : run.instance.getPlayers()) {
            Pos pos = p.getPosition();
            if (!targetable(p) || pos.blockX() != t.pos.blockX() || pos.blockZ() != t.pos.blockZ()
                    || (int) Math.floor(pos.y() + 0.01) != t.pos.blockY()) continue;
            if (cfg.bites != DungeonTuning.ClaqueurBites.TOUJOURS && t.bitten.contains(p.getUuid())) continue;
            snap(run, t, p, cfg, now);
            return;
        }
    }

    private static void snap(DungeonRun run, Trap t, Player victim, DungeonTuning.Claqueur cfg, long now) {
        t.state = State.SPENT;
        t.bitten.add(victim.getUuid());
        t.untilMs = now + (long) (Math.max(0, cfg.rearmSeconds) * 1000);
        Pos at = new Pos(t.pos.x() + 0.5, t.pos.y(), t.pos.z() + 0.5);
        Entity jaws = new Entity(EntityType.EVOKER_FANGS);
        jaws.setInstance(run.instance, at).thenRun(() -> jaws.triggerStatus((byte) 4));
        jaws.scheduleRemove(java.time.Duration.ofMillis(1200));
        run.instance.playSound(SNAP, at.x(), at.y(), at.z());
        if (cfg.damage > 0) victim.damage(Damage.fromPosition(DamageType.GENERIC, at, (float) cfg.damage));
        if (cfg.rootSeconds > 0) {
            ROOTED.put(victim.getUuid(), now + (long) (cfg.rootSeconds * 1000));
            var speed = victim.getAttribute(Attribute.MOVEMENT_SPEED);
            speed.removeModifier(ROOT);
            speed.addModifier(new AttributeModifier(ROOT, -1, AttributeOperation.ADD_MULTIPLIED_TOTAL));
            victim.sendActionBar(Component.text("Un Claqueur ! Esquive pour te dégager", NamedTextColor.RED));
        }
    }

    /** Frees a rooted player; true if they were rooted. */
    private static boolean release(Player p) {
        if (ROOTED.remove(p.getUuid()) == null) return false;
        p.getAttribute(Attribute.MOVEMENT_SPEED).removeModifier(ROOT);
        return true;
    }

    // ---- Bulbe Aigre ----

    private static void bulbe(DungeonRun run, Trap t, long now) {
        DungeonTuning.Bulbe cfg = DungeonTuning.get().traps.bulbe;
        Vec c = t.pos.add(0.5, 0.5, 0.5);
        switch (t.state) {
            case ARMED -> {
                double r = Math.max(0.5, cfg.triggerRadius);
                for (Player p : run.instance.getPlayers()) {
                    if (targetable(p) && p.getPosition().add(0, 1, 0).distanceSquared(c) <= r * r) {
                        t.state = State.FUSE;
                        t.untilMs = now + (long) (Math.max(0, cfg.fuseSeconds) * 1000);
                        run.instance.playSound(SWELL, c.x(), c.y(), c.z());
                        break;
                    }
                }
            }
            case FUSE -> {
                run.instance.sendGroupedPacket(new ParticlePacket(PUS, c.x(), c.y(), c.z(), 0.4f, 0.4f, 0.4f, 0f, 6));
                if (now >= t.untilMs) burst(run, t, now);
            }
            case CLOUD -> {
                double r = Math.max(0.5, cfg.cloudRadius);
                run.instance.sendGroupedPacket(new ParticlePacket(ACID, c.x(), c.y() - 0.5, c.z(), (float) (r * 0.45), 0.8f, (float) (r * 0.45), 0f, 18));
                if (now - t.lastHurtMs >= 500) {
                    t.lastHurtMs = now;
                    float amount = (float) (Math.max(0, cfg.damagePerSecond) * 0.5);
                    for (Player p : run.instance.getPlayers()) {
                        if (amount > 0 && targetable(p) && p.getPosition().add(0, 1, 0).distanceSquared(c) <= r * r) {
                            p.damage(Damage.fromPosition(DamageType.GENERIC, c, amount));
                        }
                    }
                }
                if (now >= t.untilMs) t.state = State.SPENT;
            }
            case SPENT -> {}
        }
    }

    private static void burst(DungeonRun run, Trap t, long now) {
        DungeonTuning.Bulbe cfg = DungeonTuning.get().traps.bulbe;
        t.state = State.CLOUD;
        t.untilMs = now + (long) (Math.max(0, cfg.cloudSeconds) * 1000);
        t.lastHurtMs = 0;
        if (run.instance.getBlock(t.pos).compare(BULBE_BLOCK)) run.instance.setBlock(t.pos, Block.AIR);
        Vec c = t.pos.add(0.5, 0.5, 0.5);
        run.instance.playSound(BURST, c.x(), c.y(), c.z());
        run.instance.playSound(SPLASH, c.x(), c.y(), c.z());
        run.instance.sendGroupedPacket(new ParticlePacket(Particle.ITEM_SLIME, c.x(), c.y(), c.z(), 0.6f, 0.6f, 0.6f, 0.15f, 40));
    }
}
