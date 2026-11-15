# Les cristaux d'Éther

> **Statut : PROPOSITION** (2026-11-13), idée de HolyPite (3 tailles × 4 puretés). Jalon 2 (le butin du donjon, `donjon.md` §7 tâche 7).

## 1. L'idée

L'Éther est le mana du monde : il cristallise dans les profondeurs des Donjons Vivants, et il est d'autant plus pur qu'on s'approche du Cœur (`vision-et-roadmap.md` §2). Ce n'est **pas une monnaie** : c'est une ressource à part, le catalyseur de la fusion des Cercles (jalon 3) et la matière des fioles de cristal (`fioles-et-ichon.md`).

Un cristal a **une taille** et **une pureté**. Chaque cran de taille ou de pureté ajoute **+1 rareté** :

| | Impur (+0) | Souillé (+1) | Trouble (+2) | Cristallin (+3) |
|---|---|---|---|---|
| **Petit** (+0) | commun | peu commun | rare | épique |
| **Moyen** (+1) | peu commun | rare | épique | légendaire |
| **Gros** (+2) | rare | épique | légendaire | **mythique** |

12 cristaux, du *Petit cristal d'Éther impur* (commun) au *Gros cristal d'Éther cristallin* (mythique). Chaque rareté a 1 à 3 cristaux : le jeu tire d'abord une rareté (comme tout le butin), puis un cristal de cette rareté au hasard.

**Noms (provisoires).** L'ordre doit se lire d'un coup d'œil. « Souillé » sonne plus sale qu'« Impur », alors qu'il est au-dessus. Propositions, du moins pur au plus pur :
- **Terne → Voilé → Limpide → Cristallin** (on voit à travers de mieux en mieux) ;
- ou **Brut → Trouble → Clair → Pur**.

Les tailles peuvent rester Petit / Moyen / Gros, ou devenir **Éclat / Cristal / Amas d'Éther**.

## 2. À quoi ils ressemblent

- **La taille se voit à l'icône** : les bourgeons d'améthyste de Minecraft, sans texture à créer (composant `ITEM_MODEL`) : petit = `small_amethyst_bud`, moyen = `medium_amethyst_bud`, gros = `large_amethyst_bud`.
- **La pureté se voit à la couleur du nom** (sa rareté) et à une ligne de lore avec une jauge `◆◆◇◇`. Le cristallin brille (reflet d'enchantement).
- Ils s'empilent par 64, une pile par sorte.
- Catégorie d'objet nouvelle `ETHER` : la Digestion des sacs ne les mange jamais, et une table de butin peut les tirer à part.

## 3. Où on les trouve

La règle : **plus on s'enfonce, plus c'est pur**.

| Source | Ce qu'on y trouve |
|---|---|
| Coffres des salles | 25 % d'un tirage `ETHER`, 1–2 cristaux |
| Cadavres (Estomac) | aventurier 20 %, marchand 40 % |
| Coffre du Cœur | **un tirage garanti**, 2–4 cristaux, chance augmentée |
| L'Ostiaire | rien de plus : c'est le coffre du Cœur qui récompense |

**La profondeur.** Aujourd'hui, le palier d'un coffre dépend seulement de la taille du donjon. On ajoute la **profondeur de la salle** : le nombre de salles qui la séparent de la Gueule. Chaque salle de profondeur ajoute de la chance (`chancePerDepth`, réglable) **aux tirages d'Éther seulement**. On ne l'applique pas à l'équipement, pour ne pas toucher à son équilibre. Un coffre à côté de la Gueule donne surtout des cristaux ternes, une cache au fond d'une branche en donne de bien meilleurs.

**Plus tard (pas au jalon 2) :** des **veines d'Éther** dans les salles de style CRISTAL. Ce serait un nouveau panneau `[veine]`, récolté avec un clic droit comme un bassin, avec la chance de réveiller quelque chose.

## 4. À quoi ils servent

Au jalon 2, **à rien encore**, sauf à les garder et à les vendre. Il faut pourtant qu'ils aient de la valeur dès le premier run, sinon on les jette.

- **Revente** à un PNJ (le Prêtre ou la Forge), à un prix par rareté : de quoi transformer un bon run en argent.
- **Jalon 3** : la fusion de 3 Cercles demande un cristal, et la pureté du cristal fixe ce que la fusion peut donner. C'est la raison d'être de l'Éther.
- **Plus tard** : fabriquer des fioles de cristal (un cristal moyen trouble → une petite fiole de cristal, par exemple).

## 5. Questions ouvertes

1. **Les noms** : les tiens (Impur / Souillé / Trouble / Cristallin) ou un des jeux proposés au §1 ?
2. **Combiner** : est-ce qu'on peut faire 3 petits → 1 moyen de même pureté (au Prêtre, contre un peu d'argent), pour que les petits servent à quelque chose ? Ou est-ce qu'on garde ça pour le jalon 3 ?
3. **Revente au jalon 2** : d'accord pour la revente en attendant la fusion, et chez qui ?
4. **Profondeur** : est-ce que la chance en plus selon la profondeur te va, ou est-ce que la pureté doit être fixée par la salle (Gueule = terne, Cœur = cristallin) ?

## 6. Ce qu'il faudra coder

- 12 `GameItem`s générés comme le catalogue d'équipement (`EtherCrystal`, `EtherSize` × `EtherPurity`), catégorie `ETHER`.
- Une ligne `excludedCategories` de plus pour la Digestion.
- `DungeonChests` : la profondeur de la salle (`RunRoom`), passée en chance aux tirages `ETHER`. Réglages dans `butin/` et la nouvelle profondeur dans `donjons/`.
- Les tables `caverne_salle`, `caverne_coeur` et `cadavre_*` gagnent un tirage `ETHER`.
- Le prix de revente, si validé.
