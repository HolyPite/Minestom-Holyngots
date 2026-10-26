package org.example.mmo.mob.boss;

import org.example.config.Comment;
import org.example.config.ConfigFile;
import org.example.config.ConfigService;

/**
 * Guardian values, loaded from {@code config/gardiens/} and reloadable with {@code /reloadconfig}
 * (read at use: a reload changes the next attacks and the next spawns). Design: {@code docs/design/gardien.md}.
 */
@Comment("""
        Les Gardiens des donjons : leurs PV, leurs phases et chacune de leurs attaques.
        Les durées sont en ticks (20 ticks = 1 seconde) sauf mention contraire.
        Modifie, sauvegarde, puis /reloadconfig : les attaques suivantes et les prochains Gardiens prennent les nouvelles valeurs.
        Ce fichier est régénéré au chargement : garde les valeurs, mais tes propres commentaires seront écrasés.""")
public final class GardienTuning {

    /** What happens when every player has left the Guardian's room. */
    public enum ResetMode { REINITIALISE, RIEN }

    public static final class Common {
        @Comment("Quand plus aucun joueur n'est dans la salle du Gardien : REINITIALISE (PV pleins, retour à la phase 1) ou RIEN.")
        public ResetMode reset = ResetMode.REINITIALISE;
        @Comment("Secondes sans joueur dans la salle avant la réinitialisation.")
        public int resetSeconds = 10;
        @Comment("Secondes de mémoire de la menace : les dégâts et l'Impact infligés plus anciens ne comptent plus pour choisir sa cible.")
        public int threatSeconds = 10;
        @Comment("Poids de l'Impact dans la menace (1 point d'Impact = N points de dégâts) : celui qui casse la Garde attire le Gardien.")
        public double threatImpactWeight = 3.0;
        @Comment("Ticks de pause entre deux attaques.")
        public int attackGapTicks = 12;
        @Comment("Hauteur (en blocs) des particules des zones annoncées au sol.")
        public double telegraphHeight = 0.15;
        @Comment("Rayon (en blocs) autour du Gardien hors donjon (/spawnmob) : sa « salle » de test.")
        public double testArenaRadius = 16;

        public Common() {}
    }

    public static final class Sweep {
        @Comment("Ticks d'annonce (le bras armé, le cône rouge au sol).")
        public int windupTicks = 18;
        @Comment("Ticks d'annonce quand il te fixe.")
        public int fixedWindupTicks = 12;
        @Comment("Portée du cône (blocs).")
        public double range = 4.5;
        @Comment("Ouverture du cône (degrés).")
        public double angle = 100;
        @Comment("Multiplicateur des dégâts de son attaque.")
        public double damageMultiplier = 1.6;
        @Comment("Force du recul.")
        public double knockback = 14;
        @Comment("Secondes de recharge.")
        public double cooldownSeconds = 3;

        public Sweep() {}
    }

    public static final class Slam {
        @Comment("Ticks d'annonce (les poings levés, le cercle sous lui).")
        public int windupTicks = 24;
        @Comment("Rayon de départ et rayon final de l'onde (blocs).")
        public double startRadius = 1;
        public double endRadius = 10;
        @Comment("Ticks que met l'onde pour aller du rayon de départ au rayon final.")
        public int waveTicks = 20;
        @Comment("Épaisseur de l'anneau (blocs) : un joueur au sol dans l'anneau est touché.")
        public double ringWidth = 1.2;
        @Comment("Distance maximale de sa cible pour qu'il choisisse cette attaque.")
        public double useRange = 7;
        public double damageMultiplier = 1.2;
        public double cooldownSeconds = 7;

        public Slam() {}
    }

    public static final class Fixation {
        @Comment("Ticks où il flaire (posture SNIFFING) avant de choisir.")
        public int sniffTicks = 20;
        @Comment("Secondes pendant lesquelles il ne poursuit que le joueur fixé.")
        public double durationSeconds = 8;
        @Comment("Bonus de vitesse pendant la Fixation (0.15 = +15 %).")
        public double speedBonus = 0.15;
        public double cooldownSeconds = 25;

        public Fixation() {}
    }

    public static final class Spit {
        @Comment("Ticks d'annonce (la gorge qui gonfle).")
        public int windupTicks = 16;
        @Comment("Nombre de globules (un par joueur, plusieurs sur le même s'il y a moins de joueurs).")
        public int count = 3;
        @Comment("Ticks de vol d'un globule.")
        public int flightTicks = 22;
        @Comment("Dégâts du globule touché de plein fouet (multiplicateur de son attaque).")
        public double damageMultiplier = 0.5;
        @Comment("Rayon (blocs) et durée (secondes) de la flaque d'Ichon.")
        public double puddleRadius = 2;
        public double puddleSeconds = 6;
        @Comment("Ralentissement dans la flaque (0.4 = -40 % de vitesse).")
        public double puddleSlow = 0.4;
        @Comment("Dégâts par seconde dans la flaque.")
        public double puddleDamagePerSecond = 2;
        public double cooldownSeconds = 6;

        public Spit() {}
    }

    public static final class Tendril {
        @Comment("Ticks d'annonce (le cercle sous le joueur, le sol qui craque).")
        public int windupTicks = 18;
        @Comment("Rayon du cercle (blocs).")
        public double radius = 1.5;
        @Comment("Hauteur de la vrille (blocs).")
        public double height = 3.5;
        @Comment("Force de la projection vers le haut.")
        public double launch = 12;
        public double damageMultiplier = 1.0;
        public double cooldownSeconds = 5;

