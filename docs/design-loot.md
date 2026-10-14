# Le butin par rareté — fiche de design

> Statut : **VALIDÉ** le 2026-10-14, implémenté (`mmo/loot/`, valeurs dans `config/butin.json5`).
> Première utilisation : le butin de l'arène (`design-arene.md` §4 bis). Le concept est pensé pour être **réutilisé** ailleurs : monstres, coffres, quêtes, boss.

## Intention
On veut un butin **lisible et réglable**. La plupart du temps des choses communes, parfois un frisson (un objet épique), très rarement un moment mémorable (un légendaire). Et plus on prend de risques, plus les chances montent.

On veut aussi **ne rien maintenir à la main** : quand on crée un nouvel objet ou un nouveau Cercle avec sa rareté, il entre tout seul dans le bon tirage.

## 1. Les trois parts d'un butin
Un tirage de butin peut donner trois choses, chacune avec sa propre règle :

| Part | Comment on la tire |
|---|---|
| **Monnaie** | Une formule, plus une marge d'incertitude |
| **Cercle** | Tirage par rareté (§3) dans le pool des Cercles |
| **Objet** | Tirage par rareté (§3) dans un pool d'objets |

## 2. La monnaie : une formule avec incertitude
`montant = base × croissance^palier × aléa(1 − marge, 1 + marge)`
- **base** : montant du premier palier (ex. 30 PA) ;
- **croissance** : multiplicateur par palier (ex. ×1,4) ;
- **palier** : 0 pour le premier palier de récompense, 1 pour le suivant… (vagues 3, 6, 9 → paliers 0, 1, 2) ;
- **marge** : l'incertitude (ex. 0,25 = de −25 % à +25 %).

Avec ces exemples :

| Palier | Fourchette |
|---|---|
| Vague 3 | 22–37 PA |
| Vague 6 | 32–53 PA |
| Vague 9 | 44–74 PA |
| Vague 15 | 86–144 PA (jusqu’à 1 PO 44 PA) |

## 3. Le tirage par rareté (Cercles et objets)
**Les tables de rareté** sont générées automatiquement à partir de la rareté que chaque objet porte déjà dans le code (`Rarity`). Une table « Cercle épique » contient tous les Cercles marqués `EPIC`.

**L'échelle des raretés**, du bas vers le haut :

| Rareté | Couleur | Rôle |
|---|---|---|
| `USELESS` | gris | Hors tirage : des déchets qui ne servent qu'à être revendus |
| `COMMON` | blanc | Le plancher du tirage |
| `UNCOMMON` | vert | Dans le tirage |
| `RARE` | bleu | Dans le tirage |
| `EPIC` | violet | Dans le tirage |
| `LEGENDARY` | or | Dans le tirage |
| `MYTHIC` | rouge sombre | Le sommet du tirage |
| `UNIC` | noir | Hors tirage : objets de quête ultra-rares et événements spéciaux |

**Un tirage se fait en deux temps** :
1. **La rareté, tirée en cascade du haut vers le bas.** On tente d'abord mythique. Si ça ne passe pas, légendaire, puis épique, rare, peu commun. Si rien ne passe, c'est **commun, à 100 %**. Taux de départ :

| Mythique | Légendaire | Épique | Rare | Peu commun |
|---|---|---|---|---|
| 0,005 % | 0,05 % | 0,5 % | 5 % | 25 % |

2. **Un élément au hasard** dans la table de cette rareté.

**La chance monte avec le risque.** Tous les taux sont multipliés par la chance du palier : `luckByTier` = ×1, ×1,5, ×3, ×5, ×8, puis la dernière valeur se répète.
- Quand le peu commun dépasse 100 % (dès ×4), il réussit toujours : il devient **naturellement le plancher**, et le commun disparaît.
- Plus loin, c'est le rare qui devient le plancher, et ainsi de suite.

**Une table vide descend d'un cran** (légendaire → épique → …), puis remonte s'il n'y a rien en dessous. On ne tombe jamais sur rien par accident. En attendant de vrais objets, des **objets d'essai** comblent les raretés vides :
- un Cercle commun, un légendaire et un mythique ;
- un éclat mythique.

## 4. Les pools : qui peut tomber où
Chaque source de butin a un **pool** qui dit quels objets peuvent en sortir :
- **Pool « Cercles »** : tous les Cercles.
- **Pool d'objets de l'arène** : par catégorie (matériaux, munitions, armes, armures…), avec une liste d'exclusions.
  - Exclus automatiquement : les catégories absentes de la liste (`DEV`, `MISC`, `CURRENCY`, `QUEST`…), et les raretés `USELESS` et `UNIC`.
  - Exclusions à la main : `AdminSlayer`, par exemple.

Le pool permet de réutiliser le système. Un loup du bestiaire aurait un pool « crocs, peaux », un coffre de donjon un pool « armes et armures ».

## 5. Application à l'arène
- On garde le **calendrier** : seules les vagues de récompense (3, 6, 9…) remplissent le butin. Les tables par vague (`lootTable`) **disparaissent**, c'était la source de la confusion.
- À chaque palier, chaque joueur reçoit dans son butin :
  - la monnaie (§2) ;
  - **30 %** de chance d'avoir un Cercle, tiré par rareté ;
  - **60 %** de chance d'avoir un objet, tiré par rareté dans le pool de l'arène.
- La chance suit le **numéro du palier** : vague 3 = palier 1, vague 6 = palier 2…
- Toutes les valeurs sont dans `config/butin.json5`, profil `arene`, et se rechargent avec `/reloadconfig`.

## 6. Idées en plus (proposées, pas encore validées)
- **Annonce selon la rareté** : un Cercle ou objet épique ou mieux ajouté au butin déclenche un son et une couleur, selon la DA. Un légendaire est annoncé à tout le groupe.
- **Protection contre la malchance** (*pity*) : après N paliers sans rare ou mieux, le suivant en garantit un. *À parker tant qu'on n'a pas de vrais retours.*
- **Le même format pour toutes les sources** : un « profil de butin » (monnaie + slots + pool + coefficients) qu'on attache à une vague, un monstre, un coffre ou un boss.

## 7. Décisions (2026-10-14)
1. Une **chance de slot** pour les Cercles et pour les objets, plutôt qu'un Cercle garanti à chaque palier.
2. Les raretés vides sont comblées par des **objets d'essai**, à remplacer par de vrais Cercles et objets.
3. La chance suit le **palier**.
4. Les taux sont des **pourcentages**.
5. Le tirage est **en cascade du haut vers le bas**, et le multiplicateur s'applique à **toutes** les raretés : le plancher monte tout seul.
