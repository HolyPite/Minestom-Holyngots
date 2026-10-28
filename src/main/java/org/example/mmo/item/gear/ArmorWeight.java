package org.example.mmo.item.gear;

import net.minestom.server.item.Material;
import net.minestom.server.registry.RegistryKey;
import net.minestom.server.item.armor.TrimPattern;

import java.util.List;

/**
 * The armour weights (design {@code equipement.md} §4): one outfit per weight and per rarity step, named after
 * who wears it. Numbers live in {@link GearTuning}.
 */
public enum ArmorWeight {
    LEGER(List.of("Capuche", "Veste", "Chausses", "Bottes"), TrimPattern.WAYFINDER, List.of(
            new Outfit("recrue", "de recrue", "LEATHER", 0x7A5A3A),
            new Outfit("rodeur", "de rôdeur", "LEATHER", 0x4F6B3A),
            new Outfit("pisteur", "de pisteur", "LEATHER", 0x2F5560),
            new Outfit("ombre_cave", "d'Ombre-Cave", "LEATHER", 0x3B2C4A),
            new Outfit("souffle_long", "du Souffle-Long", "LEATHER", 0xD9D2B8))),
    MOYEN(List.of("Coiffe", "Haubert", "Jambières", "Bottes"), TrimPattern.RIB, List.of(
            new Outfit("mineur", "de mineur", "COPPER", -1),
            new Outfit("guilde", "de la Guilde", "CHAINMAIL", -1),
            new Outfit("veilleur", "de veilleur", "CHAINMAIL", -1),
            new Outfit("chitine", "de chitine", "IRON", -1),
            new Outfit("arpenteur", "de l'Arpenteur", "GOLDEN", -1))),
    LOURD(List.of("Heaume", "Cuirasse", "Grèves", "Solerets"), TrimPattern.SENTRY, List.of(
            new Outfit("terrassier", "de terrassier", "IRON", -1),
            new Outfit("garde", "de garde", "IRON", -1),
            new Outfit("rempart", "de rempart", "IRON", -1),
            new Outfit("geode", "de géode", "DIAMOND", -1),
            new Outfit("gardien", "du Gardien", "NETHERITE", -1)));

    /**
     * One outfit: the id suffix of its pieces, the end of their names, the vanilla armour set it looks like
     * ({@code LEATHER}, {@code IRON}…) and, for leather, its dye (-1 = none).
     */
    public record Outfit(String slug, String suffix, String look, int dye) {
        public Material material(ArmorPiece piece) {
            String kind = switch (piece) {
                case CASQUE -> "HELMET";
                case PLASTRON -> "CHESTPLATE";
                case JAMBIERES -> "LEGGINGS";
                case BOTTES -> "BOOTS";
            };
            return Material.fromKey("minecraft:" + (look + "_" + kind).toLowerCase());
        }
    }

    /** Piece names, in {@link ArmorPiece} order. */
    public final List<String> pieceNames;
    public final RegistryKey<TrimPattern> trim;
    /** One outfit per rarity step, COMMON → LEGENDARY ({@link WeaponFamily#RARITIES}). */
    public final List<Outfit> outfits;

    ArmorWeight(List<String> pieceNames, RegistryKey<TrimPattern> trim, List<Outfit> outfits) {
        this.pieceNames = pieceNames;
        this.trim = trim;
        this.outfits = outfits;
    }
}
