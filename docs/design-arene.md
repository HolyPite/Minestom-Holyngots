# L'Arène — fiche de design (jalon 1)

> Statut : **VALIDÉ** le 2026-10-13, implémenté sur `jalon-1/combat`.
> Critère de fin du jalon 1 : *« 10 minutes de combat dans l'arène, avec un pote, et vous avez envie de recommencer. »*

## Intention
Un lieu **fermé et rejouable** où tout le combat du jalon 1 se met à l'épreuve : Souffle, esquive, Garde, Cercles, et les trois créatures. On ne cherche pas encore à faire du contenu définitif. On veut une **boucle courte et nerveuse** qu'on relance avec plaisir, et un **banc d'essai** pour régler les fichiers de config.

**Lore** : *la Fosse de la Guilde*, une fosse d'entraînement où l'Alliance lâche des monstres capturés dans les donjons pour éprouver ses aventuriers. Ça prépare le jalon 3 (la Guilde).

## 1. Le lieu
> Révision du 2026-10-14 : l'arène se fait **à la main**. La version générée par le code reste en secours tant que la map n'existe pas.

**La map faite à la main** se trouve dans un dossier de `worlds/` (nommé dans `arene.json5 → place.world`). Elle est chargée **en lecture seule** : un bloc cassé pendant un combat revient au redémarrage. Le code n'a besoin que de quelques positions, toutes dans `place` :
- le spawn de la **galerie**, à l'arrivée et après une mort ;
- les **points de chute** des joueurs dans la fosse ;
- les **points de sortie** des monstres ;
- le **centre** de la fosse.

Le reste est libre. La **cloche** marche n'importe où dans ce monde, et les piliers comme les murs n'ont pas de coordonnées : le Vorbace se brise la garde contre **n'importe quel bloc solide**.

**La version générée (secours)** est construite par le code au démarrage, dans sa propre instance, et rien n'est sauvegardé :
- **Une fosse circulaire** d'environ 40 blocs de diamètre, avec un sol en pierre variée et des murs de 6 blocs.
- **4 piliers** à mi-rayon. Ils servent de couverture contre les charges, et surtout de **piège** : un Sac-Vorbace qui **percute un pilier ou un mur** pendant sa charge se **brise la garde** (Brèche immédiate). Esquiver une charge *devant un pilier* devient une technique.
- **4 herses** dans le mur, d'où sortent les monstres.
- **Une galerie** surélevée tout autour, d'où l'on regarde : c'est là qu'on arrive, et qu'on attend après une mort.
- Des lanternes et des chaînes pour l'ambiance. C'est sobre, mais lisible.

## 1 bis. L'heure et l'éclairage
- **L'heure est figée pendant une vague.** Elle suit 4 moments, dans l'ordre du jour :

| Moment | Heure Minecraft |
|---|---|
| Aurore | 23 000 |
| Zénith | 6 000 |
| Crépuscule | 12 500 |
| Minuit | 18 000 |

- **La première vague tire un moment au hasard**, ou un moment fixe si on le règle. **Chaque vague suivante avance d'un moment.**
- **Le passage se fait pendant la pause.** Le ciel glisse vers le moment suivant en 3 s, puis une cloche sonne et les lumières changent. Le titre annonce le moment : *« Vague 4 — Minuit »*.
- **Hors combat**, l'arène reste au crépuscule.
- **L'éclairage suit une convention par type de bloc**, réglable dans `dayCycle.lights` :
  - les lampes à redstone s'allument au crépuscule et à minuit ;
  - les bougies au crépuscule, à minuit et à l'aurore ;
  - les feux de camp à minuit et à l'aurore.

  Au démarrage, le code repère ces blocs dans la map. Les lanternes, torches et autres sources sans état allumé/éteint restent toujours allumées.
- *Parking :* faire peser l'heure sur le jeu (plus de Rampants à minuit, par exemple) attendra un autre jalon.

## 2. La boucle : des vagues
- On entre avec **`/arene`**, qui téléporte dans la galerie. On lance avec **`/arene start`**, ou en cliquant sur une cloche dans la galerie. Tous les joueurs de la galerie descendent dans la fosse.
- **Des vagues qui s'enchaînent**, avec une pause de 10 s entre deux (titre « Vague N », compte à rebours, Souffle rempli). Exemple :

