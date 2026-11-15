# Le pack de ressources : objets, armures et mobs modélisés

> **Statut : PROPOSITION** (2026-11-15). Validé dans le bac à sable `C:\Users\paulg\IdeaProjects\Custom_entities_and_items` (mêmes versions que nous) : relire ses `docs/integration-holyngots.md` et `docs/problemes-rencontres.md` avant chaque étape. Hors jalon (outil transverse), mais il sert le jalon 2 : icônes du butin, look du Gardien.

## 1. Le but

Holyngots n'a aujourd'hui **aucun pack** : tout est vanilla, et le `CUSTOM_MODEL_DATA` posé sur chaque objet ne sert qu'à retrouver son id (`ItemUtils`). On veut :

1. un **pack généré au démarrage** depuis les fichiers du dépôt et servi par le serveur lui-même (obligatoire pour jouer) ;
2. des **objets** à l'apparence propre (2D ou 3D Blockbench) ;
3. des **armures** à texture portée propre ;
4. des **mobs modélisés et animés** (WorldSeedEntityEngine, « WSEE ») ;
5. plus tard, une **police** pour des jauges dessinées (Souffle, Garde, vie).

Il n'existe encore **aucune texture ni aucun modèle** : on démarre avec des **placeholders** faits par Claude (§6), soignés et cohérents, que HolyPite reprendra un par un en gardant les mêmes noms de fichier.

## 2. Trois étapes, chacune testable seule

| Étape | Contenu | Risque |
|---|---|---|
| **1. Pack + objets** | Le pack servi, `GameItem.Builder.model()`, un premier lot d'icônes | Faible : un objet sans modèle garde son look vanilla |
| **2. Armures** | Une apparence portée par set du catalogue | Faible |
| **3. Mobs WSEE** | La bibliothèque, puis un premier mob, puis le branchement complet | **Élevé** : on avance par petites sous-étapes (§5) |

La police HUD vient après, quand on refera les jauges.

## 3. Le pack

- **Code** : package `org.example.mmo.pack` (repris du bac à sable : `ResourcePackBuilder`, `PackHttpServer`, `PackService`, `LanAddress`, `ClasspathFiles`), namespace **`holyngots`**.
- **Sources** dans le dépôt : `src/main/resources/pack/` copié tel quel (`assets/holyngots/textures/...`), `src/main/resources/bbmodel/item/<id>.bbmodel` (objets 3D), `src/main/resources/bbmodel/mob/<id>/<id>.bbmodel` (mobs).
- **Construction** au démarrage, après `ItemBootstrap` (le pack lit `ItemRegistry`) : zip **déterministe** (entrées triées, date fixe) → SHA-1 stable → le client garde son cache tant que rien ne change.
- **Envoi** dans `AsyncPlayerConfigurationEvent`, pack obligatoire (Minestom expulse en cas de refus). Format lu dans `MinecraftServer.RESOURCE_PACK_VERSION` (88 en 26.2), jamais codé en dur.
- **Hébergement** : le serveur HTTP intégré sert `/pack/<sha1>.zip`. Le client télécharge **directement** : en local, l'IP du réseau (`LanAddress`) ; avec playit.gg, il faut **un deuxième tunnel** vers le port du pack, ou mettre le zip ailleurs (n'importe quel hébergement statique : l'URL au SHA-1 suffit).
- **Réglages** `config/pack.json5` :
  - `mode` : `SERVI` (serveur intégré) / `EXTERNE` (URL donnée) / `AUCUN` (pas de pack, pour déboguer) ;
  - `port` (8765), `publicHost` (vide = détecté), `externalUrl` ;
  - `prompt` : le message affiché au joueur.
- **Build** : `Add-Opens: java.base/java.lang` dans le manifeste (exigé par WSEE, étape 3). On garde notre jar sans suffixe `-all`.

## 4. Objets et armures

