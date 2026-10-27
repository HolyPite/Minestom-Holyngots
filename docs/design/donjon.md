# Le Donjon Vivant — fiche de design

> Statut : **EN COURS** — validée le 2026-10-23, tâches 1 à 4 codées sur `jalon-2/donjon` (voir §7). Jalon 2 (`plan/vision-et-roadmap.md` §6).
> Lore : `Aetheidos/World building/docs/Bestiaire/Anatomie_Donjon.md`, `Donjons_Vivants.md`, `Economie_Donjon.md`.
> Catalogue des panneaux, avec des exemples : `guides/panneaux-donjon.md`.

## Intention
Le donjon est le **contenu-roi** (pilier 2). Un groupe de 1 à 4 joueurs entre par la Gueule, traverse un Labyrinthe différent à chaque fois, et finit au Cœur, où l'attend le Gardien. C'est là que se trouvent les meilleurs butins.

Deux contraintes :
- **Soutenable seul** : tu construis les salles une fois, et le jeu les assemble. Un nouveau donjon = un nouveau monde de construction, pas de code.
- **Agréable à explorer** : des salles de **taille libre**, pas une grille. C'est plus de travail à la construction, mais chaque run a une forme qui lui est propre.

Choix validés (2026-10-23) :
- un monde de construction par donjon ;
- des salles de taille libre ;
- une commande pour entrer, en attendant les Gueules dans le monde (jalon 4) ;
- une caverne classique pour le premier biome ;
- les portes : un seul Jigsaw par porte, la taille de l'ouverture est libre (§2) ;
- les marqueurs en panneaux, à détailler (§3) ;
- le générateur (§4) ;
- pas de rotation des salles en v1 (Parking) ;
- le butin ramassé est gardé (§5) ;
- 4 tailles de donjon où seul le nombre de salles change (§4), durées à caler une fois les salles construites ;
- un type `PUITS` (descente verticale) et un type `MUR` (bouchon construit pour les portes inutilisées) ;
- la Cuve s'arrête quand on crève sa poche d'Ichon (§3).

## 1. L'anatomie : les types de salle
Le générateur suit l'anatomie du lore. Chaque salle construite porte un **type** :

| Type | Rôle | Dans un run |
|---|---|---|
| `GUEULE` | L'entrée, où l'on arrive et où l'on revient après une mort | 1, au début |
| `COULOIR` | Un passage sinueux, avec peu de place pour combattre | Plusieurs, entre deux salles |
| `PUITS` | Un couloir vertical : une porte au plafond, une au sol. Une chute à sens unique : on s'enfonce vers le Cœur | Quelques-uns, **sur le chemin principal seulement** |
| `ESCALIER` | Un passage vertical qu'on peut remonter (échelle, échafaudage, escalier en colimaçon) : une porte au plafond, les autres sur les côtés, en bas. Il relie deux salles d'un même étage, descend, ou monte vers un étage au-dessus | Partout ; **seul passage vertical permis sur une branche** |
| `CARREFOUR` | Une salle à 3 sorties ou plus, qui crée les embranchements | Quelques-uns |
| `SALLE` | Une salle de combat ou de découverte (chrysalides, coffre) | Plusieurs |
| `CUVE` | La Cuve à Ichon : des slimes y naissent sans arrêt | Selon la taille (`estomac.md` §4) : 0 ou 1 en PETIT, 1 en MOYEN, 1 ou 2 en GRAND, 2 en GEANT ; toujours sur une branche latérale |
| `ESTOMAC` | Un cul-de-sac piégé (fosses, gaz), avec des cadavres à fouiller — voir `estomac.md` | Selon la taille : 0 ou 1 en PETIT et MOYEN, 1 en GRAND, 1 ou 2 en GEANT ; en cul-de-sac |
| `COEUR` | La salle du Gardien et du meilleur butin | 1, au bout du chemin principal |
| `MUR` | Pas une salle : un **bouchon construit** (éboulis, racines, paroi de chair) posé devant une porte inutilisée | Autant que de portes libres |

**La forme d'un run** : la Gueule, puis un **chemin principal** qui mène au Cœur. Des **branches** partent des carrefours, et une branche peut elle-même se diviser à un carrefour. La Cuve et l'Estomac se placent sur des branches, jamais sur le chemin principal. Les couloirs s'intercalent entre les salles pour donner du rythme : on respire dans une salle, on se faufile dans un couloir.

**Exemple : un donjon moyen** (chemin principal en gras `══`, branches en `──`) :

