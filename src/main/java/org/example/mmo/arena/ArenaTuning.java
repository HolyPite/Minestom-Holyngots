package org.example.mmo.arena;

import net.minestom.server.coordinate.Pos;
import org.example.config.Comment;
import org.example.config.ConfigFile;
import org.example.config.ConfigService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Arena values, loaded from {@code config/arene/} and reloadable with {@code /reloadconfig}
 * (applies from the next wave). Design: {@code docs/design/arene.md}.
 */
@Comment("""
        La Fosse de la Guilde (arène de test). Modifie, sauvegarde, puis /reloadconfig : effet dès la vague suivante.
        Ce fichier est régénéré au chargement : garde les valeurs, mais tes propres commentaires seront écrasés.""")
public final class ArenaTuning {

    private static final Logger LOG = LoggerFactory.getLogger(ArenaTuning.class);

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

    @Comment("""
            Le lieu. Positions au format "x y z" ou "x y z yaw pitch" (ce qu'affiche F3, les "/" sont acceptés).
            Une coordonnée sans virgule décimale (ex. 12) vise le centre du bloc.""")
    @ConfigFile("lieu")
    public Place place = new Place();

    @Comment("L'heure de l'arène : figée pendant une vague, elle avance d'un moment à chaque vague.")
    @ConfigFile("cycle-jour")
    public DayCycle dayCycle = new DayCycle();

    @Comment("Les vagues de base, jouées dans l'ordre puis en boucle (\"mob\" = id d'archétype, comme pour /spawnmob).")
    @ConfigFile("vagues")
    public List<Wave> waves = new ArrayList<>(List.of(
            new Wave(new Spawn("gregane", 4)),
            new Wave(new Spawn("rampant", 10)),
            new Wave(new Spawn("sac_vorbace", 1)),
            new Wave(new Spawn("gregane", 6), new Spawn("rampant", 6)),
            new Wave(new Spawn("sac_vorbace", 1), new Spawn("gregane", 4))));
    @Comment("Monstres en plus à chaque nouveau cycle de vagues (0.3 = +30 %).")
    @ConfigFile("vagues")
    public double cycleGrowth = 0.3;
    @Comment("Monstres en plus par joueur supplémentaire dans la fosse (0.5 = +50 % par joueur).")
    @ConfigFile("vagues")
    public double extraPlayerBonus = 0.5;
    @Comment("Délai avant la première vague (secondes).")
    @ConfigFile("vagues")
    public int firstWaveDelaySeconds = 5;
    @Comment("Pause entre deux vagues (secondes). Le Souffle est rempli pendant la pause.")
    @ConfigFile("vagues")
    public int pauseSeconds = 10;
    @Comment("Part des PV max rendue à chaque survivant entre deux vagues (0.25 = 25 %).")
    @ConfigFile("vagues")
    public double pauseHealRatio = 0.25;

    @Comment("""
            Le butin et l'encaissement. Argent, Cercles et objets gagnés vont dans un butin que le joueur ne touche pas avant
            d'encaisser, et qui est perdu si la partie s'arrête avant. Le contenu se règle dans butin/tables/arene/.
            Calendrier d'une étape : première vague, puis toutes les N vagues (ex. 1 et 3 → vagues 1, 4, 7...).""")
    @ConfigFile("butin")
    public Loot loot = new Loot();

    public static final class Loot {
        @Comment("Table tirée à chaque vague de récompense, un fichier de butin/tables/arene/ (palier 1 = première récompense).")
        public String table = "vague";
        @Comment("Première vague qui remplit le butin (0 = jamais).")
        public int rewardFirstWave = 3;
        @Comment("Puis toutes les N vagues (0 = seulement la première).")
        public int rewardEveryWaves = 3;
        @Comment("Première vague après laquelle on propose d'encaisser (0 = jamais).")
        public int cashOutFirstWave = 3;
        @Comment("Puis toutes les N vagues (0 = seulement la première).")
        public int cashOutEveryWaves = 3;
        @Comment("Pause après une vague d'encaissement (secondes) : le temps de lire et de choisir.")
        public int cashOutPauseSeconds = 20;

        boolean isRewardWave(int wave) {
            return hits(wave, rewardFirstWave, rewardEveryWaves);
        }

        boolean isCashOutWave(int wave) {
            return hits(wave, cashOutFirstWave, cashOutEveryWaves);
        }

        /** First cash-out wave strictly after {@code wave}, or -1. */
        int nextCashOut(int wave) {
            if (cashOutFirstWave <= 0) return -1;
            if (wave < cashOutFirstWave) return cashOutFirstWave;
            if (cashOutEveryWaves <= 0) return -1;
            return cashOutFirstWave + ((wave - cashOutFirstWave) / cashOutEveryWaves + 1) * cashOutEveryWaves;
        }

        private static boolean hits(int wave, int first, int every) {
            if (first <= 0 || wave < first) return false;
            return every <= 0 ? wave == first : (wave - first) % every == 0;
        }
    }

