# Le butin par rareté — fiche de design

> Statut : **PROPOSITION** (2026-10-14), à valider avant de coder.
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
**Les tables de rareté** sont générées automatiquement à partir de la rareté que chaque objet porte déjà dans le code (`Rarity`). Une table « Cercle épique » contient tous les Cercles marqués `EPIC`, une table « objet rare » tous les objets du pool marqués `RARE`.

**Les raretés du jeu** :

| Rareté | Couleur | Dans les tirages aléatoires ? |
|---|---|---|
| `USELESS` | gris | Non |
| `COMMON` | blanc | Oui |
| `UNCOMMON` | vert | Oui |
| `RARE` | bleu | Oui |
| `EPIC` | violet | Oui |
| `LEGENDARY` | or | Oui |
| `MYTHIC` | rouge sombre | Non, réservé (boss, quêtes) |
| `UNIC` | noir | Non, réservé (boss, quêtes) |

**Un tirage se fait en deux temps** :
1. **On tire la rareté**. Exemple au premier palier : légendaire 0,05 %, épique 0,5 %, rare 5 %, peu commun 25 %, commun pour le reste (69,45 %).
2. **On tire un élément au hasard** dans la table de cette rareté.

**La chance monte avec le risque.** Les taux de `RARE` et au-dessus sont multipliés par un coefficient qui dépend du palier :

| Palier | Coefficient | Légendaire | Épique | Rare |
|---|---|---|---|---|
| Vague 3 | ×1 | 0,05 % | 0,5 % | 5 % |
| Vague 6 | ×1,5 | 0,075 % | 0,75 % | 7,5 % |
| Vague 9 | ×3 | 0,15 % | 1,5 % | 15 % |
| Plus loin | Valeurs suivantes de la liste | | | |

  Le coefficient vient d'une liste réglable, par exemple `[1, 1.5, 3, 5, 8]`. Après la fin de la liste, on garde la dernière valeur.
- **`UNCOMMON` n'est pas multiplié**, et `COMMON` prend ce qui reste. Sinon les communs disparaîtraient très vite : à ×3, multiplier aussi le peu commun donnerait 75 % de peu communs.
- **Si la somme des taux dépasse 100 %**, tout est ramené à l'échelle, et le commun tombe à 0.
- **Une table vide** (aucun Cercle légendaire n'existe pour l'instant) **descend d'un cran** : légendaire → épique → rare… On ne tombe jamais sur rien par accident.

## 4. Les pools : qui peut tomber où
Chaque source de butin a un **pool** qui dit quels objets peuvent en sortir :
- **Pool « Cercles »** : tous les Cercles.
- **Pool d'objets de l'arène** : par catégorie (matériaux, munitions, armes, armures…), avec une liste d'exclusions.
  - Exclus automatiquement : les objets `DEV`, les pièces (l'argent passe par la monnaie) et les objets de quête.
  - Exclusions à la main : `AdminSlayer`, par exemple.

Le pool permet de réutiliser le système. Un loup du bestiaire aurait un pool « crocs, peaux », un coffre de donjon un pool « armes et armures ».

## 5. Application à l'arène
- On garde le **calendrier** : seules les vagues de récompense (3, 6, 9…) remplissent le butin. Les tables par vague (`lootTable`) **disparaissent**, c'était la source de la confusion.
- À chaque palier, chaque joueur reçoit dans son butin :
  - la monnaie (§2) ;
  - avec une chance de **slot Cercle** (ex. 30 %), un Cercle tiré par rareté ;
  - avec une chance de **slot objet** (ex. 60 %), un objet tiré par rareté dans le pool de l'arène.
- Le **coefficient de chance** suit le numéro du palier.

## 6. Idées en plus (proposées, pas encore validées)
- **Annonce selon la rareté** : un Cercle ou objet épique ou mieux ajouté au butin déclenche un son et une couleur, selon la DA. Un légendaire est annoncé à tout le groupe.
- **Protection contre la malchance** (*pity*) : après N paliers sans rare ou mieux, le suivant en garantit un. *À parker tant qu'on n'a pas de vrais retours.*
- **Le même format pour toutes les sources** : un « profil de butin » (monnaie + slots + pool + coefficients) qu'on attache à une vague, un monstre, un coffre ou un boss.

## 7. Questions ouvertes
1. **Un Cercle à chaque palier, c'est trop.** Je propose une chance de slot (§5). Une autre option serait une table « rien » dans le tirage de rareté.
2. **Les Cercles actuels** sont 3 `UNCOMMON`, 5 `RARE` et 1 `EPIC`. Aucun n'est `COMMON` ni `LEGENDARY`. Avec la descente d'un cran, un « commun » tiré donnerait… rien en dessous. Il faut soit remonter (commun → peu commun), soit répartir les raretés des Cercles autrement.
3. Le coefficient de chance doit-il suivre le **palier** (3, 6, 9 → ×1, ×1,5, ×3) ou le **numéro de vague** ?
4. Tes taux sont-ils bien en **pourcentages** (légendaire 0,05 % = 1 chance sur 2 000) ?
