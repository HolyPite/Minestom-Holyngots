# L'Estomac — fiche de design

> **Statut : VALIDÉ, codé et testé en jeu** (2026-10-27 ; reste le multijoueur et l'équilibrage), idée de HolyPite. Jalon 2 (le donjon).
> Lore : `Anatomie_Donjon.md` §4 (l'Estomac) et §5 (le Cœur), `Economie_Donjon.md` §3 (les « estomacs » d'un vieux donjon), `Collecteurs/Zone_d_Influence.md` (les Collecteurs régurgitent leur collecte dans les fosses digestives), `Symbiotes/Bulbe_Aigre.md`.
> S'appuie sur `fioles-et-ichon.md` (fioles, bassins) et `donjon.md` §2–3 (générateur, panneaux).

## Intention

Aujourd'hui l'Estomac est une salle piège sans rien à gagner : 2 Bulbes Aigres, 2 Claqueurs, de la chair. C'est fidèle à la phrase du lore « Aucun intérêt », mais un joueur n'a aucune raison d'y entrer.

**Le lore réconcilié.** « Aucun intérêt » est ce que répète la Guilde, et c'est vrai neuf fois sur dix : l'acide dissout tout, et ce qui est dur (métaux, bijoux) finit par migrer vers le Cœur. Mais les Collecteurs reviennent de la surface tous les deux ou trois jours pour **régurgiter leur collecte** dans les fosses. Ce qui vient d'arriver n'est pas encore digéré : parfois un aventurier tué en surface avec son équipement, très rarement un marchand et sa marchandise. Le vétéran le sait : c'est pour ça que l'Économie parle de fouiller les « estomacs » d'un vieux donjon.

Ce que ça apporte au run :
- un **pari** : traverser les Bulbes et longer l'acide pour fouiller des cadavres qui sont presque toujours de la camelote ;
- une **décision lisible** : on voit de loin si c'est un cadavre d'aventurier ou de marchand, et on choisit d'y aller ou non ;
- une **lecture du donjon** : l'odeur trahit l'Estomac avant d'y entrer ;
- un **second liquide** à récolter, l'acide, futur ingrédient d'alchimie.

## 1. Les fosses d'acide

Des fosses de suc digestif, déclarées comme un bassin : le panneau `[bassin] acide` (le liquide `acide` s'ajoute à `alchimie/liquides.json5`, vert acide vif `#7FE03A`, distinct de l'Ichon vert-jaune). L'eau de la salle prend sa couleur, comme celle de la Cuve.

**Y entrer fait mal.** Un joueur dont les pieds ou le corps sont dans l'acide subit une brûlure sur la durée (dégâts par seconde, le même type que le nuage du Bulbe) et un ralentissement, tant qu'il y reste et une seconde après. Les monstres ne sont pas touchés, comme pour les pièges. Les fosses ont un bord : on peut toujours en ressortir à pied (Minestom n'a pas de nage), mais on y laisse des PV.

**Les fosses ne baissent jamais.** L'Estomac sécrète du suc en continu : le niveau reste le même, les fosses restent dangereuses. Le bassin gagne un réglage `niveau` : `BAISSE` (l'Ichon, comme aujourd'hui) ou `FIXE` (l'acide).

**Mais l'acide actif s'épuise.** Ce qu'un alchimiste veut, c'est la partie fraîche et concentrée qui mousse à la surface. C'est un stock partagé par le run, comme l'Ichon : capacité (5 doses par fosse) × le facteur de groupe (`groupe.json5 → difficulty.basinCapacity`), **sans recharge** : ce qui est pris est pris pour le run.
- **On voit le stock aux bulles.** La surface mousse et bouillonne (particules et petit son) en proportion de ce qui reste. À zéro, elle est calme.
- **Épuisé**, la récolte refuse : « L'acide est éventé, il ne mord plus. »

**L'acide ronge le verre.** Seules les **fioles de cristal** (petite et grande) le tiennent. Une fiole ordinaire (petite, grande, d'alchimiste) peut se **fissurer** au remplissage : la fiole est perdue, avec une éclaboussure d'acide sur le joueur et le message « Le verre se fend, l'acide te gicle dessus ! ». Sinon elle se remplit normalement, mais le joueur a pris le risque. Les fioles autorisées et la chance de fissure se règlent par liquide.

La limite vient donc de deux côtés : le stock du run, et la rareté des fioles de cristal (épique et légendaire), qui prennent ici leur vraie valeur.

## 2. L'odeur

