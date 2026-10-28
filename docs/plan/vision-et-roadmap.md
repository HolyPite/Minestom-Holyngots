# Vision & Roadmap — Holyngots

> **Statut : VALIDÉ le 2026-10-13.** Ce document remplace l'approche « ajout par ajout ».
> Toute nouvelle fonctionnalité doit pouvoir se rattacher à un jalon ci-dessous ; sinon elle va au
> **Parking** (§7). Une fois validé, ce document fait foi et on le tient à jour à chaque jalon terminé.
>
> Univers de référence : *Aetheidos* (`C:\Personnel\Fat projet\Aetheidos`) — on y puise, on n'est pas
> obligé de tout utiliser.
>
> Dernière mise à jour : 2026-10-12.

---

## 1. Contraintes réelles (le cadre)

| Contrainte | Conséquence sur le plan |
|---|---|
| **Dev solo** (+ Claude), plus de builders | Le monde doit être **généré** ou **assemblé** à partir de petites pièces. Pas de grande map faite à la main. |
| **Temps irrégulier** (thèse, soirées) | Des jalons **courts**, découpés en tâches de 1 à 2 h. Chaque jalon se termine par quelque chose de **jouable**, pas par du code invisible. |
| **Public : amis, puis petite communauté (10-20)** | Fichiers JSON, pas de base de données. Un seul serveur. La profondeur passe avant le volume. |
| **Majoritairement solo, donjons en groupe** | Le monde ouvert se fait en solo. Les donjons s'adaptent de 1 à 4 joueurs, mais sont **pensés** pour 2 à 4. |

---

## 2. Le pitch

> **An 550 de la Reconquête.** Tu débarques sur le *Vaste*, le continent rongé par les **Donjons
> Vivants** : des organismes souterrains qui synthétisent des monstres pour se nourrir. Inscrit à la
> **Guilde des Aventuriers** d'une tête de pont de l'Alliance, tu élagues les donjons, tu graves des
> **Cercles** sur des cristaux d'Éther pour forger ton propre style de combat, et tu gravis les
> rangs de **G** à **S**.