```
                                   ┌─────────┐
                                   │ ESTOMAC │  cul-de-sac piégé
                                   └────┬────┘
                                        │
 ┌────────┐    ┌─────────┐    ┌─────────┴─┐    ┌─────────┐    ┌───────┐
 │ GUEULE ╞════╡ COULOIR ╞════╡ CARREFOUR ╞════╡ COULOIR ╞════╡ SALLE │
 └────────┘    └─────────┘    └─────┬─────┘    └─────────┘    └───╥───┘
                                    │                             ║
                              ┌─────┴───┐                   ┌─────╨─────┐    ┌───────┐
                              │  SALLE  │ coffre            │ CARREFOUR ├────┤ SALLE │ coffre
                              └─────┬───┘                   └─────╥─────┘    └───┬───┘
                                    │                             ║              │
                              ┌─────┴───┐                   ┌─────╨───┐      ┌───┴────┐
                              │ COULOIR │                   │ COULOIR │      │  CUVE  │ slimes
                              └─────┬───┘                   └─────╥───┘      └────────┘
                                    │                             ║
                              ┌─────┴───┐                   ┌─────╨───┐    ┌─────────┐
                              │  SALLE  │ cul-de-sac        │  SALLE  ╞════╡  COEUR  │ Gardien
                              └─────────┘                   └─────────┘    └─────────┘
```

Ici : 9 salles sur le chemin principal, 3 branches, 15 salles en tout. Le joueur ne sait pas quelle sortie mène au Cœur : il faut explorer, et les branches cachent les coffres.

## 2. Construire un donjon : le monde de construction
- **Un monde par donjon** : `worlds/donjon_<id>/`, par exemple `worlds/donjon_caverne/`. Il contient toutes les salles de ce donjon, n'importe où, espacées entre elles. Le serveur le lit **en lecture seule**, comme l'arène.

### La façon de travailler (validée)
Minestom ne sait pas placer les blocs comme le jeu normal (orientation des escaliers, portes, barrières qui se connectent…). **On construit donc en solo**, et on déclare sur le serveur :
1. **En solo** (Minecraft 26.2, créatif), un monde **superflat**. Tu construis les salles, avec leurs **Jigsaw** aux portes et leurs **panneaux** dedans.
2. **Tu quittes la partie** (pour que tout soit enregistré) et tu copies le dossier du monde dans `worlds/donjon_caverne/`.
3. **Sur le serveur**, `/donjon construire caverne` t'emmène dans le monde de construction, en créatif. Tu **déclares les salles** (ci-dessous), avec la Visu salles pour voir les boîtes.
4. **`/donjon entrer caverne`** pour tester.

Pour **retoucher une salle**, tu refais 1 et 2 avec le même monde : les salles ne bougent pas, donc leurs boîtes enregistrées restent bonnes. `/donjon recharger` relit le monde sans redémarrer.
- Laisse **au moins 2 blocs** entre deux salles, et construis **en hauteur** (au-dessus de y = 0) pour avoir la place de creuser des puits.

### La boîte et sa couche extérieure
- **La boîte déclarée entoure la salle** : elle inclut une **couche extérieure** d'un bloc tout autour (de l'air sur les côtés, le sol du superflat dessous).
- **Le jeu ignore cette couche** : seul l'intérieur de la boîte est copié, et c'est lui qui sert au contrôle de chevauchement. Deux salles peuvent ainsi être **collées** l'une à l'autre. Tu n'as pas à viser pile le mur, il suffit de prendre un bloc de marge.
- **Les Jigsaw** sont donc sur la dernière couche de la salle elle-même (le seuil), juste à l'intérieur de la marge.

### Déclarer et modifier une salle
On le fait sur le serveur, avec un outil admin, sans écrire de coordonnées à la main :
1. `/donjon salle coin1` puis `/donjon salle coin2`, en visant les deux coins opposés de la boîte, marge comprise (comme WorldEdit) ;
2. `/donjon salle ajouter <nom> <TYPE>`.

**Une salle se modifie sans la redéclarer** :
- `/donjon salle modifier <nom>` remplace sa boîte par la sélection en cours (après un nouveau `coin1` / `coin2`) ;
- `/donjon salle renommer <nom> <nouveau>`, `/donjon salle type <nom> <TYPE>`, `/donjon salle retirer <nom>` ;
- `/donjon salle liste`, et `/donjon salle aller <nom>` pour t'y téléporter ;
- `/donjon salle verifier [nom]` relit les portes et les panneaux d'une salle (ou de toutes) et signale ce qui cloche : Jigsaw pas sur le bord, salle sans porte, `MUR` sans exactement un Jigsaw, chevauchement.
- **Viser un coin** : `coin1` / `coin2` prennent le bloc que tu regardes (à 8 blocs au plus), sinon le bloc sous tes pieds.

