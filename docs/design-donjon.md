# Le Donjon Vivant — fiche de design

> Statut : **PROPOSITION** (2026-10-23), à valider avant de coder. Jalon 2 (`vision-et-roadmap.md` §6).
> Lore : `Aetheidos/World building/docs/Bestiaire/Anatomie_Donjon.md`, `Donjons_Vivants.md`, `Economie_Donjon.md`.

## Intention
Le donjon est le **contenu-roi** (pilier 2). Un groupe de 1 à 4 joueurs entre par la Gueule, traverse un Labyrinthe différent à chaque fois, et finit au Cœur, où l'attend le Gardien. C'est là que se trouvent les meilleurs butins.

Deux contraintes :
- **Soutenable seul** : tu construis les salles une fois, et le jeu les assemble. Un nouveau donjon = un nouveau monde de construction, pas de code.
- **Agréable à explorer** : des salles de **taille libre**, pas une grille. C'est plus de travail à la construction, mais chaque run a une forme qui lui est propre.

Choix validés (2026-10-23) : un monde de construction par donjon, des salles libres, une commande pour entrer en attendant les Gueules dans le monde (jalon 4), et une caverne classique pour le premier biome.

## 1. L'anatomie : les types de salle
Le générateur suit l'anatomie du lore. Chaque salle construite porte un **type** :

| Type | Rôle | Dans un run |
|---|---|---|
| `GUEULE` | L'entrée, où l'on arrive et où l'on revient après une mort | 1, au début |
| `COULOIR` | Un passage sinueux, avec peu de place pour combattre | Plusieurs |
| `CARREFOUR` | Une salle à 3 sorties ou plus, qui crée les embranchements | Quelques-uns |
| `SALLE` | Une salle de combat ou de découverte (chrysalides, coffre) | Plusieurs |
| `CUVE` | La Cuve à Ichon : des slimes y naissent sans arrêt | 0 ou 1, toujours sur une branche latérale |
| `ESTOMAC` | Un cul-de-sac piégé (fosses, gaz), sans butin | 0 ou 1, en cul-de-sac |
| `COEUR` | La salle du Gardien et du meilleur butin | 1, au bout du chemin principal |

**La forme d'un run** : la Gueule, puis un **chemin principal** de N salles (réglable, par exemple 8 à 12) qui mène au Cœur. Des **branches** de 1 à 3 salles partent des carrefours. La Cuve et l'Estomac se placent sur des branches, jamais sur le chemin principal.

## 2. Construire un donjon : le monde de construction
- **Un monde par donjon** : `worlds/donjon_<id>/`, par exemple `worlds/donjon_caverne/`. Tu y construis toutes les salles de ce donjon, n'importe où, espacées entre elles. Le jeu le lit **en lecture seule**, comme l'arène.
- **Déclarer une salle** se fait en jeu, avec un outil admin, sans écrire de coordonnées à la main :
  1. `/donjon salle coin1` puis `/donjon salle coin2` en visant les deux coins opposés de la salle (comme WorldEdit) ;
  2. `/donjon salle ajouter <nom> <TYPE>`.
  - Le jeu enregistre la boîte de la salle et détecte ses **portes** et ses **marqueurs** (§3).
  - Les salles sont sauvegardées dans `config/donjons/<id>.json5` (une liste de salles, modifiable à la main).
  - `/donjon salle liste`, `/donjon salle voir <nom>` (contour en particules) et `/donjon salle retirer <nom>` servent à vérifier.
- **Les portes** sont des **blocs Jigsaw** (le bloc « puzzle » de Minecraft) posés au sol, au milieu de l'ouverture, **tournés vers l'extérieur** de la salle. Leur orientation donne la direction de la sortie.
  - Toutes les portes d'un donjon ont **la même taille** (réglable par donjon, par exemple 3 de large et 4 de haut). Deux salles s'emboîtent quand deux portes se font face.
  - *Plus tard* : plusieurs tailles de porte, avec le nom écrit dans le Jigsaw (« petite », « grande »).
- **Une porte qui ne sert pas** est **murée** à la génération, avec le bloc de mur du donjon (réglable : `stone`, `deepslate`…).
- Les Jigsaw et les marqueurs **disparaissent** dans la copie : les joueurs ne les voient jamais.

## 3. Les marqueurs : ce qui vit dans une salle
On place des **panneaux** dans la salle pendant la construction. Leur texte dit ce qu'il y a à cet endroit :

| Texte du panneau | Effet |
|---|---|
| `[mob] gregane 2-3` | Fait apparaître 2 à 3 Grégane ici à l'arrivée du groupe |
| `[mob] rampant 4` | 4 Rampants |
| `[coffre] caverne/salle` | Un coffre rempli par la table `donjon > caverne_salle` de `butin.json5` |
| `[gardien] <mob>` | Le Gardien, dans la salle du Cœur |
| `[piege] claqueur` / `[piege] bulbe` | Un symbiote-piège (tâche 3 du jalon) |

