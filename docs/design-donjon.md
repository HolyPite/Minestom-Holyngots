# Le Donjon Vivant — fiche de design

> Statut : **PROPOSITION révisée** (2026-10-23), à valider avant de coder. Jalon 2 (`vision-et-roadmap.md` §6).
> Lore : `Aetheidos/World building/docs/Bestiaire/Anatomie_Donjon.md`, `Donjons_Vivants.md`, `Economie_Donjon.md`.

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
- 4 tailles de donjon où seul le nombre de salles change (§4).

## 1. L'anatomie : les types de salle
Le générateur suit l'anatomie du lore. Chaque salle construite porte un **type** :

| Type | Rôle | Dans un run |
|---|---|---|
| `GUEULE` | L'entrée, où l'on arrive et où l'on revient après une mort | 1, au début |
| `COULOIR` | Un passage sinueux, avec peu de place pour combattre | Plusieurs, entre deux salles |
| `CARREFOUR` | Une salle à 3 sorties ou plus, qui crée les embranchements | Quelques-uns |
| `SALLE` | Une salle de combat ou de découverte (chrysalides, coffre) | Plusieurs |
| `CUVE` | La Cuve à Ichon : des slimes y naissent sans arrêt | 0 ou 1, toujours sur une branche latérale |
| `ESTOMAC` | Un cul-de-sac piégé (fosses, gaz), sans butin | 0 ou 1, en cul-de-sac |
| `COEUR` | La salle du Gardien et du meilleur butin | 1, au bout du chemin principal |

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
- **Un monde par donjon** : `worlds/donjon_<id>/`, par exemple `worlds/donjon_caverne/`. Tu y construis toutes les salles de ce donjon, n'importe où, espacées entre elles. Le jeu le lit **en lecture seule**, comme l'arène.

### Déclarer et modifier une salle
On le fait en jeu, avec un outil admin, sans écrire de coordonnées à la main :
1. `/donjon salle coin1` puis `/donjon salle coin2`, en visant les deux coins opposés de la salle (comme WorldEdit) ;
2. `/donjon salle ajouter <nom> <TYPE>`.

**Une salle se modifie sans la redéclarer** :
- `/donjon salle modifier <nom>` remplace sa boîte par la sélection en cours (après un nouveau `coin1` / `coin2`) ;
- `/donjon salle renommer <nom> <nouveau>`, `/donjon salle type <nom> <TYPE>`, `/donjon salle retirer <nom>` ;
- `/donjon salle liste`, et `/donjon salle aller <nom>` pour t'y téléporter.

**Le fichier `config/donjons/<id>.json5`** ne garde que le **nom, le type et la boîte** de chaque salle, et il reste modifiable à la main. Les **portes et les panneaux ne sont pas enregistrés** : ils sont relus dans le monde de construction au démarrage et à chaque `/donjon recharger`. Tu peux donc déplacer une porte, ajouter un panneau ou retoucher le décor : rien n'est à redéclarer. Seul un changement de taille de la boîte passe par `modifier`.

### Voir les salles : les arêtes en particules
Un interrupteur **« Visu salles »** dans le panneau admin, à côté de « Visu zones » :
- les **12 arêtes de chaque boîte** sont tracées en particules, avec un point par bloc, pour les salles à **moins de 64 blocs** ;
- **une couleur par type** (la Gueule en vert, le Cœur en rouge, les couloirs en gris, etc.) et le **nom de la salle** flotte au centre ;
- les **portes** sont marquées par une colonne de particules et une flèche dans la direction de sortie ;
- la **sélection en cours** (coin1 / coin2) est tracée en blanc, pour voir la boîte avant de l'ajouter ;
- les **erreurs** sont tracées en rouge : une porte hors du bord de sa boîte, deux boîtes qui se chevauchent.

Les particules sont envoyées en « longue distance », sinon le client les coupe vers 32 blocs. Le tracé est rafraîchi toutes les demi-secondes, seulement pour toi.