**Le fichier du donjon, `config/donjons/liste/<id>.json5`**, ne garde que le **nom, le type et la boîte** de chaque salle, et il reste modifiable à la main. Les **portes et les panneaux ne sont pas enregistrés** : ils sont relus dans le monde de construction au démarrage et à chaque `/donjon recharger`. Tu peux donc déplacer une porte, ajouter un panneau ou retoucher le décor : rien n'est à redéclarer. Seul un changement de taille de la boîte passe par `modifier`.

### Voir les salles : les arêtes en particules
Un interrupteur **« Visu salles »** dans le panneau admin, à côté de « Visu zones » :
- les **12 arêtes de chaque boîte** sont tracées en particules, avec un point par bloc, pour les salles à **moins de 64 blocs** ;
- **une couleur par type** (la Gueule en vert, le Cœur en rouge, les couloirs en gris, etc.) et le **nom de la salle** flotte au centre ;
- les **portes** sont marquées par une colonne de particules et une flèche dans la direction de sortie ;
- la **sélection en cours** (coin1 / coin2) est tracée en blanc, pour voir la boîte avant de l'ajouter ;
- les **erreurs** sont tracées en rouge : une porte qui n'est pas sur le bord de la salle, deux salles qui se chevauchent.

Les particules sont envoyées en « longue distance », sinon le client les coupe vers 32 blocs. Le tracé est rafraîchi toutes les demi-secondes, seulement pour toi.

### Les portes : un Jigsaw par porte
- **Tu poses un seul bloc Jigsaw par porte** (le bloc « puzzle » de Minecraft), **dans le sol**, au milieu du seuil, **sur le bord de la salle** (juste à l'intérieur de la marge), **tourné vers l'extérieur**. Son orientation donne la direction de la sortie.
- **La taille de l'ouverture, c'est toi qui la construis** : 2 de large dans un boyau, 7 de large dans une grande salle. Le Jigsaw ne marque que le centre du seuil.
- **À la génération**, deux salles se raccordent quand on peut placer leurs deux Jigsaw **face à face, collés l'un à l'autre** (comme dans Minecraft). Le seuil fait alors 2 blocs d'épaisseur, un de chaque salle.
- **Si deux ouvertures n'ont pas la même taille**, le passage reste praticable mais on voit la marche. Pour l'éviter, tu peux écrire une **étiquette** dans le champ « nom » du Jigsaw (`etroite`, `large`…). Deux portes étiquetées ne se raccordent que si leur étiquette est la même, et une porte sans étiquette va avec tout.
- **Une porte qui ne sert pas est bouchée par un `MUR`** : une petite construction à toi (éboulis, racines, paroi de chair…), déclarée comme une salle de type `MUR`, avec un seul Jigsaw. Le générateur la pose devant la porte comme une salle, avec le même contrôle de chevauchement et d'étiquette. On obtient un mur propre, dans le style du biome, au lieu d'un aplat de blocs.
  - **Si aucun `MUR` ne rentre** (place, taille), le générateur remplit l'air de l'ouverture avec le bloc de mur du donjon (réglable : `stone`, `deepslate`…), en partant du Jigsaw, dans le plan du bord de la salle. La console signale ces portes, pour savoir quel `MUR` construire.
  - *Plus tard* : un `MUR` cassable qui cache une salle secrète.

### Les portes verticales (le `PUITS`)
- **Pas besoin de Jigsaw spéciaux** : le bloc Jigsaw de Minecraft peut déjà être tourné **vers le haut** ou **vers le bas** (il a 12 orientations). Le jeu lit cette orientation.
  - **Jigsaw dans le sol, tourné vers le bas** = « porte qui descend ».
  - **Jigsaw au plafond, tourné vers le haut** = « porte d'arrivée », par où l'on tombe.
  - Un Jigsaw tourné vers le haut ne se raccorde qu'à un Jigsaw tourné vers le bas, juste au-dessus. Un Jigsaw tourné vers un côté reste une porte normale, même s'il est posé dans le sol.
- **Le sens est imposé** : en partant de la Gueule, on **descend**, sauf par un `ESCALIER` : comme il se remonte, sa porte du haut peut mener à des salles **au-dessus** (on y entre par une trappe dans leur sol, jamais par un puits). On ne fait donc pas que descendre. Sur le chemin principal, un puits peut donc être une simple chute sans échelle : on ne remonte jamais par là, et après une mort on repart de la Gueule.
- **Sur une branche, on doit pouvoir faire demi-tour** (revu le 2026-10-24) : une branche finit en cul-de-sac. Le `PUITS` y est donc interdit, et **toute descente sur une branche mène à un `ESCALIER`**, y compris une trappe dans le sol d'une salle. L'escalier porte la remontée : on y entre par le plafond, et ses autres portes sont sur les côtés, en bas. Sans escalier construit, les branches restent à plat.
- **Pas de dégâts de chute** dans le jeu pour l'instant (Minestom n'en a pas). Une chute de 30 blocs ne coûte rien. Si on en ajoute un jour, il faudra de l'eau en bas des puits.
- Une salle normale peut aussi avoir une porte au sol ou au plafond : une trappe dans une salle qui descend vers la suivante, sans passer par un `PUITS`.

