package org.example.mmo.mob.boss.ostiaire;

import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.text.Component;
import net.minestom.server.coordinate.Pos;
import net.minestom.server.coordinate.Vec;
import net.minestom.server.entity.EntityPose;
import net.minestom.server.entity.metadata.monster.WardenMeta;
import net.minestom.server.instance.block.Block;
import net.minestom.server.particle.Particle;
import org.example.mmo.combat.mechanic.StabilityManager;
import org.example.mmo.combat.util.HealthUtils;
import org.example.mmo.mob.boss.BossFight;
import org.example.mmo.mob.boss.BossPhase;
import org.example.mmo.mob.boss.BossScript;
import org.example.mmo.mob.boss.GardienTuning;
import org.example.mmo.mob.boss.attack.Charge;
import org.example.mmo.mob.boss.attack.Combo;
import org.example.mmo.mob.boss.attack.Eruption;
import org.example.mmo.mob.boss.attack.Fixate;
import org.example.mmo.mob.boss.attack.Slam;
import org.example.mmo.mob.boss.attack.Spit;
import org.example.mmo.mob.boss.attack.Summon;
import org.example.mmo.mob.boss.attack.Sweep;
import org.example.mmo.mob.boss.fx.HitBox;
import org.example.mmo.mob.boss.fx.Pulse;
import org.example.utils.TextStyles;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * L'Ostiaire, Guardian of the Caverne's Cœur (design {@code docs/design/gardien.md}). Phase 1 « L'Éveil »
 * (Fauche, Martèlement, Fixation), phase 2 « L'Ancrage » from {@code anchorAt} of its HP (it anchors to the
 * heart, Nœuds of flesh heal and shield it; it spits, raises tendrils, calls Rampants — the last Nœud cut
 * snaps the cords into a long Brèche), phase 3 « L'Arrachement » (faster, shorter announcements, combos, a
 * charge to bait into a wall, and the heart's Pulsation every {@code pulse.everySeconds}).
 */
public final class OstiaireScript implements BossScript {

    private static final Logger LOG = LoggerFactory.getLogger(OstiaireScript.class);

    private Pulse heart;
    private HitBox back;
    private HitBox chest;
    private final List<FleshNode> nodes = new ArrayList<>();
    private int nodesTotal;
    private boolean anchored;
    private boolean cordsBroken;
    private int walkTicks;
    private long nextPulseMs;

    private static GardienTuning.Ostiaire t() {
        return GardienTuning.get().ostiaire;
    }

    @Override
    public Component name() {
        return TextStyles.gradientBold("L'Ostiaire", TextStyles.MOB_START, TextStyles.MOB_END);
    }

    @Override
    public List<BossPhase> phases(BossFight f) {
        Sweep sweep = new Sweep(() -> t().sweep);
        Slam slam = new Slam(() -> t().slam);
        Fixate fixate = new Fixate(() -> t().fixation);
        Combo combo = new Combo("enchainement",
                List.of(new Sweep(() -> t().sweep), new Sweep(() -> t().sweep), new Slam(() -> t().slam)),
                () -> 10, d -> d <= t().sweep.range + 0.5);

        BossPhase eveil = BossPhase.builder("eveil", BossBar.Color.YELLOW)
                .attack(sweep).attack(slam).attack(fixate)
                .onEnter(fight -> {
                    anger(fight, 40);
                    if (heart != null) heart.rhythm(30, 0.06);
                    int emerge = t().emergeTicks;
                    fight.pose(EntityPose.EMERGING, emerge);
                    fight.sound("entity.warden.emerge", 2f, 0.8f);
                    fight.lock(emerge, null);
                    fight.title("L'Ostiaire s'éveille", "Le Gardien du Cœur sort de la chair");
                })
                .until(fight -> fight.healthRatio() <= t().anchorAt)
                .build();

        BossPhase ancrage = BossPhase.builder("ancrage", BossBar.Color.PURPLE)
                .attack(new Spit(() -> t().spit))
                .attack(new Eruption(() -> t().tendril))
                .attack(new Summon(() -> t().summon, fight -> {
                    if (heart != null) heart.beat(0.25, 3);
                }))
                .attack(sweep)
                .attackWhen(fight -> anchored && !cordsBroken)
                .chaseWhen(fight -> false)
                .onEnter(fight -> {
                    anchored = false;
                    cordsBroken = false;
                    walkTicks = 0;
                    anger(fight, 80);
                    if (heart != null) heart.rhythm(20, 0.1);
                    fight.pose(EntityPose.ROARING, t().roarTicks);
                    fight.sound("entity.warden.roar", 2f, 0.8f);
                    fight.lock(t().roarTicks, null);
                })
                .onTick(this::anchoring)
                .until(fight -> cordsBroken && !fight.inBreach())
                .build();

        BossPhase arrachement = BossPhase.builder("arrachement", BossBar.Color.RED)
                .attack(sweep).attack(slam).attack(fixate).attack(combo)
                .attack(new Charge(() -> t().charge))
                .speedBonus(t().rageSpeedBonus)
                .telegraph(t().rageTelegraphFactor)
                .onEnter(fight -> {
                    anger(fight, 150);
                    if (heart != null) heart.rhythm(12, 0.12);
                    fight.pose(EntityPose.ROARING, 40);
                    fight.sound("entity.warden.roar", 2f, 0.6f);
                    fight.title("L'Ostiaire est arraché", "Fou de douleur — écoute le Cœur");
                    fight.arena().onRage().run();
                    nextPulseMs = System.currentTimeMillis() + (long) (t().pulse.everySeconds * 1000);
                })
                .onTick(fight -> {
                    if (System.currentTimeMillis() < nextPulseMs) return;
                    fight.add(new HeartPulse(fight, heart));
                    nextPulseMs = System.currentTimeMillis() + (long) (t().pulse.everySeconds * 1000);
                })
                .build();

        return List.of(eveil, ancrage, arrachement);
    }

