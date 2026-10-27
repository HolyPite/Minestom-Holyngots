# Panneaux de donjon — catalogue

> Ce que les panneaux savent faire, avec des exemples à recopier. Les règles complètes sont dans `design/donjon.md` §3.
> Vérifie un panneau en jeu avec `/donjon salle verifier <salle>` : chaque panneau y est décrit tel que le jeu l'a compris, avec ✔ ou ⚠.

## Les règles en bref
- **Ligne 1** : le type, entre crochets. Sans crochets, c'est un **panneau décoratif** : il reste dans le run.
- **Lignes 2 à 4** : des mots, lus comme une seule phrase. Un réglage peut donc commencer sur une ligne et finir sur la suivante.
- **Accents et majuscules** ne comptent pas : `[Mob]`, `Grégane` et `Répète` marchent.
- **Un mot inconnu** est ignoré et signalé par `verifier`. Le panneau marche quand même.
- **Une ligne fait environ 15 caractères** : c'est pour ça que les réglages sont courts.
- **Le panneau disparaît** dans le run (sauf `[coffre]`, qui devient un coffre). Tu peux le poser debout ou au mur : seule sa position compte, et pour un coffre, son orientation.
- **Rien ne se passe** tant qu'aucun joueur n'est entré dans la salle.

Monstres disponibles aujourd'hui : `gregane`, `sac_vorbace`, `rampant`, `slime_ichon`, et les anciens `bandit_archer`, `bandit_skirmisher`, `bandit_slinger`, `cult_pyromancer`, `forest_wolf`, `knight_zombie`, `sunken_guardian`, `tidal_trident`.

---

## `[mob]` — des monstres

### Une seule fois, à l'arrivée du groupe

| Panneau | Ce qui se passe |
|---|---|
| `[mob]`<br>`gregane` | 1 Grégane, à 2 blocs au plus du panneau |
| `[mob]`<br>`gregane 3` | 3 Grégane |
| `[mob]`<br>`gregane 2-4` | Entre 2 et 4 Grégane, tiré au hasard à chaque run |
| `[mob]`<br>`rampant 6`<br>`rayon 5` | 6 Rampants éparpillés dans un rayon de 5 blocs : une salle qui grouille |
| `[mob]`<br>`sac_vorbace`<br>`rayon 0` | 1 Sac-Vorbace pile sur le panneau (utile dans une niche) |
| `[mob]`<br>`bandit_archer 2`<br>`rayon 1,5` | 2 archers serrés sur une corniche (les décimales marchent, avec `,` ou `.`) |

**Idées de mise en scène** :
- une meute de Grégane derrière un virage : un panneau `gregane 3-5` dans le coin que le joueur ne voit pas en entrant ;
- plusieurs panneaux dans la même salle pour des groupes séparés : deux archers en hauteur, des Grégane au sol ;
- un `sac_vorbace` seul dans une grande salle vide, pour qu'il ait la place de charger.

### Des vagues qui reviennent (`repete`)

| Panneau | Ce qui se passe |
|---|---|
| `[mob]`<br>`rampant 2`<br>`repete` | 2 Rampants tout de suite, puis toutes les 20 s (valeur par défaut), 6 en vie au maximum |
| `[mob]`<br>`rampant 2`<br>`repete 10s` | Toutes les 10 s |
| `[mob]`<br>`rampant 1`<br>`repete 5s max 3` | Un filet continu, jamais plus de 3 à la fois |
| `[mob]`<br>`gregane 2-3`<br>`repete 30s max 6`<br>`rayon 6` | Une salle qui se repeuple lentement si on y traîne |
| `[mob]`<br>`slime_ichon 1`<br>`repete 4s max 10` | Un essaim de slimes : il faut avancer, pas camper |

- Les apparitions sont **en pause quand personne n'est dans la salle** : rien ne s'accumule derrière le groupe, et la salle reprend quand on y revient.
- `max` compte les monstres de **ce panneau** encore en vie. Tuer vite fait revenir plus vite.

### Liées à une source à détruire (`source`)

