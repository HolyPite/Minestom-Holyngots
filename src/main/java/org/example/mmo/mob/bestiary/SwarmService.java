package org.example.mmo.mob.bestiary;

import net.minestom.server.coordinate.Pos;
import net.minestom.server.entity.LivingEntity;
import net.minestom.server.entity.Player;
import net.minestom.server.event.Event;
import net.minestom.server.event.EventNode;
import net.minestom.server.event.entity.EntityDeathEvent;
import net.minestom.server.instance.Instance;
import net.minestom.server.network.packet.server.play.ParticlePacket;
import net.minestom.server.particle.Particle;
import org.example.mmo.mob.boss.BossService;
import org.example.bootstrap.GameContext;
import org.example.mmo.mob.MobArchetype;
import org.example.mmo.mob.MobMetadataKeys;
import org.example.mmo.mob.MobRegistry;

import java.util.concurrent.ThreadLocalRandom;

/**
 * Rampant swarm (design §3): when a mob dies near a Rampant, more Rampants crawl out of the corpse.
 * Values: {@code BestiaryTuning.rampant}.
 */
public final class SwarmService {

    public static final String ARCHETYPE_ID = "rampant";

    private SwarmService() {}

    public static void init(EventNode<Event> node) {
        node.addListener(EntityDeathEvent.class, event -> {
            if (!(event.getEntity() instanceof LivingEntity dead) || dead instanceof Player) return;
            if (ARCHETYPE_ID.equals(dead.getTag(MobMetadataKeys.ARCHETYPE_ID))) return;
            if (dead.hasTag(BossService.PART)) return;   // a Guardian's Nœud is no corpse
            Instance instance = dead.getInstance();
            if (instance == null) return;

            BestiaryTuning.Rampant t = BestiaryTuning.get().rampant;
            Pos corpse = dead.getPosition();
            long nearby = instance.getNearbyEntities(corpse, t.corpseRadius).stream()
                    .filter(e -> e instanceof LivingEntity l && !l.isDead()
                            && ARCHETYPE_ID.equals(e.getTag(MobMetadataKeys.ARCHETYPE_ID)))
                    .count();
            if (nearby == 0 || nearby >= t.maxNearby) return;

            MobArchetype rampant = MobRegistry.get(ARCHETYPE_ID);
            if (rampant == null) return;
            ThreadLocalRandom rnd = ThreadLocalRandom.current();
            int count = (int) Math.min(t.corpseSpawnCount, t.maxNearby - nearby);
            for (int i = 0; i < count; i++) {
                Pos at = corpse.add(rnd.nextDouble(-0.6, 0.6), 0.1, rnd.nextDouble(-0.6, 0.6));
                GameContext.get().mobSpawnService().spawn(rampant, instance, at);
            }
            instance.sendGroupedPacket(new ParticlePacket(Particle.ITEM_SNOWBALL,
                    corpse.x(), corpse.y() + 0.4, corpse.z(), 0.4f, 0.3f, 0.4f, 0.1f, 15));
        });
    }
}
