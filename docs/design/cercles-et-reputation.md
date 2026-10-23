# Système de Joyaux & Réputation — Design

> **Jalon 1 (2026-10-13)** : les « joyaux » s'appellent désormais **Cercles** en jeu (lore Aetheidos), et chaque Cercle actif a une **Source** (Volonté / Ancre / Ambiant) — voir `design/combat/souffle-esquive.md`. Le reste du document garde l'ancien terme.

> **Statut : design validé — MVP joyaux (Phases 1–4) implémenté dans `mmo/gem/`.** Concerne l'équipement, les effets passifs/actifs, l'activation des actifs (sans modificateur : les `n` touches de droite de la hotbar = tes `n` actifs, l'arme reste en main) et l'anti-swap hors-combat. **Pas encore construit** : fusion, acquisition (drops), effets scalés par rareté, et toute la piste réputation/rangs/rituels (les slots sont câblés à 8 débloqués). Les sections marquées *À trancher* restent ouvertes.
>
> Dernière mise à jour : 2026-05-24.

---

## 1. Vision

Remplacer un système de classes figées par une **double progression** :

- **Puissance** — des **joyaux de compétences** (objets équipables, fusionnables) qui constituent tout ton toolkit. C'est ce que tu peux *faire*.
- **Progression** — une **réputation** auprès d'une guilde d'aventuriers, qui te fait monter en **rang** (G → S). C'est ce que tu as le *droit* de faire et de porter.

Les deux pistes se rejoignent dans les **rituels** : monter en rang débloque des slots de joyaux et de la puissance brute. Ta réputation décide *combien* tu peux porter ; tes joyaux décident *quoi*.

Le tout s'inspire de la fantasy d'aventurier des webtoons médiévaux-fantastiques (rangs en lettres, éveils, examens de promotion).

---

## 2. Les deux piliers en un coup d'œil

| | Puissance (Joyaux) | Progression (Réputation / Rangs) |
|---|---|---|
| **Unité** | Joyaux équipés | Rang G → S (+ sous-tiers) |
| **Source** | Donjons (binge), drops rares, quêtes | Toute action (missions = voie efficace) |
| **Rythme** | Rapide, sans limite de temps réel | Mêlé : régulier via missions, lent via combat |
| **Sert** | Ta force de combat à l'instant T | L'accès au contenu + la puissance de base |
| **Profil joueur** | Le hardcore qui farme | Le régulier qui revient chaque jour |

L'objectif de ce découpage : servir le binge-player *et* le casual sans frustrer ni l'un ni l'autre.

---

## 3. Joyaux de compétences (puissance)

### 3.1 Types

Deux types seulement :

- **Actif** — compétence déclenchée explicitement par le joueur, avec cooldown.
- **Passif** — effet permanent tant que le joyau est équipé. Un passif peut porter une **condition d'activation** (« sous 30 % HP », « 10 % de chance on-hit ») — ce n'est *pas* un troisième type, juste une propriété du passif (techniquement portée par un `SkillTrigger`).

### 3.2 Slots & équipement

**8 slots** au total, répartis pour cadrer les builds sans les étouffer :

| Slots | Type accepté |
|---|---|
| 2 | Actif uniquement |
| 2 | Passif uniquement |
| 4 | Libre (Actif ou Passif) |

Les slots spécialisés garantissent un minimum de chaque archétype ; les 4 Libres laissent la liberté d'expression (un build full-actifs ou full-passifs reste possible — c'est assumé).

**UI dédiée** — un coffre **2×9** :

```
[T][🟥][🟥][🟦][🟦][🟨][🟨][🟨][🟨]   ← ligne 1 : en-têtes colorés (type de chaque slot)
[i][ A ][ A ][ P ][ P ][ L ][ L ][ L ][ L ]   ← ligne 2 : les 8 slots d'équipement
```

- Code couleur : 🟥 Actif / 🟦 Passif / 🟨 Libre. Lisible d'un coup d'œil (convention `TextStyles.*Inv` déjà utilisée par ShopGui / AdminPanelGui).
- Les joyaux *transportés* (pas équipés) vivent dans l'inventaire normal, comme n'importe quel `GameItem`.

### 3.3 Raretés & amélioration

5 paliers, alignés sur l'enum `Rarity` existant (Commun → Légendaire).

**Rythme d'amélioration « β » — alternance qualitative :**

| Transition | Effet |
|---|---|
| Commun → Peu commun | **Boost de stats** (mais costaud : −30 % CD, ×2 portée, etc.) |
| Peu commun → Rare | **Nouvel effet** ajouté |
| Rare → Épique | **Boost de stats** costaud |
| Épique → Légendaire | **Nouvel effet** ajouté |

