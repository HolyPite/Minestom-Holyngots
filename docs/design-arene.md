# L'Arène — fiche de design (jalon 1)

> Statut : **VALIDÉ** le 2026-10-13, implémenté sur `jalon-1/combat`.
> Critère de fin du jalon 1 : *« 10 minutes de combat dans l'arène, avec un pote, et vous avez envie de recommencer. »*

## Intention
Un lieu **fermé et rejouable** où tout le combat du jalon 1 se met à l'épreuve : Souffle, esquive, Garde, Cercles, et les trois créatures. On ne cherche pas encore à faire du contenu définitif. On veut une **boucle courte et nerveuse** qu'on relance avec plaisir, et un **banc d'essai** pour régler les fichiers de config.

**Lore** : *la Fosse de la Guilde*, une fosse d'entraînement où l'Alliance lâche des monstres capturés dans les donjons pour éprouver ses aventuriers. Ça prépare le jalon 3 (la Guilde).

## 1. Le lieu, généré par le code
Pas de build à la main : l'arène est **construite par le code** au démarrage, dans sa propre instance (un monde séparé, recréé à chaque lancement, rien à sauvegarder).
- **Une fosse circulaire** d'environ 40 blocs de diamètre, avec un sol en pierre variée et des murs de 6 blocs.
- **4 piliers** à mi-rayon. Ils servent de couverture contre les charges, et surtout de **piège** : un Sac-Vorbace qui **percute un pilier ou un mur** pendant sa charge se **brise la garde** (Brèche immédiate). Esquiver une charge *devant un pilier* devient une technique.
- **4 herses** dans le mur, d'où sortent les monstres.
- **Une galerie** surélevée tout autour, d'où l'on regarde : c'est là qu'on arrive, et qu'on attend après une mort.
- Des lanternes et des chaînes pour l'ambiance. C'est sobre, mais lisible.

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

## 5. Points à valider
1. **Une arène générée par le code**, à la place d'un build ou d'un monde existant.
2. **Le Vorbace qui se brise la garde contre un pilier.**
3. **La mort** : retour en galerie, puis on revient à la vague suivante.
4. **Un Cercle au hasard toutes les 3 vagues.**