        public Tendril() {}
    }

    public static final class Summon {
        @Comment("Monstre appelé des parois.")
        public String mob = "rampant";
        @Comment("Nombre de monstres par appel.")
        public int count = 4;
        @Comment("Ticks d'annonce (le Cœur qui bat fort).")
        public int windupTicks = 30;
        @Comment("Maximum de ces monstres vivants dans la salle (pas d'appel au-delà).")
        public int maxAlive = 8;
        public double cooldownSeconds = 18;

        public Summon() {}
    }

    public static final class Charge {
        @Comment("Ticks d'annonce (il gratte le sol, la ligne rouge vers sa cible).")
        public int windupTicks = 20;
        @Comment("Distances minimale et maximale de sa cible pour charger.")
        public double minRange = 5;
        public double maxRange = 16;
        @Comment("Vitesse de la charge (blocs par seconde) et durée maximale (ticks).")
        public double speed = 22;
        public int chargeTicks = 22;
        @Comment("Ticks où il reste immobile après une charge sans mur.")
        public int recoverTicks = 25;
        @Comment("Secondes de Brèche quand il percute une paroi.")
        public double wallBreachSeconds = 4;
        public double damageMultiplier = 1.8;
        public double knockback = 18;
        public double cooldownSeconds = 9;

        public Charge() {}
    }

    public static final class Pulse {
        @Comment("Secondes entre deux Pulsations du Cœur (phase 3).")
        public double everySeconds = 20;
        @Comment("Ticks entre deux battements de l'annonce (3 battements, l'onde part au 3e).")
        public int beatTicks = 20;
        @Comment("Dégâts de l'onde, en part des PV max du joueur (0.3 = 30 %), sauf s'il esquive au bon moment.")
        public double maxHealthRatio = 0.3;

        public Pulse() {}
    }

    @Comment("Pour tous les Gardiens.")
    @ConfigFile("commun")
    public Common common = new Common();
    @Comment("L'Ostiaire, Gardien du Cœur de la Caverne (design/gardien.md).")
    @ConfigFile("ostiaire")
    public Ostiaire ostiaire = new Ostiaire();

    public static final class Ostiaire {
        @Comment("PV, attaque, armure et Garde de base (les PV sont ensuite multipliés selon le groupe : groupe.json5 → difficulty.guardianHealth).")
        public double health = 900;
        public double attack = 22;
        public double armor = 25;
        public double guard = 300;
        @Comment("Vitesse de déplacement.")
        public double speed = 0.22;
        @Comment("Échelle du modèle (1 = Warden normal).")
        public double scale = 1.3;
        @Comment("Ticks de sortie du sol (posture EMERGING), invulnérable ; l'animation du client dure environ 130 ticks.")
        public int emergeTicks = 110;
        @Comment("Ticks du rugissement entre deux phases, invulnérable.")
        public int roarTicks = 50;
        @Comment("Impact ×N sur la hitbox de son dos.")
        public double backImpactFactor = 1.5;
        @Comment("Dégâts ×N sur la hitbox de sa poitrine, ouverte pendant une Brèche.")
        public double chestDamageFactor = 1.5;
        @Comment("Phase 2 à cette part de ses PV (0.65 = 65 %).")
        public double anchorAt = 0.65;
        @Comment("Nœuds de chair : 3 seul, +1 par joueur en plus (dans la limite des panneaux [ancre] noeud de la salle).")
        public int nodesBase = 3;
        public int nodesPerExtraPlayer = 1;
        @Comment("PV d'un Nœud.")
        public double nodeHealth = 60;
        @Comment("Part des dégâts qu'il subit tant qu'un Nœud vit (0.25 = 25 %).")
        public double anchoredDamageTaken = 0.25;
        @Comment("PV rendus par seconde et par Nœud vivant, en part de ses PV max (plafonné au seuil de la phase 2).")
        public double regenPerNodePerSecond = 0.01;
        @Comment("Secondes de Brèche quand les cordons cèdent.")
        public double cordsBreachSeconds = 8;
        @Comment("Secondes pour rejoindre le Cœur en phase 2 avant d'y être téléporté.")
        public double anchorWalkSeconds = 6;
        @Comment("Phase 3 : bonus de vitesse (0.2 = +20 %) et durée des annonces (0.75 = 25 % plus courtes).")
        public double rageSpeedBonus = 0.2;
        public double rageTelegraphFactor = 0.75;
        @Comment("Le Cœur affiché : bloc, taille, et décalage depuis le panneau [ancre] coeur (vers l'arrière, vers le haut).")
        public String heartBlock = "minecraft:nether_wart_block";
        public double heartSize = 3;
        public double heartBack = 2.5;
        public double heartUp = 4.5;
        public Sweep sweep = new Sweep();
        public Slam slam = new Slam();
        public Fixation fixation = new Fixation();
        public Spit spit = new Spit();
        public Tendril tendril = new Tendril();
        public Summon summon = new Summon();
        public Charge charge = new Charge();
        public Pulse pulse = new Pulse();

        public Ostiaire() {}
    }

    private static volatile GardienTuning current = new GardienTuning();

    public static GardienTuning get() {
        return current;
    }

    public static void init() {
        ConfigService.register("gardiens", GardienTuning.class, tuning -> current = tuning);
    }
}