    public static final class Place {
        @Comment("""
                Dossier du monde construit à la main, dans worlds/ (ex. "ARENE"). Vide ou introuvable = arène générée par le code.
                Le monde est chargé en lecture seule : rien n'y est jamais sauvegardé. Pris en compte au redémarrage.""")
        public String world = "";
        @Comment("Arrivée dans la galerie (/arene) et réapparition après une mort.")
        public String gallerySpawn = "0.5 70 -23.5 0 10";
        @Comment("Points de chute des joueurs dans la fosse, au lancement et entre les vagues.")
        public List<String> pitSpawns = new ArrayList<>(List.of(
                "0.5 64 -5.5 0 0", "3.5 64 -4.5 20 0", "-2.5 64 -4.5 -20 0", "0.5 64 -8.5 0 0"));
        @Comment("Points de sortie des monstres (herses). Les monstres d'une vague se répartissent entre eux.")
        public List<String> gates = new ArrayList<>(List.of(
                "21.3 64 0.5", "0.5 64 21.3", "-20.3 64 0.5", "0.5 64 -20.3"));
        @Comment("Centre de la fosse : les monstres y marchent en sortant, les sons des vagues y sont joués.")
        public String center = "0.5 64 0.5";
        @Comment("Rayon (en chunks autour du centre) chargé au démarrage et fouillé pour trouver les lumières. Pris en compte au redémarrage.")
        public int scanRadiusChunks = 4;

        Pos gallery() {
            return parseOr(gallerySpawn, new Place().gallerySpawn);
        }

        Pos centre() {
            return parseOr(center, new Place().center);
        }

        List<Pos> pitDrops() {
            return parseAll(pitSpawns, new Place().pitSpawns);
        }

        List<Pos> gatePoints() {
            return parseAll(gates, new Place().gates);
        }
    }

    public static final class DayCycle {
        @Comment("Moment de la première vague : HASARD, ou un moment fixe (AURORE, ZENITH, CREPUSCULE, MINUIT). Chaque vague suivante avance d'un moment.")
        public FirstPhase firstPhase = FirstPhase.HASARD;
        @Comment("Moment affiché quand aucun combat n'est en cours.")
        public ArenaPhase idlePhase = ArenaPhase.CREPUSCULE;
        @Comment("Durée du glissement du ciel vers le moment suivant, pendant la pause (secondes, 0 = instantané). Garde-la plus courte que la pause.")
        public double transitionSeconds = 3;
        @Comment("""
                Quelles lumières sont allumées à quel moment. "blocks" = id de bloc, * accepté (minecraft:*candle = toutes les bougies).
                Seuls les blocs qui ont un état allumé/éteint comptent : lampe à redstone, bougie, feu de camp, fourneau, torche de redstone...
                Les autres sources (lanternes, torches, glowstone) restent toujours allumées. Un bloc allumable sans règle n'est pas touché.""")
        public List<LightRule> lights = new ArrayList<>(List.of(
                new LightRule("minecraft:redstone_lamp", ArenaPhase.CREPUSCULE, ArenaPhase.MINUIT),
                new LightRule("minecraft:*candle", ArenaPhase.CREPUSCULE, ArenaPhase.MINUIT, ArenaPhase.AURORE),
                new LightRule("minecraft:*campfire", ArenaPhase.MINUIT, ArenaPhase.AURORE)));
    }

    public static final class LightRule {
        public String blocks;
        public List<ArenaPhase> on = new ArrayList<>();

        public LightRule() {}

        LightRule(String blocks, ArenaPhase... on) {
            this.blocks = blocks;
            this.on = new ArrayList<>(List.of(on));
        }
    }

    public enum FirstPhase {
        HASARD, AURORE, ZENITH, CREPUSCULE, MINUIT;

        ArenaPhase resolve() {
            if (this != HASARD) return ArenaPhase.valueOf(name());
            ArenaPhase[] all = ArenaPhase.values();
            return all[ThreadLocalRandom.current().nextInt(all.length)];
        }
    }

    /**
     * Parses {@code "x y z [yaw [pitch]]"}; separators are spaces, {@code /} or {@code ;} (as F3 prints them).
     * An x or z written without decimals is a block coordinate and is centred ({@code +0.5}).
     */
    static Pos parse(String text) {
        String[] parts = text.trim().split("\\s*[;/]\\s*|\\s*,\\s+|\\s+");
        if (parts.length < 3) throw new IllegalArgumentException("il faut au moins x y z");
        double[] v = new double[5];
        for (int i = 0; i < Math.min(5, parts.length); i++) v[i] = Double.parseDouble(parts[i].replace(',', '.'));
        double x = parts[0].matches("-?\\d+") ? v[0] + 0.5 : v[0];
        double z = parts[2].matches("-?\\d+") ? v[2] + 0.5 : v[2];
        return new Pos(x, v[1], z, (float) v[3], (float) v[4]);
    }

    private static Pos parseOr(String text, String fallback) {
        try {
            return parse(text);
        } catch (RuntimeException e) {
            return parse(fallback);
        }
    }

    private static List<Pos> parseAll(List<String> texts, List<String> fallback) {
        List<Pos> out = new ArrayList<>();
        for (String t : texts) {
            try {
                out.add(parse(t));
            } catch (RuntimeException ignored) {
                // reported once at load by validate()
            }
        }
        if (out.isEmpty()) fallback.forEach(t -> out.add(parse(t)));
        return out;
    }

    private static void validate(ArenaTuning t) {
        List<String> all = new ArrayList<>(List.of(t.place.gallerySpawn, t.place.center));
        all.addAll(t.place.pitSpawns);
        all.addAll(t.place.gates);
        for (String text : all) {
            try {
                parse(text);
            } catch (RuntimeException e) {
                LOG.warn("arene/lieu.json5: position illisible \"{}\" ({}) - ignorée", text, e.getMessage());
            }
        }
    }

    private static volatile ArenaTuning current = new ArenaTuning();

    public static ArenaTuning get() {
        return current;
    }

    public static void init() {
        ConfigService.register("arene", ArenaTuning.class, tuning -> {
            validate(tuning);
            current = tuning;
        });
    }
}