L'Estomac se trahit avant qu'on y entre, pour qu'un joueur attentif puisse faire demi-tour.
- **Dans les salles qui y mènent** (les `odeurSalles` dernières salles de sa branche, 2 par défaut), quelques particules verdâtres flottent dans l'air et un gargouillis sourd revient de temps en temps. Plus on approche, plus il y en a.
- **En entrant dans la salle juste avant**, une fois par joueur et par run, dans la barre d'action : « Une odeur âcre te prend à la gorge… »

- **Le gaz.** De temps à autre, un nuage de gaz verdâtre (des particules) sort de l'Estomac et remonte sa branche : il passe de salle en salle par les portes, sur quelques salles, ralentit, s'étiole et disparaît. Il est inoffensif, mais il donne une **direction visuelle** : on voit d'où il vient.

Le générateur sait quelles salles mènent à l'Estomac (c'est sa branche) : le run les marque au moment de la génération, il n'y a rien à construire.

## 3. Les cadavres fouillables

Un panneau `[cadavre]` pose un cadavre à cet endroit. À chaque run, le cadavre tire sa **catégorie**, puis un **modèle** au hasard dans la catégorie. Le panneau peut forcer la catégorie (`[cadavre] marchand`), pour une salle construite exprès.

| Catégorie | Apparition | Modèles (reconnaissables de loin) | Butin |
|---|---|---|---|
| **Monstre** | 85 % | tas d'os et crâne · cage thoracique de bête · carapace de Rampant vidée | surtout USELESS et commun |
| **Aventurier** | 13 % | Mannequin couché, armure rongée · assis contre la paroi, tête basse · face contre terre, son arme à côté | surtout peu commun, rare, épique : de l'équipement |
| **Marchand** | 2 % | Mannequin avec un sac à dos · caisse éventrée et marchandises éparpillées · mule de bât à moitié digérée | rare, épique, légendaire ; mythique avec beaucoup de chance |

**Les modèles.** Les monstres sont des blocs et des blocs affichés (os, crânes, chitine). Les aventuriers et les marchands utilisent le **Mannequin**, l'entité de forme humaine de Minecraft 26.x : elle porte une armure et prend une pose (couché, assis…). Les armures sont tirées parmi quelques jeux usés (cuir, mailles…), pour la variété. Chaque catégorie a donc une silhouette à elle : un tas d'os ne ressemble jamais à un humain, et un marchand se voit à son sac ou à sa caisse.

**La fouille** est celle des coffres du donjon (`butin.md` §9 bis) : un tirage par joueur et par cadavre, une fenêtre à vider à son rythme, l'état « À fouiller / Déjà fouillé / Vide » dans l'indication, et pas de roulette. Le clic se fait sur une boîte de clic invisible posée sur le cadavre (une entité `INTERACTION`, comme les points faibles des boss), pour que les tas d'os et les Mannequins se fouillent de la même façon.

**Les tables** : `butin/tables/donjon/cadavre_monstre.json5`, `cadavre_aventurier.json5`, `cadavre_marchand.json5`, avec un palier = la taille du donjon (comme le Cœur). La camelote de la Caverne (os rongés, fragments de chitine, dents cariées, boucles rouillées) sert de remplissage.

**Quand ?** Les cadavres sont posés dès que la salle d'avant s'éveille, pour qu'ils soient déjà là quand on regarde dans l'Estomac depuis la corniche.

**Combien ?** De 2 à 4 cadavres par Estomac (`corpsesPerStomach`, `"2-4"`), tirés au hasard parmi les panneaux `[cadavre]` de la salle, donc pas toujours au même endroit. Les autres restent vides.

## 4. Les organes par taille

Un donjon plus grand est un organisme plus vieux, qui a développé plus d'organes. Chaque taille règle un pourcentage par organe : **150 %** veut dire 1 garanti, plus 50 % de chance d'un deuxième.

| Taille | Cuve | Estomac |
|---|---|---|
| PETIT | un seul organe : la Cuve à 75 %, sinon l'Estomac | |
| MOYEN | 100 % | 50 % |
| GRAND | 150 % (1 ou 2) | 100 % |
| GEANT | 200 % (2) | 150 % (1 ou 2) |

