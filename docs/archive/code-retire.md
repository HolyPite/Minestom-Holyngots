# Archive — code retiré

Ce qui a existé, pourquoi on l'a retiré et comment le récupérer. Rien n'est perdu : tout est dans git.

**Récupérer un fichier :**
```bash
git show archive/pre-jalon-0:src/main/java/org/example/mmo/npc/dialog/BookGuiManager.java
```
**Repartir de l'état complet d'avant le nettoyage :**
```bash
git checkout -b exploration archive/pre-jalon-0
```

---

## Jalon 0 — tag `archive/pre-jalon-0` (2026-10-13)

| Retiré | Ce que c'était | Pourquoi |
|---|---|---|
| `mmo/dev/advancementui/` (14 classes), `AdvancementUiCommand` (`/advui`), `resources/skilltrees/basic_combat.json`, `docs/advancement-ui-tools.md` | Un arbre de compétences affiché dans l'écran des advancements, défini en JSON, qui s'ouvrait à la première connexion | Une démo sans rôle dans le design : la progression passe par les Cercles (gemmes) et les rangs. **Technique réutilisable** si on veut un jour afficher un arbre (de rangs, de rituels) dans l'UI des advancements. |
| `mmo/npc/dialog/BookGuiManager` | Les dialogues de PNJ dans un livre écrit (`OpenBookPacket` + `ClickEvent`) | Remplacé par `NpcDialogService` (API de dialogues native 1.21.6+). |
| `core:frenzy_buff` (`FrenzyPower`), `core:bulwark_shield` (`BulwarkShieldPower`) | Des buffs par effets de potion vanilla | Sans effet : le moteur de combat lit `StatType`, pas les potions. `MobSkills.frenzy/bulwark` utilisent maintenant `gem:frenzy` / `gem:bulwark` (modificateurs d'attributs). **Effet de bord : les buffs du loup et du gardien englouti fonctionnent réellement, à rééquilibrer si besoin.** |
| `MobRiderConfig` + `MobArchetype.Builder.rider(...)` | Une config « mob chevauchant un autre mob » | Stockée par le builder mais jamais lue : les montures n'ont jamais été implémentées. |
| Quêtes `Try`, `SpeedTrial`, `TheGrandTour` | Quêtes de test (tutoriel, course chronométrée, tour des PNJ qui donnait l'arme admin) | Contenu de test. `RitualQuest` dépendait de `speed_trial` : ce prérequis a été retiré. |
| Zone `projectile_range` | Le « champ de tir du culte » (bandit_slinger, cult_pyromancer, tidal_trident) | Zone de test des IA à distance. Ces mobs restent invocables avec `/spawnmob`. |
| Commandes `/npcdialog`, `/npc_interact` | Routes internes des boutons de dialogue PNJ (`run_command`) | Visibles dans l'autocomplétion des joueurs. Les boutons envoient maintenant un clic custom (`DialogAction.Custom` → `PlayerCustomClickEvent`). `/npc_interact` n'était plus appelée nulle part. |
| `combat/util/CombatTags`, `utils/Explosion/Explosions`, `utils/Tables`, `utils/List` | Des utilitaires | Jamais référencés. |

## La barre de boss de la Garde — tag `archive/garde-barre-boss` (2026-10-24)

| Retiré | Ce que c'était | Pourquoi |
|---|---|---|
| `combat/ui/GuardBarService`, `combat.json5 → garde.bossBarRadius` | Une barre de boss « Garde » / « BRÈCHE » pour les mobs `MobTag.BOSS`, montrée aux joueurs à moins de 32 blocs | Confondue avec une barre de vie. La Garde est maintenant une ligne de l'étiquette de chaque mob (`MobHealthBarService`), boss compris. |

## L'équipement de test — tag `archive/equipement-test` (2026-10-28)

| Retiré | Ce que c'était | Pourquoi |
|---|---|---|
| `items/WEAPON/` : ArcaneWand, AssassinDagger, Excalibur, FireBrand, FrostcasterStaff, HunterShortbow, IceWand, SunkenGuardianHalberd, VoidBlade, WarHammer ; `items/ARMOR/` : Polstron, SunkenGuardianPlate | Les armes et armures de test (Excalibur à 100 d'attaque, une dague épique moins forte qu'un marteau rare…) | Remplacées par le catalogue de `design/equipement.md` (`mmo/item/gear/`). Les mobs legacy portent et lâchent maintenant `lance_guilde`, `cuirasse_garde`, `veste_recrue`, `arc_guilde`. `admin_slayer` reste, en `DEV`. **À reprendre** : les baguettes et bâtons (`MAGIC_ATTACK`) reviendront avec les Cercles et le mana. |

### Reporté (pas supprimé)
- **XP et niveaux** (`PlayerData.level/experience`, `grantExperience`, `ExperienceReward`, `QuestStep.requiredLevel`) : ils seront **remplacés** par la réputation et les rangs au jalon 3 plutôt que supprimés maintenant, car le verrou de niveau des quêtes deviendra un verrou de rang.