**Objets.** `GameItem.Builder.model()` donne à l'objet le composant `item_model = holyngots:<id>`. `model("autre_id")` réutilise le modèle d'un autre objet : utile pour les familles générées (le catalogue d'équipement, les cristaux) tant qu'il n'y a pas un modèle par objet. À la construction du pack, pour chaque objet avec un modèle :
- si `bbmodel/item/<id>.bbmodel` existe → modèle 3D (`ItemModelBaker`, réduction automatique dans la limite [-16, 32]) ;
- sinon si `textures/item/<id>.png` existe → modèle 2D (`handheld` pour une arme, `generated` sinon) ;
- sinon → **un avertissement au démarrage et le look vanilla**. Le bac à sable plantait dans ce cas ; nous, on ne plante pas.

`CUSTOM_MODEL_DATA` **reste** : c'est l'identifiant de l'objet (`ItemUtils`).

**Armures.** Un `asset_id` par set (`ArmorWeight` × `Outfit` : 15 sets) posé par `GearCatalog` dans le `look` (composant `equippable`), textures `textures/entity/equipment/humanoid/<set>.png` et `humanoid_leggings/<set>.png` (patron 64×32). **Aucun attribut d'armure** : les stats restent dans `StatMap`. Les garnitures et la teinture actuelles disparaissent quand un set a sa texture. Les mobs équipés en profitent aussi (`MobSpawnService` passe par `toItemStack()`).

**Fioles** : elles restent vanilla dans un premier temps. Une fiole pleine est une potion teintée par son liquide. Un modèle custom devra garder cette teinte (source de teinte `potion` des définitions d'objet) : à faire une fois le reste en place.

## 5. Les mobs modélisés (le gros morceau)

Le principe (validé dans le bac à sable) :
- un mob reste une `EntityCreature` **invisible** qui porte l'IA, les stats, la vie et la barre de vie ;
- un modèle WSEE la suit : un `item_display` par os, animé par le serveur ;
- les hitbox `INTERACTION` du modèle renvoient les coups à l'entité porteuse (`setOwner`). `CombatListener` ne change donc pas.

On avance **par sous-étapes**, chacune commitée et testée avant la suivante :

| | Sous-étape | Ce qu'on vérifie en jeu |
|---|---|---|
| **3a** | Dépendance WSEE, la **racine sûre** (contournement du bug WSEE 13.0.4 + Minestom 2026.10, piège 10 du bac à sable), génération des modèles dans le pack, une commande admin qui pose un modèle immobile | Le modèle apparaît, s'anime en boucle, disparaît proprement |
| **3b** | `ModeledMob` branché sur `MobArchetype.entityFactory` : un mob modélisé qui se bat avec l'IA, les stats et la barre de vie de l'archétype | `/spawnmob` : il poursuit, frappe, prend des coups, meurt |
| **3c** | Les animations aux bons moments : marche et repos, attaque (mêlée de `CombatListener`, préparation de `TelegraphedAttackGoal`, `ChargeGoal`), coup reçu, Brèche, mort | Chaque animation part au bon moment, sans glissade |
| **3d** | La compatibilité avec nos systèmes : victoire de donjon et arène (qui retirent les monstres d'un coup), corps pour les Rampants, la nuée, la noyade (`WaterMovement`), le groupe de difficulté | Un run complet avec ce mob |
| **3e** | Les boss : le moteur de Gardien pilote des poses et des parties : à concevoir à part | (plus tard) |

Règles retenues du bac à sable :
- **Format Blockbench « Entité Bedrock »**, **un seul os racine** `root` (les hitbox à part), os spéciaux `hitbox*` et `head`. Un contrôle au démarrage refuse un modèle à plusieurs racines.
- **Le matériau réservé à WSEE** est `MAGMA_CREAM` : WSEE réécrit sa définition d'objet. Il ne sert à rien d'autre dans Holyngots (vérifié), et doit le rester.
- **Le dossier des modèles générés** doit rester sur le disque tant que le serveur tourne : on le met dans `run/wsee/`, ignoré par git.
- **L'entité porteuse** a une boîte de collision proche du modèle : la barre de vie et le pathfinding se calent sur elle.
- **Les animations** :
  - les boucles ne se relancent qu'au **changement** d'état ;
  - la mort se joue sans fondu, puis le mob est retiré quand l'animation se termine. Ce retrait retardé doit rester compatible avec `DungeonVictory`, qui retire tout d'un coup.
- **Le coût réseau** : un mob, c'est une entité par os. Une meute de 5 Grégane à 10 os, c'est 50 entités. Il faut viser des modèles sobres (6 à 12 os) pour les monstres en nombre, et garder les détails pour les Gardiens.

**Premier mob proposé : le Sac-Vorbace.** Il est seul, il a une silhouette marquée (la poche), et ses attaques à animer sont claires (charge, morsure, poche percée). La Grégane vient après : elle demande des modèles légers, puisqu'elle vient en meute.

## 6. Les placeholders

Rien n'existe encore, donc Claude fait une **base soignée** que HolyPite reprendra.

**Méthode** (leçon du bac à sable : construire un gros modèle pas à pas avec le MCP Blockbench n'est pas fiable) :
- les textures et les `.bbmodel` sont **générés par des scripts** (`tools/art/`, Python sans dépendance), de façon reproductible ;
- Blockbench (son MCP) sert à **voir, vérifier et retoucher**.

Les fichiers ont leur **nom définitif** : les remplacer suffit, sans toucher au code.

**Style** : pixel art 16×16 pour les icônes, la palette de la DA (`direction-artistique.md`), la couleur de la rareté en accent. Pour l'Éther et les Cercles, un même gabarit décliné, pour que la famille se reconnaisse.

**Premier lot (étape 1)** :

| Objets | Nombre | Idée |
|---|---|---|
| Cercles | 9 + 3 témoins | Un disque gravé, une rune par famille (mobilité, feu, défense…), le cadre en couleur de rareté |
| Sacs | 6 | Du sac de toile au « ventre » organique, un par rareté |
| Babioles | 5 | Os rongé, éclat de chitine, dent cariée, boucle rouillée, croûte d'Ichon |
| Cristaux d'Éther | 12 | Si la fiche `ether.md` est validée avant |
| Armes | 30 | En 2D d'abord, une silhouette par famille et un détail par rareté ; quelques légendaires en 3D Blockbench |

**Les armures (étape 2)** : 15 sets, des textures 64×32 simples (le poids se lit à la matière : tissu, maille, plaques).

**Le Sac-Vorbace (étape 3)** : un modèle Blockbench d'environ 10 os, avec repos, marche, charge, morsure, coup reçu et mort.

## 7. Questions ouvertes

1. **Hébergement avec tes potes** : un deuxième tunnel playit pour le port du pack, ou un hébergement externe ?
2. **Premier mob** : d'accord pour le Sac-Vorbace ?
3. **Le premier lot d'icônes** : cet ordre, ou une priorité ?
4. **Le MCP Blockbench dans ce projet** : à ajouter au `.mcp.json` de Holyngots, avec des chemins en `/` (piège 2 du bac à sable).