Principe : un upgrade ne doit jamais être un simple « +5 % ». Soit la rareté change *le ressenti* du joyau (un dash 2× plus rapide), soit elle change *sa nature* (un dash qui devient invulnérable, puis qui déclenche un AOE à l'arrivée). C'est ce qui rend la fusion désirable.

> Exemple — **Dash** :
> - *Commun* : dash 5 blocs.
> - *Rare* : + invulnérabilité pendant le dash.
> - *Légendaire* : + AOE de dégâts à l'arrivée.

### 3.4 Fusion

- **3 joyaux (rareté n) + 1 catalyste → 1 joyau (rareté n+1).**
- **3 identiques** → le même joyau, rareté supérieure.
- **3 différents** → un joyau supérieur tiré **parmi ces 3** (pool restreinte, *pas* aléatoire global — on évite le regret « j'ai perdu 3 joyaux pour un truc dont je ne veux pas »).
- Les joyaux gagnent aussi **lentement** en grade via l'usage — mais bien moins efficace que la fusion (fallback pour les joyaux auxquels on est attaché).
- Le **catalyste** est le vrai régulateur de rythme : sa rareté détermine le tier de fusion, et il s'obtient via les missions répétables de la guilde (voir §4).

### 3.5 Acquisition

| Source | Ce qu'on y trouve |
|---|---|
| **Donjons** | Joyaux (source principale, *binge-friendly*) |
| **Mobs** | Joyaux — chance **extrêmement** faible |
| **Quêtes & quêtes de PNJ** | Joyaux, en récompense |
| **Missions répétables de guilde** | **Catalystes de fusion** (gated par rang) |

### 3.6 Anti-swap

On empêche le changement de joyaux abusif en combat **sans** mécanique lourde (pas d'autel obligatoire, pas de channel de 20 s) :

- **Swap libre uniquement hors-combat** : aucun dégât reçu depuis 8 s (signal `DamageTracker.getLastDamageTimestamp`, déjà utilisé par `HpRegenService`).
- La friction naturelle d'ouvrir l'UI dédiée fait le reste.

Tu peux donc te préparer devant un donjon, mais pas tricher en plein combat.

### 3.7 Équilibrage : incompatibilités

Pas de matrice d'exclusion hard-codée (« X interdit Y ») — ça vieillit mal et c'est arbitraire pour le joueur. À la place : **diminishing returns** par famille d'effet. Le 2ᵉ joyau de soin rend ~60 % de son effet, le 3ᵉ ~30 %, etc. Naturel, scalable, et ça nerf les builds full-régé / full-armor sans interdire l'expérimentation.

### 3.8 Synergies — *À trancher*

Idée : certaines combinaisons créent un effet spécial (ex. Dash + Slash équipés → le dash déclenche un slash automatique à l'arrivée). Modèle non décidé : émergent (auto-détecté dès que les deux sont équipés) vs explicite (recette / slot de synergie). **Parqué.**

---

## 4. Réputation & rangs (progression)

### 4.1 Réputation

Remplace l'XP. Gagnée par **toute action d'aventurier** : missions de guilde (voie la plus efficace), mais aussi mobs tués, donjons complétés, quêtes de PNJ. Philosophie : *chaque action compte*. Conséquence assumée : un farmeur peut monter en rang sans faire les missions — elles restent la voie rapide, pas la voie exclusive.

### 4.2 Rangs & sous-tiers

Remplace les niveaux. **Grades en lettres : G / F / E / D / C / B / A / S** (SS / SSS réservés pour une extension future). Chaque rang possède des **sous-tiers** (ex. F3 → F2 → F1) pour un scaling fluide.

> Note : mécaniquement, « rang + sous-tier » est une courbe de niveaux réhabillée. La différence tient à la **source** (réputation, pas XP de farm) et au **gating** (l'accès au contenu suit le rang). On garde les avantages d'une courbe propre avec l'habillage d'une fantasy d'aventurier.

### 4.3 La guilde & le tableau de missions

**Une seule guilde** (institution PNJ). Un **tableau de missions** propose des quêtes répétables (journalières / hebdomadaires). Plus ta réputation est haute :

- plus tu débloques de missions **difficiles**,
- dans des **zones dures d'accès**,
- avec des **récompenses de plus en plus intéressantes** (dont les catalystes de fusion de haut tier).

Garde-fous anti-corvée : **variété** des missions (kill, escorte, exploration, livraison, énigme — pas que « tue 20 zombies ») et **choix** (le board propose 5-6 missions, le joueur en prend 2-3 ; pas de FOMO à tout compléter).

### 4.4 Gating de zone

**Mou.** Un joueur peut entrer dans une zone au-dessus de son rang, mais les mobs (difficulté **fixe par zone**) l'y démolissent. Récompense le courage et le skill, sans mur artificiel.

### 4.5 Mort

**Aucune perte de stuff.** La mort coûte du *temps* (le flow de respawn 5 s déjà en place via `PlayerDeathService`), pas du matériel. MMO accessible et peu punitif.

---

## 5. Rituels — le pont entre les deux pistes

C'est le mécanisme qui convertit le rang (réputation) en puissance mécanique.

### 5.1 Concept

À chaque montée de rang, l'aventurier accomplit un **rituel** : une **épreuve de promotion** à passer (donjon-test / examen), pas un déblocage automatique. Réussir un rituel donne :

1. **+1 slot de joyau** (8 rangs G → S ≈ 1 slot par rang = nos 8 slots) ;
2. **un gros boost de stats de base** (la puissance brute monte par paliers).

La puissance de base n'est donc **pas plate** : un S-rank est intrinsèquement plus fort qu'un G-rank, même nu — fantasy d'éveil / de percée.

### 5.2 Scaling des sous-tiers

Entre deux rituels, chaque sous-tier donne un **petit filet de stats = ~10 % du boost du dernier rituel**. Auto-scalant : comme les rituels de haut rang donnent de plus gros boosts, le filet grossit avec eux, sans jamais rattraper le palier. C'est ce qui rend la montée *fluide* entre les grandes cérémonies.

> ⚠️ Le tout premier rang (G) n'a pas de « rituel précédent » pour ancrer le 10 %. Solution proposée : **rejoindre la guilde = un rite d'initiation** (le rituel zéro) qui pose la stat de base. Bonus narratif : l'entrée dans le jeu devient cérémonielle.

### 5.3 Lieu & branche dédiée

Les rituels se déroulent dans une **zone gérée par une branche spécialisée de la guilde** (un « Ordre » dédié aux rituels). Ça justifie un espace à part et donne de la couleur au lore. *(Lieu potentiellement partagé avec l'autel de fusion des joyaux — à décider.)*

---

## 6. Relation armes / joyaux

Pour éviter que les armes deviennent de simples stat-sticks maintenant que les pouvoirs sont des joyaux échangeables :

- **L'arme = l'identité du coup.** Attaque de base, attaque chargée, élément, procs on-hit, et **un** actif signature mécaniquement lié à l'arme (FireBrand → nova, IceWand → gel). Ça reste sur l'arme, indépendant des joyaux.
- **Les joyaux = le toolkit universel.** Dash, soin, bouclier, buff, slash, et tous les actifs/passifs génériques.

Règle de tri en cas de doute sur où mettre un nouveau pouvoir : *« est-ce que ça décrit comment je tape, ou qui je suis ? »*

---

## 7. Questions ouvertes (*À trancher*)

- **Synergies entre joyaux** : émergent vs explicite (§3.8).
- **Nombre de sous-tiers par rang** : tuning du scaling.
- **Distribution exacte des slots** : confirmé ~1 slot par rang, à valider.
- **Modèle de proc des passifs à condition** : chance flat / conditionnel / cooldown interne.
- **Lieu du rituel** : partagé ou non avec l'autel de fusion.
- **Peut-on perdre de la réputation ?** (échec de mission, mort) — par défaut non, à confirmer.

---

## 8. Notes d'implémentation (pistes, à raffiner)

- **Joyaux** : nouveaux `GameItem` avec une `Category.GEM` et une `Rarity` qui *signifie* quelque chose. Réutilisent drop/pickup/shop/currency existants (`ItemEventsCustom`).
- **Compétences de joyaux** : modélisables au-dessus de `SkillDefinition` + `SkillTrigger` existants (le projet a déjà des triggers RIGHT_CLICK_AIR, PICKUP… à étendre avec ON_HIT / ON_DAMAGED / PASSIVE_TICK / EQUIP).
- **Anti-swap** : réutiliser `DamageTracker.getLastDamageTimestamp`.
- **Réputation & rang** : nouveaux champs persistés sur `PlayerData` (ex. `reputation`, `rank`, `unlockedGemSlots`, équipement de joyaux). Ajout de champs publics avec valeur par défaut = rétrocompatible avec les saves GSON existants.
- **UI d'équipement** : GUI 2×9 façon ShopGui/AdminPanelGui, palette `TextStyles.*Inv`.
- **Fusion** : un GUI dédié (PNJ ou autel).
- **Référence Minestom** : utiliser le MCP `mcp__minestom__*` pour les inventaires custom, packets de recipe, etc.

> Ce doc est vivant : à mettre à jour quand on tranche les points du §7 et au fil de l'implémentation.
