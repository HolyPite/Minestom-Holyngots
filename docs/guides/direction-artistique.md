# Direction artistique — Minestom-Holyngots

> **Statut : guide de référence.** Ce document décrit la cohérence visuelle, textuelle et sonore du serveur.
> On s'y réfère pour tout ajout (texte, interface, son, item, PNJ). On peut s'en écarter quand le contexte
> le justifie — mais l'écart doit être un choix, pas un oubli. En cas de doute, les **principes directeurs**
> (§1) priment.
>
> Source de vérité technique : `org.example.utils.TextStyles`, `mmo/item/datas/Rarity`,
> `mmo/combat/mechanic/damage/DamageElement`, `mmo/combat/ui/CombatFx`. Si ce doc et le code divergent,
> on corrige celui qui a tort — et on met les deux d'accord dans le même commit.

---

## 1. Principes directeurs

Cinq règles qui tranchent en cas de conflit :

1. **Le feedback est immédiat et lisible.** Le joueur doit comprendre ce qui vient de se passer sans lire.
   Couleur + symbole + son portent l'information avant le texte.
2. **Chaque canal a son rôle** (§6). On ne met pas une notice d'état dans le chat, ni un événement de jeu
   dans l'action bar. Le mauvais canal, c'est du bruit.
3. **On parle au joueur comme à un aventurier qu'on accompagne** (§2). Français, tutoiement, ton chaleureux
   et héroïque — jamais condescendant, jamais purement technique.
4. **La couleur veut dire quelque chose** (§3). Le vert rassure, le rouge alerte, l'or valorise. On ne casse
   pas cette grammaire pour faire joli.
5. **La cohérence prime sur l'originalité.** Avant d'inventer un symbole, une couleur ou un format, on
   vérifie qu'il n'en existe pas déjà un pour le même usage. Réutiliser > créer.

---

## 2. Langue & ton

| Règle | Détail |
|---|---|
| **Langue** | Français, partout. Aucun texte joueur en anglais (les ids techniques restent en anglais). |
| **Adresse** | Tutoiement systématique (« Tes Cercles », « Tu ne peux pas… »). Jamais de vouvoiement. |
| **Registre** | **Aventure héroïque** : chaleureux, encourageant, épique mais accessible. Le serveur accompagne le joueur, il ne le sermonne pas. |
| **Personne** | Le jeu s'adresse au joueur (« tu »). Les PNJ parlent à la 1ʳᵉ personne, avec leur propre voix. |

### Le ton « aventure héroïque » en pratique

- **Encourage, ne réprimande pas.** Une limite se formule comme un conseil, pas comme un reproche.
  - ✅ « Reprends ton souffle avant de rééquiper (8 s après un combat). »
  - ❌ « Action interdite : vous êtes en combat. »
- **Donne de la couleur sans noyer l'info.** Une phrase peut être imagée *et* claire.
  - ✅ « La forge t'attend, aventurier. » · ✅ « Cercle scellé dans son écrin. »
  - ❌ « Item équipé avec succès dans le slot 3. »
- **Reste bref.** Le flavor sert le rythme du jeu d'action, il ne le ralentit pas. Une notice = une ligne.
- **Les PNJ ont une voix.** Le Forgeron est bourru, le Prêtre solennel, le Guide bienveillant. Cohérence
  par personnage d'un dialogue à l'autre.

### Nuance par contexte

Le flavor monte et descend selon le canal :

| Contexte | Dose de flavor |
|---|---|
| Dialogues PNJ, lore d'item, titres de quête | **Forte** — c'est là que vit l'univers. |
| Titres / sous-titres d'événement (mort, montée de niveau) | **Moyenne** — épique mais lisible en un coup d'œil. |
| Notices d'état (action bar), libellés de bouton, hints | **Faible** — clair d'abord, une touche de chaleur ensuite. |
| Valeurs chiffrées, ids, debug | **Nulle** — fonctionnel pur. |

---

## 3. Couleurs

Gouvernance **hybride** : un **sens fixe** pour les feedbacks d'état, des **dégradés contextuels** pour les
titres et boutons.

### 3.1 Sémantique d'état (sens fixe)

Pour tout ce qui informe le joueur (notices, lore, hints, valeurs), la couleur dérive du **sens**, pas du
contexte. C'est la grammaire à respecter avant tout :

