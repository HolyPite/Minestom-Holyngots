# La doc d'Holyngots — sommaire

Par où commencer, et où ranger un nouveau document. Les chemins des documents entre eux partent de ce dossier `docs/`.
La doc technique du code (systèmes, classes, conventions) est dans **`CLAUDE.md`**, à la racine du projet.

## `plan/` — le pilotage
| Document | À quoi il sert |
|---|---|
| [`plan/vision-et-roadmap.md`](plan/vision-et-roadmap.md) | **La source de vérité** : le pitch, les 4 piliers, les jalons avec leur critère de fin, et le Parking des idées pour plus tard. À relire avant de lancer quoi que ce soit. |
| [`plan/a-tester.md`](plan/a-tester.md) | Ce qui est codé mais pas encore vérifié en jeu (multijoueur, équilibrage, contenu manquant). On ajoute une ligne à chaque fonctionnalité, on coche quand c'est vérifié. |

## `design/` — les fiches de design
Une fiche par système : l'intention, les règles, les choix faits et les questions ouvertes. Une fiche est écrite et **validée avant de coder** ; son statut est en tête.

| Fiche | Système | Jalon | Statut |
|---|---|---|---|
| [`design/combat/souffle-esquive.md`](design/combat/souffle-esquive.md) | Le Souffle (endurance) et l'esquive | 1 | Validé, codé |
| [`design/combat/garde.md`](design/combat/garde.md) | La Garde et la Brèche des monstres | 1 | Validé, codé |
| [`design/combat/bestiaire-v1.md`](design/combat/bestiaire-v1.md) | Grégane, Sac-Vorbace, Rampant | 1 | Validé, codé |
| [`design/arene.md`](design/arene.md) | La Fosse de la Guilde (vagues, butin en jeu, encaisser) | 1 | Validé, codé |
| [`design/butin.md`](design/butin.md) | Le butin par rareté, les tables, la roulette | 1 | Validé, codé |
| [`design/cercles-et-reputation.md`](design/cercles-et-reputation.md) | Les Cercles (ex-joyaux) et la réputation qui remplacera les niveaux | 1 → 3 | Cercles codés, réputation à venir |
| [`design/donjon.md`](design/donjon.md) | Le Donjon Vivant : salles, générateur, panneaux, runs | 2 | En cours (tâches 1 à 6 faites) |
| [`design/groupe.md`](design/groupe.md) | Le groupe : invitations, chef, appel, coéquipiers sur la barre de localisation, quêtes en commun | 2 | Codé (2026-10-25), à tester à plusieurs |
| [`design/gardien.md`](design/gardien.md) | Le Gardien du Cœur (l'Ostiaire) et le moteur de boss réutilisable : phases, attaques annoncées, zones, pièces affichées | 2 | Codé (2026-10-26), à tester en jeu |
| [`design/fioles-et-ichon.md`](design/fioles-et-ichon.md) | Les fioles à contenu générique (couleur du liquide) et la récolte d'Ichon dans la Cuve | 2 | Codé (2026-10-27), à tester en jeu |
| [`design/equipement.md`](design/equipement.md) | L'équipement du jalon 2 (budget par rareté, 6 familles d'armes, 3 poids d'armure) et les potions de soin | 2 | Codé (2026-10-28), à tester en jeu |
| [`design/sacs.md`](design/sacs.md) | Les sacs : un par rareté (1×9 à 6×9), la case Sac du Journal, aimant, rangement auto et autres pouvoirs par rareté | 2 | Codé (2026-10-28), à tester en jeu |
| [`design/ether.md`](design/ether.md) | Les cristaux d'Éther : 3 tailles × 4 puretés (commun → mythique), plus purs en profondeur | 2 | Proposition (2026-11-13) |
| [`design/pack-ressources.md`](design/pack-ressources.md) | Le pack de ressources servi par le serveur, les objets et armures à modèle, les mobs modélisés (WSEE), les placeholders | — | Proposition (2026-11-15) |
| [`design/estomac.md`](design/estomac.md) | L'Estomac : fosses d'acide, odeur, cadavres fouillables (monstre, aventurier, marchand), nombre de Cuves et d'Estomacs par taille | 2 | Codé et testé en solo (2026-10-27) |

## `guides/` — les références d'usage
| Guide | Pour qui, pour quoi |
|---|---|
| [`guides/direction-artistique.md`](guides/direction-artistique.md) | Le ton, les couleurs, les symboles, les sons : tout texte, interface ou son joueur suit ce guide. |
| [`guides/panneaux-donjon.md`](guides/panneaux-donjon.md) | Le catalogue des panneaux de donjon, avec des exemples à recopier en construisant. |

## `archive/` — ce qui n'a plus cours
| Document | Contenu |
|---|---|
| [`archive/code-retire.md`](archive/code-retire.md) | Le code retiré : pourquoi, et comment le récupérer (tags git `archive/…`). |
| `archive/anciens-guides/` | Les anciens guides des monstres (2025, en anglais). **Périmés** : ils décrivent l'ancienne organisation du code (`org.example.mmo.npc.mob`). La référence à jour est la section *Mobs* de `CLAUDE.md`. |

## Ranger un nouveau document
- **Une nouvelle fiche de design** va dans `design/` (dans `design/combat/` si elle touche au combat). Son nom est le système, sans préfixe : `design/guilde.md`. Elle commence par son statut (`PROPOSITION`, `VALIDÉ`, `EN COURS`) et sa date.
- **Un guide pratique** (comment construire, comment régler) va dans `guides/`.
- **Un document qui ne sert plus** va dans `archive/`, au lieu d'être supprimé.
- Pense à ajouter la ligne correspondante dans ce sommaire.
