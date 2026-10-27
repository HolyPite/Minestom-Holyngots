package org.example.mmo.group;

import org.example.config.Comment;
import org.example.config.ConfigService;

import java.util.ArrayList;
import java.util.List;

/**
 * Group values, loaded from {@code config/groupe.json5} and reloadable with {@code /reloadconfig}.
 * Design: {@code docs/design/groupe.md}.
 */
@Comment("""
        Le groupe : de 1 à 4 joueurs autour d'un chef, dans le monde comme au donjon.
        Modifie, sauvegarde, puis /reloadconfig.
        Ce fichier est régénéré au chargement : garde les valeurs, mais tes propres commentaires seront écrasés.""")
public final class GroupTuning {

    /** How group mates show on the locator bar. */
    public enum LocatorMode { BARRE, AUCUNE }

    public static final class Difficulty {
        @Comment("Multiplicateur du nombre de monstres d'un panneau [mob], pour 1, 2, 3, 4 joueurs debout dans le run (un nombre non entier est arrondi au hasard).")
        public List<Double> mobCount = new ArrayList<>(List.of(1.0, 1.5, 2.0, 2.5));
        @Comment("Multiplicateur des PV des monstres, pour 1, 2, 3, 4 joueurs.")
        public List<Double> mobHealth = new ArrayList<>(List.of(1.0, 1.25, 1.5, 1.75));
        @Comment("Multiplicateur des PV du Gardien, pour 1, 2, 3, 4 joueurs.")
        public List<Double> guardianHealth = new ArrayList<>(List.of(1.0, 1.6, 2.2, 2.8));
        @Comment("Multiplicateur de la contenance d'un bassin (l'Ichon de la Cuve, partagé par le groupe), pour 1, 2, 3, 4 joueurs debout quand la salle s'éveille.")
        public List<Double> basinCapacity = new ArrayList<>(List.of(1.0, 1.5, 2.0, 2.5));

        public Difficulty() {}

        /** The multiplier for {@code players} players (the last value beyond the list, 1 for an empty list). */
        public static double at(List<Double> values, int players) {
            if (values == null || values.isEmpty()) return 1;
            Double v = values.get(Math.max(0, Math.min(values.size() - 1, players - 1)));
            return v == null || v <= 0 ? 1 : v;
        }
    }

    @Comment("Nombre maximal de joueurs dans un groupe.")
    public int maxSize = 4;
    @Comment("Secondes avant qu'une invitation expire.")
    public int inviteSeconds = 60;
    @Comment("Secondes pendant lesquelles un joueur déconnecté garde sa place dans le groupe.")
    public int disconnectGraceSeconds = 300;
    @Comment("Secondes laissées à chaque membre pour répondre à un appel (avant un donjon) ; sans réponse, l'appel est annulé.")
    public int readySeconds = 60;
    @Comment("Distance (en blocs, même monde) jusqu'à laquelle un monstre tué par un coéquipier fait avancer tes quêtes « tuer » et te donne ses objets de quête.")
    public double questShareRadius = 48;
    @Comment("Les coéquipiers sur la barre de localisation : BARRE (affichés) ou AUCUNE.")
    public LocatorMode locator = LocatorMode.BARRE;
    @Comment("Couleur de chaque place du groupe (ordre d'arrivée), en hexadécimal : barre de localisation et panneau de droite.")
    public List<String> colors = new ArrayList<>(List.of("#55FF55", "#55FFFF", "#FFAA00", "#FF55FF"));
    @Comment("Difficulté des donjons selon le nombre de joueurs (premier jet, à peaufiner).")
    public Difficulty difficulty = new Difficulty();

    private static volatile GroupTuning current = new GroupTuning();

    public static GroupTuning get() {
        return current;
    }

    public static void init() {
        ConfigService.register("groupe.json5", GroupTuning.class, tuning -> current = tuning);
    }

    /** Colour of the place {@code index} of a group (wraps around). */
    public int color(int index) {
        List<String> list = colors == null || colors.isEmpty() ? List.of("#55FF55") : colors;
        String hex = list.get(Math.floorMod(index, list.size()));
        try {
            return Integer.parseInt(hex.trim().replace("#", ""), 16);
        } catch (RuntimeException e) {
            return 0x55FF55;
        }
    }
}
