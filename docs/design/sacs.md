# Les sacs

> **Statut : VALIDÉ, codé** (2026-10-28, révision 3, à tester en jeu), idée de HolyPite. Jalon 2 (le donjon).
>
> **Révision 3 :** la Digestion a un rang maximum que le joueur choisit dans les options.
>
> **Révision 2 :**
> - plus aucun bouton dans les fenêtres : la fouille rapide devient un geste, et le tri se fait tout seul à la fermeture ;
> - les fioles de ceinture descendent en épique ;
> - le mythique gagne la Digestion ;
> - le sac s'ouvre avec accroupi + F, parce qu'accroupi + E n'est pas détectable (§2).

## Intention

Le butin du donjon remplit vite l'inventaire. On veut **un sac qu'on fait évoluer**, plutôt que des sacs qu'on empile :
- un seul sac porté au début, dans une **case Sac** du Journal ;
- d'autres cases plus tard, gagnées avec la progression ;
- chaque rareté donne une rangée de plus et un petit **pouvoir** de plus ;
- chaque pouvoir peut être coupé dans les options, à côté de l'esquive double-tap.

---

## 1. Les sacs

Six sacs, un par rareté. La taille suit exactement les six coffres de Minecraft.

| Rareté | Taille | Nom | Couleur (bundle teint) |
|---|---|---|---|
| Commun | 1×9 | Besace de recrue | blanc |
| Peu commun | 2×9 | Sacoche de la Guilde | vert |
| Rare | 3×9 | Sac de pisteur | bleu |
| Épique | 4×9 | Sac en cuir de Vorbace | violet |
| Légendaire | 5×9 | Poche de Sac-Vorbace | orange |
| Mythique | 6×9 | Ventre sans fond | rouge |

- **L'objet** est un *bundle* teint de la couleur de sa rareté. On lui retire son comportement vanilla : sinon le client essaierait d'y ranger des objets tout seul.
- **Sa catégorie est `SAC`.** C'est une nouvelle catégorie, pour que les tirages de butin ne mélangent pas les sacs avec les fioles.
- **Le contenu appartient au sac.** Un sac qu'on retire de la case garde ce qu'il contient. On peut le jeter à un pote, qui reçoit le tout.
- **Pas de sac dans un sac.** Un sac refuse aussi les autres sacs.

## 2. La case Sac et l'ouverture

- **Le Journal** gagne une entrée **« Sac »** qui ouvre une petite fenêtre :
  - en haut, la ou les cases Sac (une seule au début, les autres affichées verrouillées) ;
  - en bas, les sacs que tu as dans l'inventaire.
- **Les gestes dans cette fenêtre** :
  - un clic sur un sac de l'inventaire le met dans la case, et l'ancien revient dans l'inventaire avec son contenu ;
  - un clic sur la case ouvre le sac ;
  - un clic avec Maj sur la case retire le sac.
- **Ouvrir vite**, même en combat : **accroupi + F**. Le F seul reste l'esquive. Cette touche est une option, qu'on peut couper.
  - *Pourquoi pas accroupi + E (inventaire) :* le client n'envoie rien au serveur quand on ouvre son propre inventaire. Le serveur ne peut donc pas le savoir, et on ne peut pas s'en servir comme touche.
- **Seul le sac porté s'ouvre.** Un sac dans l'inventaire est un objet fermé, qu'on peut seulement mettre dans la case, jeter ou donner.
- **Pas de duplication possible** : le sac porté n'est pas dans l'inventaire, donc on ne peut ni le jeter ni le déplacer pendant qu'il est ouvert.
- **On peut l'ouvrir en combat.** Pendant ce temps, on ne se bat pas.
- **À la mort, on garde le sac porté et ce qu'il contient**, comme le reste de l'inventaire.
- **Plus tard** : d'autres cases Sac, gagnées avec les rangs (jalon 3). Le compteur `PlayerData.bagSlots` existe déjà, à 1.

## 3. Les pouvoirs par rareté

Ils se cumulent en montant : un sac épique a les pouvoirs des crans en dessous.

| Rareté | Pouvoir ajouté |
|---|---|
| Commun | — |
| Peu commun | **Aimant** : les objets au sol à moins de **2 blocs** glissent vers toi |
| Rare | Aimant à 3 blocs + **Rangement** : tout objet ramassé va dans le sac tant qu'il y a de la place (une pile à compléter ou une case libre), sinon dans l'inventaire ; et **Tri** : le sac se range tout seul quand on le ferme (par catégorie, puis rareté, puis nom) |
| Épique | Aimant à 4 blocs + **Fioles de ceinture** : accroupi + clic droit, sans fiole en main, boit une gorgée de la première potion de soin du sac |
| Légendaire | Aimant à 5 blocs + **Fouille rapide** : accroupi + clic droit sur un coffre ou un cadavre fouillable prend tout sans ouvrir la fenêtre, d'abord dans le sac puis dans l'inventaire |
| Mythique | Aimant à 6 blocs + **Digestion** : les objets ramassés jusqu'au rang choisi (de « camelote » à « rare ») sont digérés tout de suite et rapportent leur prix de revente en pièces, sans prendre de place |