- Les Jigsaw et les panneaux **disparaissent** dans la copie : les joueurs ne les voient jamais. Un Jigsaw de côté devient le bloc de mur (il est dans le sol du seuil), un Jigsaw vertical devient de l'air (il marque un trou).

## 3. Les marqueurs : ce qui vit dans une salle
On place des **panneaux** dans la salle pendant la construction. **La première ligne donne le type, entre crochets** ; les lignes suivantes sont lues comme une suite de mots (un réglage peut donc passer d'une ligne à l'autre). Les accents et les majuscules ne comptent pas (`[Piège]`, `Répète`). **Un panneau dont la première ligne n'est pas entre crochets est un décor** : il reste dans le run. Les panneaux marqueurs disparaissent, sauf `[coffre]`, qui devient un coffre.

*Format fixé le 2026-10-24 (tâche 4).* `/donjon salle verifier` montre comment chaque panneau a été compris et ce qui cloche.

| Panneau (une ligne par case) | Effet |
|---|---|
| `[mob]` · `gregane 2-3` | 2 à 3 Grégane, **une seule fois**, quand le premier joueur entre dans la salle, autour du panneau (rayon 2 par défaut) |
| `[mob]` · `rampant 2` · `repete 15s max 6` · `rayon 5` | Des Rampants qui **reviennent** : 2 toutes les 15 s, 6 en vie au maximum, dans un rayon de 5 blocs. En pause quand personne n'est dans la salle |
| `[mob]` · `slime_ichon 1` · `repete 5s max 8` · `source cuve1` | Comme au-dessus, mais **s'arrête pour de bon** quand la source « cuve1 » est détruite |
| `[coffre]` · `caverne_salle` | Un **coffre** à la place du panneau, tourné comme lui. Chaque joueur a son propre tirage (table `donjon > caverne_salle` de `butin/`), posé dans un vrai coffre au milieu d'objets de remplissage, qu'il vide à son rythme (`design/butin.md` §9 bis). `categorie/table` pour une autre catégorie |
| `[source]` · `poche_ichon` · `nom cuve1` | Une **source** destructible (types dans `donjons/sources.json5`) |
| `[gardien]` · `sunken_guardian` | Le Gardien, qui apparaît à l'entrée dans la salle ; sa mort est la victoire (§5) |
| `[piege]` · `claqueur` (au sol) ou `bulbe` (sur un mur ou au plafond) | Un symbiote-piège : la mâchoire cachée dans le sol (morsure et immobilisation, une esquive libère, se réarme) ou la pustule (bloc de miel) qui éclate en nuage acide quand on s'approche (usage unique). Les monstres ne les déclenchent pas et sont immunisés |

- **Les mots d'un `[mob]`** : l'id du monstre, puis un nombre ou `min-max` (1 par défaut), puis dans n'importe quel ordre `unique` (par défaut) ou `repete` suivi d'une durée (`15s` ou `15`), `max N`, `rayon N` (décimales acceptées), `source <nom>`. Un mot inconnu est ignoré et signalé.
- **Les valeurs par défaut** sont dans `donjons/panneaux.json5` : rayon d'un `[mob]` unique, durée, maximum et rayon d'un `repete`, catégorie et palier des coffres.
- **Les monstres apparaissent quand le premier joueur entre dans la salle**, pas au lancement : c'est plus léger, et ça évite qu'ils errent vers la Gueule. Ils apparaissent sur une case libre (sol dessous, deux blocs d'air) dans le rayon, sinon sur le panneau.
- **À l'entrée dans un run**, les admins voient le nombre de panneaux de chaque sorte et les problèmes (monstre ou table inconnus, source citée mais absente de la salle).

### Les sources : crever la Cuve
**Le lore** (`Anatomie_Donjon.md` §3, `Gestation_des_Monstres.md`) : la Cuve est une piscine de mucus brut où le donjon déverse son Ichon. Des Slimes en émergent sans arrêt, c'est la « maternité ». Un liquide ne se casse pas, mais **ce qui l'alimente**, si. D'où l'idée :
- au fond de la Cuve pulse une **Poche d'Ichon** (ou une veine nourricière), un objet à points de vie ;
- **tant qu'elle vit, les Slimes reviennent** (`REPETE`) ;
- **la crever** arrête la Cuve pour de bon, avec un gros jet de mucus, et laisse récolter de l'**Ichon**, la ressource que les récolteurs viennent chercher (`Economie_Donjon.md` : carburant de l'Imperium, gélifiant, béton organique).

