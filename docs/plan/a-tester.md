# À tester — la liste des vérifications en attente

> Tout ce qui est codé mais **pas encore vérifié en jeu**, faute de joueurs, d'équipement ou de contenu.
> On ajoute une ligne dès qu'une fonctionnalité sort sans test complet, on coche (et on date) quand c'est vérifié.
> Créée le 2026-10-23, pour ne pas bloquer la suite en attendant une séance à plusieurs.

**Ce qui manque pour tester** :
- **un ou plusieurs autres joueurs** : tout ce qui se joue en groupe ;
- **de l'équipement varié** : plus d'armes, d'armures et de Cercles par rareté (aujourd'hui, des objets d'essai comblent les raretés vides). Sans ça, le butin et les builds ne se testent qu'à moitié.

## Jalon 1 — critère de fin
- [x] **Le datapack du donjon d'essai en solo** (`worlds/donjon_test/datapacks/donjon_test` → `<monde>/datapacks/`, `/reload`, `/function donjon:test`) : le pack est accepté par la version solo, les 21 salles apparaissent avec leurs Jigsaw et le texte des panneaux.
- [ ] **10 minutes de combat dans l'arène, avec un pote, et vous avez envie de recommencer** (`plan/vision-et-roadmap.md` §6). *Reporté : on avance au jalon 2 en attendant.*

