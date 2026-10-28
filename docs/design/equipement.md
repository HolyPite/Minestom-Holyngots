# L'équipement du jalon 2 et les potions de soin

> **Statut : VALIDÉ, codé** (2026-10-28, à tester en jeu), demande de HolyPite. Le ×1,25 par cran est **provisoire** : HolyPite le trouve faible, on le revoit quand on saura comment les combats montent (`equipement/budget.json5 → growthPerRarity`). Jalon 2 (le donjon).

## Intention

L'équipement qui existe aujourd'hui, ce sont des objets de test : Excalibur à 100 d'attaque, une dague épique moins forte qu'un marteau rare, une plastron peu commun à 18 d'armure… Le butin du donjon tire au hasard dans ces objets, donc la récompense n'a pas de sens.

On veut **un catalogue cohérent pour explorer le donjon** :
- chaque rareté est un vrai cran au-dessus de la précédente, mais un bon joueur en commun s'en sort ;
- les familles d'armes et les poids d'armure se jouent différemment, sans qu'une soit meilleure que les autres ;
- les noms et les looks collent au monde (une Guilde qui descend dans des cavernes vivantes).

Et **une potion de soin** : une fiole remplie de liquide de soin, qu'on boit gorgée par gorgée.

---

## 1. Les repères

Ce que le joueur affronte aujourd'hui :

| | PV | Attaque | Armure |
|---|---|---|---|
| Joueur nu | 20 | 1 | 0 |
| Rampant | 6 | 3 | 0 |
| Grégane | 25 | 4 | 0 |
| Slime d'Ichon | — | — | — |
| Sac-Vorbace | 120 | 14 (morsure ×1,6, charge ×1,5) | 20 |
| L'Ostiaire | 900 | 22 | 25 |

Les dégâts valent **attaque × 100 / (100 + armure)**. Donc 20 d'armure retirent 17 % des dégâts, 50 en retirent 33 %, et 100 en retirent 50 %. L'armure ne devient jamais une immunité.

## 2. Le budget par rareté

Une seule échelle, d'environ **×1,25 par cran**, pour les armes comme pour les armures :

| Rareté | Attaque (épée) | Armure (tenue complète, poids moyen) | Santé (tenue complète) |
|---|---|---|---|
| Commun | 7 | 12 | +8 |
| Peu commun | 9 | 15 | +10 |
| Rare | 11 | 19 | +13 |
| Épique | 14 | 23 | +16 |
| Légendaire | 17 | 29 | +20 |
| Mythique | 21 | 37 | +24 |

*(Les valeurs exactes sont base × 1,25^cran, arrondies objet par objet.)*