Côté jeu, c'est un vrai choix : **foncer** vers la poche sous la pression des Slimes, ou **éviter** la branche. La même mécanique sert aux **Chrysalides** du lore (des murs de cocons : en casser une libère un monstre incomplet mais agressif).

Panneaux : `[source]` / `poche_ichon` / `nom cuve1` pose la source, et le `[mob]` en `repete` la cite avec `source cuve1`. La Poche est une entité immobile avec des points de vie (`donjons/sources.json5` : nom, entité, points de vie, taille, message). Crevée, elle éclate en mucus, un message prévient le groupe, et les apparitions liées s'arrêtent. *La récolte d'Ichon (fioles, bassin partagé que la Poche nourrit) : voir `design/fioles-et-ichon.md`.*

*Idée notée (2026-10-26)* : la Poche deviendra un **bloc affiché qui pulse** dans la fosse, avec une hitbox invisible (entité `INTERACTION`) qu'on frappe, au lieu du magma cube. Elle réutilisera les pièces du moteur de boss (`design/gardien.md` §8, `Pulse` et `HitBox`).

Le **Slime d'Ichon** (`slime_ichon`) est un premier monstre simple, à valeurs fixes, pour que la Cuve vive. Il rejoindra `bestiaire/` quand il aura une vraie fiche.

## 4. Le générateur
1. Il pose la Gueule à l'origine du monde du run.
2. Il prend une **porte libre**, choisit une salle du bon type qui a une porte compatible en face, et la place de sorte que les deux Jigsaw se touchent.
   - La salle est **refusée si sa boîte chevauche** une salle déjà posée. Il essaie alors une autre salle, ou une autre porte.
