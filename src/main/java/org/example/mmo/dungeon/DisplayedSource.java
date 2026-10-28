package org.example.mmo.dungeon;

import net.kyori.adventure.key.Key;
import net.kyori.adventure.sound.Sound;
import net.kyori.adventure.text.Component;
import net.minestom.server.MinecraftServer;
import net.minestom.server.coordinate.Pos;
import net.minestom.server.coordinate.Vec;
import net.minestom.server.entity.EntityType;
import net.minestom.server.entity.LivingEntity;
import net.minestom.server.entity.attribute.Attribute;
import net.minestom.server.instance.block.Block;
import net.minestom.server.network.packet.server.play.ParticlePacket;
import net.minestom.server.particle.Particle;
import net.minestom.server.tag.Tag;
import net.minestom.server.timer.TaskSchedule;
import org.example.mmo.combat.ui.MobHealthBarService;
import org.example.mmo.dungeon.DungeonTuning.SourceKind;
import org.example.mmo.mob.MobMetadataKeys;
import org.example.mmo.mob.boss.fx.HitBox;
import org.example.mmo.mob.boss.fx.Pulse;

/**
 * A source drawn as a displayed block that beats (design {@code fioles-et-ichon.md} §4): what players hit is a
 * hitbox relaying to an invisible living body that holds the HP and the nameplate (like a Guardian's Nœud). It
 * beats faster as it is hurt; its death is the source's death ({@link DungeonMarkers}).
 */
final class DisplayedSource {

    private static final Sound BEAT = Sound.sound(Key.key("block.slime_block.step"), Sound.Source.HOSTILE, 0.8f, 0.5f);

    private final DungeonRun run;
    private final LivingEntity body;
    private final Pulse visual;
    private final HitBox box;
    private final Pos centre;
    private final double size;
    private int ticks;
    private int period = 30;

    private DisplayedSource(DungeonRun run, MarkerSpec.Source spec, String key, SourceKind kind, Tag<String> kindTag, Vec at) {
        this.run = run;
        this.size = Math.max(0.4, kind.displaySize);
        Pos floor = new Pos(at.x() + 0.5, at.y(), at.z() + 0.5);
        this.centre = floor.add(0, size / 2, 0);
        double health = Math.max(1, kind.health);
        body = new LivingEntity(EntityType.ARMOR_STAND);
        body.setInvisible(true);
        body.setNoGravity(true);
        body.setSilent(true);
        body.getAttribute(Attribute.MAX_HEALTH).setBaseValue(health);
        body.getAttribute(Attribute.KNOCKBACK_RESISTANCE).setBaseValue(1);
        body.setHealth((float) health);
        body.setTag(DungeonMarkers.SOURCE, key);
        body.setTag(kindTag, spec.kind());
        body.setTag(MobMetadataKeys.DISPLAY_NAME, Component.text(kind.name));
        body.setInstance(run.instance, floor).thenRun(() -> MobHealthBarService.attach(body));
        Block block = kind.block == null ? null : Block.fromKey(kind.block.trim());
        visual = new Pulse(run.instance, centre, block == null ? Block.SLIME_BLOCK : block, size, period, 0.1);
        box = new HitBox(run.instance, body, 0, 0, size * 1.1, size * 1.1, 1, 1);
    }

    /** @param key the source's identity in the run ({@link DungeonRun#sourceKey}) */
    static void spawn(DungeonRun run, MarkerSpec.Source spec, String key, SourceKind kind, Tag<String> kindTag, Vec at) {
        DisplayedSource source = new DisplayedSource(run, spec, key, kind, kindTag, at);
        run.spawned.add(source.body);
        run.displayedSources.add(source);
    }

    /** One task for every run: the beats and the hitboxes follow every tick. */
    static void init() {
        MinecraftServer.getSchedulerManager().buildTask(() -> {
            for (DungeonRun run : DungeonService.runs()) run.displayedSources.removeIf(s -> !s.tick());
        }).repeat(TaskSchedule.tick(1)).schedule();
    }

    private boolean tick() {
        if (body.isDead()) {
            burst();
            return false;
        }
        if (body.isRemoved()) {   // the run closes, or the dungeon is won: quietly
            remove();
            return false;
        }
        ticks++;
        double ratio = body.getHealth() / Math.max(1, body.getAttribute(Attribute.MAX_HEALTH).getValue());
        int wanted = (int) Math.round(10 + 20 * ratio);   // 30 ticks at full health, 10 when nearly dead
        if (wanted != period) {
            period = wanted;
            visual.rhythm(period, 0.1 + 0.12 * (1 - ratio));
        }
        if (ticks % period == 0) run.instance.playSound(BEAT, centre.x(), centre.y(), centre.z());
        visual.tick();
        box.tick();
        return true;
    }

    private void burst() {
        run.instance.sendGroupedPacket(new ParticlePacket(Particle.ITEM_SLIME, centre.x(), centre.y(), centre.z(),
                (float) size * 0.6f, (float) size * 0.5f, (float) size * 0.6f, 0.3f, 90));
        run.instance.sendGroupedPacket(new ParticlePacket(Particle.SPLASH, centre.x(), centre.y(), centre.z(),
                (float) size * 0.5f, (float) size * 0.4f, (float) size * 0.5f, 0.3f, 40));
        remove();
        if (!body.isRemoved()) body.remove();
    }

    private void remove() {
        visual.remove();
        box.remove();
    }
}