Ce que ça donne :
- **Le temps pour tuer**, avec une épée et des coups chargés : un Grégane meurt en 4 coups en commun et en 2 en épique. Un Sac-Vorbace demande 18 coups en commun et 10 en épique, moins si on vise la poche ou la Brèche.
- **Ce qu'on encaisse** : en tenue commune (28 PV, 12 d'armure), une morsure de Sac-Vorbace fait 20 PV. En tenue épique (36 PV, 23 d'armure), elle en fait 18. Un coup de l'Ostiaire fait 20 PV en commun et 18 en épique.

**L'armure protège, mais c'est l'esquive qui sauve.** C'est voulu par le pilier combat.

## 3. Les familles d'armes

Chaque famille a le même **dégât par seconde** à ±5 %, mais pas le même rythme :

| Famille | Cadence | Attaque (× épée) | Portée / angle | Impact | Bonus | Le style |
|---|---|---|---|---|---|---|
| **Épée** | 1,0 s | ×1 | 3,5 m / 70° | 10 | — | polyvalente |
| **Dague** | 0,6 s | ×0,6 | 3 m / 50° | 4 | crit +15 %, dégâts crit +50 % | rapide, colle l'esquive |
| **Hache** | 1,3 s | ×1,3 | 3,5 m / 110° | 18 | — | balaie les meutes (Grégane, Rampants) |
| **Masse** | 1,8 s | ×1,9 | 3 m / 90° | 45 | recul +30 % | casse les Gardes : Sac-Vorbace, Ostiaire |
| **Lance** | 1,2 s | ×1,2 | 4,5 m / 25° | 12 | perforation +15 % | frappe de loin, en ligne |
| **Arc** | tir chargé 1,25 s | ×1,1 par flèche | — | 6 | — | à distance, consomme des flèches |

L'Impact et les bonus grandissent avec la rareté au même rythme que l'attaque (×1,25 par cran).

**Les cinq crans de chaque famille** (Commun → Légendaire), soit 30 armes. Chaque rareté a son matériau, pour qu'on la reconnaisse de loin :

| Famille | Commun | Peu commun | Rare | Épique | Légendaire |
|---|---|---|---|---|---|
| Épée | Lame de recrue *(pierre)* | Épée de la Guilde *(fer)* | Lame de pisteur | Taille-Chair | **Aube des Profondeurs** |
| Dague | Surin rouillé | Dague de rôdeur | Croc de Rampant | Murmure-Lame | **Dernier Souffle** |
| Hache | Hachette de mineur | Hache de la Guilde | Fendoir de Vorbace | Hache-Racine | **Mâchoire du Gouffre** |
| Masse | Gourdin cerclé | Masse de la Guilde | Brise-Garde | Marteau de géode | **Cœur de Pierre** |
| Lance | Pique de recrue | Lance de la Guilde | Épieu d'os | Lance de chitine | **Aiguille de l'Ostiaire** |
| Arc | Arc courbé | Arc de la Guilde | Arc de traqueur | Arc-Tendon | **Corde de l'Abîme** |

- **Les légendaires** ont les stats de leur cran, plus une ligne d'histoire. Leur effet signature (un pouvoir) viendra plus tard, au Parking.
- **Le mythique** : aucun pour l'instant. Le budget est prévu, et l'éclat de test reste le seul objet mythique.
- **Le look par cran** :
  - Commun : bois ou pierre.
  - Peu commun : fer.
  - Rare : fer, avec un nom en couleur.
  - Épique : diamant.
  - Légendaire : netherite ou or.
  - Pour les dagues et les lances, les épées et les tridents font l'affaire.

## 4. Les armures : 4 pièces, 3 poids

Les pièces et leur part du budget : **casque 20 %, plastron 35 %, jambières 28 %, bottes 17 %**.

| Poids | Armure | Santé | En plus | Le style |
|---|---|---|---|---|
| **Léger** *(cuir teint)* | ×0,6 | ×0,8 | Agilité +8, Souffle +5 par pièce (au cran commun, ×1,25 par cran) | esquive moins chère, plus d'esquives |
| **Moyen** *(maille, fer)* | ×1 | ×1 | — | équilibré |
| **Lourd** *(fer, diamant, netherite)* | ×1,45 | ×1,2 | Anti-recul +5 % par pièce, **Agilité −5** par pièce | encaisse, mais chaque esquive coûte plus |

**Une tenue par poids et par cran**, nommée d'après son porteur : 3 poids × 5 crans × 4 pièces = **60 pièces**, mais seulement 15 noms de tenue.

| Poids | Commun | Peu commun | Rare | Épique | Légendaire |
|---|---|---|---|---|---|
| Léger | de recrue | de rôdeur | de pisteur | d'Ombre-Cave | **du Souffle-Long** |
| Moyen | de mineur | de la Guilde | de veilleur | de chitine | **de l'Arpenteur** |
| Lourd | de terrassier | de garde | de rempart | de géode | **du Gardien** |

Exemples de noms : « Capuche de rôdeur », « Plastron de chitine », « Bottes du Gardien ».

Le cuir est teint selon la tenue, et les pièces rares et au-dessus portent une **garniture** (armor trim) à la couleur de leur rareté, pour qu'on lise un joueur d'un coup d'œil.

## 5. Le ménage

- **Les anciennes armes et armures de test sont retirées**, avec le tag `archive/equipement-test` et une entrée dans `code-retire.md` :
  - armes : Excalibur, Lame du Néant, Marteau de Guerre, Dague d'assassin, Brandon de feu, les trois bâtons et baguettes, Arc de Traqueur, Hallebarde du Gardien englouti ;
  - armures : Polstron et Plaque du Gardien englouti.
- **Les mobs legacy qui les portent ou les lâchent** (Gardien englouti, Trident des marées, butins de bandits) reçoivent l'équivalent du nouveau catalogue.
- **Ce qu'on garde** : `admin_slayer` (passé en `DEV`, hors butin) et l'éclat mythique de test.
- **Les baguettes et la magie** (`MAGIC_ATTACK`) sortent du catalogue. Elles reviendront avec les Cercles et le mana ; je les mets au Parking.
- **La Forge** (`BlacksmithShop`) vend les communs (armes 20 PA, pièces 10 PA) et les peu communs (60 PA, 30 PA), et les rachète au quart.

## 6. Les potions de soin

**Le liquide.** On ajoute un nouveau liquide `soin`, la « Potion de soin » rouge vif (`#E0303A`). Le « Sang de vie » reste un ingrédient brut pour l'alchimie future. Un liquide déclare désormais **s'il se boit**, et ce que fait une gorgée (`alchimie/liquides.json5 → drink`).

**Boire.**
- On boit en maintenant le clic droit avec la fiole en main, pendant **1 s**. C'est l'animation de boisson de Minecraft, et on avance au ralenti pendant ce temps.
- Une gorgée = **une dose**. La fiole garde ses doses restantes, et une fois vide elle redevient une fiole vide qu'on peut remplir à nouveau. Une grande fiole de cristal vaut donc 10 soins.
- **Une gorgée soigne 8 PV en 2 s** : la moitié tout de suite, le reste en quatre fois. C'est un geste à placer entre deux attaques, pas un bouton panique.
- **Un délai partagé de 6 s** entre deux gorgées, toutes fioles confondues. Il s'affiche sur la fiole (cooldown de l'objet) et dans la barre d'action.
- **Être touché pendant qu'on boit n'interrompt pas la gorgée.** On reste exposé pendant cette seconde, c'est déjà le prix.
- Boire est refusé quand on est en train de mourir, ou quand on a tous ses PV (« Tu n'as pas besoin de soin »).

**Où en trouver.**
- **Le butin** peut donner une fiole déjà pleine. Une table écrira `petite_fiole@soin` (l'objet, puis `@`, puis le liquide), pleine à ras bord. Ça marche aussi dans le remplissage d'un coffre.
- **Les coffres de salle** (`caverne_salle`) : 30 % de chances d'une petite fiole de soin.
- **Les cadavres d'aventurier** : 40 %. **Les cadavres de marchand** : une grande fiole de soin.
- **Le coffre du Cœur** : jamais. On est sorti, on n'en a plus besoin.
- **Le Prêtre** en vend : petite fiole de soin 8 PA, grande 15 PA, et des fioles vides.

**Les réglages** (`alchimie/liquides.json5`) :

| Réglage | Défaut |
|---|---|
| `soin.drink.healPerDose` | 8 PV |
| `soin.drink.healSeconds` | 2 s |
| `soin.drink.instantPercent` | 50 % |
| `soin.drink.drinkSeconds` | 1 s |
| `drinkCooldownSeconds` (commun à tous les liquides qui se boivent) | 6 s |

## 7. Les réglages de l'équipement

`config/equipement/` :
- `budget.json5` : l'attaque, l'armure et la santé par rareté (§2), et la part de chaque pièce (§4) ;
- `familles.json5` : la cadence, le multiplicateur, la portée, l'angle, l'Impact et les bonus de chaque famille (§3) ;
- `poids.json5` : les multiplicateurs et les bonus de chaque poids (§4).

Les stats sont **calculées à partir de ces fichiers au démarrage**. Une modification demande donc un redémarrage : les objets déjà dans un inventaire portent leur description. `/reloadconfig` le rappelle.

Les noms, matériaux et couleurs sont dans le code : une classe par famille d'armes et une par poids d'armure, avec un tableau de crans.

## 8. Plus tard (Parking)

- Les effets signature des légendaires.
- Les armes magiques.
- Les mythiques.
- Les potions de Souffle et d'antidote contre l'acide.
- L'alchimie, qui ferait les soins à partir du Sang de vie.

## Ordre de construction

1. **La potion de soin** : le liquide qui se boit, la gorgée, le délai, le butin `objet@liquide`.
2. **L'outil de catalogue** : les budgets en config, une fabrique d'armes et d'armures qui calcule les stats.
3. **Les 30 armes et les 60 pièces d'armure.**
4. **Le ménage** : le tag d'archive, les mobs legacy, la Forge.
5. **Les tables de butin** à revoir avec `/butin simuler`.
