package org.example.mmo.dungeon;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.minestom.server.coordinate.Pos;
import net.minestom.server.coordinate.Vec;
import net.minestom.server.entity.Entity;
import net.minestom.server.entity.EntityPose;
import net.minestom.server.entity.EntityType;
import net.minestom.server.entity.EquipmentSlot;
import net.minestom.server.entity.LivingEntity;
import net.minestom.server.entity.metadata.avatar.MannequinMeta;
import net.minestom.server.entity.metadata.display.AbstractDisplayMeta;
import net.minestom.server.entity.metadata.display.BlockDisplayMeta;
import net.minestom.server.entity.metadata.display.ItemDisplayMeta;
import net.minestom.server.entity.metadata.other.InteractionMeta;
import net.minestom.server.event.Event;
import net.minestom.server.event.EventNode;
import net.minestom.server.event.player.PlayerEntityInteractEvent;
import net.minestom.server.instance.Instance;
import net.minestom.server.instance.block.Block;
import net.minestom.server.item.ItemStack;
import net.minestom.server.item.Material;
import net.minestom.server.tag.Tag;
import org.example.mmo.dungeon.DungeonTuning.CorpseKind;
import org.example.mmo.dungeon.DungeonTuning.Range;
import org.example.mmo.world.BlockInteractionHintService;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/**
 * Searchable corpses (design {@code estomac.md} §3): when a room with {@code [cadavre]} signs (or the room before
 * it) wakes up, 2–4 of them get a corpse — a kind (monster, adventurer, merchant: forced by the sign or drawn), then
 * one of three models of that kind, each with its own silhouette so the kind reads from afar. Searched like the
 * dungeon chests (one roll per player, a window to empty at one's own pace), from the kind's loot table, tier = the
 * dungeon size. Monster remains are block and item displays; adventurers and merchants are lying Mannequins.
 */
final class DungeonCorpses {

    /** On every piece of a corpse that can be clicked: the corpse's sign position, "x y z". */
    static final Tag<String> CORPSE = Tag.String("holyngots:corpse");
    private static final double HINT_RANGE = 1.6;
    private static final String[][] NAMES = {
            {"Tas d'os", "Carcasse de bête", "Carapace de Rampant"},
            {"Cadavre d'aventurier", "Aventurier face contre terre", "Aventurier à moitié digéré"},
            {"Marchand et son sac", "Caisse de marchand éventrée", "Marchand sur sa malle"}};

    /** A laid corpse: its sign position (the key of its loot in {@code run.chestLoot}), kind and model. */
    record Corpse(Vec pos, CorpseKind kind, int model) {
        String name() {
            return NAMES[kind.ordinal()][model];
        }
    }

    private DungeonCorpses() {}

    static void init(EventNode<Event> gameNode) {
        gameNode.addListener(PlayerEntityInteractEvent.class, e -> {
            String key = e.getTarget().getTag(CORPSE);
            if (key == null) return;
            DungeonRun run = DungeonService.runAt(e.getInstance());
            Corpse corpse = run == null ? null : run.corpses.get(parse(key));
            if (corpse == null) return;
            DungeonTuning t = DungeonTuning.get();
            DungeonChests.search(e.getPlayer(), run, corpse.pos(), t.markers.chestCategory, t.stomach.table(corpse.kind()),
                    run.size.ordinal(), Component.text(corpse.name()), "Il n'y a plus rien sur ce cadavre");
        });
        BlockInteractionHintService.addResolver((player, instance, pos) -> {
            DungeonRun run = DungeonService.runAt(instance);
            if (run == null || run.corpses.isEmpty()) return null;
            Vec at = new Vec(pos.blockX() + 0.5, pos.blockY() + 0.5, pos.blockZ() + 0.5);
            for (Corpse c : run.corpses.values()) {
                if (c.pos().add(0.5, 0.5, 0.5).distanceSquared(at) > HINT_RANGE * HINT_RANGE) continue;
                return switch (DungeonChests.state(run, c.pos(), player)) {
                    case A_FOUILLER -> BlockInteractionHintService.hint("Fouiller : " + c.name(), "Clic droit");
                    case FOUILLE -> BlockInteractionHintService.hint(c.name() + " — reprendre", "Clic droit");
                    case VIDE -> Component.text(c.name() + " — vide", NamedTextColor.GRAY);
                };
            }
            return null;
        });
    }

