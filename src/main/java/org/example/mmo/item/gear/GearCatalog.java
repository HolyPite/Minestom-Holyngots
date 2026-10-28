package org.example.mmo.item.gear;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import net.minestom.server.color.Color;
import net.minestom.server.component.DataComponents;
import net.minestom.server.entity.EntityType;
import net.minestom.server.item.ItemStack;
import net.minestom.server.item.Material;
import net.minestom.server.item.armor.TrimMaterial;
import net.minestom.server.item.component.ArmorTrim;
import net.minestom.server.registry.RegistryKey;
import org.example.mmo.item.GameItem;
import org.example.mmo.item.GameItem.ProjectileOptions.Trigger;
import org.example.mmo.item.ItemRegistry;
import org.example.mmo.item.datas.AmmoType;
import org.example.mmo.item.datas.Category;
import org.example.mmo.item.datas.Rarity;
import org.example.mmo.item.datas.StatType;

import java.text.Normalizer;
import java.time.Duration;
import java.util.Map;

/**
 * Builds the gear catalogue (design {@code equipement.md}): every {@link WeaponFamily} step and every
 * {@link ArmorWeight} outfit piece, with stats computed from {@link GearTuning} — the attack, armour and health of
 * the rarity step, shaped by the family or the weight. Run once at boot (by {@code items/GEAR/GearItems}).
 */
public final class GearCatalog {

    private GearCatalog() {}

    public static void registerAll() {
        GearTuning t = GearTuning.get();
        for (WeaponFamily family : WeaponFamily.values()) {
            for (int i = 0; i < family.steps.size(); i++) {
                ItemRegistry.register(weapon(t, family, family.steps.get(i), WeaponFamily.RARITIES.get(i)));
            }
        }
        for (ArmorWeight weight : ArmorWeight.values()) {
            for (int i = 0; i < weight.outfits.size(); i++) {
                for (ArmorPiece piece : ArmorPiece.values()) {
                    ItemRegistry.register(armor(t, weight, weight.outfits.get(i), piece, WeaponFamily.RARITIES.get(i)));
                }
            }
        }
    }

    private static GameItem weapon(GearTuning t, WeaponFamily family, WeaponFamily.Step step, Rarity rarity) {
        GearTuning.Family f = t.family(family);
        GameItem.Builder b = new GameItem.Builder(step.id(), name(step.name(), rarity))
                .rarity(rarity)
                .category(Category.WEAPON)
                .material(step.material())
                .stackSize(1)
                .tradable(true)
                .stat(StatType.ATTACK, atLeastOne(t.budget.grow(t.budget.attack * f.attackFactor, rarity)))
                .stat(StatType.STABILITY_BREAK, atLeastOne(t.budget.grow(f.impact, rarity)))
                .attackShape(f.range, f.angle)
                .baseAttackSpeed(Duration.ofMillis(Math.max(100, f.cooldownMs)));
        stats(b, f.scaled, f.flat, t, rarity);
        if (step.story() != null) b.story(step.story());
        switch (family) {
            case DAGUE -> b.attackSounds("entity.player.attack.sweep", 1.6f, "entity.player.attack.strong", 1.4f);
            case HACHE -> b.attackSounds("entity.player.attack.sweep", 0.8f, "entity.player.attack.strong", 0.8f);
            case MASSE -> b.attackSounds("entity.player.attack.sweep", 0.6f, "entity.zombie.attack_wooden_door", 0.8f);
            case LANCE -> b.attackSounds("entity.player.attack.sweep", 1.2f, "item.trident.hit", 1f)
                    // A spear's vanilla lunge and charged thrust would fight our own melee: plain stabbing only.
                    .look(s -> s.without(DataComponents.KINETIC_WEAPON).without(DataComponents.PIERCING_WEAPON)
                            .without(DataComponents.ATTACK_RANGE));
            case ARC -> b.projectile(options -> options
                    .trigger(Trigger.USE_RELEASE)
                    .chargeTicks(25L)
                    .projectileType(EntityType.ARROW)
                    .speed(2.4D)
                    .spread(0.01D)
                    .hasGravity(true)
                    .cooldownTicks(10L)
                    .allowOffHand(false)
                    .ammoRequirement(AmmoType.ARROW, 1));
            default -> {}
        }
        return b.build();
    }

