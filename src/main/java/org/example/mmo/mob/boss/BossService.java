package org.example.mmo.mob.boss;

import net.minestom.server.MinecraftServer;
import net.minestom.server.entity.Entity;
import net.minestom.server.entity.EntityCreature;
import net.minestom.server.entity.LivingEntity;
import net.minestom.server.entity.Player;
import net.minestom.server.entity.damage.Damage;
import net.minestom.server.event.Event;
import net.minestom.server.event.EventNode;
import net.minestom.server.event.entity.EntityDamageEvent;
import net.minestom.server.event.entity.EntityDeathEvent;
import net.minestom.server.tag.Tag;
import net.minestom.server.timer.TaskSchedule;
import org.example.mmo.combat.mechanic.StabilityManager;
import org.example.mmo.mob.boss.fx.HitBox;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The boss engine (design {@code docs/design/gardien.md} §8): one {@link BossFight} per living boss, ticked
 * every server tick. A boss archetype calls {@link #start} from its {@code onSpawn}; a dungeon then gives it its
 * room with {@link #bind}. Threat comes from the damage and the Impact players deal it.
 */
public final class BossService {

    private static final Logger LOG = LoggerFactory.getLogger(BossService.class);

    /** On the living parts of a fight (a Nœud's body): the UUID of their boss. */
    public static final Tag<UUID> PART = Tag.UUID("holyngots:boss_part");

    private static final Map<UUID, BossFight> FIGHTS = new ConcurrentHashMap<>();

    private BossService() {}

    public static void init(EventNode<Event> gameNode) {
        HitBox.init(gameNode);
        gameNode.addListener(EntityDamageEvent.class, e -> {
            if (e.isCancelled()) return;
            Damage damage = e.getDamage();
            if (damage == null || !(damage.getAttacker() instanceof Player player)) return;
            Entity victim = e.getEntity();
            BossFight fight = FIGHTS.get(victim.getUuid());
            if (fight != null) {
                fight.addThreat(player, damage.getAmount());
                return;
            }
            UUID owner = victim.getTag(PART);
            BossFight parent = owner == null ? null : FIGHTS.get(owner);
            if (parent != null) parent.focus = player;
        });
        StabilityManager.addImpactListener((victim, source, amount) -> {
            BossFight fight = FIGHTS.get(victim.getUuid());
            if (fight != null && source instanceof Player p) fight.addThreat(p, amount * GardienTuning.get().common.threatImpactWeight);
        });
        gameNode.addListener(EntityDeathEvent.class, e -> {
            BossFight fight = FIGHTS.remove(e.getEntity().getUuid());
            if (fight != null) fight.end();
        });
        MinecraftServer.getSchedulerManager().buildTask(BossService::tick).repeat(TaskSchedule.tick(1)).schedule();
    }

    /** Makes {@code boss} a boss run by {@code script}; its arena is a test ring until {@link #bind} gives it a room. */
    public static BossFight start(EntityCreature boss, BossScript script) {
        BossFight fight = new BossFight(boss, script, BossArena.around(boss.getPosition(), GardienTuning.get().common.testArenaRadius));
        FIGHTS.put(boss.getUuid(), fight);
        return fight;
    }

    /** Gives a boss its room (a dungeon's Cœur). Call right after spawning it. */
    public static void bind(LivingEntity boss, BossArena arena) {
        BossFight fight = FIGHTS.get(boss.getUuid());
        if (fight != null) fight.arena(arena);
    }

    public static BossFight fight(LivingEntity boss) {
        return FIGHTS.get(boss.getUuid());
    }

    /** Share of the damage {@code victim} takes from its boss state (1 for anything else). */
    public static double damageTakenFactor(LivingEntity victim) {
        BossFight fight = FIGHTS.get(victim.getUuid());
        return fight == null ? 1 : fight.damageTaken();
    }

    private static void tick() {
        for (Map.Entry<UUID, BossFight> entry : FIGHTS.entrySet()) {
            BossFight fight = entry.getValue();
            try {
                fight.tick();
            } catch (RuntimeException ex) {
                LOG.error("Boss fight tick failed", ex);
            }
            if (fight.ended()) FIGHTS.remove(entry.getKey());
        }
    }
}
