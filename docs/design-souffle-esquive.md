# Souffle & esquive — fiche de design (jalon 1)

> Statut : **VALIDÉ** le 2026-10-13, implémenté sur `jalon-1/combat`. Les chiffres sont des valeurs de départ, on les règle dans l'arène via `config/combat.json5` + `/reloadconfig`.

## Intention
Le combat actuel se joue sur le **timing de la frappe** (charge, `HitQuality`). Il manque l'autre moitié : **la défense active**. Le Souffle est la ressource qui la porte. Il oblige à choisir à chaque instant : *j'esquive maintenant, je garde de quoi lancer un Cercle, ou je reprends mon souffle ?*

Trois règles :
1. **Frapper est gratuit.** L'attaque de base reste réglée par la charge, pas par le Souffle. On ne punit pas le joueur qui tape.
2. **Le Souffle est la force vitale du porteur.** Il paie l'esquive et les Cercles de **Volonté**. Les Cercles d'**Ancre** puisent dans leur propre gravure, donc ils ne sont limités que par leur recharge (§3).
3. **Vider sa barre se paie.** L'épuisement est un vrai état, lisible, dont on sort en reculant.
4. **L'équipement façonne le Souffle** : réserve, récupération et coût d'esquive sont des stats. Un build agile esquive souvent, un build lourd encaisse.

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
| Coût | **25 × 100 / (100 + Agilité)** | 4 esquives avec une barre pleine sans équipement. Voir §2 bis. |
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

## 2 bis. L'équipement et le Souffle

| Stat | Effet | Existe déjà ? |
|---|---|---|
| `STAMINA` → « Souffle » | +X à la réserve max (peut être **négative** : une armure lourde réduit le Souffle) | oui |
| `STAMINA_REGEN` → « Récup. Souffle » | +X par seconde (négatif possible aussi) | oui |
| **`AGILITY` → « Agilité »** (nouvelle) | Réduit le coût de l'esquive : `25 × 100 / (100 + Agilité)`. 50 d'Agilité → 16,7 ; 100 → 12,5. Une Agilité **négative** (armure lourde) l'augmente : -30 → 35,7. | non |

Pourquoi l'Agilité ne s'appuie pas sur la **vitesse de déplacement** : la vitesse change sans cesse (frénésie, ralentissement, palier Épuisé). Un coût d'esquive qui bougerait avec elle serait illisible. L'Agilité ne vient que de l'équipement et des Cercles, donc on peut la lire dans la fiche de stats.

La formule en `100 / (100 + x)` donne des rendements décroissants : le coût **ne tombe jamais à zéro**, même avec beaucoup d'Agilité.