| Sens | Couleur | Usages typiques |
|---|---|---|
| Succès · positif · soin · gain | `GREEN` | confirmation d'action, soin, objectif validé, bouton « Parler » |
| Danger · perte · dégât · échec | `RED` | avertissements, dégâts subis, action impossible, alerte |
| Information · contrôle · aide | `YELLOW` | hints de touche (`▸ Touche [3]`), libellé « Aide » |
| Valeur · récompense · compte à rebours | `GOLD` | monnaie, loot, marqueur de quête `✦`, cooldown affiché |
| En-tête de section · info neutre | `AQUA` | titres de bloc dans le lore (« Pouvoirs ») |
| Magie · mystique · quête | `LIGHT_PURPLE` | flavor arcanique, fil narratif de quête |
| Corps de texte | `GRAY` | lignes de lore courantes, descriptions |
| Secondaire · méta · désactivé | `DARK_GRAY` | séparateurs (` | `, ` • `), métadonnées, slot vide |
| Valeur forte · nom neutre | `WHITE` | noms d'item/pouvoir, valeurs chiffrées |

> **Règle d'or :** une nouvelle couleur de feedback se choisit par son **sens** dans cette table, jamais
> « parce qu'elle rend bien ». Si le sens n'existe pas encore, on l'ajoute ici avant de l'employer.

### 3.2 Dégradés contextuels (`TextStyles`)

Les titres, boutons et bannières utilisent les dégradés gras nommés. On appelle **toujours** le helper
nommé — on ne recode pas un dégradé à la main.

**Fond sombre** (dialogues PNJ, labels monde, titres flottants) :

| Helper | Dégradé | Usage |
|---|---|---|
| `title()` | or → aqua | en-têtes de page / section |
| `talk()` | vert → aqua | bouton « Parler », objectifs de dialogue |
| `shop()` | or → violet | boutons de boutique |
| `quest()` | violet → aqua | boutons et lignes de quête |
| `primary()` | or → jaune | actions neutres (Accepter, Suivant, Terminer) |
| `gradientBold(MOB_*)` | rouge → or | bannières de nom de mob |
| `gradientBold(NPC_*)` | or → jaune | labels de PNJ |

**Fond clair** (inventaires, custom-names sur slots clairs) :

| Helper | Dégradé | Usage |
|---|---|---|
| `titleInv()` | violet → aqua foncé | barre de titre d'inventaire |
| `primaryInv()` | rouge → violet foncé | boutons neutres en inventaire |
| `actionInv()` | vert → bleu foncé | action positive en inventaire |
| `dangerInv()` | rouge foncé → rouge | alerte / annulation en inventaire |

> **Fond clair vs sombre :** les GUI conteneurs (chest, hopper) ont un fond gris pâle — les dégradés
> sombres (`*Inv`) y restent lisibles. Les overlays plein écran (titres, action bar, dialogues sur le
> monde) utilisent la palette claire (`title`, `talk`…). Ne pas croiser les deux.

### 3.3 Rareté (8 paliers)

Échelle fixe, du rebut au unique. Toujours utiliser `Rarity.color`.

| Palier | Couleur |
|---|---|
| `USELESS` | gris |
| `COMMON` | blanc |
| `UNCOMMON` | vert |
| `RARE` | bleu |
| `EPIC` | violet |
| `LEGENDARY` | or |
| `MYTHIC` | rouge foncé |
| `UNIC` | noir |

### 3.4 Éléments de dégât

Chaque élément a une couleur **et** une particule (`DamageElement`). La couleur sert le texte de dégât
flottant ; la particule l'impact visuel.

| Élément | Couleur | Particule |
|---|---|---|
| `NEUTRAL` | gris | `SWEEP_ATTACK` |
| `FIRE` | rouge | `FLAME` |
| `WATER` | bleu | `SPLASH` |
| `EARTH` | vert foncé | `BLOCK` |
| `AIR` | blanc | `CLOUD` |
| `LIGHT` | jaune | `END_ROD` |
| `DARKNESS` | violet foncé | `LARGE_SMOKE` |

Types de dégât sans élément (`NEUTRAL`) : `PHYSICAL` → blanc, `MAGICAL` → violet clair, `TRUE_DAMAGE` → gris foncé.

### 3.5 Monnaie

