package org.example.mmo.arena;

import org.example.config.Comment;
import org.example.config.ConfigService;

import java.util.ArrayList;
import java.util.List;

/**
 * Arena values, loaded from {@code config/arene.json5} and reloadable with {@code /reloadconfig}
 * (applies from the next wave). Design: {@code docs/design-arene.md}.
 */
@Comment("""
        La Fosse de la Guilde (arène de test). Modifie, sauvegarde, puis /reloadconfig : effet dès la vague suivante.
        Ce fichier est régénéré au chargement : garde les valeurs, mais tes propres commentaires seront écrasés.""")
public final class ArenaTuning {

    public static final class Spawn {
        public String mob;
        public int count;

        public Spawn() {}

        Spawn(String mob, int count) {
            this.mob = mob;
            this.count = count;
        }
    }

    public static final class Wave {
        public List<Spawn> spawns = new ArrayList<>();

        public Wave() {}

        Wave(Spawn... spawns) {
            this.spawns = new ArrayList<>(List.of(spawns));
        }
    }

    @Comment("Les vagues de base, jouées dans l'ordre puis en boucle (\"mob\" = id d'archétype, comme pour /spawnmob).")
    public List<Wave> waves = new ArrayList<>(List.of(
            new Wave(new Spawn("gregane", 4)),
            new Wave(new Spawn("rampant", 10)),
            new Wave(new Spawn("sac_vorbace", 1)),
            new Wave(new Spawn("gregane", 6), new Spawn("rampant", 6)),
            new Wave(new Spawn("sac_vorbace", 1), new Spawn("gregane", 4))));
    @Comment("Monstres en plus à chaque nouveau cycle de vagues (0.3 = +30 %).")
    public double cycleGrowth = 0.3;
    @Comment("Monstres en plus par joueur supplémentaire dans la fosse (0.5 = +50 % par joueur).")
    public double extraPlayerBonus = 0.5;
    @Comment("Délai avant la première vague (secondes).")
    public int firstWaveDelaySeconds = 5;
    @Comment("Pause entre deux vagues (secondes). Le Souffle est rempli pendant la pause.")
    public int pauseSeconds = 10;
    @Comment("Part des PV max rendue à chaque survivant entre deux vagues (0.25 = 25 %).")
    public double pauseHealRatio = 0.25;
    @Comment("Toutes les N vagues repoussées, chaque survivant reçoit un Cercle au hasard (0 = jamais).")
    public int rewardEveryWaves = 3;

    private static volatile ArenaTuning current = new ArenaTuning();

    public static ArenaTuning get() {
        return current;
    }

    public static void init() {
        ConfigService.register("arene.json5", ArenaTuning.class, tuning -> current = tuning);
    }
}