- C'est **lisible en construisant** et ça se déplace à la main, sans fichier à tenir à jour.
- Les monstres apparaissent **quand le premier joueur entre dans la salle**, pas au lancement : c'est plus léger, et ça évite qu'ils errent vers la Gueule.

## 4. Le générateur
1. Il pose la Gueule à l'origine du monde du run.
2. Il prend une **porte libre**, choisit une salle du bon type qui a une porte en face, et la place de sorte que les deux portes se touchent.
   - La salle est **refusée si sa boîte chevauche** une salle déjà posée. Il essaie alors une autre salle, ou une autre porte.
3. Il construit le chemin principal jusqu'au Cœur, puis les branches.
4. Il mure les portes restées libres.
5. **Si la génération échoue** (pas de place, pas de salle compatible), il recommence avec une autre graine. Au bout de N échecs, il prévient dans la console, ce qui veut dire qu'il manque des salles ou des portes.
- **La graine du run** est affichée aux admins : on peut rejouer exactement le même donjon (`/donjon entrer caverne <graine>`) pour corriger un bug de salle.
- **Rotation des salles** : voir la question 2 du §8.

**La copie des blocs** se fait salle par salle, du monde de construction vers le monde du run, en arrière-plan. Il faut compter environ une seconde pour 15 salles moyennes. Les joueurs attendent dans un écran de chargement (titre « Le donjon s'ouvre… »), puis arrivent à la Gueule.

## 5. Un run : entrée, mort, sortie
- **Entrer** (en attendant les Gueules du jalon 4) :
  - `/donjon entrer <id>` crée un run et t'y envoie ;
  - `/donjon rejoindre <joueur>` te met dans le run d'un autre, avant qu'il soit trop avancé. C'est provisoire, jusqu'au système de groupe (tâche 4).
- **L'inventaire** : le run est rattaché au groupe « jeu », comme l'arène. On garde son équipement, et rien n'est perdu au retour. Jeter un objet est bloqué (il disparaîtrait à la fermeture).
- **La mort** : on réapparaît à la **Gueule** après le délai habituel. Les monstres déjà tués le restent. *Si tout le groupe est mort en même temps*, le run **échoue** : tout le monde est renvoyé au monde, et le butin non sorti est perdu.
- **Le Cœur** : tuer le Gardien ouvre le **butin du Cœur** (table `donjon > caverne_coeur`, avec la roulette) et fait apparaître une **sortie**. Le run est réussi.
- **Sortir** : `/donjon quitter`, ou la sortie du Cœur. On revient là où on était avant d'entrer.
- **La fermeture** : le monde du run est détruit quand il est vide, après 30 s, ou 2 minutes après la victoire.
- **Ce qu'on garde** : ce qu'on ramasse dans le donjon va **directement dans l'inventaire**. Mourir ne fait rien perdre, mais échouer en groupe fait perdre le butin du Cœur. *Point à valider* : faut-il un butin « à risque » comme dans l'arène ? Voir la question 4.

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
2. **L'outil de salles** : `/donjon salle …`, la détection des Jigsaw et des panneaux, `config/donjons/<id>.json5`.
3. **Le générateur** : assemblage, chevauchements, portes murées, graine.
4. **Les marqueurs** : monstres à l'entrée dans la salle, coffres via `butin.json5`.
5. **Le Gardien** et le butin du Cœur. Puis les symbiotes-pièges (Claqueur, Bulbe Aigre).
6. **Le groupe** (invitation, entrée commune, difficulté de 1 à 4 joueurs).
7. **Le butin du donjon** : cristaux d'Éther, Cercles, artefacts, avec la **provenance** des objets (`design-loot.md` §10).

Ce que tu construis, en parallèle : `worlds/donjon_caverne/` avec une Gueule, 3 ou 4 couloirs, 2 carrefours, 4 ou 5 salles, un Cœur. Ça fait 10 à 15 salles, soit une soirée ou deux.

## 8. Questions à valider
1. **Les portes en blocs Jigsaw**, posés au sol au milieu de l'ouverture et tournés vers l'extérieur, avec **une taille de porte unique** par donjon : ça te va ?
2. **Faire tourner les salles** (0°, 90°, 180°, 270°) multiplie la variété : 15 salles en valent 60. Mais il faut faire tourner aussi l'orientation des blocs (escaliers, torches…), ce qui demande du travail en plus. Je propose **sans rotation pour la première version** : tu mets des portes sur plusieurs côtés de tes salles. On ajoute la rotation après, si le donjon manque de variété.
3. **Les marqueurs en panneaux** (`[mob] gregane 2-3`) : ça te va, ou tu préfères un autre bloc ?
4. **La mort et le butin** :
   - (a) **simple** : mourir ramène à la Gueule, et ce qu'on ramasse est gardé ;
   - (b) **à risque**, comme l'arène : le butin du donjon est mis de côté et perdu si le groupe échoue.
   - Je propose (a) pour ce jalon, avec seulement le butin du Cœur à risque, puisqu'il n'arrive qu'à la fin.
5. **La taille d'un run** : 8 à 12 salles sur le chemin principal, plus 2 ou 3 branches, soit environ 15 à 20 minutes. Ça te semble bien ?