Quatre métaux, du plus commun au plus précieux. **Toute somme affichée** suit trois règles :

1. **Unités en MAJUSCULES** : `PC` (cuivre), `PA` (argent), `PO` (or), `PV` (vermeil).
2. **Une couleur par métal** — la valeur *et* l'unité sont peintes dans la couleur du métal, jamais en blanc/gris neutre. Un montant multi-métal se lit donc en plusieurs couleurs (« **3 PO** **5 PA** **20 PC** »).
3. **Marqueur `💰`** autorisé pour introduire un prix (« 💰 Prix : … ») — seule exception assumée à la préférence monochrome du §5.

| Métal | Unité | Couleur | Valeur |
|---|---|---|---|
| Cuivre | `PC` | `#B5651D` | 1 |
| Argent | `PA` | `#C8D2DC` | 100 PC |
| Or | `PO` | `#FFC83D` | 10 000 PC |
| Vermeil | `PV` | `#E34B6A` | 1 000 000 PC |

> **Source unique : `Currency.formatComponent(long)`** colore chaque segment automatiquement. **Toujours** passer par elle pour afficher une somme — ne jamais reconstruire un montant coloré à la main, ni embarquer `Currency.format(...)` (texte brut) dans un `Component` mono-couleur. Les couleurs vivent dans `UiTheme` (voir §9).
>
> ⚠️ `PV` désigne aussi les **Points de Vie** dans les feedbacks de soin (`+N PV`, en vert). Pas de collision en pratique — les contextes sont disjoints (montant monnaie coloré par métal vs soin vert) — mais à garder en tête avant de réutiliser le sigle.

---

## 4. Typographie

| Règle | Détail |
|---|---|
| **Italique** | **Toujours désactivée** sur le texte custom : `.decoration(TextDecoration.ITALIC, false)`. Minecraft italicise le lore et les custom-names par défaut — c'est le bug le plus fréquent. |
| **Gras** | Réservé aux **titres, boutons et en-têtes de section**. Le corps de texte n'est jamais gras. Les dégradés nommés sont déjà gras (`gradientBold`). |
| **Casse** | Pas de TOUT-MAJUSCULE, sauf flourish d'événement court et fort (`☠ ÉLIMINÉ`). Les libellés sont en casse de phrase (« Joyaux équipés », pas « JOYAUX ÉQUIPÉS »). |
| **Dégradés** | Uniquement via `TextStyles`. Jamais de boucle `lerp` recodée ailleurs. |
| **Accents** | Conservés et corrects (« é », « à », « ç »). On n'écrit pas en français sans accents. |
| **Composant, pas String** | Tout texte joueur est un `Component` Adventure. Pas de legacy `§` codes. |

---

## 5. Iconographie

Glossaire des symboles. **Réutiliser** avant d'en inventer un nouveau ; un symbole = un sens.

| Symbole | Sens | Contexte |
|---|---|---|
| `✦` | Coup critique · marqueur de valeur (quête, mode) | encadre le nombre sur un crit ; préfixe une quête active |
| `☠` | Élimination · mort | flourish de coup fatal (« ☠ ÉLIMINÉ »), titre de mort |
| `⟳` | Recharge en cours | cooldown d'un actif / passif déclenché (suivi du compte à rebours en or) |
| `•` | Puce de liste · séparateur léger | lignes de scoreboard, listes d'objectifs |
| `▸` | Indication de touche / action | « ▸ Touche [3] pour lancer » |
| ` | ` | Séparateur de champs (dur) | méta de pouvoir dans le lore (en `DARK_GRAY`) |
| ` - ` | Élément de sous-liste | lignes de pouvoir dans le lore |
| `→` | Direction · « mène à » · conséquence | « → Retourne voir X », « Clic gauche → Acheter », mapping touche→sort. **Toujours le `→` Unicode, jamais `->` ASCII.** |
| `◄` `►` | Pagination | boutons « ◄ Page précédente » / « Page suivante ► » |
| `─` | Filet séparateur (ligne) | séparation de blocs dans un lore d'item (en `DARK_GRAY`) |
| `✔` | Validé · sélectionné | onglet/option actif (« ✔ Onglet affiché », en `GREEN`) |
| `×` | Multiplicateur · quantité | « ×10 », « Acheté 3× », suffixe de combo `×N` |
| `❤ · ·` `❤ ❤ ·` `❤ ❤ ❤` | Pulsation du Cœur : les trois battements avant l'onde (esquive au 3e) | barre d'action, en `GOLD` puis `RED` au dernier |
| `★` | Chef du groupe | devant son nom (fenêtre Groupe, panneau de droite), en `GOLD` |
| `✔` `⌛` `✘` | Appel du groupe : prêt · en attente · pas prêt | ligne d'appel, en `GREEN` / `YELLOW` / `RED` |
| `↑` `↗` `→` `↘` `↓` `↙` `←` `↖` | Direction d'un coéquipier, relative à ton regard | après sa distance, en `GRAY` |
| `◆` `◇` | Garde (pleine · entamée) | ligne de Garde de l'étiquette d'un mob, 10 segments en `YELLOW` / `DARK_GRAY` (comme les cœurs `❤` `❣` de la ligne de vie) ; « BRÈCHE » en or gras quand elle casse |

