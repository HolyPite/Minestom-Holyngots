# Le butin par rareté — fiche de design

> Statut : **VALIDÉ** le 2026-10-14, implémenté (`mmo/loot/`, valeurs dans `config/butin/`).
> Révision du 2026-10-16 : tables rangées par catégorie et faites de tirages, commande `/butin`, roulette (§1, §4, §8, §9, §10).
> Première utilisation : le butin de l'arène (`design/arene.md` §4 bis). Le concept est pensé pour être **réutilisé** ailleurs : monstres, coffres, quêtes, boss.

## Intention
On veut un butin **lisible et réglable**. La plupart du temps des choses communes, parfois un frisson (un objet épique), très rarement un moment mémorable (un légendaire). Et plus on prend de risques, plus les chances montent.

On veut aussi **ne rien maintenir à la main** : quand on crée un nouvel objet ou un nouveau Cercle avec sa rareté, il entre tout seul dans le bon tirage.

## 1. Catégories, tables et tirages
Le butin est rangé sur trois niveaux, dans `config/butin/tables/` :
- **la catégorie** dit qui se sert du butin (`arene`, plus tard `coffre`, `boss`…). C'est un simple rangement ;
- **la table** est la recette d'une récompense (`arene > vague`) ;
- **le tirage** est une ligne de la recette : « X % de chance d'avoir N choses de tel type ».

| Champ d'un tirage | Rôle |
|---|---|
| `type` | `ARGENT`, `CERCLE` ou `OBJET` (une énumération, donc extensible) |
| `chance` | En %, la chance que ce tirage donne quelque chose (100 = garanti) |
| `count` | Combien de fois on lance ce tirage (ex. 3 objets) |
| `money` | Pour `ARGENT` : la formule du §2 |
| `itemCategories` | Pour `OBJET` : le pool par catégorie d'objet (`MATERIAL`, `WEAPON`…) |
| `items` | Facultatif : une liste précise d'ids, qui remplace le pool automatique. Avec un seul id, c'est un drop fixe |
| `excluded` | Les ids retirés du pool |

**Une table** porte aussi les **chances de rareté** et la **croissance de la chance par palier** (`luckGrowthPerTier`). Elles valent pour tous ses tirages de Cercle et d'objet.

**Les quantités** (2026-10-23) : un tirage d'objet peut donner plusieurs exemplaires de ce qui sort. Sans ça, une munition ou un loot de monstre sortait à l'unité, ce qui ne valait rien.
- La quantité dépend de **ce qui sort**, pas du tirage : un même tirage peut sortir une épée ou des flèches.
- La règle se met dans la table, `quantities` :
  - une clé **en MAJUSCULES** est une **catégorie** d'objet (`AMMO`, `MATERIAL`…) et fixe la règle générale ;
  - une clé **en minuscules** est l'**id d'un objet**, et l'emporte sur sa catégorie quand on veut être plus précis ;
  - la valeur est `"min-max"`, ou un nombre seul pour une quantité fixe ;
  - ce qui n'est pas listé sort à 1 (armes, armures, Cercles).
- La quantité grandit avec le palier : `quantityGrowthPerTier` (1,2 = +20 % par palier, cumulé ; 1 = pas de croissance).
- Par défaut, `AMMO` sort par 8 à 16 et `MATERIAL` par 1 à 3, avec une croissance de 1,2. Par exemple :
```
"quantities": { "AMMO": "8-16", "MATERIAL": "1-3", "wolf_pelt": "1" },
"quantityGrowthPerTier": 1.2
```

**Le système ne répond qu'à une question : « qu'est-ce qu'on gagne ? »** Celui qui l'appelle décide du reste : quand on tire, quel palier, et où va le butin. L'arène le met dans le butin à encaisser, un coffre le mettra dans son inventaire.

Exemples, pour plus tard :
```
"coffre": { "foret": { "draws": [
  { "type": "ARGENT", "chance": 80, "money": { "baseCopper": 500, "margin": 0.5 } },
  { "type": "OBJET",  "chance": 100, "count": 2, "itemCategories": ["MATERIAL"] },
  { "type": "OBJET",  "chance": 5,   "items": ["carte_au_tresor"] } ] } },
"boss": { "gardien_englouti": { "draws": [
  { "type": "CERCLE", "chance": 100 },
  { "type": "OBJET",  "chance": 100, "items": ["sunken_guardian_ember"] },
  { "type": "OBJET",  "chance": 40,  "count": 2, "itemCategories": ["WEAPON", "ARMOR"] } ] } }
```

## 2. La monnaie : une formule avec incertitude
`montant = base × croissance^palier × aléa(1 − marge, 1 + marge)`
- **base** : montant du premier palier (ex. 30 PA) ;
- **croissance** : multiplicateur par palier (ex. ×1,4) ;
- **palier** : 1 pour la première récompense, 2 pour la suivante… (vagues 3, 6, 9 → paliers 1, 2, 3). La formule compte à partir de 0, donc le palier 1 donne la base ;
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