    /** The room wakes up (or the room before it): lays its corpses, once. */
    static void lay(DungeonRun run, DungeonRun.RunRoom room) {
        if (room.corpsesLaid) return;
        room.corpsesLaid = true;
        List<DungeonRun.PlacedMarker> signs = new ArrayList<>(room.markers.stream().filter(m -> m.spec() instanceof MarkerSpec.Corpse).toList());
        if (signs.isEmpty()) return;
        DungeonTuning.Stomach cfg = DungeonTuning.get().stomach;
        Random r = new Random(run.seed * 977 + room.box.minX() * 31L + room.box.minZ());
        Collections.shuffle(signs, r);
        int n = Math.min(signs.size(), Range.of(cfg.corpsesPerStomach, 3).pick(r));
        for (DungeonRun.PlacedMarker m : signs.subList(0, n)) {
            CorpseKind forced = ((MarkerSpec.Corpse) m.spec()).kind();
            Corpse c = new Corpse(m.pos(), forced != null ? forced : cfg.drawKind(r), r.nextInt(3));
            run.corpses.put(m.pos(), c);
            build(run, c, r);
        }
    }

    // ── The models ───────────────────────────────────────────────────────────

    private static void build(DungeonRun run, Corpse c, Random r) {
        Instance in = run.instance;
        Pos base = new Pos(c.pos().x() + 0.5, floorY(in, c.pos()), c.pos().z() + 0.5, r.nextFloat() * 360, 0);
        List<Entity> parts = new ArrayList<>();
        switch (c.kind()) {
            case MONSTRE -> {
                switch (c.model()) {
                    case 0 -> {   // a heap of bones and a skull
                        parts.add(block(in, base, Block.BONE_BLOCK, new Vec(0, 0.14, 0), new Vec(0.55, 0.28, 0.75), rot(0, 1, 0, 20)));
                        parts.add(item(in, base, Material.SKELETON_SKULL, new Vec(0.35, 0.42, -0.1), 0.7, rot(0, 1, 0, 140)));
                        parts.add(item(in, base, Material.BONE, new Vec(-0.4, 0.03, 0.3), 0.8, mul(rot(0, 1, 0, 60), rot(1, 0, 0, 90))));
                        parts.add(item(in, base, Material.BONE, new Vec(0.2, 0.03, 0.55), 0.8, mul(rot(0, 1, 0, -30), rot(1, 0, 0, 90))));
                        parts.add(item(in, base, Material.BONE, new Vec(-0.1, 0.32, -0.3), 0.7, mul(rot(0, 1, 0, 100), rot(1, 0, 0, 70))));
                    }
                    case 1 -> {   // the ribcage of a beast: a spine and two rows of ribs
                        for (int i = 0; i < 3; i++) {
                            parts.add(item(in, base, Material.BONE, new Vec(0, 0.04, -0.7 + i * 0.6), 0.9, mul(rot(0, 1, 0, 45), rot(1, 0, 0, 90))));
                        }
                        for (int i = 0; i < 4; i++) {
                            double z = -0.6 + i * 0.4;
                            for (int side = -1; side <= 1; side += 2) {
                                parts.add(item(in, base, Material.BONE, new Vec(side * 0.32, 0.33, z), 0.85,
                                        mul(rot(0, 0, 1, side * 35), rot(0, 1, 0, 45))));
                            }
                        }
                        parts.add(block(in, base, Block.BONE_BLOCK, new Vec(0, 0.2, 1.15), new Vec(0.4, 0.4, 0.5), rot(0, 1, 0, 8)));
                    }
                    default -> {   // a Rampant's shell, emptied: plates of chitin and thin legs
                        parts.add(block(in, base, Block.BROWN_TERRACOTTA, new Vec(0, 0.2, 0), new Vec(0.8, 0.32, 1.1), rot(1, 0, 0, -6)));
                        parts.add(block(in, base, Block.BROWN_TERRACOTTA, new Vec(0, 0.15, 0.75), new Vec(0.55, 0.25, 0.4), rot(1, 0, 0, 12)));
                        parts.add(block(in, base, Block.PACKED_MUD, new Vec(0, 0.1, -0.7), new Vec(0.5, 0.18, 0.35), rot(1, 0, 0, -15)));
                        for (int i = 0; i < 3; i++) {
                            for (int side = -1; side <= 1; side += 2) {
                                parts.add(block(in, base, Block.DARK_OAK_PLANKS, new Vec(side * 0.55, 0.08, -0.35 + i * 0.35),
                                        new Vec(0.5, 0.05, 0.05), rot(0, 1, 0, side * (20 - i * 20))));
                            }
                        }
                    }
                }
            }
            case AVENTURIER -> {
                LivingEntity body = mannequin(in, base, c.model() == 1 ? EntityPose.SWIMMING : EntityPose.SLEEPING, c.model() != 2);
                gear(body, r, c.model() == 2 ? 0.25 : 0.6, false);
                parts.add(body);
                Material weapon = pick(r, Material.IRON_SWORD, Material.STONE_SWORD, Material.IRON_AXE, Material.BOW, Material.WOODEN_SWORD);
                parts.add(item(in, base, weapon, new Vec(0.9, 0.03, 0.2), 0.8, mul(rot(0, 1, 0, r.nextInt(360)), rot(1, 0, 0, 90))));
                if (c.model() == 2) {
                    parts.add(item(in, base, Material.BONE, new Vec(-0.6, 0.03, 0.5), 0.7, mul(rot(0, 1, 0, 30), rot(1, 0, 0, 90))));
                    parts.add(item(in, base, Material.BONE, new Vec(0.4, 0.03, -0.8), 0.7, mul(rot(0, 1, 0, 110), rot(1, 0, 0, 90))));
                }
            }
            case MARCHAND -> {
                if (c.model() != 1) {
                    LivingEntity body = mannequin(in, base, c.model() == 0 ? EntityPose.SLEEPING : EntityPose.SWIMMING, true);
                    gear(body, r, 0.3, true);
                    parts.add(body);
                }
                if (c.model() == 0) {   // the pack still on its back
                    parts.add(block(in, base, Block.BARREL, new Vec(-0.55, 0.3, 0), new Vec(0.55, 0.6, 0.5), rot(0, 0, 1, 80)));
                } else if (c.model() == 1) {   // a crate burst open, the merchant long gone
                    parts.add(block(in, base, Block.BARREL, new Vec(0, 0.3, 0), new Vec(0.8, 0.6, 0.8), rot(0, 0, 1, 75)));
                    parts.add(block(in, base, Block.OAK_PLANKS, new Vec(0.75, 0.05, 0.2), new Vec(0.7, 0.08, 0.3), rot(0, 1, 0, 25)));
                    parts.add(block(in, base, Block.OAK_PLANKS, new Vec(-0.6, 0.18, 0.6), new Vec(0.6, 0.08, 0.3), rot(0, 0, 1, 25)));
                } else {   // lying on its chest
                    parts.add(block(in, base, Block.OAK_PLANKS, new Vec(0.95, 0.3, 0), new Vec(0.6, 0.55, 0.85), rot(0, 1, 0, 10)));
                    parts.add(block(in, base, Block.SPRUCE_SLAB, new Vec(0.95, 0.6, 0), new Vec(0.66, 0.1, 0.9), rot(0, 1, 0, 10)));
                }
                // Goods spilled around: the merchant's tell.
                Material[] goods = {Material.EMERALD, Material.GOLD_NUGGET, Material.PAPER, Material.GOLD_INGOT, Material.BOOK, Material.AMETHYST_SHARD};
                for (int i = 0; i < 5; i++) {
                    double a = r.nextDouble() * Math.PI * 2, d = 0.7 + r.nextDouble() * 0.6;
                    parts.add(item(in, base, goods[r.nextInt(goods.length)], new Vec(Math.cos(a) * d, 0.03, Math.sin(a) * d), 0.45,
                            mul(rot(0, 1, 0, r.nextInt(360)), rot(1, 0, 0, 90))));
                }
            }
        }
        // One box to click on, whatever the model (a lying Mannequin's own box is tiny).
        Entity box = new Entity(EntityType.INTERACTION);
        InteractionMeta im = (InteractionMeta) box.getEntityMeta();
        im.setWidth(1.8f);
        im.setHeight(0.8f);
        im.setResponse(true);
        box.setNoGravity(true);
        parts.add(box);
        String key = c.pos().blockX() + " " + c.pos().blockY() + " " + c.pos().blockZ();
        for (Entity e : parts) {
            e.setTag(CORPSE, key);
            if (e.getInstance() == null) e.setInstance(in, base);
            run.corpseParts.add(e);
        }
    }