- *Vérifié hors jeu le 2026-10-27 sur 200 graines par taille (Caverne et donjon d'essai) : PETIT 72 % Cuve / 28 % Estomac ; MOYEN 1 Cuve, 52 % d'Estomac ; GRAND 1 ou 2 Cuves (45 % deux), 1 Estomac ; GEANT 2 Cuves, 1 ou 2 Estomacs. Un seul run Caverne GEANT sur 198 manque d'un organe (faute de place), et 2 GEANT sur 200 échouaient déjà avant.*
- Chaque taille (`liste/<id>.json5 → sizes`) gagne `cuve` et `estomac` (en %), et `organes` : `CHACUN` (chaque organe tiré à part) ou `UN_SEUL` (un seul organe : la Cuve à son pourcentage, sinon l'Estomac).
- **Ce qui est tiré est garanti.** Le générateur tire d'abord le nombre de Cuves et d'Estomacs du run, puis les pose comme il pose déjà la Cuve garantie : des branches strictes en plus, puis un autre essai avec une graine dérivée. Un run qui manque un organe n'est accepté qu'en dernier recours.
- **Plus d'un exemplaire par run.** La règle « un seul exemplaire de Cuve et d'Estomac » devient « autant que tiré ». La Gueule et le Cœur restent uniques.
- **Chaque Cuve est indépendante** : sa Poche, son bassin, ses Slimes. Deux Cuves = deux Poches à crever ou à laisser vivre.
- **En PETIT, un run sur quatre n'a pas d'Ichon.** Ce n'est pas grave : un PETIT donjon sera peu joué.
- **Où.** L'Anatomie place l'Estomac « au point le plus bas, avant le Cœur ». On ne l'impose pas : il reste en bout de branche, n'importe laquelle.

## 5. La Caverne

- **Une deuxième Cuve** dans `CaverneWorldGenerator`, pour que deux Cuves d'un même run ne soient pas identiques : en longueur, avec deux fosses.
- **L'Estomac est une fosse profonde où l'on entre en hauteur.** Les monstres y jettent les cadavres d'en haut : la porte s'ouvre sur une corniche, haut dans la paroi, et la salle plonge en dessous. Une rampe étroite descend le long des parois jusqu'au fond (c'est aussi le chemin du retour) ; en tomber, c'est finir dans l'acide. Au fond, les fosses d'acide (une ou plusieurs avec `[bassin] acide`), les cadavres entre les fosses et au pied de la paroi d'entrée, là où ils tombent (5 à 6 panneaux `[cadavre]`). Il garde ses Bulbes (sur les parois, le long de la rampe) et ses Claqueurs (sur la rampe).
- **Deux Estomacs** sur ce modèle : un rond et large, un étroit et plus profond.
- **Le donjon d'essai** : l'Estomac orange gagne une fosse d'acide et deux panneaux `[cadavre]`.

## 6. Réglages

Tout se règle, avec `/reloadconfig` (sauf la couleur de l'eau, au redémarrage comme pour l'Ichon).

| Fichier | Ajout |
|---|---|
| `alchimie/liquides.json5` | le liquide `acide` ; pour chaque liquide, `vials` (fioles autorisées, vide = toutes) et `crackChance` (% de fissure des autres) |
| `donjons/bassins.json5` | `level` `BAISSE` / `FIXE` ; le bassin `acide` (capacité, sans recharge, dégâts par seconde, ralentissement, éclaboussure) |
| `donjons/estomac.json5` | `smellRooms`, message et particules de l'odeur ; le gaz (fréquence, salles parcourues, vitesse) ; `corpsesPerStomach` (`"2-4"`) ; chance de chaque catégorie de cadavre ; jeux d'armure des Mannequins |
| `donjons/liste/<id>.json5 → sizes` | `cuve`, `estomac` (%), `organs` `CHACUN` / `UN_SEUL` |
| `butin/tables/donjon/` | `cadavre_monstre`, `cadavre_aventurier`, `cadavre_marchand` |

Les clés des réglages sont en anglais dans le code, avec leur description en français.

## 7. Plus tard (noté, pas codé)

- **La digestion qui avance** : un cadavre se dissout au fil du run, et son butin baisse si on tarde.
- **Les restes des joueurs** : un joueur mort dans le donjon laisse peut-être un jour son propre cadavre dans l'Estomac.
- **L'acide en alchimie** : dissoudre, graver, purifier. À voir avec le reste de l'alchimie.
- **L'odeur et l'expérience** : un joueur de haut rang la sent de plus loin (réputation, jalon 3).

## Ordre de construction

1. Les paliers d'organes par taille dans le générateur (plusieurs Cuves et Estomacs, tirage garanti), vérifiés hors jeu sur 200 graines par taille.
2. L'acide : le liquide, `niveau FIXE`, les bulles, la brûlure, les fioles de cristal et la fissure.
3. L'odeur et le gaz.
4. Les cadavres : le panneau, les modèles, la fouille, les trois tables.
5. La Caverne (deuxième Cuve, deux Estomacs profonds où l'on entre en hauteur) et le donjon d'essai.
6. CLAUDE.md, le catalogue des panneaux, `a-tester.md`.
