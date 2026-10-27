# Les fioles et l'Ichon de la Cuve — fiche de design

> **Statut : VALIDÉ, codé** (2026-10-27, à tester en jeu), idée de HolyPite. Jalon 2 (le donjon), avec une porte ouverte sur l'alchimie (plus tard).
> Lore : `Anatomie_Donjon.md` §3 (la Cuve), `Gestation_des_Monstres.md`, `Economie_Donjon.md` (le mucus polyvalent).

## Intention

La Cuve a déjà sa mécanique : crever la Poche d'Ichon arrête les Slimes (`donjon.md` §3). Il lui manque **ce qu'on vient y chercher**. Dans le lore, l'Ichon est le « pétrole » du Vaste : une substance qui sert à presque tout (gélifiant, béton organique, carburant). Dans le jeu, il servira surtout à l'**alchimie et la magie** (à développer plus tard).

Ce que ça apporte au run :
- une **action de récolte** : on remplit ses fioles dans le bassin, fiole en main ;
- un **choix** autour de la Poche : la crever tout de suite pour être tranquille, ou la laisser vivre pour que le bassin se remplisse, sous la pression des Slimes ;
- une raison de **préparer son run** : on amène ses fioles, ou on en trouve dans les coffres.

## 1. Les fioles : un récipient, un contenu

Une fiole est un **récipient** avec une capacité en **doses**. Son **contenu est une donnée générique** (quel liquide, combien de doses). Ce n'est pas un objet différent par fiole pleine. Le même système servira aux potions plus tard : une fiole « contient » de l'Ichon aujourd'hui, du « Sang de vie » demain.

| Fiole | Id | Rareté | Capacité |
|---|---|---|---|
| Petite fiole | `petite_fiole` | Commun | 1 dose |
| Grande fiole | `grande_fiole` | Peu commun | 2 doses |
| Fiole d'alchimiste | `fiole_alchimiste` | Rare | 4 doses |
| Petite fiole de cristal | `petite_fiole_cristal` | Épique | 6 doses |
| Grande fiole de cristal | `grande_fiole_cristal` | Légendaire | 10 doses |

Les capacités sont réglables, comme le reste.

- **Vide**, c'est une bouteille en verre, et les fioles vides s'empilent. **Pleine**, c'est une fiole de potion qui ne s'empile pas.
- **La couleur du liquide suit le contenu.** Une potion Minecraft accepte une couleur personnalisée : l'Ichon est vert-jaune bilieux, la vie rouge bordeaux, l'eau bleu clair, etc. Chaque **liquide** est déclaré une fois, avec son nom, sa couleur et une ligne de lore. On ne peut pas la boire : le composant « consommable » est retiré.
- **Le nom et le lore.** Le nom devient « Petite fiole d'Ichon ». Le lore affiche `Ichon · 3/4 doses`, avec une jauge de doses dans la couleur du liquide.
- **Remplir.** Un clic remplit tout ce que la fiole peut prendre, dans la limite de ce qui reste au bassin. Une fiole entamée se complète. On ne mélange jamais deux liquides : une fiole d'eau refuse l'Ichon.
- **Vider.** Rien pour l'instant. Plus tard, on verse dans un alambic ou on boit une potion.
- **Les cristaux.** Les fioles de cristal sont faites d'**Éther cristallisé** : ce sera le lien avec les cristaux d'Éther de la tâche 7 (les fabriquer à partir de cristaux, plus tard).
- **Où les trouver ?** Dans les coffres du donjon, via une nouvelle catégorie d'objets `CONTENANT` ajoutée au tirage `caverne_salle`, et plus tard chez un marchand. Le joueur peut aussi les amener de l'extérieur.

**À faire côté code.** La sauvegarde de l'inventaire (`ItemData`) ne garde aujourd'hui que l'id et la quantité. Elle gagne un champ **contenu** (liquide + doses), lu et réécrit sur l'objet au chargement, sinon une fiole pleine redeviendrait vide à la reconnexion.

## 2. Le bassin d'Ichon