## Arène (`design/arene.md`)
- [ ] **Encaisser à plusieurs** : un joueur encaisse et remonte, l'autre continue. La partie se poursuit, chacun garde son butin, et le récapitulatif de fin est juste pour les deux.
- [ ] **Mort d'un joueur en groupe** : il revient à la vague suivante et partage la récompense. Le groupe entier tombé = butins perdus.
- [ ] **Difficulté à 2, 3 ou 4 joueurs** (`extraPlayerBonus`) : est-ce que ça reste jouable et tendu ?
- [ ] **Déconnexion en pleine partie** : le butin est perdu, la partie continue pour les autres.
- [ ] **Le cycle jour/nuit** : transition du ciel, cloche, lumières qui s'allument au bon moment.
- [ ] **La carte construite à la main**, quand elle existera : chargement en lecture seule, positions de `place` (galerie, points d'entrée, portes, centre), lumières détectées.
- [ ] **Le Sac-Vorbace qui se brise la garde contre un pilier** (point 2 de la fiche).

## Butin et roulette (`design/butin.md`)
- [ ] **Inventaire plein** à l'encaissement et avec `/butin tirer` : le surplus est mis de côté, puis rendu dès qu'une place se libère, y compris après une reconnexion.
- [ ] **Roulette en groupe** : chacun a la sienne, et le choix « Encaisser ou continuer » n'arrive qu'après.
- [ ] **Roulette coupée** par la vague suivante quand les calendriers de récompense et d'encaissement sont décalés (pause de 10 s) : rien n'est perdu.
- [ ] **Équilibrage des raretés et des quantités** sur une vraie partie longue (vague 15 à 25) : chance par palier (`luckGrowthPerTier`), argent, quantités de munitions et de matériaux.

## Groupe (`design/groupe.md`) — à plusieurs
- [x] **Inviter** depuis le Journal → Groupe (bouton d'un joueur, ou son nom tapé dans le champ) et avec `/groupe inviter` ; l'invité voit le message avec **[Accepter] [Refuser]** cliquables et l'invitation dans sa fenêtre ; expiration après 60 s.
- [x] **La fenêtre Groupe** : membres avec ★ chef, PV, distance et flèche ; « dans la Caverne » pour un membre en donjon ; « hors ligne (m:ss) » ; gérer un membre (nommer chef, exclure), quitter (avec confirmation).
- [x] **Déconnexion** : place gardée 5 min, le chef passe au suivant s'il se déconnecte, retour = « est de retour » ; au-delà, le joueur sort du groupe ; un groupe réduit à une personne se dissout.
- [x] **La barre de localisation** : chaque coéquipier du même monde dans sa couleur ; **est-ce qu'elle cache la barre du Souffle ?** (sinon `groupe.json5 → locator: AUCUNE`).
- [x] **L'onglet Groupe** du panneau de droite (Journal → Scoreboard) : couleurs, PV, distance et flèche, état de l'appel.
- [x] **Pas de dégâts entre coéquipiers** (frappe en arc, flèches), mais toujours entre joueurs hors groupe.
- [x] **Quêtes en commun** : un loup tué par un coéquipier à moins de 48 blocs fait avancer ta quête ; chacun reçoit ses objets de quête.
- [x] **L'appel avant un donjon** : seul le chef lance `/donjon entrer` ; fenêtre « Prêt / Pas cette fois » + boutons dans le chat ; un refus, 60 s sans réponse ou un changement dans le groupe annulent ; tous prêts → tout le monde entre ensemble, même de loin.
- [ ] **Rejoindre le run du groupe** depuis la fenêtre Groupe (après `/donjon quitter`, ou en arrivant dans le groupe) ; plus possible une fois le Cœur vaincu.
- [x] **La difficulté à 2, 3, 4** (`groupe.json5 → difficulty`) : nombre de monstres, PV, Gardien ; à peaufiner. *(vérifié 2026-10-25 : la hausse se sent ; l'équilibrage reste à peaufiner)*

## Gardien — l'Ostiaire (`design/gardien.md`)
*À tester d'abord seul avec `/spawnmob ostiaire` (une « salle » de 16 blocs autour de lui), puis dans la Caverne régénérée (redémarre le serveur).*
- [x] **L'éveil** : il sort du sol (animation du Warden), invulnérable pendant ce temps, titre « L'Ostiaire s'éveille », barre de boss jaune.
- [x] **La Fauche** (cône rouge au sol, esquive sur le côté), **le Martèlement** (anneau qui s'élargit : sauter ou esquiver à travers), **la Fixation** (« L'Ostiaire te fixe », fil rouge, il ne suit que toi).
- [x] **Les hitbox** : frapper son dos (Impact ×1,5, la Garde casse plus vite) ; en Brèche, sa poitrine (dégâts ×1,5). Frapper un Nœud au mur.
- [x] **L'Ancrage à 65 %** : rugissement, il va se plaquer devant le cœur, les cordons vers les Nœuds, barre violette « Cordons n/N » ; il ne prend que 25 % des dégâts et se soigne ; Crachat (flaques qui ralentissent), Vrille (cercle sous toi), Appel (Rampants). *(vérifié le 2026-10-26)*
- [x] **Les cordons cèdent** : le dernier Nœud coupé → Brèche de 8 s, titre, tout le monde frappe.
- [x] **L'Arrachement** : barre rouge, plus rapide, Enchaînement, **Charge** (la faire percuter une paroi → assommé 4 s), **Pulsation** toutes les 20 s (❤ · · → esquive au 3e battement, sinon 30 % des PV), les Claqueurs du Cœur s'arment. *(vérifié le 2026-10-26)*
- [x] **Le Cœur affiché qui bat** dans le mur du fond (plus vite à chaque phase) : bien placé ? (`gardiens/ostiaire.json5 → heartBack`, `heartUp`, `heartSize`).
- [x] **Sortir de la salle** 10 s → il se réinitialise (PV pleins, phase 1) ; **sa mort** → la victoire habituelle. *(vérifié le 2026-10-26)*
- [ ] **À plusieurs** : sa cible suit la menace (celui qui casse la Garde le « tient ») ; plus de Nœuds ; la durée visée est de 3 à 5 min à 2.
- [ ] **L'équilibrage** (PV 900, attaque 22, Garde 300, dégâts de chaque attaque) : tout est dans `gardiens/`.

## Fioles et Ichon (`design/fioles-et-ichon.md`)
- [x] **Les fioles** (`/giveitem petite_fiole` … `grande_fiole_cristal`) : bouteille vide qui s'empile par 16, nom et lore (« Vide · contenance N doses » dans les coffres) ; remplie, une fiole de potion vert-jaune qu'on ne peut pas boire, nom « Petite fiole d'Ichon », lore `Ichon · 3/4 doses` + jauge, seule dans sa case.
- [x] **La fiole garde son contenu** à la déconnexion / reconnexion, et en passant d'un monde à l'autre (arène, donjon, monde de construction).
- [x] **La récolte dans la Cuve** : l'eau de la Cuve est vert-jaune ; l'indice « Récolter : Ichon (N doses) » fiole en main, « il te faut une fiole » sans ; clic droit = glouglou, particules, barre d'action `+N doses d'Ichon · bassin : X/Y` ; une pile de fioles vides en donne une pleine dans l'inventaire ; fiole pleine, fiole d'un autre liquide et inventaire plein refusés.
- [x] **Le bassin qui baisse** : un cran (du bord vers le centre) à chaque tiers, boue au fond à sec, « à sec » en le visant ; remonte quand la Poche le remplit.
- [x] **La Poche nourrit le bassin** : démarre à 60 %, +1 dose toutes les 20 s tant qu'elle vit, un Slime surgit parfois en récoltant (« Le bassin s'agite ! »), +6 doses d'un coup quand elle éclate, plus rien après la victoire.
- [x] **La Poche affichée** : un bloc de slime qui pulse sur son panneau, de plus en plus vite quand on la frappe ; barre de vie au-dessus ; on la touche à l'épée (et à l'arc ?) ; elle éclate en mucus, les Slimes s'arrêtent ; elle disparaît proprement à la victoire et à la fermeture du run.
- [x] **Les fioles dans les coffres** : petites fioles dans le remplissage, une fiole (rareté au tirage) dans 25 % des coffres de salle.
- [ ] **À plusieurs** : le bassin partagé (150 % à deux), deux joueurs qui récoltent en même temps.
- [x] **Le donjon d'essai** : la `cuve` a un bassin 3×3 (régénérer `worlds/donjon_test` avec `TestWorldGenerator`, serveur arrêté).
- [ ] **Équilibrage** : contenance (20 doses), recharge, chance de Slime, jet final (`donjons/bassins.json5`), contenance des fioles (`alchimie/fioles.json5`).

## Les sacs (`design/sacs.md`)
- [ ] **Les sacs** : `/giveitem besace_recrue` … `ventre_sans_fond` : bundle de la couleur de la rareté, le client ne range rien dedans tout seul, lore « 3×9 cases · vide ».
- [ ] **La case Sac** (Journal → Sac) : cliquer un sac en bas le porte, l'ancien revient dans l'inventaire avec son contenu ; clic sur la case = ouvrir ; Maj + clic = retirer (refusé si l'inventaire est plein) ; les pouvoirs du sac porté dans le livre.
- [ ] **Accroupi + F** ouvre le sac porté (F seul esquive toujours, accroupi + F sans sac esquive aussi) ; on peut l'ouvrir en combat.
- [ ] **Le contenu tient** : déconnexion / reconnexion, aller-retour arène / donjon / monde de construction ; un sac jeté puis ramassé (ou donné à un pote) garde son contenu ; un sac glissé dans le sac en ressort.
- [ ] **L'aimant** (peu commun et +) : les objets glissent vers soi, pas ceux qu'on vient de jeter (2 s) ; coupé dans les options.
- [ ] **Rangement et tri** (rare et +) : tout ce qu'on ramasse va dans le sac tant qu'il y a de la place, le reste dans l'inventaire ; le sac se range à la fermeture.
- [ ] **Inventaire plein** : un objet qu'on ne peut pas ramasser reste au sol (avant, il disparaissait).
- [ ] **Fioles de ceinture** (épique et +) : accroupi + clic droit, épée en main, boit une potion de soin du sac (pas avec un arc ni une fiole en main ; à mains vides le client n'envoie rien).
- [ ] **Fouille rapide** (légendaire et +) : accroupi + clic droit sur un coffre de donjon ou un cadavre : tout part dans le sac puis l'inventaire, pièces dans la bourse, le reste dans le coffre.
- [ ] **Digestion** (mythique) : le rang réglé dans les options ; ce qui est ramassé jusqu'à ce rang devient des pièces (« Digéré : … · +X ») ; jamais les fioles, sacs, Cercles, munitions, pièces.
- [ ] **Les sources** : la Forge (besace 30 PA, sacoche 90 PA, pas rachetées), les cadavres et le Cœur, la poche d'un Sac-Vorbace percé puis tué (3 %).
- [ ] **Équilibrage** : tailles, rayons, prix de digestion, chances de drop.

## Équipement et potions de soin (`design/equipement.md`)
- [ ] **Les armes** : `/giveitem lame_recrue`, `surin_rouille`, `hachette_mineur`, `gourdin_cercle`, `pique_recrue`, `arc_courbe` (et leurs crans au-dessus) : le rythme de chaque famille (barre de charge), la portée et l'angle, la casse de Garde de la masse ; les lances n'ont plus la poussée ni la charge vanilla et frappent normalement ; noms en couleur de rareté.
- [ ] **Les armures** : les 3 poids portés en entier ; cuir teint par tenue, garnitures bleues / violettes / dorées dès le rare ; l'agilité du léger rend l'esquive moins chère, le lourd la rend plus chère.
- [ ] **Le temps pour tuer** : Grégane en ~4 coups en commun, Sac-Vorbace ~18 ; ce qu'on encaisse en tenue commune / épique.
- [ ] **La potion de soin** : une fiole pleine (`/butin tirer donjon cadavre_marchand`, ou le Prêtre) se boit en maintenant le clic droit 1 s ; +4 PV tout de suite puis +4 en 2 s, cœurs, délai de 6 s affiché sur la fiole ; refus à PV pleins ; la fiole garde ses autres doses puis redevient vide.
- [ ] **Le butin** : petites fioles de soin dans 30 % des coffres de salle, 40 % des cadavres d'aventurier, une grande sur chaque marchand ; les nouvelles armes et armures sortent des coffres et des cadavres.
- [ ] **Les boutiques** : la Forge (communs + peu communs, rachat) et le Prêtre (fioles de soin pleines, une par case).
- [ ] **`/equip [rareté] [poids]`** : armure portée (l'ancienne rangée dans l'inventaire), les 6 armes, des flèches et 2 grandes fioles de cristal de soin ; l'autocomplétion propose les raretés et les poids.
- [ ] **Équilibrage** : ×1,25 par cran (provisoire), familles et poids (`equipement/`), soin (`alchimie/liquides.json5 → soin.drink`, `boire.json5`), prix.

## L'Estomac (`design/estomac.md`)
- [x] **Les organes par taille** : en PETIT tantôt une Cuve, tantôt un Estomac ; en GRAND parfois deux Cuves (les deux modèles, `cuve` et `cuve_longue`, chacune sa Poche) ; en GEANT deux Cuves et parfois deux Estomacs.
- [x] **L'Estomac en hauteur** (`estomac_fosse`, `estomac_gouffre`, régénérer `worlds/donjon_caverne`) : la porte donne sur une corniche, la rampe se descend et se remonte sans sauter, on tombe dans le vide côté intérieur ; la salle est assez éclairée ; les Bulbes le long de la rampe, le Claqueur sur la rampe.
- [x] **Les fosses d'acide** : eau vert acide ; y mettre les pieds brûle (« L'acide te ronge ! ») et ralentit, jusqu'à 1 s après ; les monstres n'y craignent rien ; le niveau ne baisse pas ; les bulles diminuent avec le stock et s'arrêtent à zéro (« L'acide est éventé, il ne mord plus »).
- [x] **Récolter l'acide** : fiole de cristal = sans risque ; fiole ordinaire = « ta fiole risque de se fendre » dans l'indice, une chance sur deux de perdre la fiole avec une éclaboussure ; fiole verte « Petite fiole d'acide ».
- [x] **L'odeur** : particules verdâtres autour de soi dans les 2 salles avant l'Estomac, gargouillis, le message une fois en entrant dans la salle juste avant.
- [x] **Le gaz** : de temps en temps un nuage vert sort de l'Estomac, remonte la branche de porte en porte, ralentit et s'étiole ; le souffle qui l'annonce.
- [x] **Les cadavres** : 2 à 4 par Estomac, déjà posés quand on arrive sur la corniche ; les 9 modèles (os, cage thoracique, carapace ; Mannequins couchés, face contre terre, à moitié digérés ; sac à dos, caisse éventrée, malle) ont l'air de cadavres (Mannequin couché bien au sol, sans étiquette « NPC ») ; on les distingue de loin ; aucun ne bouge ni ne prend de coups.
- [x] **La fouille d'un cadavre** : clic droit dessus → fenêtre au nom du cadavre, butin + camelote ; « Fouiller : … » / « reprendre » / « vide » en le visant.
- [x] **Les cadavres disparaissent** à la fermeture du run, et restent à la victoire.
- [x] **Le donjon d'essai** : l'Estomac orange a une fosse d'acide 3×3 et deux panneaux `[cadavre]` (dont un marchand forcé).
- [ ] **À plusieurs** : chacun son tirage sur un même cadavre ; le stock d'acide partagé (×1,5 à deux).
- [ ] **Équilibrage** : tables `cadavre_*` (`/butin simuler donjon cadavre_marchand 3`), chances de catégorie, 5 doses d'acide par fosse, dégâts (5/s), fréquence du gaz (40 s).

## Donjon (`design/donjon.md`)
- [ ] **Blocs et objets dans un run** : impossible de casser un bloc en survie (le bloc revient tout de suite), possible en créatif ; jeter un objet (Q) marche, un pote peut le ramasser ; une fiole pleine jetée garde son contenu.
- [x] **Les coffres fouillés** (`butin.md` §9 bis) : un vrai coffre s'ouvre, le butin mêlé au remplissage (os rongé, chitine, flèches…) ; son et particules selon la meilleure rareté ; les pièces prises sont encaissées tout de suite (aussi en glissant, en Maj+clic, en fermant avec une pile sous le curseur).
- [x] **Les trois états** : « Fouiller » → « Déjà fouillé — reprendre » → « Vide » ; le couvercle reste ouvert pour toi seulement, aussi après t'être éloigné et revenu ; à deux, chacun a son propre coffre. *(vérifié seul le 2026-10-26 ; « chacun son coffre » reste à voir à deux)*
- [x] **La victoire au calme** : à la mort du Gardien, tous les monstres restants s'effondrent et les pièges se taisent avant la roulette du Cœur.
- [x] **Les Claqueurs sur le chemin** (placement `PASSAGE`) : celui de la Gueule (vers la porte ouest), du couloir des racines, de la salle de l'éboulement et de l'Estomac se marchent dessus sans les chercher.
- [x] **Les bouchons en roche** : une porte qu'aucun MUR ne peut boucher (salle voisine collée) est murée avec la roche de la paroi autour, plus de plaque de pierre unie.
- [x] **La victoire** (tuer le Gardien du Cœur) : titre, les Rampants/Slimes « repete » s'arrêtent, roulette du butin du Cœur (`caverne_coeur`, palier = taille), colonne de lumière « Sortie » qui fait sortir, rappels 60/30/10 s puis renvoi dehors ; à deux : chacun son tirage, celui qui est mort le reçoit à sa réapparition.
- [ ] **Le Claqueur** : la poussière qui le trahit, la morsure (crocs, dégâts), l'immobilisation et l'esquive qui libère, le réarmement 10 s après ; les monstres passent dessus sans rien déclencher.
- [ ] **Le Bulbe Aigre** : bloc de miel sur le mur, gonflement quand on approche, nuage acide (dégâts, durée), le frapper le fait éclater, les monstres immunisés.
- [ ] **Équilibrage du butin du Cœur** (`butin/tables/donjon/caverne_coeur.json5`) et des pièges (`donjons/pieges.json5`).
- [ ] **Les bouchons de sol et de plafond** de la Caverne : une trappe ou un trou de plafond inutile est fermé par de l'éboulis ou des racines, plus par une plaque de pierre (petit creux au milieu, c'est normal).
- [ ] **« Déjà fouillé »** en visant un coffre de donjon qu'on a ouvert ; « Fouiller [Clic droit] » sinon, et pour les autres joueurs.
- [x] **Le Gardien du Cœur** apparaît à l'entrée dans la salle *(corrigé le 2026-10-24 : les veines de chair recouvraient son panneau)*.
- [ ] **La Caverne en jeu** (`/donjon entrer caverne PETIT|MOYEN|GRAND|GEANT`) : la lumière des blocs de lumière (assez claire ? trop ?), les portes raccordées sans marche ni trou, l'escalier en colimaçon dans les deux sens (demi-marches, palier, échelle par le trou du plafond jusqu'à l'échelle de la trappe au-dessus), les trappes et leur échelle, les bassins sous les trous du plafond, les pentes en demi-marches, les murs `MUR` devant les portes inutiles, l'arrivée au centre de la Gueule.
- [ ] **La Caverne, monstres et coffres** : les Grégane, Rampants et Sac-Vorbace des panneaux trouvent de la place pour apparaître (mousse, racines) ; les coffres des caches et du lac ; la Cuve (Poche + Slimes) ; le Gardien du Cœur devant le cœur de chair.
- [ ] **La Caverne en solo** : `/function donjon:caverne` construit les 42 salles en 2 étapes ; les arbres d'azalée ne perdent pas leurs feuilles, le gravier ne tombe pas, l'eau ne coule pas hors des bassins.
- [ ] **Même graine après un redémarrage** : un run noté (graine + taille) redonne le même donjon une fois le serveur relancé.
- [ ] **Un run avec une vraie Gueule** construite en solo, copiée dans `worlds/donjon_caverne/` et déclarée dans `donjons/liste/caverne.json5` : blocs, panneaux et coffres copiés, Jigsaw remplacés, point d'arrivée correct.
- [ ] **Mort en groupe** : un joueur tombe et revient à la Gueule ; tout le groupe à terre = tout le monde ressort (`groupWipe` = `ECHEC`).
- [ ] **`/donjon rejoindre`** à deux, puis fermeture du run 30 s après le départ du dernier.
- [ ] **Déconnexion dans un run** : on se reconnecte à sa dernière position dans le monde, sans perdre son inventaire.
- [ ] **Le donjon d'essai** (`worlds/donjon_test`) : `/donjon construire test` montre les 19 cubes et la Visu les reconnaît ; ouvert en solo (fichiers `region/` copiés dans un monde superflat), les blocs, Jigsaw et panneaux sont là.
- [ ] **Le générateur en jeu** sur le donjon d'essai : `/donjon entrer test PETIT|MOYEN|GRAND|GEANT`, salles raccordées porte contre porte, chaîne trappe → puits → fond praticable, escalier remontable sur une branche (échafaudage) et qui mène à un étage au-dessus, boucles praticables, pas de retour à la Gueule après deux puits de suite, portes libres bouchées (`MUR` ou blocs), même graine = même donjon, temps de chargement d'un `GEANT`.
- [ ] **Les panneaux en jeu** (`/donjon entrer test`) : Grégane à l'entrée de `salle_combat`, Rampants qui reviennent dans `salle_essaim` (pause hors de la salle, 6 max), coffre de `salle_coffre` (un tirage par joueur, roulette, déjà fouillé), Poche d'Ichon de la `cuve` (points de vie, éclatement, Slimes qui s'arrêtent), Gardien du `coeur`.
- [ ] **Le Slime d'Ichon** : taille, combat, dégâts ; équilibrage de la Cuve (5 s, 8 max).
- [ ] **Coffre à plusieurs** : chacun son tirage, le coffre ne se vide pas pour les autres.
- [ ] **L'outil de salles** dans un vrai monde de construction : `coin1`/`coin2` en visant, `ajouter`, `modifier`, `renommer`, `type`, `retirer`, `aller` ; `donjons/liste/<id>.json5` bien réécrit.
- [ ] **Détection des Jigsaw et des panneaux** : orientation lue (côtés, haut, bas), étiquette du champ « nom », texte des panneaux (format des panneaux de la 26.2).
- [ ] **Visu salles** : arêtes visibles jusqu'à 64 blocs, couleurs par type, portes vertes/rouges avec flèche, sélection en blanc, chevauchements en flammes, noms flottants, barre d'action dans une salle ; pas de ralentissement avec beaucoup de salles.

## Corrections après la première partie à deux (2026-10-28)
- [ ] **Invulnérabilité après un coup** : 5 Grégane autour de soi ne font plus tourner en boucle ; un coup, puis 0,5 s sans coup ni recul de créature (`combat/coups.json5`) ; l'acide et les nuages continuent de mordre.
- [ ] **Godmode** : plus aucune attaque du Gardien ne tue (Fauche, Martèlement, Charge, battement du cœur).
- [ ] **Claqueur** : il mord chaque joueur une seule fois ; un autre joueur peut encore se faire prendre.
- [ ] **Deux Cuves identiques** : crever la Poche de l'une n'arrête pas les Slimes ni la recharge de l'autre.

## Monstres
- [ ] **Dans l'eau** : un monstre qui marche au fond ou nage en surface avance à 40 % de sa vitesse (`bestiaire/commun.json5 → waterSpeedPercent`), puis reprend sa vitesse en sortant.

## Combat — à régler dans l'arène
- [ ] **Souffle et esquive** (`combat/`) : coûts, régénération, épuisement, esquive parfaite.
- [ ] **Garde et Brèche** (`combat/garde.json5`) : la ligne `◆◇ Garde` de l'étiquette (cachée tant qu'elle est intacte, « BRÈCHE » quand elle casse, boss compris), durée de la Brèche.
- [x] **Les monstres flottent** : une Grégane dans le lac ou un bassin de la Caverne remonte, nage vers toi et ressort sur la berge ; le Gardien (`COULE`) marche au fond.
  - *2026-10-25 :* ils flottaient mais s'agitaient sur place sans avancer (le chemin passait par le fond, d'où la berge est inaccessible, et l'eau était refusée par le pathfinder). Le chemin passe maintenant en surface. Vérifié en jeu le 2026-10-25.
- [x] **Les tapis de mousse** (et neige fine, plantes) : les monstres marchent dessus et les traversent, au lieu de s'arrêter au bord.
- [ ] **L'étiquette suit son monstre** : s'éloigner d'un monstre jusqu'à ne plus le voir, puis revenir (aussi à deux joueurs, l'un arrivant après l'autre) — le nom et les cœurs restent au-dessus de lui.
- [x] **L'étiquette disparaît avec son monstre** : tuer d'un coup un monstre du monde (et d'un donjon) en face de toi — plus de nom ni de barre qui flotte à l'endroit de sa mort. *(2026-10-25 : elle restait, le joueur l'ayant reçue avec son monstre n'étant pas compté comme spectateur par Minestom ; corrigé, vérifié en jeu.)*
- [ ] **Les 3 Cercles du Souffle** : Pas-de-Vent, Contre-Taille, Rupture.
- [ ] **Le bestiaire v1** (`bestiaire/`) : Grégane (meute, agrippement), Sac-Vorbace (charge, point faible, fuite), Rampant (essaim).
- [ ] **Builds variés**, une fois qu'il y aura plus de Cercles et d'équipement.