Pourquoi ça colle à l'existant :
- **Les Donjons Vivants** ont une anatomie (Gueule → Labyrinthe → Cuve à Ichon → Estomac → Cœur gardé). C'est un **plan de donjon tout prêt**, et le « labyrinthe sans logique apparente » justifie un donjon **généré de façon procédurale**.
- **La magie des Cercles pré-gravés** (« Incantation Fixe », 90 % des combattants) est *exactement* le système de gemmes. Une gemme devient **un Cercle gravé sur un cristal**, et la fusion devient la regravure sur un cristal plus pur.
- **Le Souffle** (la magie coûte de l'énergie vitale, comme un sprint) donne enfin un rôle à l'endurance.
- **Les Cristaux d'Éther** (plus purs près du Cœur) sont le catalyseur de fusion déjà prévu dans le design des gemmes.
- **Les rangs G→S + la guilde** viennent du design existant, et l'Alliance (« primes de donjon », paradis des aventuriers) en est le cadre naturel.

---

## 3. Les 4 piliers

Toute fonctionnalité doit servir au moins un pilier. Sinon, elle va au Parking.

1. **Un combat d'action exigeant.** Timing (déjà en place : `HitQuality`), esquive, gestion du Souffle, et des ennemis aux comportements lisibles (avertissements visuels, points faibles).
2. **Les Donjons Vivants, contenu-roi.** Instanciés, générés à partir de salles faites main, avec un Gardien au Cœur. C'est la source principale de puissance (Cercles, cristaux).
3. **Une progression d'aventurier.** Réputation → rangs G→S → rituels (slots de Cercles et stats de base). On **supprime XP et niveaux**.
4. **Un monde qui raconte.** Les monstres de surface sont des *Collecteurs* liés à un donjon. Le lore explique ce que fait le joueur et pourquoi.

### La boucle de jeu (ce que fait un joueur pendant une session)

```
Enclave (hub) ──► Tableau de missions (choisir 2-3 missions)
     ▲                       │
     │                       ▼
Fusion / vente /     Terres de Pénombre (solo) : Collecteurs, matériaux,
rituel de rang  ◄──   repérage de la Gueule d'un donjon
     ▲                       │
     │                       ▼
     └──── butin ◄──── Donjon Vivant (groupe) : Labyrinthe → Cuve → Cœur + Gardien
```

---

## 4. Revue critique de l'existant : garder, refondre, supprimer

### ✅ On garde (solide)
- Le **moteur de combat** (`CombatEngine`, timing, crit, stabilité, retours visuels et sonores). C'est la meilleure partie du projet.
- L'**IA des mobs** (`MobAi`, attaques télégraphiées, déplacement en groupe, aggro, laisse de zone).
- **Le système de gemmes** : la mécanique reste, seul l'habillage change (→ Cercles).
- La **mort et le respawn**, le **scoreboard**, le **panneau admin**, les **dialogues PNJ** (API native) et la **direction artistique**.
- Les **quêtes** côté moteur (objectifs, étapes, répétables). C'est le contenu qu'on refait.

### 🔁 On refond
| Quoi | Pourquoi | Vers quoi |
|---|---|---|
| Gemmes → **Cercles gravés** | Ancrage dans le lore | Renommage et lore, mécanique identique |
| Endurance → **Souffle** | Aujourd'hui elle ne sert à rien et écrase la barre d'XP | Ressource partagée entre **esquive** et **Cercles actifs**, avec des paliers d'épuisement (malus sous 25 %). On doit choisir : esquiver ou lancer. |
| 4 mondes (game1/2, build1/2) | Doublon sans raison de gameplay | **1 monde persistant** (enclave + Terres de Pénombre) + **donjons instanciés à la demande**. Le monde de build devient local au dev. |
| Bestiaire actuel (bandits, knight zombie, sunken guardian, trident…) | Générique, hors lore | Le bestiaire d'Aetheidos : **Gréganes** (meute, lâches quand seuls), **Sac-Vorbace** (fuit quand sa poche est pleine, point faible : la poche), **Rampants** (essaims), **Claqueur** / **Bulbe Aigre** (pièges-blocs), un **Gardien** (boss). On garde les **bandits** en pillards humains des Terres de Pénombre. On réutilise la technique d'IA. Les mobs actuels sont **conservés** dans `archetypes/legacy/` (toujours enregistrés et invocables par `/spawnmob`, mais retirés des zones) : ils servent de mémoire de ce qui a été fait et de ce qui est faisable. |
| Positions en dur dans le code (PNJ, zones, pierres) | Il faut recompiler pour déplacer un PNJ | **Comportements en Java, positions en JSON**, posées en jeu avec un outil admin (`/poi`). |
| Menu dans le livre de recettes | Visible seulement inventaire ouvert | À garder pour l'instant, à revoir au jalon 3. |

### ❌ On supprime
- **XP et niveaux** (`PlayerData.level/experience`, `grantExperience`, toasts de niveau) → **remplacés** par la réputation au jalon 3, pas supprimés avant, car le `requiredLevel` des quêtes deviendra un verrou de rang.
- **L'arbre de compétences en advancements** (`mmo/dev/advancementui`, 14 classes, plus son ouverture automatique au spawn) : une démo sans rôle dans le design.
- **`BookGuiManager`** (ancien dialogue), **`CombatTags`**, **`Explosions`**, **`Tables`**, **`utils/List`**, **`MobRiderConfig`** (stocké, jamais utilisé).
- **Les pouvoirs à potions** (`FrenzyPower`, `BulwarkShieldPower`), qui n'ont aucun effet dans le moteur.
- **Le contenu de test** : quêtes `Try`, `SpeedTrial`, `TheGrandTour`…, la zone `projectile_range`, l'arme admin en récompense. Ce qui sert encore au dev part derrière un mode dev.

> **Méthode de suppression** : avant de supprimer, on pose un tag git `archive/pre-jalon-0`. Le code supprimé reste récupérable à tout moment (`git show archive/pre-jalon-0:<chemin>`) et `docs/archive/code-retire.md` liste ce qui a été retiré et pourquoi. Le code mort laissé dans les sources coûte cher : il doit compiler à chaque montée de version, ClassGraph le scanne, et il brouille les recherches.

---

## 5. Stratégie de monde (dev solo)

| Espace | Méthode |
|---|---|
| **Terres de Pénombre** (monde ouvert) | **Génération procédurale** dans Minestom (un `Generator` à base de bruit : relief, biomes, ruines de l'Âge d'Or posées comme structures). Le monde est infini et cohérent sans builder. |
| **L'Enclave** (hub) | **Un seul lieu fait main**, petit (place, guilde, forge, port), éventuellement à partir de schematics libres de droits. Collé dans le monde généré. |
| **Donjons Vivants** | **Assemblage procédural de salles faites main** : on construit une fois 10 à 15 salles types (couloir, carrefour, Cuve, Estomac, salle du Cœur), et un générateur les assemble selon l'anatomie du lore. Chaque run est différent. |

Une salle de donjon se construit en 15 à 30 minutes. C'est ce qui rend le contenu soutenable seul.

---

## 6. Les jalons

Chaque jalon a un **critère de fin jouable**. On n'en commence pas un nouveau tant que le précédent n'est pas atteint. Pas de dates : le rythme suit ta disponibilité.

### Jalon 0 — Assainir *(petit)*
- [x] Commit isolé de la montée de version Minestom 26.2 (+ normalisation des fins de ligne, `.gitattributes`).
- [x] Permissions : `config/admins.json` (`AdminRegistry`), commandes dev et panneau admin réservés aux admins.
- [x] Spawn déterministe, retour dans le *dernier monde* du joueur, messages corrompus de `TeleportUtils` → logs.
- [x] Tag `archive/pre-jalon-0`, suppressions du §4 (arbre advancements, code mort, potions, contenu de test), `docs/archive/code-retire.md`.
- [x] Modèle de branches : `master` stable + une branche par jalon (`jalon-N/<nom>`).
- [x] Mise à jour de CLAUDE.md.

**Critère de fin :** un serveur propre, sans contenu de test, que seul un admin peut casser.

### Jalon 1 — Le combat qu'on a envie de rejouer
- [x] **Souffle** : ressource, barre dédiée, esquive (dash court, i-frames brèves), coût des Cercles actifs (selon leur Source), paliers d'épuisement. *(à régler dans l'arène)*
- [x] Cercles : renommage et lore des 6 gemmes existantes.
- [x] 2 ou 3 nouveaux Cercles qui exploitent le Souffle : Pas-de-Vent, Contre-Taille, Rupture. *(à équilibrer dans l'arène)*
- [x] **Garde** (ex-Stabilité) : lisible sans barre, Brèche qui immobilise et expose, barre de boss pour les Gardiens. Voir `design/combat/garde.md`.
- [x] Bestiaire v1 : **Grégane** (meute), **Sac-Vorbace** (point faible, fuite), **Rampant** (essaim).
- [x] Arène de test : la Fosse de la Guilde (`/arene`), vagues en boucle, voir `design/arene.md`.

**Critère de fin :** 10 minutes de combat dans l'arène, avec un pote, et vous avez envie de recommencer.

> *2026-10-23* : critère **reporté** (pas encore de séance à plusieurs, ni assez d'équipement varié). On avance au jalon 2 ; les vérifications en attente sont listées dans `docs/plan/a-tester.md`.

### Jalon 2 — Le premier Donjon Vivant
- [x] Système d'instances de donjon (création à la demande, fermeture à la fin, sortie et mort). *(2026-10-23 — `design/donjon.md` §7 tâche 1)*
- [ ] Générateur par assemblage de salles + 10 à 15 salles construites. *(Générateur fait le 2026-10-23, testé sur le donjon d'essai ; restent les salles de la Caverne.)*
- [x] Symbiotes-pièges (Claqueur, Bulbe Aigre) et un **Gardien** (boss à phases) *(pièges le 2026-10-24 ; l'Ostiaire et le moteur de boss codés le 2026-10-26, `design/gardien.md`, à tester en jeu)*.
- [x] **Groupe** (invitation, entrée commune, difficulté adaptée de 1 à 4 joueurs) *(codé le 2026-10-25, `design/groupe.md` ; difficulté à peaufiner, à tester à plusieurs)*.
- [ ] Butin : cristaux d'Éther (puretés), Cercles (premiers drops), artefacts. *(Équipement de base : catalogue de 30 armes et 60 pièces d'armure + potions de soin, le 2026-10-28, `design/equipement.md`.)*

**Critère de fin :** un run de 15 à 20 minutes à 2 ou 3, avec un boss mémorable.

### Jalon 3 — L'Enclave et la Guilde
- [ ] Hub (un seul lieu construit) + outil `/poi` (positions en JSON).
- [ ] **Réputation + rangs G et F** (remplace XP/niveaux et `requiredLevel`), inscription = **rite d'initiation**, premier **rituel** (F).
- [ ] **Tableau de missions** (4 types : élagage, récolte, prime sur un Gardien, exploration).
- [ ] **Fusion** des Cercles (3 + cristal d'Éther).
- [ ] PNJ réécrits dans le lore (maître de guilde, graveur de Cercles, marchand de l'Alliance).

**Critère de fin :** de l'inscription au rang F, la boucle §3 tourne entièrement.

### Jalon 4 — Les Terres de Pénombre → **Tranche verticale complète**
- [ ] Générateur de terrain (relief, 1 ou 2 biomes, ruines).
- [ ] Collecteurs liés à leur donjon (zone d'influence), Gueules de donjon visibles dans le monde.
- [ ] Bandits pillards, ressources récoltables pour les missions.
- [ ] Une **chaîne d'accueil** : l'arrivée au port, l'inscription, la première mission, le premier donjon.

**Critère de fin : une session de playtest d'1 à 2 h avec des amis, qui découvrent le jeu sans explication.**

### Après la tranche verticale
On corrige selon les retours du playtest, *puis* on **duplique le modèle** : nouveaux biomes de donjon (volcanique, glacial…), rangs E et D, nouveaux rituels, Errants, Cultes Symbiotiques. Chaque extension réutilise des systèmes existants au lieu d'en créer.

---

## 7. Parking (bonnes idées, *pas maintenant*)

Métiers et artisanat · économie entre joueurs, hôtel des ventes · PvP · réputation par faction (Imperium / Synode / Alliance) · housing · synergies de Cercles · Zones de Résonance / Distorsion (des modificateurs magiques de zone, excellente idée pour plus tard) · incantation libre (tracer un Cercle) · base de données · donjons qui grandissent si on ne les élague pas (monde persistant réactif) · roue de butin en 3D (objets flottants qui tournent au-dessus du joueur, visible des autres — pour les gros paliers ou les boss ; la roulette en coffre passe d'abord) · rotation des salles de donjon (0/90/180/270°, en tournant aussi escaliers, torches… — ×4 de variété ; en v1 on met des portes sur plusieurs côtés) · boucles dans le donjon (deux chemins qui se rejoignent) · **à repenser avant le jalon 3 : l'activation des Cercles actifs** (aujourd'hui les dernières cases de la barre, qui la rendent moins utilisable ; *2026-10-28*). Accroupi + touche 1 à 6 est écarté : pas assez fluide en combat. HolyPite préférerait un bouton de souris + touche 1 à 6. À vérifier : le serveur ne voit pas qu'un bouton de souris est maintenu, il ne voit que le clic.

Une idée entre au plan seulement si elle sert un pilier **et** le jalon en cours.

---

## 8. Décisions prises (2026-10-13)

1. **Cercles / Souffle** : adopté. Les gemmes deviennent des Cercles gravés, l'endurance devient le Souffle.
2. **Monnaie** : on garde les **4 pièces** (PC/PA/PO/PV). Les **cristaux d'Éther** sont une ressource à part (catalyseur de fusion), qui pourra devenir une **monnaie premium** si on monétise un jour le serveur.
3. **Nom** : **Holyngots** pour l'instant.
4. **Anciens mobs** : conservés dans `archetypes/legacy/` (voir §4).
5. **Ordre des jalons** : validé. On attaque par le combat (jalon 1) juste après l'assainissement (jalon 0).