3. Il construit le chemin principal jusqu'au Cœur, puis les branches.
4. Il mure les portes restées libres.
5. **Si la génération échoue** (pas de place, pas de salle compatible), il recommence avec une autre graine. Au bout de N échecs, il prévient dans la console, ce qui veut dire qu'il manque des salles ou des portes.
- **Le vide** : un joueur qui tombe à plus de `voidFallDepth` blocs sous la salle la plus basse du run est ramené à la Gueule.
- **La graine du run** est affichée aux admins : on peut rejouer exactement le même donjon (`/donjon entrer caverne <taille> <graine>`) pour corriger un bug de salle.
- **Pas de rotation des salles en v1** : tu mets des portes sur plusieurs côtés. La rotation est au Parking (`plan/vision-et-roadmap.md` §7).
- **Une salle évite de se répéter** dans un même run tant qu'il en reste d'autres du même type.
- **Le rythme** : après un couloir ou un puits, le générateur préfère une salle ou un carrefour ; après une salle, un couloir.
- **Un seul exemplaire** de Gueule et de Cœur par run. **Les Cuves et les Estomacs sont tirés par taille** (`estomac.md` §4 : PETIT l'un ou l'autre, jusqu'à 2 Cuves et 2 Estomacs en GEANT). Les branches finissent sur les Cuves tant qu'il en manque, puis sur les Estomacs. **Ce qui est tiré est posé** : si aucune branche n'a pu poser un organe, le générateur ajoute des branches pour lui (d'abord sur une porte libre, puis derrière une ou deux salles), puis recommence avec une autre graine dérivée ; ce n'est qu'après 20 essais qu'il accepte le run auquel il en manque le moins. *(Vérifié le 2026-10-27 sur 200 graines par taille, Caverne et donjon d'essai : 100 %. Avant : de 12 % en GEANT à 58 % en PETIT.)* Les autres branches finissent de préférence sur une `SALLE` (un cul-de-sac à coffre).
- **Les branches** partent d'abord des carrefours, puis de n'importe quelle porte libre, y compris celle d'une autre branche.
- **Les boucles** (revu le 2026-10-24 : elles sont voulues, c'est drôle de retomber sur une salle connue). Le générateur les cherche (`loopChance`, 60 % par défaut) :
  - en posant une salle, il préfère, avec cette chance, une position où ses autres portes de côté tombent pile contre des portes libres ;
  - avant de reboucher, il tente pour chaque porte libre de côté une **salle-pont** dont une autre porte touche une autre porte libre ;
  - deux portes libres qui tombent face à face sont reliées au lieu d'être murées.
  Seules des portes de côté font des boucles : on peut toujours les parcourir dans les deux sens.
- **Construire sur une grille pour avoir des boucles** : une boucle demande que deux portes tombent exactement face à face. Avec des tailles quelconques, ça n'arrive presque jamais. Avec un **module** (par exemple 9 blocs), ça arrive souvent :
  - chaque côté qui porte des portes fait un multiple de 9 de long (9, 18, 27…) ;
  - chaque porte est au milieu d'une case de 9 (à 4, 13, 22… blocs du coin, sans la marge) ;
  - les couloirs font 9 ou 18 de long ; leur largeur est libre s'ils n'ont pas de porte sur les côtés ;
  - les puits n'ont que des portes verticales, centrées.
  Sur le donjon d'essai (grille de 9), on obtient en moyenne 0,5 boucle par run `MOYEN`, 1,3 en `GRAND` et 2,8 en `GEANT`. La hauteur reste libre. Une salle hors grille marche quand même, elle fera juste moins de boucles.
- **Reboucher** : chaque porte libre reçoit un `MUR` compatible (même direction opposée, même étiquette) qui rentre sans chevaucher, sinon l'ouverture est remplie avec `wallBlock` (dans le plan du bord de la salle, 512 blocs au plus).
- **Si tout échoue** (après `generationAttempts` essais), le run n'a que la Gueule, et les admins reçoivent un message.
- **Ce que voient les admins** en entrant : la graine, la taille, le nombre de salles, de branches, de boucles, de `MUR` et de portes bouchées en blocs, puis le chemin principal salle par salle. `/donjon entrer <id> <taille> <graine>` rejoue exactement ce donjon.

### Les tailles de donjon
Seul le nombre de salles change (valeurs réglables par donjon dans `config/donjons/liste/<id>.json5`) :

| Taille | Chemin principal | Branches | Salles en tout | Durée visée |
|---|---|---|---|---|
| `PETIT` | 4 à 6 | 1 | ~6–8 | 5–10 min |
| `MOYEN` | 8 à 12 | 2–3 | ~13–18 | 15–20 min |
| `GRAND` | 14 à 20 | 4–6 | ~25–35 | 30–40 min |
| `GEANT` | 25 à 35 | 8–12 | ~50–70 | 1 h et plus |

- **Plus il y a de salles, plus c'est labyrinthique** : les branches se divisent, il y a plus de culs-de-sac et le Cœur est plus loin.
- **Ça demande plus de salles construites** : un donjon géant avec 15 salles revoit les mêmes en boucle. Compter environ 1 salle construite pour 3 salles d'un run.
- *Plus tard* : des **boucles** (deux chemins qui se rejoignent), qui demandent que deux portes tombent pile en face. C'est plus dur à générer, donc au Parking.

**La copie des blocs** se fait salle par salle, du monde de construction vers le monde du run, en arrière-plan. Il faut compter environ une seconde pour 15 salles moyennes. Les joueurs attendent dans un écran de chargement (titre « Le donjon s'ouvre… »), puis arrivent à la Gueule.

## 5. Un run : entrée, mort, sortie
- **Entrer** (en attendant les Gueules du jalon 4) :
  - `/donjon entrer <id> [taille]` crée un run (la taille `defaultSize` du donjon, `MOYEN` par défaut) et t'y envoie ;
  - `/donjon entrer <id> <taille> <graine>` (admins) rejoue un donjon précis ;
  - **En groupe** (`design/groupe.md`) : seul le chef lance le donjon, après un **appel** où chaque membre en ligne coche « Prêt » ; tout le groupe entre alors ensemble. Un membre qui en est sorti, ou qui arrive dans le groupe, le **rejoint** depuis la fenêtre Groupe tant que le run n'est ni gagné ni échoué. `/donjon rejoindre <joueur>` ne sert plus qu'aux admins, pour les tests.
  - **La difficulté** suit le nombre de joueurs debout dans le run quand une salle se réveille : plus de monstres, plus de PV, un Gardien plus solide (`groupe.json5 → difficulty`, premier jet).
- **L'inventaire** : le run est rattaché au groupe « jeu », comme l'arène. On garde son équipement, et rien n'est perdu au retour. Jeter un objet est bloqué (il disparaîtrait à la fermeture).
- **La mort** : on réapparaît à la **Gueule** après le délai habituel. Les monstres déjà tués le restent. *Si tout le groupe est mort en même temps*, le run **échoue** : tout le monde est renvoyé au monde.
- **Le Cœur** *(codé le 2026-10-24)* : le Gardien tombé, c'est la **victoire** :
  - tout le run voit « **Le Cœur est à découvert** », et les apparitions répétées s'arrêtent dans tout le donjon (sans Gardien, il s'affame) ; **tous les monstres du donjon s'effondrent** et les pièges se taisent : le butin du Cœur (avec la roulette) se tire au calme ;
  - **chaque joueur du run** tire le **butin du Cœur**, avec la roulette : la table `heartTable` du donjon (`donjon > caverne_coeur`), au palier de la taille (PETIT 0, MOYEN 1, GRAND 2, GÉANT 3). Un joueur mort à ce moment-là le reçoit à sa réapparition, un joueur ailleurs dans le donjon le reçoit aussi ;
  - une **colonne de lumière « Sortie »** s'ouvre là où le Gardien est tombé : y entrer fait sortir du donjon.
- **Sortir** : `/donjon quitter`, ou la sortie du Cœur. On revient là où on était avant d'entrer.
- **La fermeture** : le monde du run est détruit quand il est vide (après 30 s, tout de suite après une victoire ou un échec), ou `victory.closeSeconds` (2 minutes) après la victoire, avec des rappels à 60, 30 et 10 s : ceux qui sont encore dedans sont renvoyés dehors.
- **Ce qu'on garde (validé)** : tout ce qui entre dans l'inventaire est **gardé**, même en cas de mort ou d'échec. Ce qui reste au sol est perdu à la fermeture. Il n'y a pas de butin « à risque » comme dans l'arène.

## 6. Premier biome : la Caverne
Pour ce jalon, une **caverne classique** : pierre, ardoise des abîmes, mousse, stalactites, quelques lianes lumineuses. C'est rapide à construire et facile à lire en combat.

**Idée pour lui donner du sens sans système en plus** : on construit les salles avec un **dégradé**. Elles sont minérales près de la Gueule, de plus en plus *vivantes* en s'enfonçant (mousse, vrilles, blocs de chair), et cristallines autour du Cœur (améthyste, calcite : les cristaux d'Éther). Le lore est raconté par la construction seule.