**Règles d'emploi**

- Un symbole **renforce** la couleur, il ne la remplace pas : `⟳` est en or comme le compte à rebours qui suit.
- Pas plus d'**un symbole décoratif par ligne** — au-delà, ça devient du bruit visuel.
- Les emojis pleine couleur (🟥🟦🟨) sont tolérés dans la **doc** et les schémas, mais dans le jeu on
  préfère les blocs de verre teinté (panneaux d'inventaire) ou les symboles monochromes ci-dessus.

---

## 6. Hiérarchie des canaux

Le bon message au bon endroit. C'est le principe le plus important côté ergonomie.

| Canal | Pour quoi | Pas pour |
|---|---|---|
| **Titre** (gros, centré) | événement majeur et rare : mort, montée de niveau, entrée de zone | tout ce qui se répète souvent |
| **Sous-titre** | complément immédiat du titre (« Tué par X — Respawn dans 5 s ») | message autonome |
| **Action bar** | **notices d'état** : cooldown, plus de munitions, contenu d'un loot, statut de respawn-stone, rappel de touches | événements de jeu narratifs |
| **Chat** | **événements de jeu visibles** : ce que le joueur veut pouvoir relire | statuts éphémères, spam de combat |
| **Lore d'item** | mécaniques, stats, pouvoirs, flavor de l'objet | feedback temps réel |
| **GUI / inventaire** | interaction structurée : loadout, boutique, menu | notice ponctuelle (passer par l'action bar) |
| **Texte flottant / son** | feedback de combat instantané (dégâts, crit, impact) | information persistante |

**Règles**

- **Notice d'état → action bar, toujours.** (Convention `CLAUDE.md`.) Le chat ne sert qu'aux événements
  que le joueur pourrait vouloir relire.
- **Pas de spam de combat dans le chat ni en titre.** Les dégâts passent par le texte flottant + la barre
  de vie + le son.
- **Un titre se mérite.** Si l'événement arrive plus d'une fois par minute, ce n'est probablement pas un titre.

---

## 7. Composants d'interface (GUI)

Modèle de référence : `GemEquipGui` / `ShopGui`. Tout nouveau panneau s'en inspire.

| Convention | Détail |
|---|---|
| **Titre d'inventaire** | via `TextStyles.titleInv("…")`. Casse de phrase. |
| **Filler** | `UiTheme.FILLER` — vitre teintée **grise** (`UiTheme.FILLER_MATERIAL`) à `customName` vide. Aliaser la constante (`private static final ItemStack FILLER = UiTheme.FILLER;`), ne jamais reconstruire un pane à la main : on change la couleur une fois dans `UiTheme` et tous les GUIs suivent (§9). |
| **En-têtes de section** | panneaux de verre teinté + nom gras blanc, italique off. Couleur du verre = sens (rouge=actif, bleu=passif, jaune=libre…). |
| **Item d'aide** | un `BOOK` nommé « Aide » (`YELLOW`), lore en `GRAY` expliquant les clics, avec la contrainte/alerte éventuelle en `RED` en bas. |
| **Modèle de clic** | « cancel-all + route par slot » : on annule **tout** `InventoryPreClickEvent`, puis on agit selon le slot cliqué. Le joueur ne déplace jamais d'item librement. |
| **Slot vide / verrouillé** | custom-name explicite en `GRAY` (« Slot Actif (vide) ») / `DARK_RED` (« Slot verrouillé ») + lore expliquant comment le débloquer. |
| **Italique** | off sur chaque `customName` et chaque ligne de lore (rappel du §4). |
| **Schéma en en-tête** | documenter la grille en commentaire de classe (voir `GemEquipGui`) — la disposition des slots se lit d'un coup d'œil. |

---

## 8. Design sonore

Le son est un canal de feedback à part entière (§6). Couche d'impact : `CombatFx`.

### Impact de combat (`CombatFx.playImpact`)

Deux couches empilées au moment d'un coup confirmé :

| Déclencheur | Son |
|---|---|
| `FIRE` | `block.fire.extinguish` |
| `WATER` | `entity.generic.splash` |
| `EARTH` | `block.stone.hit` |
| `AIR` | `entity.breeze.shoot` |
| `LIGHT` | `block.amethyst_block.chime` |
| `DARKNESS` | `block.sculk.charge` |
| `MAGICAL` (élément `NEUTRAL`) | `entity.evoker.cast_spell` |
| `PHYSICAL` / `TRUE_DAMAGE` (neutre) | *silencieux* — on s'appuie sur les `attackSounds` de l'arme |
| Crit (accent additionnel) | `entity.player.attack.crit`, pitch randomisé |

### Ambiance

| Effet | Son | Portée |
|---|---|---|
| Battement de cœur (HP < 25 %) | `entity.warden.heartbeat` | **audible par le joueur seul** (`Sound.Emitter.self()`) |

**Règles**

- **L'élément porte le son.** Un nouveau type de dégât élémentaire reçoit une note dans cette palette,
  cohérente avec sa couleur (§3.4).
- **Le silence est un choix valide.** Le physique neutre est muet exprès : c'est l'arme qui sonne, pas le moteur.
- **Feedback perso = `Sound.Emitter.self()`.** Ce qui ne concerne qu'un joueur (battement de cœur, alerte
  perso) ne se diffuse pas à l'entourage.
- **Le pitch porte la nuance** (crit = pitch plus haut et légèrement aléatoire) plutôt que d'empiler les sons.

---

## 9. Constantes globales (`UiTheme`)

Les valeurs partagées entre interfaces vivent dans **`org.example.utils.UiTheme`** — un seul fichier à éditer pour re-skinner tout le serveur.

| Constante | Rôle |
|---|---|
| `UiTheme.FILLER_MATERIAL` | Matériau des vitres de remplissage (actuellement `GRAY_STAINED_GLASS_PANE`). |
| `UiTheme.FILLER` | Le `ItemStack` de filler partagé (nom vide). Les GUIs l'aliasent au lieu d'en fabriquer un. |
| `UiTheme.COPPER / SILVER / GOLD / VERMEIL` | Couleurs des métaux monétaires (§3.5), consommées par `Currency.formatComponent`. |

**Principe** : une valeur visuelle réutilisée par ≥ 2 interfaces (couleur, matériau, dimension) n'est pas recopiée — elle est déclarée dans `UiTheme` et référencée. Ajouter une constante partagée plutôt que dupliquer une littérale. Les helpers de **texte** restent dans `TextStyles` ; `UiTheme` couvre le reste de la chrome d'UI.

---

## Checklist avant d'ajouter du contenu

- [ ] Texte en français, tutoiement, ton aventure héroïque (§2)
- [ ] `ITALIC` désactivée sur tout custom-name / lore (§4)
- [ ] Couleur de feedback choisie par son **sens** (§3.1) ; dégradé via un helper `TextStyles` nommé (§3.2)
- [ ] Message sur le **bon canal** (§6) — notice d'état → action bar, pas chat
- [ ] Symbole réutilisé du glossaire (§5), pas inventé
- [ ] Rareté / élément via les enums (`Rarity`, `DamageElement`), jamais une couleur en dur (§3.3, §3.4)
- [ ] Somme d'argent affichée via `Currency.formatComponent` — unités MAJUSCULES, couleur par métal (§3.5)
- [ ] Nouveau panneau : modèle cancel-all + route par slot, `UiTheme.FILLER` (gris), item d'aide (§7)
- [ ] Valeur visuelle partagée par ≥ 2 interfaces → déclarée dans `UiTheme`, pas dupliquée (§9)
- [ ] Son d'impact cohérent avec la couleur de l'élément (§8)
