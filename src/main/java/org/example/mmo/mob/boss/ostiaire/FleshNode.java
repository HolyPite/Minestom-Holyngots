package org.example.mmo.mob.boss.ostiaire;

import net.kyori.adventure.text.Component;
import net.minestom.server.coordinate.Pos;
import net.minestom.server.entity.EntityType;
import net.minestom.server.entity.LivingEntity;
import net.minestom.server.entity.attribute.Attribute;
import net.minestom.server.instance.block.Block;
import net.minestom.server.particle.Particle;
import org.example.mmo.combat.ui.MobHealthBarService;
import org.example.mmo.mob.MobMetadataKeys;
import org.example.mmo.mob.boss.BossFight;
import org.example.mmo.mob.boss.BossService;
import org.example.mmo.mob.boss.fx.BossFx;
import org.example.mmo.mob.boss.fx.HitBox;
import org.example.mmo.mob.boss.fx.Pulse;
import org.example.mmo.mob.boss.fx.Tendril;

/**
 * A Nœud de chair (design gardien §4): a displayed pustule on a wall of the Cœur, tied to the Ostiaire by a
 * cord. What players hit is a hitbox relaying to an invisible living body that holds the HP, so the whole
 * combat (numbers, nameplate, cleave) works on it.
 */
final class FleshNode implements BossFx {

    private static final double SIZE = 0.9;

    private final BossFight fight;
    private final Pos spot;
    private final LivingEntity body;
    private final Pulse visual;
    private final HitBox box;
    private final Tendril cord;
    private boolean burst;

    FleshNode(BossFight fight, Pos spot, double health) {
        this.fight = fight;
        this.spot = spot;
        body = new LivingEntity(EntityType.ARMOR_STAND);
        body.setInvisible(true);
        body.setNoGravity(true);
        body.setSilent(true);
        body.getAttribute(Attribute.MAX_HEALTH).setBaseValue(health);
        body.getAttribute(Attribute.KNOCKBACK_RESISTANCE).setBaseValue(1);
        body.setHealth((float) health);
        body.setTag(BossService.PART, fight.boss().getUuid());
        body.setTag(MobMetadataKeys.DISPLAY_NAME, Component.text("Nœud de chair"));
        body.setInstance(fight.instance(), bodyPos()).thenRun(() -> MobHealthBarService.attach(body));
        visual = new Pulse(fight.instance(), spot, Block.NETHER_WART_BLOCK, SIZE, 16, 0.12);
        box = new HitBox(fight.instance(), body, 0, spot.y() - SIZE * 0.7 - bodyPos().y(), SIZE * 1.4, SIZE * 1.4, 1, 1);
        cord = new Tendril(fight.instance(), chest(), Block.CRIMSON_HYPHAE, 6, 0.22);
        cord.set(chest(), spot, 0.8, 0.15, 0);
        fight.particles(Particle.CRIMSON_SPORE, spot, 0.4f, 12);
        fight.sound("block.sculk.spread", spot, 1f, 0.6f);
    }

    private Pos bodyPos() {
        return spot.sub(0, 0.85, 0);
    }

    private Pos chest() {
        return fight.position().add(0, fight.boss().getBoundingBox().height() * 0.6, 0);
    }

    boolean alive() {
        return !burst && !body.isDead() && !body.isRemoved();
    }

    @Override
    public boolean tick() {
        if (!alive()) {
            if (!burst) burstFx();
            return false;
        }
        if (body.getPosition().distanceSquared(bodyPos()) > 0.01) {
            body.setVelocity(net.minestom.server.coordinate.Vec.ZERO);
            body.teleport(bodyPos());
        }
        visual.tick();
        box.tick();
        cord.tick();
        return true;
    }

    private void burstFx() {
        burst = true;
        fight.sound("block.slime_block.break", spot, 1.4f, 0.5f);
        fight.sound("entity.warden.hurt", spot, 1f, 1.4f);
        fight.particles(Particle.ITEM_SLIME, spot, 0.5f, 30);
        fight.particles(Particle.CRIMSON_SPORE, spot, 0.6f, 20);
        cord.snap(Particle.CRIMSON_SPORE);
    }

    @Override
    public void remove() {
        burst = true;
        visual.remove();
        box.remove();
        cord.remove();
        if (!body.isRemoved()) body.remove();
    }
}