**Construite le 2026-10-24** par un générateur (`CaverneWorldGenerator`, voir CLAUDE.md) : 46 pièces dans `worlds/donjon_caverne`, déclarées comme donjon `caverne`, et le même monde en datapack pour le solo (`/function donjon:caverne`). Quatre styles de roche : **minéral** (pierre, tuf, stalactites, toiles), **vivant** (mousse, racines, lianes à baies lumineuses, azalées), **cristal** (calcite, améthyste et ses pousses) et **chair** (verrues, champilampes, vrilles pleureuses). La lumière vient de blocs de lumière invisibles.

| Pièces | Ce qu'elles ont de particulier |
|---|---|
| `gueule` | Une grande bouche minérale, des crocs de stalactites tout autour, un campement de la Guilde (tonneaux, lanterne) et un panneau de bienvenue |
| 10 couloirs | Droits, en coude dans les quatre sens, deux **pentes** qui montent de 4 blocs en demi-marches |
| 3 carrefours | À piliers, à racines de palétuvier, et un petit carrefour de cristal à 4 portes |
| 13 salles | Forêt de stalagmites, **lac souterrain** avec des chaussées, salle moussue avec un **arbre d'azalée**, salle de racines (Sac-Vorbace), nid de Rampants, deux salles avec une **trappe** dans le sol, deux salles d'arrivée sous un trou du plafond (avec un bassin), et 4 **caches à coffre** à une seule porte (une par côté, pour finir les branches) |
| 2 puits | Racines, et un puits de cristal de 22 blocs |
| 2 escaliers | Un **escalier en colimaçon** en demi-marches autour d'un puits ouvert, un palier, puis une échelle par le trou du plafond |
| Cuve, Estomac, Cœur | La Cuve et sa fosse de mucus ; l'Estomac tout en chair, avec ses pièges ; le Cœur, une géode géante avec un **cœur de chair** à moitié enfoncé dans le mur du fond |
| 12 `MUR` | Éboulis ou racines, un par côté, plus un bouchon de **sol** (sous une trappe inutile) et un de **plafond** (au-dessus d'un trou du plafond inutile) dans chaque style *(ajoutés le 2026-10-24 : avant, ces trous étaient bouchés d'une plaque de pierre)* |

Les règles qui permettent de les enchaîner : les portes de côté sont toutes dans la même rangée du sol, avec une ouverture de 3×3, et calées sur la grille de 9. Un trou dans le sol a une échelle sur son bord ouest, dans la même colonne que l'échelle de l'escalier du dessous : on remonte d'un escalier sans sauter. Le tour de chaque salle est plein, sauf les ouvertures : une porte inutile est murée proprement. Testé hors du jeu : 200 donjons (50 graines par taille), sans échec ni chevauchement, avec des boucles.

**Propositions de biomes pour la suite**, toutes tirées du lore :

