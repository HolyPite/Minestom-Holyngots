# Le groupe

> Jalon 2, tâche 6 du donjon (`design/donjon.md`). Validé le 2026-10-25. Valeurs : `config/groupe.json5`.

Un **groupe** réunit de 1 à 4 joueurs autour d'un **chef**. Il vit dans le monde normal comme ailleurs : le donjon ne fait que s'en servir, le groupe ne sait rien des donjons.

## 1. Les règles

- **On crée un groupe en invitant.** Il n'y a pas de bouton « créer » : inviter un joueur fait de toi le chef d'un groupe à deux, dès qu'il accepte.
- **Le chef** invite, exclut, nomme un autre chef et lance les activités du groupe (un donjon). Tout membre peut **partir** quand il veut.
- **Le chef part ou se déconnecte** : le rôle passe au membre suivant encore en ligne. Un groupe réduit à une personne se dissout.
- **Une déconnexion** garde la place `disconnectGraceSeconds` (5 min) : un crash ne casse pas le groupe. Passé ce délai, le joueur sort du groupe.
- **Une invitation** expire après `inviteSeconds` (60 s). Accepter alors qu'on est déjà dans un groupe fait quitter l'ancien.
- Le groupe est **en mémoire** : il disparaît au redémarrage du serveur.
- Taille maximale : `maxSize` (4).

## 2. L'interface : le Journal → « Groupe »

Une entrée **Groupe** dans le Journal d'aventurier ouvre une **fenêtre de dialogue** (comme les PNJ) :

- **Groupe** : la liste des membres (`★ Paul — ❤ 18/20 — 12 blocs ↗`, `Ami — dans la Caverne`, `Bob — hors ligne (4:12)`), puis les boutons **Inviter un joueur**, **Invitations reçues (n)**, **Gérer un membre** (chef), **Quitter le groupe**, et ceux des activités en cours (« Rejoindre le groupe dans la Caverne », « Je suis prêt » pendant un appel).
- **Inviter** : un bouton par joueur en ligne (le même monde d'abord, les plus proches en premier) et un champ « nom du joueur ».
- **Gérer un membre** : choisir un membre, puis **Nommer chef** ou **Exclure**.
- **Recevoir une invitation** n'ouvre rien (on peut être en combat) : un message de chat avec **[Accepter] [Refuser]** cliquables, un rappel dans la barre d'action, et l'invitation dans la fenêtre Groupe.
- Commande de secours **`/groupe`** : `inviter <joueur>`, `accepter [joueur]`, `refuser [joueur]`, `quitter`, `exclure <joueur>`, `chef <joueur>` ; sans argument, elle ouvre la fenêtre.

## 3. Voir son groupe

- **La barre de localisation** (au-dessus de la barre d'XP) montre chaque coéquipier du même monde, avec sa couleur (`colors`), mise à jour chaque seconde. Seuls tes coéquipiers y sont. `locator` = `BARRE` ou `AUCUNE` pour la couper. *À surveiller : le client montre la barre de localisation à la place de la barre d'XP, qui porte le Souffle.*
- **L'onglet « Groupe » du panneau de droite** : chaque membre dans sa couleur, ses PV, et sa distance avec une flèche (relative à ton regard), ou le monde où il est, ou « hors ligne ».
- Les **messages du groupe** (arrivées, départs, nouveau chef, appels) vont à tous ses membres, dans le chat.

## 4. Ce que le groupe change

- **Pas de dégâts entre coéquipiers** (frappe en arc, projectiles).
- **Les quêtes en commun** : un monstre tué par un membre fait avancer les objectifs « tuer » de chaque coéquipier dans le même monde et à moins de `questShareRadius` (48 blocs), et chacun reçoit ses objets de quête lâchés par ce monstre. « Parler », « aller à », « rapporter » restent personnels.
- **Le butin reste personnel**, comme avant.

## 5. L'appel (ready check)

Une activité de groupe (un donjon) commence par **un appel** lancé par le chef : chaque autre membre en ligne reçoit une fenêtre « **[Prêt] [Pas cette fois]** » (et les mêmes boutons dans le chat et dans la fenêtre Groupe). Le chef est prêt d'office.

- Tout le monde en ligne a coché **Prêt** → l'activité démarre avec eux.
- Un refus, `readySeconds` (60 s) sans réponse, ou un changement dans le groupe → l'appel est annulé et le groupe prévenu. Le chef peut l'annuler.
- Les membres hors ligne ne comptent pas.

## 6. Dans le donjon

- **Seul le chef** lance un donjon (`/donjon entrer`) quand d'autres membres sont en ligne → l'appel. Tous prêts → le run s'ouvre et **tout le monde y entre ensemble**, d'où qu'il soit. Un membre déjà dans un autre donjon bloque le départ.
- **Le run appartient au groupe** : un membre qui en est sorti (ou qui arrive dans le groupe) le **rejoint** depuis la fenêtre Groupe tant que le run n'est ni gagné ni échoué. `/donjon rejoindre` devient une commande d'admin (tests).
- Quitter le groupe en plein donjon : on finit son run, mais on ne peut plus y revenir.
- **La difficulté** suit le nombre de joueurs du run debout quand une salle se réveille (ou quand une apparition répétée a lieu) : `difficulty.mobCount`, `mobHealth`, `guardianHealth` donnent les multiplicateurs pour 1, 2, 3, 4 joueurs (premier jet, à peaufiner). Un compte non entier est arrondi au hasard (1,5 → 1 ou 2). Les pièges ne changent pas.

## 7. Code

| Fichier | Rôle |
|---|---|
| `mmo/group/Group` | Membres (ordre d'arrivée), chef, noms, déconnexions, appel en cours |
| `mmo/group/GroupService` | Invitations, accepter/refuser, quitter, exclure, nommer chef, déconnexions ; `groupOf`, `onlineMembers`, `areMates`, `questSharers` ; extensions `addAction` / `addWhereLabel` (le donjon y ajoute « Rejoindre » et « dans la Caverne ») |
| `mmo/group/ReadyCheck` | L'appel |
| `mmo/group/GroupDialogs` | Les fenêtres (clé `holyngots:group`) |
| `mmo/group/GroupLocator` | La barre de localisation |
| `mmo/group/GroupTuning` | `config/groupe.json5` |
| `commands/GroupCommand`, `player/menu/entries/GroupEntry`, `ScoreboardTab.GROUP` | Commande, Journal, onglet |

## Parking

Chat de groupe (`/g`), butin partagé, groupes de plus de 4, groupe sauvegardé au redémarrage, marqueur d'un coéquipier dans un autre monde.
