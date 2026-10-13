# Souffle & esquive — fiche de design (jalon 1)

> Statut : **PROPOSITION** — à valider avant de coder. Les chiffres sont des valeurs de départ, on les règle dans l'arène.

## Intention
Le combat actuel se joue sur le **timing de la frappe** (charge, `HitQuality`). Il manque l'autre moitié : **la défense active**. Le Souffle est la ressource qui la porte. Il oblige à choisir à chaque instant : *j'esquive maintenant, je garde de quoi lancer un Cercle, ou je reprends mon souffle ?*

Trois règles :
1. **Frapper est gratuit.** L'attaque de base reste réglée par la charge, pas par le Souffle. On ne punit pas le joueur qui tape.
2. **Esquiver et lancer un Cercle actif coûtent du Souffle.** Ils piochent dans la même réserve, c'est ça qui crée les choix.
3. **Vider sa barre se paie.** L'épuisement est un vrai état, lisible, dont on sort en reculant.

---

## 1. La ressource

| Paramètre | Valeur | Notes |
|---|---|---|
| Souffle max | **100** + stat `STAMINA` | Stat renommée « Souffle » dans l'UI. |
| Régénération | **25 / s** + stat `STAMINA_REGEN` | Contre 5/s aujourd'hui : une barre vide se remplit en 4 s. |
| Délai avant régén | **0,8 s** après la dernière dépense | Empêche d'enchaîner les esquives en tirant sur la régénération. |
| Affichage | **Barre d'XP** = jauge, **niveau** = valeur | Déjà en place. L'XP vanilla n'est pas utilisée ailleurs (les niveaux partent au jalon 3). |

## 2. L'esquive

| Paramètre | Valeur | Notes |
|---|---|---|
| Touche | **F** (échanger les mains) | Touche dédiée, sans usage dans le jeu. L'échange de mains est annulé. Voir §6. |
| Coût | **25** | 4 esquives avec une barre pleine. |
| Direction | Selon les touches de déplacement (ZQSD) | Lue via `player.inputs()`. **Sans touche enfoncée → vers l'arrière.** |
| Distance | ~**4 blocs**, à plat | Une impulsion de vitesse, pas une téléportation : les murs l'arrêtent. |
| I-frames | **6 ticks (0,3 s)** dès le départ | Pendant ce temps, les coups au corps à corps et les projectiles sont annulés, avec « Esquivé ! » via `CombatFeedback.showDodge`. |
| Délai minimum | **10 ticks** entre deux esquives | Contre le spam de touche, même avec du Souffle. |
| En l'air | **Une esquive par saut**, rechargée au sol | Permet de rattraper un saut, pas de voler. |
| Bloquée si | étourdi (`StabilityManager`), mort en cours, épuisé | |

### Esquive parfaite (le cœur du *fun*)
Si un coup **aurait touché** pendant les **4 premiers ticks** des i-frames, l'esquive est **parfaite** :
- **+15 Souffle** rendus, ce qui la rend presque gratuite ;
- un son distinct (`block.amethyst_block.chime` aigu) et une petite gerbe de particules ;
- la **prochaine frappe dans la seconde** compte comme `PERFECT`, quelle que soit sa charge.

Ça récompense **la lecture des mobs** : les attaques téléphonées (`MobAi.telegraphed`) deviennent des occasions de contre-attaque, plus seulement des dangers.

## 3. Les Cercles actifs
Chaque Cercle actif reçoit un **coût en Souffle** en plus de son temps de recharge.

| Cercle (gemme actuelle) | Coût proposé |
|---|---|
| Ruée (`gem_dash`) | 20 |
| Braise (`gem_ember`) | 30 |
| Rempart (`gem_bulwark`) | 35 |

Si le Souffle manque, le sort **n'est pas lancé** : message dans la barre d'action, son sourd, et **pas de recharge consommée**. Les Cercles passifs, y compris les déclenchés, ne coûtent rien.

## 4. Les paliers d'épuisement

| Palier | Condition | Effet |
|---|---|---|
| **Frais** | Souffle > 25 % | Normal. |
| **Haletant** | Souffle ≤ 25 % | Aucune pénalité, seulement un avertissement : souffle court discret (son de respiration) toutes les ~2 s. |
| **Épuisé** | Le Souffle **touche 0** | **-20 % de vitesse**, ni esquive ni Cercle actif, régénération en pause **1,5 s** puis à **50 %**. On en sort quand le Souffle **remonte à 40 %**. Titre court « Épuisé » et particules de nuage autour du joueur. |

L'idée : vider sa barre n'est jamais interdit, mais ça ouvre une fenêtre de vulnérabilité de 2 à 3 s. Le bon joueur garde toujours **une esquive en réserve**.

## 5. Côté technique (aperçu)
- `StaminaManager` → **`SouffleService`** (même package `combat/mechanic`) : réserve, délai de régénération, paliers. API : `trySpend(player, amount)`, `refund`, `state(player)`.
- **`DodgeService`** : `PlayerSwapItemEvent` (annulé) → impulsion + tag i-frames. Un listener `EntityDamageEvent` en priorité haute annule les dégâts pendant les i-frames et détecte l'esquive parfaite.
- `GemDefinition` gagne un champ `souffleCost`, vérifié par `GemLoadoutService` avant l'exécution.
- Renommage UI : `STAMINA` → « Souffle », `STAMINA_REGEN` → « Récup. Souffle ». Les noms Java restent.
- Mise à jour de CLAUDE.md et de la DA (sons, palier « Épuisé »).

## 6. Points à valider

1. **Touche d'esquive : F** (recommandé). Alternatives : double-tap Shift (moins précis, entre en conflit avec l'accroupissement), ou Shift + saut. F est instantané et sans ambiguïté.
2. **L'attaque de base reste gratuite** (recommandé). L'alternative « chaque frappe coûte un peu » à la Dark Souls rendrait le jeu plus lourd. La charge joue déjà ce rôle de rythme.
3. **Le sprint reste gratuit** (recommandé pour l'instant). Si l'exploration devient trop facile, on pourra le faire coûter du Souffle plus tard (en Parking).
4. **Les mobs n'ont pas de Souffle** : leur rythme vient de leur IA (windup / cooldown). Un mob qui esquive serait un comportement d'IA à part, pour un futur boss.