**La chance monte avec le risque.** Tous les taux sont multipliés par la chance du palier : `luckGrowthPerTier^(palier − 1)`. Avec 1,6, ça donne ×1, ×1,6, ×2,6, ×4,1, ×6,6, ×10,5, ×16,8…
- *Révision du 2026-10-23* : une liste fixe (`luckByTier` = ×1, ×1,5, ×3, ×5, ×8) plafonnait à ×8 dès le palier 5. Les longues parties n'avaient alors plus rien à gagner en rareté. La croissance continue sans limite, comme l'argent et les quantités.
- Quand le peu commun dépasse 100 % (dès ×4, soit le palier 4 avec 1,6), il réussit toujours : il devient **naturellement le plancher**, et le commun disparaît.
- Plus loin, c'est le rare qui devient le plancher, et ainsi de suite.

**Une table vide descend d'un cran** (légendaire → épique → …), puis remonte s'il n'y a rien en dessous. On ne tombe jamais sur rien par accident. En attendant de vrais objets, des **objets d'essai** comblent les raretés vides :
- un Cercle commun, un légendaire et un mythique ;
- un éclat mythique.

## 4. Les pools : qui peut tomber où
Chaque tirage a un **pool** qui dit quels objets peuvent en sortir :
- **`CERCLE`** : tous les Cercles.
- **`OBJET`** : tous les objets des catégories `itemCategories`.
- **Une liste `items`** remplace le pool automatique. Elle peut contenir n'importe quelle rareté, même `USELESS` ou `UNIC` : c'est un choix explicite.
- **Exclus automatiquement** des pools automatiques : les raretés `USELESS` et `UNIC`, et les Cercles du pool d'objets.
- **Exclusions à la main** : `excluded`, par exemple `admin_slayer`.

## 5. Application à l'arène
- On garde le **calendrier** : seules les vagues de récompense (3, 6, 9…) remplissent le butin.
- La table est `arene > vague`. Elle est choisie par `arene/butin.json5 → table`, ce qui permettra plus tard une table de boss sans toucher au code.
- La table par défaut a trois tirages :
  - l'**argent** (§2), garanti ;
  - **30 %** de chance d'avoir un **Cercle** ;
  - **60 %** de chance d'avoir un **objet** (matériaux, munitions, armes, armures, hors `admin_slayer`).
- La chance suit le **numéro du palier** : vague 3 = palier 1, vague 6 = palier 2…

## 6. Idées en plus (proposées, pas encore validées)
- **Annonce selon la rareté** : un Cercle ou objet épique ou mieux ajouté au butin déclenche un son et une couleur, selon la DA. Un légendaire est annoncé à tout le groupe.
- **Protection contre la malchance** (*pity*) : après N paliers sans rare ou mieux, le suivant en garantit un. *À parker tant qu'on n'a pas de vrais retours.*
- **Les monstres** ont encore leurs propres tables de butin, écrites en Java (`MobLootTable`, avec la part de dégâts de chaque joueur). Plus tard, elles pourront appeler une table de `butin/`, ou y migrer.

## 7. Décisions (2026-10-14)
1. Une **chance de slot** pour les Cercles et pour les objets, plutôt qu'un Cercle garanti à chaque palier.
2. Les raretés vides sont comblées par des **objets d'essai**, à remplacer par de vrais Cercles et objets.
3. La chance suit le **palier**.
4. Les taux sont des **pourcentages**.
5. Le tirage est **en cascade du haut vers le bas**, et le multiplicateur s'applique à **toutes** les raretés : le plancher monte tout seul.
6. (2026-10-16) Le butin est rangé en **catégories → tables → tirages**. N'importe quelle source peut avoir sa table sans code de tirage spécifique.
7. (2026-10-16) **Commande de test générique** `/butin` et **roulette en coffre**. La roue en 3D est au Parking (`plan/vision-et-roadmap.md` §7).