### Les portes : un Jigsaw par porte
- **Tu poses un seul bloc Jigsaw par porte** (le bloc « puzzle » de Minecraft), **dans le sol**, au milieu du seuil, **sur le bord de la boîte**, **tourné vers l'extérieur**. Son orientation donne la direction de la sortie.
- **La taille de l'ouverture, c'est toi qui la construis** : 2 de large dans un boyau, 7 de large dans une grande salle. Le Jigsaw ne marque que le centre du seuil.
- **À la génération**, deux salles se raccordent quand on peut placer leurs deux Jigsaw **face à face, collés l'un à l'autre** (comme dans Minecraft). Le seuil fait alors 2 blocs d'épaisseur, un de chaque salle.
- **Si deux ouvertures n'ont pas la même taille**, le passage reste praticable mais on voit la marche. Pour l'éviter, tu peux écrire une **étiquette** dans le champ « nom » du Jigsaw (`etroite`, `large`…). Deux portes étiquetées ne se raccordent que si leur étiquette est la même, et une porte sans étiquette va avec tout.
- **Une porte qui ne sert pas est murée** : le générateur remplit l'air de l'ouverture, en partant du Jigsaw, dans le plan du bord de la boîte, avec le bloc de mur du donjon (réglable : `stone`, `deepslate`…).
- Les Jigsaw et les panneaux **disparaissent** dans la copie : les joueurs ne les voient jamais.

## 3. Les marqueurs : ce qui vit dans une salle
On place des **panneaux** dans la salle pendant la construction. La première ligne donne le type, les suivantes les réglages. *À détailler ensemble avant la tâche 4* ; voici la base :

| Panneau | Effet |
|---|---|
| `[mob]` / `gregane 2-3` | 2 à 3 Grégane, une seule fois, à l'arrivée du groupe dans la salle |
| `[mob]` / `rampant 2` / `repete 15s max 6` / `rayon 5` | Des Rampants qui reviennent : 2 toutes les 15 s, 6 en vie au maximum, dans un rayon de 5 blocs autour du panneau |
| `[coffre]` / `caverne_salle` | Un coffre rempli par la table `donjon > caverne_salle` de `butin.json5` |
| `[gardien]` / `<mob>` | Le Gardien, dans la salle du Cœur |
| `[piege]` / `claqueur` ou `bulbe` | Un symbiote-piège (tâche 5) |

- **Le mode d'apparition** est un choix : `UNIQUE` (par défaut) ou `REPETE`.
  - En `REPETE`, il faut une **zone d'apparition**. Je propose, pour commencer, un **rayon autour du panneau**, qui tient sur une ligne.
  - Si un rayon ne suffit pas (une salle en L), on pourra plus tard déclarer une zone nommée avec l'outil de salles, et le panneau la citera.
  - **Quand s'arrête un `REPETE`** : quand plus aucun joueur n'est dans la salle. *À discuter* : une limite totale, ou une source à détruire (la Cuve).
- Les monstres apparaissent **quand le premier joueur entre dans la salle**, pas au lancement : c'est plus léger, et ça évite qu'ils errent vers la Gueule.

## 4. Le générateur
1. Il pose la Gueule à l'origine du monde du run.
2. Il prend une **porte libre**, choisit une salle du bon type qui a une porte compatible en face, et la place de sorte que les deux Jigsaw se touchent.
   - La salle est **refusée si sa boîte chevauche** une salle déjà posée. Il essaie alors une autre salle, ou une autre porte.
3. Il construit le chemin principal jusqu'au Cœur, puis les branches.
4. Il mure les portes restées libres.
5. **Si la génération échoue** (pas de place, pas de salle compatible), il recommence avec une autre graine. Au bout de N échecs, il prévient dans la console, ce qui veut dire qu'il manque des salles ou des portes.
- **La graine du run** est affichée aux admins : on peut rejouer exactement le même donjon (`/donjon entrer caverne <taille> <graine>`) pour corriger un bug de salle.
- **Pas de rotation des salles en v1** : tu mets des portes sur plusieurs côtés. La rotation est au Parking (`vision-et-roadmap.md` §7).
- **Une salle évite de se répéter** dans un même run tant qu'il en reste d'autres du même type.

### Les tailles de donjon
Seul le nombre de salles change (valeurs réglables par donjon dans `config/donjons/<id>.json5`) :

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
  - `/donjon entrer <id> [taille]` crée un run (taille `MOYEN` par défaut) et t'y envoie ;
  - `/donjon rejoindre <joueur>` te met dans le run d'un autre, avant qu'il soit trop avancé. C'est provisoire, jusqu'au système de groupe (tâche 6).