| Biome | Ambiance | Particularité de jeu possible |
|---|---|---|
| **Caverne charnelle** | L'intérieur organique du donjon : chair, nervures, mucus, champilampes | Murs qui « digèrent » (dégâts au contact), chrysalides partout |
| **Grotte d'Éther** | Saturée de mana : géodes, cristaux, lumière froide | Plus de cristaux d'Éther, Cercles boostés ou perturbés |
| **Ruine avalée** | Une cité de l'Âge d'Or engloutie par la larve : briques, cuivre oxydé, machines | Artefacts plus fréquents, salles plus géométriques |
| **Gouffre engorgé** | Inondé d'Ichon : eau, boue, plateformes | Cuves partout, essaims de slimes |
| **Volcanique / glacial** | Cités par la roadmap (§6, jalon suivant) | Éléments FEU / EAU dans les monstres et les pièges |

## 7. Ordre de construction (tâches du jalon 2)
1. ✅ *(2026-10-23)* **Le run en instance** : `/donjon entrer|rejoindre|quitter|liste`, `/donjon construire|recharger` (admin), le chargement du monde de construction en lecture seule, **une seule salle copiée** (la première `GUEULE` de `donjons/liste/`, déclarée à la main en attendant l'outil, sinon une salle d'essai générée), la mort (retour à la Gueule, `groupWipe` = `ECHEC` ou `GUEULE`), le vide (ramené à la Gueule), la sortie et la fermeture.
2. ✅ *(2026-10-23)* **L'outil de salles** : `/donjon salle coin1|coin2|ajouter|modifier|renommer|type|retirer|liste|aller|verifier|visu`, « Visu salles » (aussi dans le panneau admin), la détection des Jigsaw (orientation, étiquette, bien placés ou non) et des panneaux, le contrôle des chevauchements. Les salles s'enregistrent dans `donjons/liste/<id>.json5` dès la commande.
3. ✅ *(2026-10-23)* **Le générateur** : assemblage, chevauchements, portes verticales, bouchons `MUR`, graine, tailles. Testé hors du jeu sur le donjon d'essai : 50 graines par taille, sans échec ni chevauchement, environ 1 ms par génération.
4. ✅ *(2026-10-24)* **Les marqueurs** : monstres `UNIQUE` / `REPETE`, coffres via `butin/` (un tirage par joueur, avec la roulette), sources (Poche d'Ichon) et Slime d'Ichon. Le Gardien apparaît, sa victoire est la tâche 5.
5. ✅ *(2026-10-24)* **La victoire** (titre, butin du Cœur pour chacun, colonne de sortie, fermeture 2 min après) et **les symbiotes-pièges** : Claqueur (morsure, immobilisation, poussière pour le repérer) et Bulbe Aigre (pustule, nuage acide). *Le vrai Gardien, l'Ostiaire (boss à 3 phases), est codé le 2026-10-26 : `design/gardien.md`.*
6. ✅ *(2026-10-25)* **Le groupe** (`design/groupe.md`) : invitation, chef, appel avant l'entrée, entrée commune, rejoindre le run du groupe, difficulté de 1 à 4 joueurs (premier jet).
7. **Le butin du donjon** : cristaux d'Éther, Cercles, artefacts, avec la **provenance** des objets (`design/butin.md` §10).

**Le donjon d'essai** (`/donjon entrer test`, `/donjon construire test`) : `worlds/donjon_test`, généré par `TestWorldGenerator` (voir CLAUDE.md). Ce sont 21 cubes de béton ouverts (arêtes et sol), **sur une grille de 9**, une couleur par type : Gueule vert clair, couloirs gris clair, puits cyan, escalier bleu (avec une colonne d'échafaudage), carrefours jaunes, salles bleu clair, Cuve magenta, Estomac orange, Cœur rouge, `MUR` marron (pleins, un par direction). Il a des portes sur les côtés, une chaîne `salle_trappe` → `puits` → `salle_fond` en vertical, et des panneaux d'exemple (`[mob]`, `[coffre]`, `[source]`, `[piege]`, `[gardien]`). Il sert à tester le générateur et les marqueurs sans construire.

**La Caverne** (`/donjon entrer caverne`, `/donjon construire caverne`) : le premier vrai donjon, généré (§6). On peut retoucher ses salles en solo avec le datapack, puis recopier les régions dans `worlds/donjon_caverne/` : les déclarations restent valables tant qu'on ne déplace pas les salles. **Attention : relancer `CaverneWorldGenerator` réécrit le monde** et efface ces retouches.

## 8. Questions encore ouvertes
- **Les durées par taille** (§4) : à caler quand il y aura assez de salles construites pour faire des runs.