| Vague | Composition | Ce qu'elle teste |
|---|---|---|
| 1 | 4 Gréganes | La meute, l'agrippe |
| 2 | 10 Rampants | L'essaim, les frappes en arc |
| 3 | 1 Sac-Vorbace | La charge, la poche, les piliers |
| 4 | 6 Gréganes + 6 Rampants | Le mélange |
| 5 | 1 Sac-Vorbace + 4 Gréganes | La pression |
| 6+ | Les vagues 1 à 5 reviennent, plus nombreuses (+30 % par cycle) | L'endurance |

- **Adaptation au groupe** : +50 % de monstres par joueur en plus.
- Toutes les compositions et valeurs sont dans **`config/arene.json5`**, rechargeable.

## 3. La mort et la fin
- **Mourir dans la fosse** : tu réapparais dans la **galerie** et tu **redescends à la vague suivante** si ton groupe tient encore. On peut donc se relayer à deux.
- **La partie s'arrête** quand **tous** les joueurs de la fosse sont morts, ou avec `/arene quitter`.
- **À la fin** : un récap dans le chat (vague atteinte, durée, Gréganes, Rampants et Vorbaces tués), et un **record** de vague par joueur, gardé en mémoire.

## 4. Récompenses
- **Toutes les 3 vagues**, chaque joueur encore vivant reçoit **un Cercle au hasard**. C'est la première vraie source de Cercles en jeu, et elle sert à **tester les builds**.
- Les pièces et la cargaison des Sac-Vorbaces tombent normalement.

## 4 bis. Encaisser ou continuer — VALIDÉ le 2026-10-14, implémenté
> Remplace la récompense directe du §4. Les pièces et la cargaison des Vorbaces restent ramassées normalement : elles sont acquises tout de suite.

**Intention** : chaque pause devient une décision. Partir maintenant avec ce qu'on a, ou tenir une vague de plus pour gagner plus, au risque de tout perdre.

- **Le butin de la Fosse** : les Cercles gagnés aux paliers ne vont plus dans l'inventaire. Ils s'accumulent dans un butin personnel, qui n'existe que pendant la partie.
  - Le butin grossit plus vite quand on tient : 1 Cercle par palier au premier cycle de vagues, 2 au deuxième, 3 au troisième (réglable).