- **L'inventaire** : le run est rattaché au groupe « jeu », comme l'arène. On garde son équipement, et rien n'est perdu au retour. Jeter un objet est bloqué (il disparaîtrait à la fermeture).
- **La mort** : on réapparaît à la **Gueule** après le délai habituel. Les monstres déjà tués le restent. *Si tout le groupe est mort en même temps*, le run **échoue** : tout le monde est renvoyé au monde.
- **Le Cœur** : tuer le Gardien ouvre le **butin du Cœur** (table `donjon > caverne_coeur`, avec la roulette) et fait apparaître une **sortie**. Le run est réussi.
- **Sortir** : `/donjon quitter`, ou la sortie du Cœur. On revient là où on était avant d'entrer.
- **La fermeture** : le monde du run est détruit quand il est vide, après 30 s, ou 2 minutes après la victoire.
- **Ce qu'on garde (validé)** : tout ce qui entre dans l'inventaire est **gardé**, même en cas de mort ou d'échec. Ce qui reste au sol est perdu à la fermeture. Il n'y a pas de butin « à risque » comme dans l'arène.

## 6. Premier biome : la Caverne
Pour ce jalon, une **caverne classique** : pierre, ardoise des abîmes, mousse, stalactites, quelques lianes lumineuses. C'est rapide à construire et facile à lire en combat.

**Idée pour lui donner du sens sans système en plus** : on construit les salles avec un **dégradé**. Elles sont minérales près de la Gueule, de plus en plus *vivantes* en s'enfonçant (mousse, vrilles, blocs de chair), et cristallines autour du Cœur (améthyste, calcite : les cristaux d'Éther). Le lore est raconté par la construction seule.

**Propositions de biomes pour la suite**, toutes tirées du lore :

| Biome | Ambiance | Particularité de jeu possible |
|---|---|---|
| **Caverne charnelle** | L'intérieur organique du donjon : chair, nervures, mucus, champilampes | Murs qui « digèrent » (dégâts au contact), chrysalides partout |
| **Grotte d'Éther** | Saturée de mana : géodes, cristaux, lumière froide | Plus de cristaux d'Éther, Cercles boostés ou perturbés |
| **Ruine avalée** | Une cité de l'Âge d'Or engloutie par la larve : briques, cuivre oxydé, machines | Artefacts plus fréquents, salles plus géométriques |
| **Gouffre engorgé** | Inondé d'Ichon : eau, boue, plateformes | Cuves partout, essaims de slimes |
| **Volcanique / glacial** | Cités par la roadmap (§6, jalon suivant) | Éléments FEU / EAU dans les monstres et les pièges |

## 7. Ordre de construction (tâches du jalon 2)
1. **Le run en instance** : `/donjon entrer|quitter`, le chargement du monde de construction, **une seule salle copiée** (la Gueule), la mort, la sortie et la fermeture. C'est jouable tout de suite avec une salle de test.
2. **L'outil de salles** : `/donjon salle …`, « Visu salles », la détection des Jigsaw et des panneaux, `config/donjons/<id>.json5`.
3. **Le générateur** : assemblage, chevauchements, portes murées, graine, tailles.
4. **Les marqueurs** : monstres `UNIQUE` / `REPETE`, coffres via `butin.json5`.
5. **Le Gardien** et le butin du Cœur. Puis les symbiotes-pièges (Claqueur, Bulbe Aigre).
6. **Le groupe** (invitation, entrée commune, difficulté de 1 à 4 joueurs).
7. **Le butin du donjon** : cristaux d'Éther, Cercles, artefacts, avec la **provenance** des objets (`design-loot.md` §10).

Ce que tu construis, en parallèle : `worlds/donjon_caverne/` avec une Gueule, 3 ou 4 couloirs, 2 carrefours, 4 ou 5 salles, un Cœur. Ça fait 10 à 15 salles, soit une soirée ou deux : assez pour un donjon `PETIT` ou `MOYEN`.

## 8. Questions encore ouvertes
1. **Un type `PUITS`** (un couloir vertical qui descend, avec une porte au plafond et une au sol) ? Les Jigsaw peuvent être tournés vers le haut ou le bas, et ça renforce l'idée qu'on s'enfonce vers le Cœur.
2. **L'arrêt d'un `REPETE`** : à la sortie des joueurs seulement, ou aussi une limite totale ou une source à détruire ?
3. **Les durées par taille** (§4) : ça correspond à ce que tu imagines ?
