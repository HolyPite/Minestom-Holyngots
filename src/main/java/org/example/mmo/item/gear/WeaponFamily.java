package org.example.mmo.item.gear;

import net.minestom.server.item.Material;
import org.example.mmo.item.datas.Rarity;

import java.util.List;

/**
 * The weapon families of the catalogue (design {@code equipement.md} §3): same damage per second, another rhythm.
 * Each lists its five steps, COMMON → LEGENDARY; numbers live in {@link GearTuning}.
 */
public enum WeaponFamily {
    EPEE("Épée", List.of(
            new Step("lame_recrue", "Lame de recrue", Material.STONE_SWORD),
            new Step("epee_guilde", "Épée de la Guilde", Material.COPPER_SWORD),
            new Step("lame_pisteur", "Lame de pisteur", Material.IRON_SWORD),
            new Step("taille_chair", "Taille-Chair", Material.DIAMOND_SWORD),
            new Step("aube_profondeurs", "Aube des Profondeurs", Material.NETHERITE_SWORD,
                    "Forgée à la lueur d'une géode, elle n'a jamais vu le soleil."))),
    DAGUE("Dague", List.of(
            new Step("surin_rouille", "Surin rouillé", Material.STONE_SWORD),
            new Step("dague_rodeur", "Dague de rôdeur", Material.COPPER_SWORD),
            new Step("croc_rampant", "Croc de Rampant", Material.IRON_SWORD),
            new Step("murmure_lame", "Murmure-Lame", Material.DIAMOND_SWORD),
            new Step("dernier_souffle", "Dernier Souffle", Material.NETHERITE_SWORD,
                    "On ne l'entend qu'une fois."))),
    HACHE("Hache", List.of(
            new Step("hachette_mineur", "Hachette de mineur", Material.STONE_AXE),
            new Step("hache_guilde", "Hache de la Guilde", Material.COPPER_AXE),
            new Step("fendoir_vorbace", "Fendoir de Vorbace", Material.IRON_AXE),
            new Step("hache_racine", "Hache-Racine", Material.DIAMOND_AXE),
            new Step("machoire_gouffre", "Mâchoire du Gouffre", Material.NETHERITE_AXE,
                    "Taillée dans la dent d'une chose qu'on n'a jamais vue entière."))),
    MASSE("Masse", List.of(
            new Step("gourdin_cercle", "Gourdin cerclé", Material.STONE_SHOVEL),
            new Step("masse_guilde", "Masse de la Guilde", Material.COPPER_SHOVEL),
            new Step("brise_garde", "Brise-Garde", Material.IRON_SHOVEL),
            new Step("marteau_geode", "Marteau de géode", Material.DIAMOND_SHOVEL),
            new Step("coeur_de_pierre", "Cœur de Pierre", Material.MACE,
                    "Il bat encore, dit-on, quand on frappe assez fort."))),
    LANCE("Lance", List.of(
            new Step("pique_recrue", "Pique de recrue", Material.STONE_SPEAR),
            new Step("lance_guilde", "Lance de la Guilde", Material.COPPER_SPEAR),
            new Step("epieu_os", "Épieu d'os", Material.IRON_SPEAR),
            new Step("lance_chitine", "Lance de chitine", Material.DIAMOND_SPEAR),
            new Step("aiguille_ostiaire", "Aiguille de l'Ostiaire", Material.NETHERITE_SPEAR,
                    "Une épine arrachée au gardien du Cœur. Elle cherche encore la chair."))),
    ARC("Arc", List.of(
            new Step("arc_courbe", "Arc courbé", Material.BOW),
            new Step("arc_guilde", "Arc de la Guilde", Material.BOW),
            new Step("arc_traqueur", "Arc de traqueur", Material.BOW),
            new Step("arc_tendon", "Arc-Tendon", Material.BOW),
            new Step("corde_abime", "Corde de l'Abîme", Material.BOW,
                    "Sa corde est un nerf. Elle tremble avant toi.")));

    /** The rarities of the steps, in order. */
    public static final List<Rarity> RARITIES = List.of(Rarity.COMMON, Rarity.UNCOMMON, Rarity.RARE, Rarity.EPIC, Rarity.LEGENDARY);

    /** One weapon: id, name, look and (legendaries) a line of story. */
    public record Step(String id, String name, Material material, String story) {
        Step(String id, String name, Material material) {
            this(id, name, material, null);
        }
    }

    public final String label;
    public final List<Step> steps;

    WeaponFamily(String label, List<Step> steps) {
        this.label = label;
        this.steps = steps;
    }
}
