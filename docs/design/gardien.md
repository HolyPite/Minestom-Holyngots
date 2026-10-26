# Le Gardien du Cœur — fiche de design (jalon 2)

> Statut : **VALIDÉ** le 2026-10-26 (nom l'Ostiaire, Warden, 25 % des dégâts pendant les cordons, Pulsation à 30 %), **codé** le 2026-10-26 (`mmo/mob/boss/`), à tester en jeu (`plan/a-tester.md`). Lore : `Aetheidos/World building/docs/Bestiaire/` (`Anatomie_Donjon.md` §5, `Gestation_des_Monstres.md`).
> Remplace `sunken_guardian`, la doublure actuelle du panneau `[gardien]`.

## Intention

Le critère de fin du jalon 2, c'est « un run de 15 à 20 minutes à 2 ou 3, **avec un boss mémorable** ». Le Gardien est la récompense du run : le moment dont on parle après.

Trois règles :
1. **Tout se lit.** Chaque attaque s'annonce : une posture, un son et une zone au sol. Le joueur qui meurt sait pourquoi, et il fera mieux au prochain essai.
2. **Le combat fait travailler nos outils**, pas les PV du joueur. L'esquive et l'esquive parfaite, la Garde et la Brèche, le Souffle, la frappe en arc et le placement. Un Gardien qui se bat comme un gros zombie, c'est raté.
3. **Ça se joue seul, et c'est mieux à plusieurs.** À plusieurs, on se partage les rôles (tenir le Gardien, couper les cordons), et rien n'est impossible seul.

Durée visée : **3 à 5 minutes** à 2 joueurs bien équipés. Une mort par joueur est normale au premier essai.

---

## 1. Qui il est — *l'Ostiaire*

> Nom proposé : **l'Ostiaire**, « celui qui garde la porte ». On peut en choisir un autre. Le nom générique « le Gardien » reste celui du rôle : chaque biome aura le sien.

Lore : selon la Gestation des Monstres, une masse énorme d'Ichon accumulée dans les profondeurs donne « des créatures complexes et colossales ». L'Ostiaire n'a jamais quitté le Cœur. Il est né de sa sédimentation, et il **reste relié à lui par des cordons de chair** qui le nourrissent. C'est l'organe immunitaire ultime du donjon. Il ne chasse pas : il **protège**.

Ce qu'il raconte au joueur :
- il sort **du sol de chair**, au pied du Cœur, quand on entre dans la salle ;
- au milieu du combat, il **retourne s'ancrer** au Cœur et le donjon le soigne. Il faut **couper les cordons** ;
- quand il est arraché du Cœur, il devient **fou de douleur** (dernière phase) ;
- à sa mort, le Cœur est « à découvert » (la victoire existante).

**Apparence** : un **Warden** à `SCALE` 1,3, avec le nom « l'Ostiaire » en dégradé de mob.
- Le Warden a les postures dont on a besoin : **EMERGING** (il sort du sol), **ROARING** (cri de phase), **SNIFFING** (il choisit sa cible), **DIGGING** (il replonge).
- Son **niveau de colère** (`WardenMeta.setAngerLevel`) accélère le battement lumineux de sa poitrine : on le monte à chaque phase.
- Ses vrilles thoraciques luisantes collent au lore des cordons.
- On **n'utilise aucun de ses pouvoirs vanilla** : pas d'Obscurité, pas d'onde sonique. Tout passe par notre moteur de combat.
- *Alternative* : un Ravageur, plus bestial, mais sans posture d'émergence.

**La salle vit avec lui**, grâce aux *display entities* (blocs et objets affichés, qu'on peut agrandir, tourner et animer en douceur, sans collision) :
- **le Cœur** est un bloc de chair affiché, grand, à moitié enfoncé dans la paroi du fond. Il **bat** : son échelle gonfle puis revient, animée par le client. Il bat plus vite en phase 3, et très fort avant chaque Pulsation ;
- **les cordons** de la phase 2 sont de vraies vrilles : des chaînes de segments affichés entre le Gardien et chaque Nœud ;
- **les vrilles d'attaque** sortent du sol (phase 2, §4) ;
- **les crachats** d'Ichon sont des globules affichés (un bloc de slime réduit) qui volent en cloche.

---

## 2. Le combat en un coup d'œil

```
 100 % ──── PHASE 1 : L'ÉVEIL ──────── 65 % ─ PHASE 2 : L'ANCRAGE ─ cordons coupés ── PHASE 3 : L'ARRACHEMENT ── 0 %
  Il sort du sol, apprend au groupe       Il s'ancre au Cœur, les cordons      Arraché : plus rapide, enchaîne,
  son vocabulaire : Fauche, Martèlement,   le soignent et le protègent ;        charge (à faire percuter les parois),
  Fixation.                               crache l'Ichon, appelle les Rampants  Pulsation du Cœur toutes les 20 s.
```

La **phase 2 ne se termine pas sur un seuil de PV** mais quand le **dernier cordon** est coupé. Le Gardien prend alors une **Brèche longue (8 s)** : c'est la grande ouverture du combat, celle où tout le groupe frappe.

---

## 3. Phase 1 — L'Éveil (100 → 65 % des PV)

**L'entrée** : le premier joueur entre dans le Cœur et la salle s'active, comme aujourd'hui.
- Le sol tremble (son `entity.warden.emerge`) et l'Ostiaire sort du sol, posture EMERGING, invulnérable. L'animation du client dure environ **6,5 s**. On peut la couper plus tôt en repassant debout, si c'est trop long.
- Une **barre de boss** « l'Ostiaire » apparaît pour tous les joueurs du run (§7), avec un titre court : « **L'Ostiaire s'éveille** ».

**Ses attaques** : il en choisit une selon la distance à sa cible, avec un temps de recharge propre à chacune.

| Attaque | Annonce (télégraphe) | Ce qui se passe | La réponse |
|---|---|---|---|
| **Fauche** | Il arme le bras sur 0,9 s (son de souffle grave). Un **cône rouge** de 100° sur 4,5 blocs se dessine au sol devant lui | Gros coup dans le cône, recul fort | **Esquiver sur le côté ou en arrière.** Une esquive *parfaite* dans le cône rend du Souffle et arme la riposte |
| **Martèlement** | Il lève les deux poings sur 1,2 s (son de pierre). Un **cercle** s'affiche sous lui | Il frappe le sol. Une **onde en anneau** s'élargit de 1 à 10 blocs en 1 s, et touche ceux qui sont **au sol** quand elle passe | **Sauter** au passage de l'anneau, ou **esquiver à travers** (invulnérabilité). Reculer ne sert à rien : l'anneau va plus loin |
| **Fixation** | Posture SNIFFING (1 s). Le joueur choisi voit « **L'Ostiaire te fixe** » dans la barre d'action, et un fil de particules le relie au boss | Pendant 8 s, il ne poursuit que lui. Il gagne +15 % de vitesse et sa prochaine Fauche est plus rapide (0,6 s) | Le fixé **kite** (recule, esquive) ; les autres frappent dans le dos. Seul, on survit à la Fixation en gardant son Souffle |

**Coups dans le dos** : une **hitbox de point faible** est accrochée sur son dos (§8, `HitBox`). La frapper inflige **Impact ×1,5**. Ça récompense ceux qui ne sont pas fixés. En Brèche, une seconde hitbox s'ouvre sur sa poitrine luisante (dégâts ×1,5).

**La Garde** : 300 environ. Une Brèche (règle existante) interrompt l'attaque en cours. Dans cette phase, briser sa Garde est **le** moyen de faire de gros dégâts.

---

## 4. Phase 2 — L'Ancrage (à 65 %)

**La transition** :
- Il rugit (posture ROARING, 2 s, invulnérable) et la barre de boss passe au violet.
- Il **recule jusqu'au Cœur**, s'y plaque et des cordons de chair le relient aux parois : des lignes de particules entre lui et chaque **Nœud**.

**Les Nœuds de chair** :
- Il y en a **3, plus 1 par joueur au-delà du premier** (5 à 3 joueurs).
- Ce sont des pustules posées sur les parois du Cœur, à portée de coup.
- **Ce qu'on voit** est un bloc de chair affiché, qui pulse. **Ce qu'on frappe** est une **hitbox** (entité `INTERACTION`, une boîte invisible et frappable) qui relaie le coup à son propriétaire. Le propriétaire est un corps vivant caché qui porte les PV : tout le combat marche donc sans rien changer (dégâts, chiffres flottants, étiquette avec les PV, frappe en arc). Des **blocs barrière** sous le visuel empêchent de le traverser.
- Chacun a ~60 PV et aucune Garde. La frappe en arc en touche deux s'ils sont proches.

**Tant qu'il reste au moins un Nœud** :
- l'Ostiaire est **enraciné** (il ne bouge pas) et ne subit que **25 %** des dégâts ;
- il **regagne 1 % de ses PV max par seconde et par Nœud vivant**. Ça plafonne à 65 % : on ne peut pas tout perdre, mais traîner coûte cher ;
- il attaque à distance :

| Attaque | Annonce | Effet | Réponse |
|---|---|---|---|
| **Crachat d'Ichon** | Gorge gonflée sur 0,8 s, glouglou | Trois globules en cloche vers trois joueurs (ou trois fois le même s'il est seul). À l'impact, une **flaque** de 2 blocs pendant 6 s : −40 % de vitesse et peu de dégâts | Rester mobile, ne pas couper un Nœud debout dans une flaque |
| **Vrille** | Un **cercle** de 1,5 bloc sous un joueur et le sol qui craque (0,9 s) | Une vrille de chair jaillit du sol (segments affichés qui se déplient), projette en l'air, puis se rétracte | Sortir du cercle, ou esquiver à travers. Elle vise surtout celui qui coupe les Nœuds : rester mobile |
| **Appel du Cœur** | Le Cœur bat fort (son `entity.warden.heartbeat` amplifié) | **4 Rampants** sortent des parois, aussi fragiles que d'habitude | La frappe en arc, la Rupture. C'est une pression, pas un mur |
| **Fauche** (de près) | Comme en phase 1 | Pour qui vient frapper l'Ostiaire lui-même | Le Nœud est prioritaire. Aller au contact est un choix |

**À plusieurs**, les rôles viennent tout seuls : un joueur coupe les Nœuds, un autre nettoie les Rampants et attire les crachats. **Seul**, on enchaîne les Nœuds en esquivant les crachats.

**Le dernier Nœud coupé** :
- les cordons claquent (son de corde qui casse et gros éclat de particules) ;
- l'Ostiaire est **arraché du Cœur** : il prend une **Brèche de 8 s** (via `forceBreach`), avec « BRÈCHE » sur l'étiquette et le titre « **Les cordons cèdent !** ». Tout le monde frappe : c'est le meilleur moment du combat ;
- la phase 3 commence à la fin de la Brèche.

---

## 5. Phase 3 — L'Arrachement (jusqu'à la mort)

Arraché du Cœur, il souffre : **+20 % de vitesse**, des télégraphes **25 % plus courts**, et la barre de boss passe au rouge. Il garde la Fauche, le Martèlement et la Fixation, et y ajoute :

| Attaque | Annonce | Effet | Réponse |
|---|---|---|---|
| **Enchaînement** | Comme la Fauche, mais il ne revient pas en garde | Fauche, puis une seconde Fauche dans l'autre sens, puis un Martèlement | Lire les trois annonces, garder **assez de Souffle pour deux esquives** (le Souffle devient la vraie ressource) |
| **Charge de déchirure** | Il gratte le sol 1 s et une **ligne** rouge vers sa cible s'affiche | Il fonce en ligne droite (`ChargeGoal`). S'il **percute une paroi de la géode**, il s'assomme : **Brèche de 4 s** (`wallBreach`, déjà fait pour le Sac-Vorbace) | **Se placer dos à un mur** pour l'y faire foncer, et esquiver au dernier moment. C'est le moment d'adresse de la phase |
| **Pulsation du Cœur** | Toutes les **20 s**, le Cœur (vide) bat trois fois : 3, 2, 1, sur un son et une lumière qui montent | Une onde de la salle entière : 30 % des PV max à ceux qui ne l'esquivent pas | Une **esquive** au moment de l'onde (le troisième battement). Une esquive parfaite donne la riposte. Apprendre le rythme fait la différence |

**Les pièges du Cœur se réveillent** : les Claqueurs et Bulbes du Cœur, posés par panneaux, s'arment en phase 3. Ils ne le sont pas avant, pour qu'on apprenne la salle.

**À sa mort** :
- il s'effondre (posture DIGGING : il replonge dans la chair) ;
- c'est la victoire existante : titre, butin du Cœur, colonne de sortie.

---

## 6. Le Gardien en groupe

- **PV** : `groupe.json5 → difficulty.guardianHealth` existe déjà (×1,6 à 2, etc.), et les Nœuds suivent le nombre de joueurs (§4).
- **La cible** :
  - il choisit sa cible par **menace** : les dégâts et surtout l'**Impact** infligés ces 10 dernières secondes ;
  - la Fixation tombe sur le joueur de plus grande menace, ou au hasard à égalité ;
  - ainsi celui qui casse sa Garde « tient » le boss, et les autres sont libres. Pas de rôle de tank imposé : la menace se lit dans le jeu.
- **Les morts** : les joueurs reviennent à la Gueule comme aujourd'hui. Pour revenir, ils retraversent le Labyrinthe, déjà vidé, donc c'est court.
- **Groupe entier tombé** : si `groupWipe = ECHEC`, le run échoue (règle existante). Avec `GUEULE`, l'Ostiaire **se réinitialise** (PV pleins, phase 1) dès que plus personne n'est dans le Cœur depuis 10 s.
- **Pas d'abus** : il ne quitte pas la salle du Cœur. Si on sort, il revient au centre et se soigne doucement (comme la laisse des zones).

---

## 7. Ce que voit et entend le joueur

- **La barre de boss** (Adventure `BossBar`), pour chaque joueur du run qui est dans le Cœur ou l'a vu :
  - « l'Ostiaire », la jauge des PV et la couleur de la phase (jaune, violet, rouge) ;
  - en phase 2, le nom affiche aussi le compteur « Cordons 3/5 ».
  - La ligne `◆◇ Garde` de l'étiquette reste au-dessus de sa tête (lisible de près).
- **La grammaire des zones** (nouvelle, réutilisable par tous les boss) :
  - les zones de dégâts s'affichent **au sol** en particules `DUST` rouge sombre pendant l'annonce ;
  - elles **s'éclairent** (rouge vif) au moment du coup ;
  - formes : cône, cercle, anneau, ligne.
- **Le son** : chaque attaque a **sa signature**, pour qu'à force on réagisse au son sans regarder. La palette est à ajouter à la DA (§3.6 des sons).
- **Les titres** : seulement aux trois moments forts. L'éveil, les cordons qui cèdent, l'arrachement, puis la victoire existante.

---

## 8. Comment c'est construit (technique)

L'idée : un **petit moteur de boss réutilisable**, pour que le Gardien du prochain biome soit surtout un nouveau fichier, pas un nouveau système.

| Élément | Rôle |
|---|---|
| `mmo/mob/boss/BossScript` | Déclaratif, comme `MobArchetype` : une liste de **phases** (`BossPhase` : condition d'entrée — seuil de PV ou événement — transition, attaques pondérées, modificateurs de vitesse ou de télégraphe), plus les hooks. |
| `mmo/mob/boss/BossAttack` | Une attaque = **annonce** (durée, posture, son, zone) → **coup** → **récupération**, avec portée min/max et recharge. Bibliothèque de départ : `Fauche` (cône), `Martelement` (anneau), `Fixation`, `Crachat` (projectiles + flaque), `Appel` (invocation), `Charge` (réutilise `ChargeGoal`), `Pulsation` (onde de salle). |
| `mmo/mob/boss/BossGoal` | Le goal d'IA qui joue le script : choisit l'attaque, passe les phases, respecte la Brèche (qui interrompt l'annonce en cours). |
| `mmo/mob/boss/TelegraphFx` | Dessine les zones au sol (cône, cercle, anneau, ligne) pour les joueurs proches. En particules d'abord. Si ce n'est pas assez lisible, avec des **plaques affichées** (un bloc de verre teinté rouge, aplati au sol, qui s'agrandit pendant l'annonce). |
| `mmo/mob/boss/fx/` | Les **pièces affichées** réutilisables, toutes à base de display entities : `Pulse` (un bloc qui bat : le Cœur, les Nœuds), `Tendril` (une chaîne de segments entre deux points, qui se tend, ondule et casse : cordons, vrilles), `DisplayProjectile` (un objet ou bloc affiché que le serveur déplace pas à pas, avec ses propres collisions et dégâts : crachats, et plus tard d'autres boss), `HitBox` (une entité `INTERACTION` de taille choisie, accrochée à un visuel ou à un mob, qui **relaie** chaque coup à un propriétaire vivant avec un multiplicateur de dégâts et d'Impact : points faibles d'un boss, Nœuds, Cœur, Poche d'Ichon), `SolidBox` (des blocs barrière posés et retirés sous un visuel fixe, pour qu'on ne le traverse pas). |
| `mmo/mob/boss/BossThreat` | Menace par joueur (dégâts, Impact ×3), avec une décroissance sur 10 s. |
| `mmo/mob/boss/BossBarService` | La barre de boss par run : nom, PV, couleur de phase, compteur. |
| `archetypes/gardiens/Ostiaire` | L'archétype Warden et son `BossScript`. Le panneau devient `[gardien] ostiaire`. |
| Les Nœuds | Posés sur des panneaux **`[ancre]`** dans le Cœur (nouveau marqueur), sinon tirés sur les parois libres de la salle. `CaverneWorldGenerator` en pose 5 dans la géode. |
| `config/gardiens.json5` | `GardienTuning` : par boss, les PV, la Garde, les seuils, et pour chaque attaque son annonce, ses dégâts, son rayon et sa recharge. Rechargeable avec `/reloadconfig` pour les **prochaines** apparitions. Valeurs en enums quand il y a un choix (`ResetMode`, `TargetMode`…). |
| Tests | `/spawnmob ostiaire` hors donjon (pour régler les attaques sans faire un run), et `/donjon entrer caverne` pour le vrai combat. |

Les postures du Warden passent par `setPose` (EMERGING, ROARING, SNIFFING, DIGGING), et les coups par le statut d'attaque.

### 8 bis. Faisabilité dans Minestom (vérifiée dans le code de la version 2026.10.07)

| Besoin | Dans Minestom | Verdict |
|---|---|---|
| Postures du Warden | `EntityPose` a `ROARING`, `SNIFFING`, `EMERGING`, `DIGGING`, `setPose` les envoie au client | ✅ L'animation est jouée par le client avec sa durée vanilla : on cale nos annonces dessus, on ne la choisit pas |
| Animation d'attaque, vrilles du Warden | `triggerStatus(4)` (attaque) et `61` (vrilles) : ce ne sont pas des constantes Minestom, mais le client vanilla les comprend | ✅ À confirmer en jeu, c'est un octet à envoyer |
| Battement de la poitrine | `WardenMeta.setAngerLevel` | ✅ |
| Gardien agrandi | L'attribut `SCALE` grossit le modèle et la hitbox **côté client** ; **le serveur ne grossit pas sa boîte** | ⚠️ On agrandit nous-mêmes sa `BoundingBox` (sinon le serveur peut refuser un coup de loin : le contrôle de portée mesure la distance à la boîte du serveur). Le Cœur fait 27×17×27, avec 6 blocs de hauteur libre : assez pour un Warden de 3,8 blocs |
| Blocs et objets affichés | `BlockDisplayMeta`, `ItemDisplayMeta` : bloc ou objet, `scale`, `translation`, rotations (quaternions), luminosité, lueur colorée | ✅ Déjà utilisés (pierres de résurrection, étiquettes en `TextDisplay`) |
| Animation douce | `setTransformationInterpolationDuration` et `StartDelta` (le client interpole l'échelle et la rotation), `setPosRotInterpolationDuration` (déplacements lissés) | ✅ Le battement du Cœur et le dépli d'une vrille sont **calculés par le client**. Le serveur n'envoie qu'un début et une fin : très peu de paquets |
| Hitbox d'un objet affiché, points faibles | Une display n'a pas de hitbox, mais l'entité `INTERACTION` en est une : boîte invisible de largeur et hauteur choisies, que le client vise et frappe. Frapper n'importe quelle entité déclenche `EntityAttackEvent` (`UseEntityListener`) | ✅ `HitBox` relaie le coup à un propriétaire vivant (notre combat ne connaît que les entités vivantes). Limite : la boîte est droite, à base carrée, sans rotation ; une forme longue se fait avec plusieurs boîtes |
| Collision qui bloque le joueur | Le client gère son propre mouvement et ne se cogne qu'à des blocs (ou à des entités solides comme le shulker) | ✅ Décor fixe : blocs barrière sous le visuel (`SolidBox`). Obstacle mobile : un shulker invisible déplacé, possible mais pas nécessaire ici |
| Collision côté serveur (touches) | `BoundingBox`, `CollisionUtils` | ✅ Crachats, vrilles, anneau : nos tests de boîtes et de formes simples |
| Projectiles affichés | Aucun moteur de projectile pour les displays, mais une display se déplace comme toute entité | ✅ `DisplayProjectile` : le serveur avance le globule à chaque tick, teste le sol et les joueurs (nos propres collisions), le client lisse le trajet |
| Barre de boss | Adventure `BossBar` (`player.showBossBar`) | ✅ Natif |
| Zones au sol | Particules `DUST` colorées (déjà dans la Visu salles), ou plaques affichées | ✅ |
| Charge contre les murs | `ChargeGoal` avec `wallBreach` (Sac-Vorbace) | ✅ Déjà fait |
| Brèche forcée | `StabilityManager.forceBreach` | ✅ Déjà fait |

**Les deux limites à garder en tête** :
- **les displays n'ont ni hitbox ni collision par eux-mêmes** : on leur en donne (hitbox `INTERACTION`, blocs barrière), et les touches (crachat, vrille, anneau) sont calculées par nos soins avec des formes simples (sphère, cylindre, cône) ;
- **les animations vanilla du Warden ont leur durée fixe** : on adapte les annonces à elles, pas l'inverse.

Rien de bloquant.

---

### 8 ter. Ce qui est codé (2026-10-26)

- **Le moteur** `mmo/mob/boss/` : `BossService` (un combat par boss vivant, mis à jour à chaque tick, menace = dégâts + Impact × `threatImpactWeight` sur `threatSeconds`), `BossFight` (phases, attaque en cours, cible, Fixation, barre de boss, verrou invulnérable des transitions, enracinement, part des dégâts subis, réinitialisation quand la salle se vide), `BossPhase` (attaques, `until`, `attackWhen`, `chaseWhen`, bonus de vitesse, durée des annonces), `BossScript`, `BossAttack`, `BossArena`.
- **Les attaques** `attack/` : `Sweep` (Fauche), `Slam` (Martèlement), `Fixate`, `Spit` (Crachat + flaque), `Eruption` (Vrille), `Summon` (Appel), `Charge`, `Combo` (Enchaînement).
- **Les pièces** `fx/` : `Telegraph` (cône, disque, anneau, ligne en particules), `Displays`, `Pulse`, `Tendril`, `DisplayProjectile`, `Puddle`, `HitBox`. `SolidBox` (blocs barrière) n'a pas été nécessaire : les Nœuds sont sur les parois, au-dessus des têtes, et le Cœur est dans le mur.
- **L'Ostiaire** : `archetypes/gardiens/OstiaireMob` + `ostiaire/OstiaireScript` (3 phases), `FleshNode`, `HeartPulse`. Valeurs : `config/gardiens.json5`.
- **Le donjon** : panneaux `[gardien] ostiaire`, `[ancre] coeur`, `[ancre] noeud` (`guides/panneaux-donjon.md`) ; les pièges du Cœur attendent la phase 3 ; la Caverne a été régénérée avec 5 ancres de Nœud et 2 Claqueurs dans le Cœur.

---

## 9. Hors de cette fiche (Parking ou plus tard)

- Le butin propre au Gardien (un « Éclat d'Ostiaire », un Cercle garanti) : c'est la **tâche 7**, le butin du donjon.
- Un mode difficile ou des affixes, un Gardien qui « apprend » de ses défaites (les vieux donjons adaptatifs du lore) : excellent pour les rangs supérieurs, pas pour le jalon 2.
- Le Gardien de chaque nouveau biome : il réutilisera le moteur de §8.
- **La Poche d'Ichon en display** (idée de HolyPite) : la source de la Cuve devient un bloc affiché qui pulse dans la fosse de mucus, avec une `HitBox` dessus. C'est ce qu'il faut « tuer ». Elle remplace le magma cube actuel et réutilise `Pulse` et `HitBox`. Même idée pour les **Chrysalides** du lore. À faire juste après le Gardien.

---

## 10. Questions pour toi

1. **Le nom** : l'Ostiaire te va, ou tu en veux un autre ?
2. **L'apparence** : Warden agrandi (postures d'émergence, vrilles) ou Ravageur ?
3. **La phase 2** : réduction des dégâts à 25 % pendant les cordons, ou invulnérable totale (plus lisible, mais il faut alors absolument couper les Nœuds) ?
4. **La Pulsation** à 30 % des PV max : trop punitive pour un premier boss ?