**La stat `DODGE` actuelle** (une chance aléatoire d'éviter un coup) entre en conflit avec l'esquive active : du hasard là où on veut de l'adresse. Aucun objet ni mob ne l'utilise, je propose de **la retirer** au profit de l'Agilité.

## 3. Les Cercles actifs : la Source du Cercle
Le lore d'Aetheidos (*Grimoire des Cercles*, étape 1) donne déjà la réponse : **le centre de tout Cercle porte une Source**, et il y en a trois. Le **Souffle** y est nommé comme la source interne des Peuples Libres (*Peuples vs Monstres*). Chaque Cercle déclare donc sa Source, sous forme d'enum `CircleSource` :

| Source | Symbole | Lore | En jeu |
|---|---|---|---|
| **Volonté** (`VOLONTE`) | 𐤉 Yod, la Main | Le porteur lance le sort par sa propre force vitale. | Coûte du **Souffle** (`souffleCost`, réglable par Cercle). Recharge courte, ou aucune. |
| **Ancre** (`ANCRE`) | 𐤈 Tet, la Roue | L'énergie est stockée dans l'objet gravé : le Cercle se « vide » à l'usage. | **Gratuit en Souffle**, limité par la **recharge**, le temps que la gravure se remplisse. |
| **Ambiant** (`AMBIANT`) | 𐤒 Qoph, l'Aiguille | Le sort puise dans l'environnement. | Gratuit ; effet **conditionné au lieu ou au contexte** (près du feu, dans l'eau, en donjon…). Pour plus tard : Parking. |

C'est cohérent dans les deux sens : **l'esquive coûte du Souffle** parce que c'est un effort de la force vitale, au même titre qu'un Cercle de Volonté. Et le joueur *voit* la différence sur l'objet : le symbole de la Source s'affiche dans le lore du Cercle.

Proposition pour les 3 Cercles actifs existants :

| Cercle (gemme actuelle) | Source | Coût / recharge |
|---|---|---|
| Ruée (`gem_dash`) | Volonté | 20 Souffle, recharge 1 s |
| Braise (`gem_ember`) | Ancre | 0, recharge actuelle |
| Rempart (`gem_bulwark`) | Ancre | 0, recharge actuelle |

Si le Souffle manque pour un Cercle de Volonté, le sort **n'est pas lancé** : message dans la barre d'action, son sourd, et **pas de recharge consommée**. Les Cercles passifs n'ont pas de coût ; ils peuvent en revanche **donner** du Souffle ou de l'Agilité via leurs stats, comme l'équipement.

*Plus tard (jalon 3) : recharger un Cercle d'Ancre plus vite en y sertissant un cristal d'Éther, ce qui colle au lore nain des Cercles permanents.*

## 4. Les paliers d'épuisement

| Palier | Condition | Effet |
|---|---|---|
| **Frais** | Souffle > 25 % | Normal. |
| **Haletant** | Souffle ≤ 25 % | Aucune pénalité, seulement un avertissement : souffle court discret (son de respiration) toutes les ~2 s. |
| **Épuisé** | Le Souffle **touche 0**. Une action reste possible tant qu'il reste du Souffle, même si elle coûte plus : la barre tombe alors à 0. | **-20 % de vitesse**, ni esquive ni Cercle actif, régénération en pause **1,5 s** puis à **50 %**. On en sort quand le Souffle **remonte à 40 %**. Titre court « Épuisé » et particules de nuage autour du joueur. |

L'idée : vider sa barre n'est jamais interdit, mais ça ouvre une fenêtre de vulnérabilité de 2 à 3 s. Le bon joueur garde toujours **une esquive en réserve**.

## 5. Côté technique (aperçu)
- `StaminaManager` → **`SouffleService`** (même package `combat/mechanic`) : réserve, délai de régénération, paliers. API : `trySpend(player, amount)`, `refund`, `state(player)`.
- **`DodgeService`** : `PlayerSwapItemEvent` (annulé) → impulsion + tag i-frames. Un listener `EntityDamageEvent` en priorité haute annule les dégâts pendant les i-frames et détecte l'esquive parfaite.
- `GemDefinition` gagne `source` (`CircleSource` : `VOLONTE` / `ANCRE` / `AMBIANT`) et `souffleCost` (pris en compte seulement pour `VOLONTE`), vérifiés par `GemLoadoutService` avant l'exécution.
- `StatType` : ajout de `AGILITY`, retrait de `DODGE` (et du jet d'esquive dans `CombatEngine`). Renommage UI : `STAMINA` → « Souffle », `STAMINA_REGEN` → « Récup. Souffle ». Les noms Java restent.
- Mise à jour de CLAUDE.md et de la DA (sons, palier « Épuisé »).

## 6. Points à valider

0. **Les Sources de Cercle** (§3) : Volonté / Ancre / Ambiant, et leur répartition sur les 3 Cercles actuels.

1. **Touche d'esquive : F** (recommandé). Alternatives : double-tap Shift (moins précis, entre en conflit avec l'accroupissement), ou Shift + saut. F est instantané et sans ambiguïté.
2. **L'attaque de base reste gratuite** (recommandé). L'alternative « chaque frappe coûte un peu » à la Dark Souls rendrait le jeu plus lourd. La charge joue déjà ce rôle de rythme.
3. **Le sprint reste gratuit** (recommandé pour l'instant). Si l'exploration devient trop facile, on pourra le faire coûter du Souffle plus tard (en Parking).
4. **Les mobs n'ont pas de Souffle** : leur rythme vient de leur IA (windup / cooldown). Un mob qui esquive serait un comportement d'IA à part, pour un futur boss.