## 8. Tester sans jouer : `/butin` (admin)
- **`/butin liste`** : les catégories et leurs tables.
- **`/butin simuler <catégorie> <table> [palier] [tirages]`** : par défaut 1 000 tirages, sans animation. Pour chaque tirage de la table, elle affiche le taux obtenu, la quantité moyenne, la répartition des raretés réellement sorties, et l'argent (moyenne, minimum, maximum), plus la part de récompenses vides. C'est l'outil pour régler les taux, avec `/reloadconfig` entre deux essais.
- **`/butin tirer <catégorie> <table> [palier]`** : un vrai tirage, joué avec la roulette, puis donné au joueur (argent dans le porte-monnaie, objets dans l'inventaire ; le surplus est mis de côté).

## 9. La roulette (le coffre)
- **Le résultat est tiré avant l'animation.** La roulette ne fait que le mettre en scène : elle ne peut pas fausser les chances.
- **Dans un coffre de 3 rangées.** La rangée du milieu défile, vite puis de plus en plus lentement, et s'arrête sur la case centrale, entre deux entonnoirs. Les rangées du haut et du bas montrent la couleur de rareté de chaque colonne. Un « tic » de plus en plus aigu accompagne chaque case.
- **Les objets qui défilent sont tirés avec les vraies chances de la table.** On voit surtout du commun, et parfois un légendaire qui passe à côté.
- **Le déroulé** suit les tirages de la table, **annoncés un par un** (retour de test du 2026-10-23 : les phases ne se distinguaient pas) :
  - le titre du coffre affiche la phase, par exemple « · 2/3 Cercle » ;
  - une case d'annonce présente ce qui va être tiré, avec sa chance (« Tirage 2/3 : cercle — 30 % de chance ») ;
  - puis vient le tirage : un compteur pour l'argent, « Pas de Cercle cette fois » s'il rate, sinon la roulette. Chaque case montre sa quantité, comme un vrai paquet ;
  - à la fin, une case **Résultat** montre tout ce qui a été gagné, côte à côte, avant que le coffre se ferme.
- **Chaque vitre porte le nom de sa rareté** : la survoler explique la couleur.
- **À l'arrêt**, le reste du coffre s'éteint et le résultat reste seul au centre, encadré par la couleur de sa rareté. *Avant, tout le coffre prenait cette couleur, et un résultat commun le rendait entièrement blanc, comme si les couleurs avaient disparu.* Le son grandit avec la rareté (simple tintement en commun, totem en légendaire, grondement en mythique).
- **Échap passe l'animation**, et la récompense est gardée. Une déconnexion ou le début de la vague suivante l'arrêtent aussi.
- **Dans l'arène**, la roulette s'ouvre pendant la pause des vagues de récompense. Sur une vague d'encaissement, le choix « Encaisser ou continuer » n'arrive qu'après la roulette.
- Réglages dans `butin/roulette.json5` :
  - `mode` : `COFFRE` ou `AUCUNE` (résultat direct) ;
  - `spinSteps` : le nombre de cases qui défilent ;
  - `slowestStepTicks` : le délai entre les deux dernières cases ;
  - `holdTicks` : le temps d'affichage de chaque résultat.
  - Avec les réglages par défaut, une récompense dure environ 6 s.

## 9 bis. Le coffre fouillé (donjons) — *validé le 2026-10-26*

En donjon, on ne maîtrise pas le rythme : une roulette par coffre se fait interrompre par les monstres, et elle lasse vite. **Les coffres de donjon s'ouvrent donc comme un vrai coffre** ; la roulette reste pour l'arène et pour le butin du Cœur (après la victoire, au calme).

- **À la première ouverture**, le tirage de la table est fait (rien ne change aux tables) et posé **au hasard** dans les 27 cases, **éparpillé en petites piles** (chaque pile coupée en 1 à 3, tant que le butin tient dans 18 cases), **mêlé à du remplissage** : des objets USELESS (déchets du lore, à revendre quelques sous aux marchands ambulants), quelques munitions, des objets de monstres. On ne voit pas tout de suite ce qui vaut quelque chose : c'est la couleur du nom qui le dit.
- **Le frisson sans roulette** : à l'ouverture, un son et des particules de la couleur de **la meilleure rareté trouvée** (rien de spécial pour du commun, un carillon pour du rare, le totem pour du légendaire…). Seul le joueur qui ouvre les voit et les entend : chacun a son propre tirage.
- **L'argent** sort en vraies pièces (cuivre, argent, or, vermeil) ; une pièce sortie du coffre est **encaissée aussitôt**.
- **Trois états, par joueur** : « Fouiller » (jamais ouvert), « Déjà fouillé » (il reste des objets, on peut revenir), « Vide » (tout est pris). Pour celui qui l'a ouvert, **le couvercle reste ouvert**.
- Ce qui reste dans un coffre est perdu à la fermeture du run. Inventaire plein = les objets restent dans le coffre.
- **Réglage** : chaque table a un `filler` facultatif (`butin/tables/<catégorie>/<table>.json5`) : `stacks` (nombre de piles, `"min-max"`) et `items` (id, poids, quantité `"min-max"`). Sans `filler`, le coffre ne contient que le tirage.

## 10. À venir : la provenance des objets
**Le besoin** : deux donjons ne doivent pas donner accès aux mêmes armes et armures. Le contexte décide de ce qu'on peut gagner, et la rareté décide ensuite laquelle sort.

**L'idée retenue** : marquer chaque objet avec sa **provenance**, comme on lui donne déjà sa rareté, par exemple `.provenance("donjon_englouti")` dans le code de l'objet.
- Un tirage filtrerait alors par provenance : « armes de provenance `donjon_englouti` ».
- Un nouvel objet rejoindrait tout seul les bonnes roulettes, sans liste à tenir à la main.
- Un objet pourra avoir plusieurs provenances, ou une provenance « commune » partagée par tout le monde.

**Quand** : avec le premier donjon. D'ici là, la liste `items` d'un tirage suffit pour les cas précis.