- **Où il est.** Par défaut, toute l'eau de la salle `CUVE`. Un panneau **`[bassin] ichon`** le délimite quand la Cuve est grande et n'a qu'un bassin à un endroit : c'est le liquide **relié** à ce panneau (proche, jusqu'à un rayon réglable). Un panneau = un bassin : plusieurs panneaux, plusieurs bassins, chacun son stock.
- **Son liquide** est de l'eau (le client sait l'afficher et on peut la viser). Il est **teinté** par un biome par liquide (`holyngots:bassin_<liquide>`, eau de la couleur du liquide), posé sur toute la salle dans le run. Le reste du donjon garde ses couleurs. Les biomes sont envoyés au client à la connexion : une nouvelle couleur ou un nouveau liquide demandent un redémarrage du serveur.
- **Récolter.** Un clic droit, une fiole en main, en visant le liquide à moins de 4 blocs : un rayon part des yeux (le client n'envoie pas de clic sur un liquide). Ça fait un glouglou, des particules de slime, et la jauge du lore monte. Un indice « Récolter l'Ichon — Clic droit » s'affiche quand on vise le bassin avec une fiole. Sans fiole en main, l'indice dit « Il te faut une fiole ».
- **Le stock est partagé par le groupe.** Le bassin a un nombre de doses commun à tous les joueurs du run. On se le partage, ou on se le dispute. Il est fixé à l'activation de la salle :
  - `capacité × facteur de groupe`, avec les facteurs **1 joueur 100 %, 2 joueurs 150 %, 3 joueurs 200 %, 4 joueurs 250 %** (`groupe.json5 → difficulty.basinCapacity`, comme `mobCount`) ;
  - un bassin **nourri par une source** démarre à `startFillPercent` de sa capacité (60 %), pour laisser de la place à la Poche ; un bassin **sans source** est un stock fixe, plein au départ.
- **On le voit baisser**, en `steps` paliers (3). Chaque fois que le stock passe sous un palier (2/3, 1/3), une part du liquide disparaît, avec un bruit de succion : la couche du dessus d'abord, puis du bord vers le centre (un bassin plat se rétrécit, un bassin profond baisse). À 0, le fond devient une **croûte** (`crust`, de la boue), et l'indice dit « à sec ». Remonter au-dessus d'un palier rend le liquide.

## 3. La Poche nourrit le bassin

La Poche d'Ichon est déjà la source des Slimes. Elle devient aussi celle du bassin.
- **Tant qu'elle vit**, elle remplit le bassin : +1 dose toutes les `rechargeSecondes` (20 s), jusqu'à la capacité. Mais les Slimes continuent de naître.
- **Chaque dose récoltée** pendant qu'elle vit a `chanceSlime` % de chances de faire surgir un Slime d'Ichon du liquide, à côté du récolteur. On l'a dérangée.
- **Crevée**, elle verse un **dernier jet** de `jetFinal` doses dans le bassin, avec une grosse gerbe de mucus (sans dépasser la capacité). La recharge et les Slimes s'arrêtent.

Un panneau `[bassin]` peut citer sa source (`[bassin] ichon source cuve1`). Sans le mot `source`, il suit la Poche de la salle s'il y en a une. Un bassin sans Poche ne se recharge jamais : c'est un stock fixe.

Les trois façons de jouer : crever tout de suite (la salle est sûre, mais le stock se limite à l'initial + le jet), farmer (en tenant les Slimes), ou crever en dernier (le jet final récompense ceux qui ont tenu).

## 4. La Poche affichée

Elle remplace le magma cube : un **bloc affiché qui pulse** dans la fosse (`Pulse` du moteur de boss), de la chair et du slime, avec une **`HitBox`** invisible qu'on frappe. Ses points de vie passent par une entité invisible qui porte la barre de vie, comme les Nœuds de l'Ostiaire (`FleshNode`). Elle pulse plus vite à mesure qu'elle perd ses PV. À sa mort, le cube enfle puis éclate en mucus. Le reste (message, arrêt des Slimes) ne change pas.

Chaque type de `[source]` choisit son rendu dans `donjons/sources.json5` : `look` `AFFICHEE` (le bloc `block`, de `displaySize` blocs) ou `ENTITE` (l'ancienne entité). La Poche d'Ichon est `AFFICHEE`. La même pièce servira aux **Chrysalides** plus tard.

## 5. Réglages

- **`config/alchimie/`** : `liquides.json5` (par id : `name`, `suffix` ajouté au nom de la fiole, `color`, `lore`) et `fioles.json5` (contenance en doses par id d'objet). L'alchimie viendra s'y ranger. Trois liquides de départ : `ichon`, `eau`, `vie`.
- **`config/donjons/bassins.json5`**, une entrée par liquide de bassin (`ichon`) : `capacity` (doses pour 1 joueur), `startFillPercent`, `rechargeSeconds`, `disturbChance` (%) et `disturbMob`, `burstDoses`, `steps`, `crust`, `radius` (jusqu'où un panneau prend le liquide relié).
- **`config/donjons/general.json5 → cuveLiquid`** : le liquide de l'eau d'une Cuve sans panneau `[bassin]` (`ichon`).
- **`config/donjons/sources.json5`** : `look` `AFFICHEE` / `ENTITE`, `block` et `displaySize` pour l'affichée.
- **`groupe.json5 → difficulty.basinCapacity`** : `[1.0, 1.5, 2.0, 2.5]`.

## 6. Plus tard (noté, pas codé)

- L'**alchimie** : verser une fiole dans un alambic, mélanger (Ichon + huile de Sac-Vorbace = carburant stable, Ichon + potion = bulle gélifiée, Ichon + sels = béton organique), boire des potions. Le contenu générique est fait pour ça.
- La **vente** de l'Ichon aux marchands ambulants et à la Guilde : une dose a un prix, une fiole de cristal pleine vaut cher.
- D'autres bassins : eau pure d'une source souterraine, sang de l'Estomac, etc. (`[bassin] <liquide>`).
- Le **Gouffre engorgé** (biome de donjon inondé d'Ichon, `donjon.md` §6) : des bassins partout.

## Ordre de construction

1. Le contenu générique : les liquides, les 5 fioles, la couleur, le lore, la sauvegarde dans `ItemData`, `config/alchimie/`.
2. Le bassin : le panneau `[bassin]`, le liquide relié, le biome teinté, la récolte au rayon, le stock partagé avec le facteur de groupe, les couches qui baissent, la croûte.
3. La Poche qui nourrit : la recharge, la chance de Slime, le jet final.
4. La Poche affichée (`Pulse` + `HitBox` + corps à PV).
5. Les fioles dans les coffres (`CONTENANT` dans `caverne_salle`), le bassin dans la Cuve de la Caverne (générateur) et du donjon test, la doc (`panneaux-donjon.md`, `CLAUDE.md`), et les lignes dans `a-tester.md`.