- **Le choix, toutes les 3 vagues** : à la fin des vagues 3, 6, 9…, chaque joueur vivant dans la fosse reçoit une fenêtre de choix (un *dialog* Minecraft, comme les PNJ) :
  - le titre annonce *« Vague 6 repoussée »* ;
  - le texte affiche le butin actuel et le prochain palier (*« Tiens jusqu'à la vague 9 : +2 Cercles »*) ;
  - deux boutons : **« Encaisser et sortir »** / **« Continuer »**.
- **Deux calendriers séparés**, réglables dans `arene.json5 → loot` : un pour les vagues qui remplissent le butin, un pour les vagues où l'on peut encaisser. Chacun se règle par sa première vague, puis un écart. Exemples :
  - tout toutes les 3 vagues ;
  - tout toutes les 4 vagues ;
  - récompenses en 1, 4, 7, 10… et encaissement en 3, 6, 9… La récompense qui tombe juste après un encaissement sert d'appât.

  La fenêtre de choix annonce combien de Cercles tomberont avant la prochaine occasion d'encaisser.
- **Entre deux paliers, on est engagé** : pas de sortie possible avec son butin, il faut tenir 3 vagues. C'est ce qui crée la tension.
- **La pause d'un palier dure plus longtemps**, 20 s au lieu de 10 (réglable), pour avoir le temps de lire et de choisir.
- **Encaisser et sortir** : le butin passe dans l'inventaire, puis on remonte dans la galerie et on est sorti de la partie. On regarde les autres, et le record compte les vagues tenues jusque-là. Ceux qui ont choisi de continuer poursuivent.
  - **Inventaire plein** : ce qui ne rentre pas est mis de côté et rendu dès que de la place se libère (au prochain changement d'inventaire). Rien n'est jamais jeté au sol.
- **Sans réponse, on continue** : fenêtre fermée avec Échap, ou fin de la pause. Sortir doit être un choix délibéré. À la fin de la pause, la fenêtre se ferme toute seule.
- **Tout perdre** : le butin de ceux qui n'ont pas encaissé disparaît quand la partie s'arrête. Ça arrive quand :
  - tout le monde est mort pendant la même vague ;
  - on part avec `/arene quitter` ;
  - on se déconnecte.

  Le récap le dit clairement : *« Butin perdu : 3 Cercles »*.
- **Mourir seul ne fait pas perdre le butin** : tu reviens à la pause suivante si ton groupe tient. Si tu es mort au moment d'un palier, tu redescends **avant** que le choix s'affiche, et tu peux donc encaisser. C'est du jeu à deux, ton pote peut te « porter ». Le risque, c'est la défaite de tout le groupe, pas une erreur isolée.

## 4 ter. Les tables de butin — VALIDÉ le 2026-10-14, implémenté
- **Rien n'est donné pendant les vagues.** Argent, Cercles et objets vont dans le **butin**, que le joueur ne touche pas avant d'encaisser. Le message du chat annonce *« Mis dans ton butin : … »* et rappelle le total en jeu.
- **Des tables nommées** dans `arene.json5 → loot.tables`. Chaque ligne est tirée séparément avec sa chance, et a un type :

| Type | Ce que ça ajoute au butin |
|---|---|
| `ARGENT` | Entre `min` et `max` pièces de cuivre |
| `CERCLE` | Entre `min` et `max` Cercles au hasard |
| `OBJET` | Entre `min` et `max` exemplaires de l'objet `item` |

- **Quelle table** : chaque vague de récompense tire dans `loot.defaultTable`, sauf si la vague de base précise sa `lootTable`.
- **Valeurs de départ** :

| Table | Argent | Autres lignes | Utilisée par |
|---|---|---|---|
| `petite` | 20–40 PA | Os ×1–3 (50 %), Cercle (10 %) | Par défaut |
| `moyenne` | 50–90 PA | Cercle (25 %) | Mélange Gréganes + Rampants |
| `grosse` | 1–2 PO | Cercle (50 %) | Les vagues du Sac-Vorbace |

- **L'argent grossit** de `moneyGrowthPerCycle` (+50 %) à chaque nouveau cycle de vagues.
- **Encaisser** verse l'argent directement dans le porte-monnaie, sans pièces dans l'inventaire. Les objets passent par l'inventaire, et le surplus est mis de côté s'il est plein.
- **La fenêtre de choix et les récaps** affichent le butin en entier : *« 1 PO 20 PA, Cercle de Ruée, Os ×2 »*.

## Gestion de l'inventaire (corrigé le 2026-10-14)
- Avant la correction, l'arène n'appartenait à aucun groupe de mondes. En entrant, les données du joueur étaient déchargées, et en sortant l'inventaire était **rechargé depuis le disque**. Résultat : les Cercles gagnés étaient perdus, les objets consommés revenaient, et le record n'était jamais enregistré.
- Maintenant, l'arène fait partie du **groupe de jeu**. Les données et l'inventaire restent chargés pendant tout l'aller-retour, sans aucun rechargement, donc rien n'est perdu ni dupliqué.
- On ne peut plus **jeter d'objet** dans l'arène, car il resterait au sol en partant.
- Se déconnecter dans l'arène sauvegarde l'inventaire tel quel. La position gardée est la dernière du monde normal.

## 5. Points à valider
1. ~~**Une arène générée par le code**~~ → build à la main, la version générée reste en secours (révision du 2026-10-14).
2. **Le Vorbace qui se brise la garde contre un pilier.**
3. **La mort** : retour en galerie, puis on revient à la vague suivante.
4. **Un Cercle au hasard toutes les 3 vagues.** → mis dans le butin, voir §4 bis.
5. **Encaisser ou continuer (§4 bis)** : un choix encaisser/continuer toutes les 3 vagues, sans réponse on continue ; le butin est perdu quand la partie s'arrête sans qu'on ait encaissé ; mourir seul ne fait pas perdre ; le butin grossit à chaque cycle.
