# Bestiaire v1 — fiche de design (jalon 1)

> Statut : **VALIDÉ** le 2026-10-13, implémenté sur `jalon-1/combat`. Lore : `Aetheidos/World building/docs/Bestiaire/`.

## Intention
Trois créatures de donjon, chacune pensée pour **faire travailler un outil différent** du combat qu'on vient de construire. Le joueur ne doit pas affronter « un mob avec plus de PV », mais un **problème** qui a sa solution.

| Créature | Le problème qu'elle pose | L'outil qui la résout |
|---|---|---|
| **Grégane** (meute) | Le nombre : ils t'agrippent et t'engluent | Esquive pour se dégager, Rupture pour disperser, tuer le premier pour casser la meute |
| **Sac-Vorbace** (point faible) | Un tank qui charge, puis qui fuit avec le butin | Se placer derrière (point faible), briser la Garde, l'achever avant qu'il s'échappe |
| **Rampant** (essaim) | Beaucoup de petites cibles rapides | Frappes en arc (cleave), Rupture, ne pas se laisser encercler |

---

## 1. Grégane — *« Un seul fuit, cinq te dévorent »*
Lore : petits humanoïdes gris caoutchouteux, des slimes durcis. Lâches seuls, féroces en groupe ; ils agrippent pour immobiliser.

- **Apparence** : zombie bébé (petit, rapide), nom « Grégane ».
- **Stats** : PV faibles (≈ 25), attaque faible, **Garde 30** (un coup chargé la brise presque), vitesse élevée.
- **Courage de meute** : toutes les secondes, il compte les Gréganes à moins de 8 blocs.
  - **Moins de 3** : il **fuit** le joueur, puis revient quand la meute se reforme.
  - **3 ou plus** : il **attaque**, avec des coups rapides et faibles.
  - Effet : tuer les premiers fait **basculer la meute en déroute**. On récompense le fait de concentrer ses coups.
- **Agrippe** : chaque coup qui touche **t'englue** (-15 % de vitesse pendant 2 s, cumulable jusqu'à -60 %). Une **esquive libère** de toutes les agrippes. C'est la raison de garder du Souffle.
- **Groupes** : ils apparaissent par 4 à 6.

## 2. Sac-Vorbace — *« Le camion-poubelle qui mord »*
Lore : quadrupède trapu et huileux, avec une énorme poche dorsale de mucus. Agressif à vide, lourd et fuyard une fois plein. La poche est son point faible.

- **Apparence** : hoglin, nom « Sac-Vorbace ».
- **Stats** : PV élevés (≈ 120), armure moyenne, **Garde 150**.
- **Attaques** :
  - une **charge** : télégraphiée, longue portée, il fonce en ligne droite. **On l'esquive sur le côté.**
  - une **morsure broyeuse** au corps à corps, lente et forte.
- **Point faible, la poche** : un coup porté **par derrière** (à plus de 110° de l'avant du mob) touche la poche.
  - **+75 % de dégâts** et **Impact ×2** ;
  - la poche a sa propre jauge, invisible. Une fois **percée**, il entre en **choc** : il **se transforme en hoglin zombifié** (changement d'apparence, idée de HolyPite), armure -50 %, plus lent ; il lâche sa « cargaison » (os et pièces au sol), et le mot flottant « POCHE PERCÉE » apparaît.
  - s'il meurt la poche intacte, la cargaison tombe aussi ; seule la **fuite** la fait perdre.
  - Après la charge, il est dos à toi : c'est le moment de frapper la poche.
- **Fuite** : sous **35 % de PV**, poche intacte, il **fuit** pour retourner au donjon avec son butin. S'il s'éloigne de plus de 30 blocs ou fuit plus de 15 s, il **disparaît, et le butin avec lui**. Le joueur choisit : percer la poche (butin garanti) ou le finir vite.
- **Seul**, parfois accompagné de Gréganes.

## 3. Rampant — *« Ils arrivent par centaines »*
Lore : mille-pattes de chitine blanche, de la taille d'un bras. Ils mangent le métal et se glissent dans les armures.

- **Apparence** : poisson d'argent, nom « Rampant ».
- **Stats** : PV très faibles (≈ 6, un à deux coups), **pas de Garde**, très rapide.
- **Morsure infiltrante** : petits dégâts **qui ignorent l'armure** (dégâts vrais). C'est là que le danger s'accumule.
- **Essaim** : ils apparaissent par **8 à 12**, et ils **s'agglutinent sur les cadavres**. Quand un mob meurt près d'un Rampant, deux autres surgissent du corps, une fois par cadavre.
- **Contre** : les frappes en arc (le cleave touche plusieurs Rampants), la Rupture (l'onde les envoie valser), ne pas rester au milieu.

---

## 4. Réglages en config
Nouveau fichier **`config/bestiaire.json5`**, rechargeable avec `/reloadconfig`. Une section par créature :
- les **stats** (PV, attaque, armure, Garde, vitesse), appliquées **aux mobs qui apparaissent après le rechargement** ;
- les **valeurs de mécanique** : rayon et seuil de meute, force de l'agrippe, angle et bonus du point faible, seuil et distance de fuite, taille d'essaim…

## 5. Et les anciens mobs ?
Comme convenu, les 8 mobs actuels passent dans `archetypes/legacy/` : ils restent enregistrés et invocables avec `/spawnmob`. Ils sortent des zones **quand l'arène de test (prochaine étape) remplacera ces zones**, pas avant, pour ne pas vider le monde.

## 6. Points à valider
1. Les **apparences** : zombie bébé, hoglin, poisson d'argent.
2. Le **courage de meute** des Gréganes (fuir à moins de 3).
3. La **fuite avec le butin** du Sac-Vorbace : c'est frustrant, mais c'est un vrai choix.
4. Les Rampants qui **surgissent des cadavres**.