    private static LivingEntity mannequin(Instance in, Pos base, EntityPose pose, boolean skinLayers) {
        LivingEntity body = new LivingEntity(EntityType.MANNEQUIN);
        MannequinMeta meta = (MannequinMeta) body.getEntityMeta();
        meta.setDescription(null);
        meta.setImmovable(true);
        if (!skinLayers) meta.setDisplayedSkinParts((byte) 0);
        body.setPose(pose);
        body.setInvulnerable(true);
        body.setNoGravity(true);
        body.setInstance(in, base);
        return body;
    }

    /** Worn and broken gear: each slot filled with {@code chance}; merchants wear travelling leather. */
    private static void gear(LivingEntity body, Random r, double chance, boolean merchant) {
        Material[][] sets = merchant
                ? new Material[][]{{Material.LEATHER_HELMET}, {Material.LEATHER_CHESTPLATE}, {Material.LEATHER_LEGGINGS}, {Material.LEATHER_BOOTS}}
                : new Material[][]{{Material.LEATHER_HELMET, Material.CHAINMAIL_HELMET, Material.IRON_HELMET},
                        {Material.LEATHER_CHESTPLATE, Material.CHAINMAIL_CHESTPLATE, Material.IRON_CHESTPLATE},
                        {Material.LEATHER_LEGGINGS, Material.CHAINMAIL_LEGGINGS},
                        {Material.LEATHER_BOOTS, Material.CHAINMAIL_BOOTS, Material.IRON_BOOTS}};
        EquipmentSlot[] slots = {EquipmentSlot.HELMET, EquipmentSlot.CHESTPLATE, EquipmentSlot.LEGGINGS, EquipmentSlot.BOOTS};
        for (int i = 0; i < slots.length; i++) {
            if (merchant && i == 1 || r.nextDouble() < chance) body.setEquipment(slots[i], ItemStack.of(sets[i][r.nextInt(sets[i].length)]));
        }
    }