    @Override
    public void onStart(BossFight f) {
        setup(f);
    }

    @Override
    public void onReset(BossFight f) {
        nodes.clear();
        anchored = false;
        cordsBroken = false;
        setup(f);
    }

    /** The heart and the two weak points; dropped by the fight on reset and at the end, so built again here. */
    private void setup(BossFight f) {
        GardienTuning.Ostiaire o = t();
        Vec front = f.arena().front().withY(0);
        front = front.lengthSquared() < 1e-6 ? new Vec(0, 0, 1) : front.normalize();
        Pos at = f.arena().anchor().sub(front.mul(o.heartBack)).add(0, o.heartUp, 0);
        Block block = Block.fromKey(o.heartBlock);
        heart = f.add(new Pulse(f.instance(), at, block == null ? Block.NETHER_WART_BLOCK : block, o.heartSize, 30, 0.06));
        double half = f.boss().getBoundingBox().width() / 2;
        back = f.add(new HitBox(f.instance(), f.boss(), half + 0.2, 0.8, 0.9, 2.0, 1, o.backImpactFactor));
        chest = f.add(new HitBox(f.instance(), f.boss(), -(half + 0.15), f.boss().getBoundingBox().height() * 0.5, 0.9, 1.1, o.chestDamageFactor, 1));
        chest.enabled(false);
    }

    @Override
    public void onTick(BossFight f) {
        if (chest != null) chest.enabled(f.inBreach());
    }

    private void anchoring(BossFight f) {
        GardienTuning.Ostiaire o = t();
        if (cordsBroken || f.locked()) return;
        if (!anchored) {
            Pos anchor = f.arena().anchor();
            if (f.walkTo(anchor, 1.2) || ++walkTicks > o.anchorWalkSeconds * 20) anchor(f);
            return;
        }
        nodes.removeIf(n -> !n.alive());
        float max = HealthUtils.resolveMaxHealth(f.boss());
        if (f.ticks() % 20 == 0 && !nodes.isEmpty()) {
            double cap = max * o.anchorAt;
            double heal = Math.min(cap - f.boss().getHealth(), max * o.regenPerNodePerSecond * nodes.size());
            if (heal > 0) {
                HealthUtils.heal(f.boss(), heal);
                f.particles(Particle.HEART, f.position().add(0, f.boss().getEyeHeight(), 0), 0.4f, 1);
            }
        }
        if (nodes.isEmpty()) snapCords(f);
    }

    private void anchor(BossFight f) {
        GardienTuning.Ostiaire o = t();
        anchored = true;
        f.stop();
        Vec front = f.arena().front().withY(0);
        Pos anchor = f.arena().anchor();
        f.boss().teleport(front.lengthSquared() < 1e-6 ? anchor : anchor.withDirection(front));
        f.root(true);
        f.damageTaken(o.anchoredDamageTaken);
        if (heart != null) heart.beat(0.3, 4);
        f.sound("entity.warden.dig", 2f, 0.6f);
        f.sound("block.sculk_catalyst.bloom", 2f, 0.5f);

        List<Pos> spots = new ArrayList<>(f.arena().nodeSpots());
        if (spots.isEmpty()) {
            LOG.warn("Ostiaire: no [ancre] noeud sign in its room, Nœuds placed in a ring");
            for (int i = 0; i < 5; i++) {
                double a = Math.PI * 2 * i / 5;
                spots.add(anchor.add(Math.cos(a) * 6, 2.5, Math.sin(a) * 6));
            }
        }
        Collections.shuffle(spots);
        int players = Math.max(1, f.players().size());
        int n = Math.min(spots.size(), Math.max(1, o.nodesBase + (players - 1) * o.nodesPerExtraPlayer));
        nodes.clear();
        for (int i = 0; i < n; i++) nodes.add(f.add(new FleshNode(f, spots.get(i), o.nodeHealth)));
        nodesTotal = n;
    }

    private void snapCords(BossFight f) {
        GardienTuning.Ostiaire o = t();
        cordsBroken = true;
        f.root(false);
        f.damageTaken(1);
        f.sound("entity.warden.roar", 2f, 1.4f);
        f.sound("block.chain.break", 2f, 0.5f);
        f.particles(Particle.CRIMSON_SPORE, f.position().add(0, 2, 0), 1.5f, 60);
        StabilityManager.forceBreach(f.boss(), (long) (o.cordsBreachSeconds * 1000));
        f.title("Les cordons cèdent !", "Il est à découvert — frappez");
    }

    @Override
    public String barExtra(BossFight f) {
        BossPhase p = f.phase();
        if (p == null || !p.name().equals("ancrage") || !anchored || cordsBroken) return null;
        long alive = nodes.stream().filter(FleshNode::alive).count();
        return "Cordons " + alive + "/" + nodesTotal;
    }

    private static void anger(BossFight f, int level) {
        if (f.boss().getEntityMeta() instanceof WardenMeta warden) warden.setAngerLevel(level);
    }
}