| Panneau | Ce qui se passe |
|---|---|
| `[mob]`<br>`slime_ichon 1`<br>`repete 5s max 8`<br>`source cuve1` | Les slimes reviennent tant que la source « cuve1 » vit, puis s'arrêtent pour de bon |

La source doit être **dans la même salle** (sinon `verifier` prévient). Plusieurs `[mob]` peuvent citer la même source : la crever les arrête tous.

---

## `[source]` — un cœur à crever

| Panneau | Ce qui se passe |
|---|---|
| `[source]`<br>`poche_ichon`<br>`nom cuve1` | Une Poche d'Ichon (un bloc de slime affiché qui pulse, 60 PV) nommée « cuve1 » |
| `[source]`<br>`poche_ichon` | Pareil ; son nom est alors `poche_ichon` (`source poche_ichon` côté `[mob]`) |

- À sa mort : éclaboussure de mucus, bruit, message au groupe (« La Poche d'Ichon éclate : la Cuve se tait. »), et tous les `[mob] … source <nom>` s'arrêtent.
- Elle **pulse** sur le panneau, de plus en plus vite à mesure qu'elle perd ses PV. On frappe le bloc (une hitbox invisible).
- Si la salle a un bassin, la Poche le **nourrit** tant qu'elle vit (voir `[bassin]`), et y verse un dernier jet en éclatant.
- **De nouveaux types** se créent dans `donjons/sources.json5`, sans code : nom affiché, apparence `AFFICHEE` (un bloc qui pulse : `block`, `displaySize`) ou `ENTITE` (`entity` : `minecraft:slime`, `minecraft:magma_cube`… et `size`), points de vie, message. Par exemple une `chrysalide` en bloc de miel de 40 PV, ou un `nid` plus solide.

**Idées** :
- la Cuve classique : une Poche au fond du bassin, un `[mob] slime_ichon … source` de chaque côté, et le joueur doit traverser l'essaim ;
- deux sources dans la même salle, chacune avec son propre essaim (`nom gauche`, `nom droite`) ;
- une salle de nids : une source par alcôve, avec un `[mob] rampant 1 repete 8s max 3 source nidN` à côté de chacune.

---

## `[bassin]` — un liquide où remplir ses fioles

| Panneau | Ce qui se passe |
|---|---|
| *(aucun panneau, dans une `CUVE`)* | Toute l'eau de la Cuve est un bassin d'Ichon (`donjons/general.json5 → cuveLiquid`) |
| `[bassin]`<br>`ichon` | L'eau **reliée** au panneau (à 2 blocs du panneau pour commencer, puis tout ce qui touche, jusqu'à `radius` = 8 blocs) est un bassin d'Ichon. Utile dans une grande Cuve qui n'a qu'un bassin à un endroit, ou dans une autre salle |
| `[bassin]`<br>`ichon source cuve1` | Pareil, nourri par la source « cuve1 » (sans `source`, la source de la salle s'il y en a une) |
| `[bassin]`<br>`acide` | Une fosse d'acide de l'Estomac : l'eau reliée au panneau **brûle et ralentit** les joueurs qui y mettent les pieds. Elle ne baisse jamais ; l'acide actif (5 doses) s'épuise, et se voit aux bulles. Seules les fioles de cristal le tiennent sans risque. **Un panneau par fosse** : une fosse sans panneau n'est que de l'eau |

- **Le liquide est de l'eau** posée en construisant. Dans le run, elle prend la couleur du liquide (vert-jaune pour l'Ichon). Un panneau = un bassin, chacun son stock.
- **Le stock est partagé par le groupe** : `capacity` doses (`donjons/bassins.json5`) × le facteur de groupe (`groupe.json5 → difficulty.basinCapacity` : 100 / 150 / 200 / 250 %).
- **Avec une source**, il démarre à `startFillPercent` %, gagne 1 dose toutes les `rechargeSeconds` tant qu'elle vit (une récolte peut alors réveiller un Slime, `disturbChance`), et reçoit `burstDoses` quand elle éclate. **Sans source**, c'est un stock fixe, plein au départ.
- **Il baisse en `steps` paliers** : la couche du dessus d'abord, puis du bord vers le centre. À sec, le fond devient de la boue (`crust`).
- Un bassin de 2 ou 3 blocs de profondeur se voit mieux baisser qu'un bassin plat.
- **Les bassins `FIXE`** (`level`, l'acide) ne baissent pas : leur stock se lit aux bulles à la surface, et ils peuvent brûler (`contactDamagePerSecond`) et ralentir (`contactSlowPercent`) les joueurs.

---

## `[coffre]` — du butin

| Panneau | Ce qui se passe |
|---|---|
| `[coffre]`<br>`caverne_salle` | Un coffre à la place du panneau, rempli par la table `donjon > caverne_salle` de `butin/` |
| `[coffre]`<br>`arene/vague` | La catégorie avant le `/` : ici la table de l'arène (pour tester) |
| `[coffre]`<br>`caverne_tresor` | Une table que tu crées : un fichier `config/butin/tables/donjon/caverne_tresor.json5` (copie `caverne_salle.json5`, change les chances) |

- **Chaque joueur l'ouvre une fois** et a son propre tirage, montré par la roulette : pas de dispute dans le groupe.
- Le coffre est **tourné comme le panneau** : un panneau au mur donne un coffre adossé à ce mur.
- Le palier des coffres est réglé dans `donjons/panneaux.json5 → chestTier`.

**Idées** : un petit coffre (`caverne_salle`) en fond de branche pour récompenser l'exploration ; un coffre riche (`caverne_tresor`) gardé par un `[mob] … repete` ; un coffre au sommet d'un escalier, pour donner envie de monter.

---

## `[gardien]` — le boss du Cœur

| Panneau | Ce qui se passe |
|---|---|
| `[gardien]`<br>`ostiaire` | Le Gardien (ici l'Ostiaire de la Caverne, `design/gardien.md`) sort du sol quand le groupe entre dans la salle. **Sa mort est la victoire** : titre « Le Cœur est à découvert », les apparitions répétées s'arrêtent dans tout le donjon, chaque joueur tire le butin du Cœur (avec la roulette), une colonne de lumière « Sortie » s'ouvre là où il est tombé, et le donjon se referme 2 minutes plus tard |

Un seul `[gardien]` par Cœur. **Les pièges de la salle du Gardien** (`[piege]`) ne s'arment qu'à sa dernière phase : on apprend la salle d'abord.

### `[ancre]` — les repères du combat

| Panneau | Ce qui se passe |
|---|---|
| `[ancre]`<br>`coeur` | **Un panneau posé au sol, juste devant le cœur de chair.** En phase 2, l'Ostiaire vient s'y plaquer, le dos au cœur, et regarde vers le centre de la salle. Le cœur affiché qui bat est placé derrière et au-dessus (`gardiens/ostiaire.json5 → heartBack`, `heartUp`). Sans ce panneau, il s'ancre là où il est apparu |
| `[ancre]`<br>`noeud` | **Un panneau accroché à une paroi**, à hauteur de coup (2 à 3 blocs du sol). Un Nœud de chair y pousse en phase 2. Mets-en au moins 5 (3 seul, un de plus par joueur) ; sans aucun, ils poussent en cercle autour de l'ancre |

---

## `[piege]` — les symbiotes

| Panneau | Ce qui se passe |
|---|---|
| `[piege]`<br>`claqueur` | **Un panneau posé au sol.** La case du panneau cache un Claqueur : rien ne se voit, sauf un peu de poussière qui s'échappe du sol de temps en temps. Le premier joueur qui marche dessus se fait mordre (des crocs surgissent) et reste **immobilisé** un instant ; une esquive le libère. Il se réarme au bout de 10 s |
| `[piege]`<br>`bulbe` | **Un panneau accroché à un mur** (ou suspendu au plafond). Il devient un **bloc de miel**, la pustule. Un joueur qui passe à moins de 2,5 blocs la fait gonfler, et elle éclate 1 s plus tard en **nuage acide** (3 blocs de rayon, 5 s). Usage unique ; la frapper la fait éclater tout de suite |

Les monstres du donjon ne déclenchent jamais les pièges et ne craignent pas le nuage : un Bulbe dans une salle pleine de Grégane, c'est un piège dans le piège. Valeurs dans `donjons/pieges.json5`.

---

## `[cadavre]` — un cadavre à fouiller

| Panneau | Ce qui se passe |
|---|---|
| `[cadavre]` | **Peut-être** un cadavre ici : chaque run en pose 2 à 4 par salle (`donjons/estomac.json5 → corpsesPerStomach`), tirés au hasard parmi ses panneaux `[cadavre]`. Sa catégorie est tirée : monstre 85 %, aventurier 13 %, marchand 2 % |
| `[cadavre]`<br>`marchand` | Un cadavre de cette catégorie (`monstre`, `aventurier` ou `marchand`), s'il est tiré parmi les panneaux de la salle |

- **Un panneau posé au sol**, là où le cadavre doit reposer. Mets-en plus que de cadavres voulus (5 ou 6 dans un Estomac) : ils ne seront pas toujours au même endroit.
- Chaque catégorie a 3 modèles qui se reconnaissent de loin : tas d'os, carcasse de bête, carapace de Rampant ; aventurier couché, face contre terre, à moitié digéré ; marchand et son sac, caisse éventrée, marchand sur sa malle.
- **La fouille** est celle des coffres : un tirage par joueur, une fenêtre à vider à son rythme. Tables `butin/tables/donjon/cadavre_monstre`, `cadavre_aventurier`, `cadavre_marchand` (palier = la taille du donjon).
- Les cadavres apparaissent dès que la salle d'avant s'éveille : ils sont déjà là quand on regarde dans leur salle.

---

## Panneaux décoratifs

| Panneau | Ce qui se passe |
|---|---|
| `Ici reposent`<br>`les imprudents` | Reste tel quel dans le run, c'est du décor |
| `→ La Cuve` | Pareil : sans crochets à la 1re ligne, le jeu n'y touche pas |

---

## Une salle complète, pour exemple : « la Cuve »
```
  [source]            [mob]               [mob]               [coffre]
  poche_ichon         slime_ichon 1       slime_ichon 1       caverne_salle
  nom cuve1           repete 5s max 6     repete 7s max 4
                      source cuve1        rayon 4 source cuve1
  (au fond du         (à gauche du        (à droite)          (derrière la Poche :
   bassin)             bassin)                                  on doit la crever pour y aller)
```
Pas besoin de `[bassin]` ici : toute l'eau de la Cuve est le bassin d'Ichon, nourri par la Poche.

## Une autre salle, pour exemple : « l'Estomac »
On y entre **en hauteur** : la porte s'ouvre sur une corniche, une rampe descend le long de la paroi jusqu'au fond.
```
  [bassin]       [bassin]       [cadavre] ×5-6     [piege]          [piege]
  acide          acide                             bulbe            claqueur
  (au bord de    (au bord de    (au fond, entre    (sur la paroi,   (sur la rampe)
   la 1re fosse)  la 2e fosse)   les fosses et      le long de
                                 sous la corniche)  la rampe)
```
L'odeur et le gaz viennent tout seuls : le jeu sait quelles salles mènent à l'Estomac.

## Ce qui pourrait venir ensuite
Des idées pour élargir le système quand on en aura besoin, sans les coder maintenant :
- `[mob] … total 20` : un nombre total d'apparitions, puis plus rien ;
- `[mob] … phase 2` : des renforts qui n'arrivent qu'à une phase du Gardien ;
- `[spawn]` : le point d'arrivée exact dans la Gueule (aujourd'hui, la case libre la plus proche du centre) ;
- `[sortie]` : où apparaît la sortie après la victoire ;
- `[zone] nom` : une zone d'apparition nommée, pour les salles en L qu'un rayon couvre mal.