    /** A block display, its centre at {@code centre} (model space, turned with the corpse), {@code size}, turned by {@code q}. */
    private static Entity block(Instance in, Pos base, Block block, Vec centre, Vec size, float[] q) {
        Entity e = new Entity(EntityType.BLOCK_DISPLAY);
        ((BlockDisplayMeta) e.getEntityMeta()).setBlockState(block);
        shape(e, centre.sub(org.example.mmo.mob.boss.fx.Displays.rotate(q, size.mul(0.5))), size, q);
        e.setNoGravity(true);
        e.setInstance(in, base);
        return e;
    }

    private static Entity item(Instance in, Pos base, Material material, Vec centre, double scale, float[] q) {
        Entity e = new Entity(EntityType.ITEM_DISPLAY);
        ((ItemDisplayMeta) e.getEntityMeta()).setItemStack(ItemStack.of(material));
        shape(e, centre, new Vec(scale, scale, scale), q);
        e.setNoGravity(true);
        e.setInstance(in, base);
        return e;
    }

    private static void shape(Entity e, Vec translation, Vec scale, float[] q) {
        AbstractDisplayMeta meta = (AbstractDisplayMeta) e.getEntityMeta();
        meta.setTranslation(translation);
        meta.setScale(scale);
        meta.setLeftRotation(q);
    }

    /** Quaternion {x, y, z, w} of a turn of {@code degrees} around the axis (x, y, z). */
    private static float[] rot(double x, double y, double z, double degrees) {
        double h = Math.toRadians(degrees) / 2, s = Math.sin(h), n = Math.sqrt(x * x + y * y + z * z);
        return new float[]{(float) (x / n * s), (float) (y / n * s), (float) (z / n * s), (float) Math.cos(h)};
    }

    /** {@code a · b}: b first, then a. */
    private static float[] mul(float[] a, float[] b) {
        return new float[]{
                a[3] * b[0] + a[0] * b[3] + a[1] * b[2] - a[2] * b[1],
                a[3] * b[1] - a[0] * b[2] + a[1] * b[3] + a[2] * b[0],
                a[3] * b[2] + a[0] * b[1] - a[1] * b[0] + a[2] * b[3],
                a[3] * b[3] - a[0] * b[0] - a[1] * b[1] - a[2] * b[2]};
    }

    @SafeVarargs
    private static <T> T pick(Random r, T... options) {
        return options[r.nextInt(options.length)];
    }

    /** The floor under the sign's cell (the sign stands on it; a few blocks down at most). */
    private static double floorY(Instance in, Vec at) {
        for (int dy = 0; dy >= -3; dy--) {
            if (in.getBlock(at.blockX(), at.blockY() + dy - 1, at.blockZ()).solid()) return at.blockY() + dy;
        }
        return at.blockY();
    }

    private static Vec parse(String key) {
        String[] p = key.split(" ");
        return new Vec(Integer.parseInt(p[0]), Integer.parseInt(p[1]), Integer.parseInt(p[2]));
    }

    /** Removes every corpse piece (the run is closing). */
    static void clear(DungeonRun run) {
        for (Entity e : run.corpseParts) if (!e.isRemoved()) e.remove();
        run.corpseParts.clear();
        run.corpses.clear();
    }
}