    private static GameItem armor(GearTuning t, ArmorWeight weight, ArmorWeight.Outfit outfit, ArmorPiece piece, Rarity rarity) {
        GearTuning.Weight w = t.weight(weight);
        double share = t.budget.share(piece) / 100;
        String pieceName = weight.pieceNames.get(piece.ordinal());
        String id = armorId(weight, weight.outfits.indexOf(outfit), piece);
        Material material = outfit.material(piece);
        GameItem.Builder b = new GameItem.Builder(id, name(pieceName + " " + outfit.suffix(), rarity))
                .rarity(rarity)
                .category(Category.ARMOR)
                .material(material != null ? material : Material.LEATHER_CHESTPLATE)
                .stackSize(1)
                .tradable(true)
                .stat(StatType.ARMOR, atLeastOne(t.budget.grow(t.budget.armor * w.armorFactor * share, rarity)))
                .stat(StatType.HEALTH, atLeastOne(t.budget.grow(t.budget.health * w.healthFactor * share, rarity)));
        stats(b, w.scaled, w.flat, t, rarity);
        RegistryKey<TrimMaterial> trim = trimFor(rarity, outfit);
        b.look(s -> {
            ItemStack out = s;
            if (outfit.dye() >= 0) out = out.with(DataComponents.DYED_COLOR, new Color(outfit.dye()));
            if (trim != null) out = out.with(DataComponents.TRIM, new ArmorTrim(trim, weight.trim));
            return out;
        });
        return b.build();
    }

    /** The id of a piece: « capuche_rodeur », « greves_rempart ». {@code step} = 0 for COMMON … 4 for LEGENDARY. */
    public static String armorId(ArmorWeight weight, int step, ArmorPiece piece) {
        return slug(weight.pieceNames.get(piece.ordinal())) + "_" + weight.outfits.get(step).slug();
    }

    /** Rare and above wear a trim in their rarity's colour (gold on gold would not show: resin instead). */
    private static RegistryKey<TrimMaterial> trimFor(Rarity rarity, ArmorWeight.Outfit outfit) {
        return switch (rarity) {
            case RARE -> TrimMaterial.LAPIS;
            case EPIC -> TrimMaterial.AMETHYST;
            case LEGENDARY, MYTHIC -> "GOLDEN".equals(outfit.look()) ? TrimMaterial.RESIN : TrimMaterial.GOLD;
            default -> null;
        };
    }

    private static void stats(GameItem.Builder b, Map<StatType, Double> scaled, Map<StatType, Double> flat, GearTuning t, Rarity rarity) {
        if (scaled != null) scaled.forEach((stat, v) -> {
            int value = (int) Math.round(t.budget.grow(v, rarity));
            if (value != 0) b.stat(stat, value);
        });
        if (flat != null) flat.forEach((stat, v) -> {
            int value = (int) Math.round(v);
            if (value != 0) b.stat(stat, value);
        });
    }

    private static Component name(String text, Rarity rarity) {
        Component c = Component.text(text, rarity.color).decoration(TextDecoration.ITALIC, false);
        return rarity.ordinal() >= Rarity.LEGENDARY.ordinal() ? c.decoration(TextDecoration.BOLD, true) : c;
    }

    private static int atLeastOne(double v) {
        return (int) Math.max(1, Math.round(v));
    }

    /** "Jambières" → "jambieres". */
    static String slug(String text) {
        return Normalizer.normalize(text, Normalizer.Form.NFD).replaceAll("\\p{M}", "")
                .toLowerCase().replaceAll("[^a-z0-9]+", "_").replaceAll("^_|_$", "");
    }
}