**Comment ces pouvoirs marchent :**
- **L'aimant** attire l'objet : il glisse vers toi en ~0,5 s au lieu d'être téléporté, et c'est le ramassage normal qui le prend. Les pièces sont attirées aussi, et elles vont toujours dans la bourse. Le délai de 2 s avant de ramasser un objet qu'on vient de jeter s'applique encore, donc un objet jeté à un pote ne revient pas vers soi.
- **Le rangement** (révisé le 2026-10-28 après le premier test : il ne prenait que les objets déjà présents) met dans le sac tout ce qui est ramassé : il complète d'abord les piles qui ne sont pas pleines, puis prend une case libre. Si le sac est plein, l'objet va dans l'inventaire.
- **Le tri** se fait à la fermeture du sac, pour qu'on n'ait jamais besoin d'un bouton. Le mythique (6×9) remplit les 54 cases de la fenêtre : il n'y aurait de toute façon pas eu de place pour un bouton.
- **Les fioles de ceinture** reprennent la gorgée de la potion de soin : même délai de 6 s, même refus quand on a tous ses PV.
- **La fouille rapide** se fait sans aucun bouton :
  - c'est la même fouille qu'à la main (même tirage, une seule fois par joueur) ;
  - ce qui ne rentre nulle part reste dans le coffre, qu'on peut rouvrir normalement ;
  - un clic droit sans s'accroupir ouvre la fenêtre comme avant ;
  - quand on regarde un coffre ou un cadavre, accroupi + clic droit fait la fouille rapide ; sinon, ce geste boit une fiole de ceinture.
- **La digestion** a un **rang maximum** choisi dans les options : `AUCUNE`, `CAMELOTE` (USELESS), `COMMUN`, `PEU_COMMUN` ou `RARE`. Avec « peu commun », tout objet USELESS, commun ou peu commun qui arrive dans l'inventaire est digéré.
  - **Ce qui compte comme « arriver dans l'inventaire »** : le ramassage au sol et la fouille rapide. Ce que tu prends à la main dans une fenêtre de coffre n'est jamais digéré.
  - **Jamais digérés** : les pièces, les objets de quête, les Cercles, les fioles, les sacs et les munitions (`sacs.json5 → digestion.excludedCategories`).
  - **Le prix** : un prix de revente par rareté (`digestion.valueByRarity`), qu'on peut remplacer objet par objet (`digestion.values`). Les marchands ambulants s'en serviront aussi.
  - Les pièces vont dans la bourse, avec « Digéré : Os rongé ×3 · +15 PC » dans la barre d'action.
  - C'est une vraie capacité de fin de jeu : on ne s'arrête plus jamais pour la camelote.

*D'autres idées de pouvoirs, pour plus tard :*
- le sac garde les flèches pour l'arc, qui tire dedans ;
- une case réservée aux fioles.

*Faisabilité des boutons :*
- **Un coffre de donjon** est une fenêtre qu'on construit nous-mêmes. On pourrait lui ajouter une 4ᵉ rangée de boutons, mais elle grandirait pour tout le monde.
- **Le sac mythique** n'a plus aucune case libre pour un bouton.
- **Le geste et le tri à la fermeture** évitent les deux problèmes.

## 4. Les options

Elles s'ajoutent aux réglages du Journal (`SettingsGui`), à côté de l'esquive double-tap, et sont sauvegardées sur `PlayerData`.

| Option | Valeurs | Défaut |
|---|---|---|
| Aimant | `ACTIF` / `COUPE` | actif |
| Rangement auto | `ACTIF` / `COUPE` | actif |
| Tri à la fermeture | `ACTIF` / `COUPE` | actif |
| Fioles de ceinture | `ACTIF` / `COUPE` | actif |
| Fouille rapide | `ACTIF` / `COUPE` | actif |
| Digestion : rang maximum | `AUCUNE` / `CAMELOTE` / `COMMUN` / `PEU_COMMUN` / `RARE` | camelote |
| Ouverture rapide (accroupi + F) | `ACTIF` / `COUPE` | actif |

Une option dont le sac n'a pas encore le pouvoir s'affiche grisée, avec la mention « à partir d'un sac rare ».

## 5. Où les trouver

- **La Forge** vend la Besace de recrue (30 PA) et la Sacoche de la Guilde (90 PA).
- **Le butin** :
  - un cadavre d'aventurier donne un sac dans 5 % des cas ;
  - un cadavre de marchand, dans 25 % des cas ;
  - le Cœur, dans 10 % des cas ;
  - la rareté suit la table qui tire le sac.
- **Le Sac-Vorbace** a une petite chance de lâcher sa poche (un sac épique ou mieux) quand on la perce puis qu'on le tue. C'est le clin d'œil du lore.

## 6. Les réglages

`config/sacs.json5` :
- la taille par rareté ;
- le rayon de l'aimant par rareté, et sa vitesse ;
- à partir de quelle rareté vient chaque pouvoir ;
- le nombre de cases Sac au départ ;
- les chances de drop sont dans les tables de butin.

## 7. Ce que ça touche dans le code

- **La sauvegarde.** `ItemData` gagne un `contents` (une liste d'`ItemData`), et `PlayerData` gagne `bags`, les sacs portés. `PlayerDataService` les écrit et les relit.
- **Les sacs dans le butin et les boutiques.** Un sac sorti du butin ou acheté est vide. `ItemRefs` n'a pas besoin de changer.
- **Le ramassage.** `ItemEventsCustom` (`PickupItemEvent`) s'occupe du rangement. L'aimant est une petite tâche qui tourne toutes les 2 ticks et attire les objets proches.

## Ordre de construction

1. Les 6 sacs, la sauvegarde du contenu, la case Sac dans le Journal, l'ouverture, accroupi + F.
2. L'aimant et le rangement, avec leurs options.
3. Le tri, les fioles de ceinture, la fouille rapide et la digestion (avec le prix de revente de la camelote).
4. Les sacs dans le butin, la Forge et le Sac-Vorbace.
