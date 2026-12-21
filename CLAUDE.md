# Minestom-Holyngots — CLAUDE.md

Action-RPG MMO server built on [Minestom](https://github.com/Minestom/Minestom) (2026.10.07, Minecraft 26.2), Java 25, Gradle 9.8.1.

> **Docs** : `docs/README.md` is the index — `docs/plan/` (roadmap, to-test list), `docs/design/` (one design sheet per system, `design/combat/` for combat), `docs/guides/` (art direction, dungeon sign catalogue), `docs/archive/` (removed code, outdated guides). New design sheet → `docs/design/<system>.md` + a line in the index.
>
> **Plan de jeu** : `docs/plan/vision-et-roadmap.md` is the source of truth for *what* to build — pitch, 4 pillars, milestones (jalons) with playable exit criteria, and a "Parking" list for ideas that don't serve the current jalon. Check it before starting any feature; tick its checkboxes when a task lands. Removed code is listed in `docs/archive/code-retire.md` (recoverable from git tags). **`docs/plan/a-tester.md`** lists what is coded but not yet verified in game (multiplayer, full inventory, balance…): add a line whenever a feature lands without a full in-game test, tick it once verified.

---

## Build & Run

```bash
./gradlew compileJava          # compile only (fast check)
./gradlew build                # full shadow jar → build/libs/
java -jar build/libs/Minestom-Holyngots-1.0-SNAPSHOT.jar
```

Server listens on `0.0.0.0:25565`. Player data saved to `playerdata/`, worlds in `worlds/`.

### Config files (`config/`)

`org.example.config.ConfigService` maps each registered config to a POJO whose **field initialisers are the defaults**: a missing file is created from them, missing keys keep their default, and a file that fails to parse is left alone with the previous values kept. Files are JSON5-ish (`//` comments, lenient Gson) and are **regenerated** from the POJO after each successful load (only rewritten when the text changes): values are kept, key order and descriptions follow the code — so document every tunable with `@Comment("…")` (field = line above the key, class = file header; French, player-facing tone). POJOs inside lists and maps are written as objects too; their field comments appear only on the first one of each class, and `null` fields are omitted (use `null` defaults for optional keys).

**One file or one folder.** `ConfigService.register("groupe.json5", …)` = one file. A path without extension (`register("donjons", …)`) = a **folder**: the game still gets one POJO, split into files by its top-level fields — `@ConfigFile("name")` puts a field in `<folder>/name.json5` (several fields may share a file; a file holding a single object or map field contains it directly, otherwise the fields are its keys), unannotated fields go to `<folder>/general.json5` (header = the class `@Comment`), `@ConfigFolder("name")` stores a `Map<String, …>` one entry per file in `<folder>/name/<key>.json5` (`depth = 2`: a map of maps, `name/<key>/<subkey>.json5`; adding / deleting a file adds / removes an entry). Part headers = the field's `@Comment` + a reload reminder. **One file per thing that grows** (one per creature, Guardian, dungeon, loot table): a new Guardian = a new field with its own `@ConfigFile`, a new dungeon or loot table = a new file. Migration: a missing `foo.json5` comes from a legacy `foo.json`; a missing folder `foo/` is split from a legacy single file `foo.json5`, which is then moved to `config/ancien/` (git-ignored). `/reloadconfig` (admin) reloads every registered config live and re-sends command trees / menu entries. Services must read the POJO **at use time** (not copy it into `static final` constants) so reloads apply. Values edited in game (e.g. dungeon rooms) are written back with `ConfigService.save(path, pojo)` (same path as registered: `"donjons"`).

| Path (`config/…`) | POJO | Files | Versioned? |
|---|---|---|---|
| `admins.json5` | `AdminRegistry.FileFormat` | one file | no — per deployment (git-ignored) |
| `groupe.json5` | `mmo/group/GroupTuning` | one file: `maxSize`, `inviteSeconds`, `disconnectGraceSeconds`, `readySeconds`, `questShareRadius`, `locator` `BARRE`/`AUCUNE`, `colors`, `difficulty.mobCount` / `mobHealth` / `guardianHealth` / `basinCapacity` = multipliers for 1–4 players | yes |
| `alchimie/` | `mmo/alchemy/AlchemyTuning` | `liquides.json5` (`liquids`: id → name, `suffix` added to a filled vial's name, `color`, lore line, optional `vials` = the only vials that hold it safely + `crackChance` / `crackDamage` for the others — `acide`, optional `drink` = what one gulp does — `soin`), `boire.json5` (`drinking.cooldownSeconds`, shared by every gulp), `fioles.json5` (`vials`: vial item id → capacity in doses) | yes |
| `equipement/` | `mmo/item/gear/GearTuning` | `budget.json5` (`growthPerRarity` = × per rarity step, attack / armour / health of the common step, share of each armour piece), `familles.json5` (per `WeaponFamily`: cooldown, attack factor, range, angle, Impact, `scaled` / `flat` extra stats), `poids.json5` (per `ArmorWeight`: armour / health factors, extra stats per piece). **Read once at boot** when the items are built: a change needs a restart | yes |
| `sacs.json5` | `mmo/bag/BagTuning` | one file: `rows` per rarity (1–6), `magnetRadius` per rarity + `magnetSpeed`, `powers` (rarity from which each power comes: `store`, `sort`, `belt`, `quickSearch`, `digest`), `digestion` (`valueByRarity`, per-item `values`, `excludedCategories`), `vorbacePocketChance` + `vorbacePocketRarities` | yes |
| `combat/` | `mmo/combat/CombatTuning` | `souffle.json5`, `esquive.json5` (`dodge`), `garde.json5`, `coups.json5` (`hits.immunityMs`: post-hit window) | yes — tuning is shared |
| `bestiaire/` | `mmo/mob/bestiary/BestiaryTuning` | `commun.json5` (`common.waterSpeedPercent`: path speed in water), one per creature: `gregane.json5`, `sac_vorbace.json5`, `rampant.json5` | yes |
| `gardiens/` | `mmo/mob/boss/GardienTuning` | `commun.json5` (`common`: reset `REINITIALISE`/`RIEN`, threat window and Impact weight, attack gap, test-arena radius), one per Guardian: `ostiaire.json5` (stats, scale, emerge/roar ticks, weak-point factors, phase-2 threshold, Nœuds, cords, rage, heart display, one block per attack `sweep`/`slam`/`fixation`/`spit`/`tendril`/`summon`/`charge`/`pulse`) | yes |
| `arene/` | `mmo/arena/ArenaTuning` | `lieu.json5` (`place`: map + positions), `cycle-jour.json5` (`dayCycle`), `vagues.json5` (`waves`, growth, extra-player bonus, delays, pause), `butin.json5` (`loot`: table name + reward / cash-out calendars) | yes |
| `butin/` | `mmo/loot/LootTuning` | `roulette.json5`, `tables/<catégorie>/<table>.json5` (`categories` → `LootTable` of draws: `arene/vague`, `donjon/caverne_salle`, `donjon/caverne_coeur`, `donjon/cadavre_monstre` / `cadavre_aventurier` / `cadavre_marchand`) | yes |
| `donjons/` | `mmo/dungeon/DungeonTuning` | `general.json5` (`closeEmptySeconds`, `groupWipe`, `voidFallDepth`, `generationAttempts`, `cuveLiquid`), `panneaux.json5` (`markers`), `victoire.json5` (`victory`), `pieges.json5` (`traps.claqueur` / `traps.bulbe`), `sources.json5` (per source kind: `look` `AFFICHEE`/`ENTITE`, block, size, HP, message), `bassins.json5` (`basins`: per liquid capacity, start fill, recharge, disturb chance/mob, burst doses, steps, crust, radius, `level` `BAISSE`/`FIXE`, contact damage / slow, empty message), `estomac.json5` (`stomach`: smell rooms / message / particles, gas frequency / rooms / speed, `corpsesPerStomach`, corpse kind chances and tables), `liste/<id>.json5` (`dungeons`: name, build `world`, `wallBlock`, `heartTable`, `rooms`, `defaultSize`, `loopChance`, `sizes` = main path, branches, branch length, `cuve` / `estomac` %, `organs` `CHACUN`/`UN_SEUL`) | yes |

New tunable system → a new POJO + `ConfigService.register(...)` at boot (a folder with `@ConfigFile` parts as soon as it has several themes or one entry per thing), instead of hard-coded constants.

---

## Minestom MCP server

A dedicated MCP server (`mcp__minestom__*`) exposes the **upstream Minestom source code** as queryable tools. Use it as the authoritative reference whenever you need to know what an API actually does — Minestom is fast-moving and the local sources jar / javadoc is often less convenient than these tools.

**When to reach for it**
- Before calling an unfamiliar Minestom API (events, packets, entity/instance methods, attributes, registries) — read the real source instead of guessing the signature.
- When a Minestom behaviour surprises you (event ordering, packet timing, default values) — confirm against the implementation, not memory.
- When porting/adapting an upstream pattern: check how Minestom itself does the same thing (e.g. how vanilla goals navigate, how `EntityDamageEvent` is fired).
- When debugging a `NoSuchMethodError` / signature mismatch after a Minestom bump — the MCP reflects the version on the classpath.

**Tool cheat-sheet** (use in this rough order — cheapest queries first)

| Tool | Use it to… |
|---|---|
| `search_class(query)` | Find a class by partial name. First stop when you have a name in mind (`"BossBar"`, `"Navigator"`). |
| `search_code_content(keyword)` | Grep across the full Minestom source. Use when you know the *behaviour* but not the class (`"showTitle"`, `"updateViewableRule"`, a packet name). |
| `list_packages()` | Get the full package list. Use for orientation when you don't even know which area to search. |
| `list_classes_in_package(package_name)` | Enumerate a package once you've narrowed down (`net.minestom.server.entity.ai.goal`). |
| `read_class_code(class_name)` | Read the full source of a specific class. The expensive call — only after the searches above pinpoint the target. |
| `read_readme()` | Upstream README overview / examples. Rarely needed once you know the project. |

**How to use it well**
- **Prefer it over web searches** for any Minestom API question — the MCP is faster and matches the exact version we depend on.
- **Don't dump entire packages**: `list_classes_in_package` then `read_class_code` on the one or two classes that matter. Avoid reading 10 classes "just to see".
- **Search before reading**: a `search_code_content` for a method name usually points straight at the relevant file, saving a full class read.
- **Use it to verify, not just discover** — when you're about to add a workaround for "Minestom doesn't support X", confirm with the MCP first; the API often exists under a different name.
- The MCP is **read-only reference** for upstream Minestom — *not* for this project's code. Use Grep/Read on the local repo for our own classes.

**Keep the MCP data in sync with the libraries.** The MCP servers are local Python scripts in `C:\Personnel\Fat projet\servers-mcp\` that read a **source copy** next to them — it does not follow our dependencies by itself. Only `minestom` is wired into this project (`.mcp.json`, untracked, with IntelliJ's `idea`); the others exist and can be added there when needed:

| Server | Source copy | Must match |
|---|---|---|
| `minestom` | `minestom-mcp/MinestomCore` (git clone, checked out on a **tag**) | `net.minestom:minestom` in `build.gradle.kts` (tag = the version string, e.g. `2026.10.07-26.2`) |
| `wsee` | `wsee-mcp/WSEECore` (git clone of WorldSeedEntityEngine) | the WSEE version we depend on, once we do |
| `minecraft` | `minecraft-mcp/minecraft` (decompiled vanilla, no git) | the Minecraft version of our Minestom (`SharedConstants.RELEASE_NETWORK_PROTOCOL_VERSION`) |
| `paper` | `paper-mcp/PaperCore` (git clone) | not used by this project |

At the start of a session that leans on one of them, and after any dependency bump, compare its version with ours (`git -C <clone> describe --tags`, `gradle/libs.versions.toml`). If it lags, tell the user and offer to update it (`git fetch --tags` + `git checkout <tag>`; the servers read the files on every call, so no restart is needed). Never trust an API seen through an outdated MCP: compiling against the real dependency is the final word.

---

## Architecture overview

### Entry & wiring

| File | Role |
|------|------|
| `Main.java` | Minestom init, player join/disconnect events |
| `bootstrap/GameLifecycle.java` | Registers ALL gameplay systems, builds event node hierarchy |
| `bootstrap/GameContext.java` | Global singleton — access via `GameContext.get()` |
| `bootstrap/InstanceRegistry.java` | World instance registry |
| `bootstrap/InstanceBootstrap.java` | Anvil world loading |
| `bootstrap/InstancesSaving.java` | Periodic chunk save |

Event node hierarchy (created in `GameLifecycle`):
```
globalEvents
└── gameNode          (all events, filtered to game instances)
    ├── playerNode    (PlayerEvent)
    ├── entityNode    (EntityEvent)
    └── inventoryNode (InventoryEvent)
```
Each system calls `MySystem.init(relevantNode)` in `registerGameplay()`.

### Auto-scan (ClassGraph)

Several systems use ClassGraph to discover content without manual registration:
- **Items** — `ItemBootstrap` scans `org.example.mmo.item.items`
- **Mobs** — `MobBootstrap` scans mob archetype/AI/loot packages
- **Powers** — `PowerBootstrap` scans `org.example.mmo.item.power.powers` (looks for `@PowerId`)
- **Quests** — `QuestBootstrap` registers quest classes
- **NPCs** — `NpcBootstrap` scans `org.example.mmo.npc.npcs`

Static blocks run automatically when the class is touched by ClassGraph.

### Static block pitfall — compile-time constants

If a class exposes `public static final String ID = "my_id"` **and** that ID is used by another class, the JVM inlines the value at compile time — the declaring class's static block **never runs**.

**Fix**: always assign `ID` inside the static block:
```java
public static final String ID;
static {
    ID = "my_id";          // not a compile-time constant → class initializes normally
    SomeRegistry.register(...)
}
```
This pattern is mandatory for all shop files and any registry-registering class whose `ID` is referenced externally.

---

## Key systems

### Combat (`mmo/combat/`)

The central gameplay system. **The `Combat-engine-modif` branch is the active work area.**

| File / package | Role |
|---|---|
| `CombatEngine` | Pure damage calculation — `calculateDamage(attacker, victim, type, element)` returns a `CombatResult`. Resolves attack/defense from `StatType`, applies penetration, crit, charge multiplier from `AttackSpeedManager`. |
| `CombatListener` | Wires melee attacks (`EntityAttackEvent`) into `CombatEngine`. The player cleave asks `HitBox.consumeAim`: a struck boss hitbox (an `INTERACTION` entity) adds its owner to the swing's victims with the box's damage / Impact factors (weak points, Nœuds). |
| `CombatProjectileListener` | Projectile hits → `CombatEngine`. |
| `CombatResult` | DTO: final damage, crit flag, mitigated amount, log lines. |
| `mechanic/AttackSpeedManager` | Per-entity charge value (0..1) that scales damage; rebuilds via attack-speed stat. |
| `CombatTuning` | Souffle + dodge values from `config/combat/` (see *Config files*). `SouffleService` / `DodgeService` read `CombatTuning.get()` on every use. |
| `mechanic/SouffleService` | The **Souffle** (design: `docs/design/combat/souffle-esquive.md`; numbers below are the `combat/` defaults). Per-player pool `100 + STAMINA` (min 10), regen `25/s + STAMINA_REGEN` after 0.8 s without spending. Shown on the XP bar (ratio) + level number (value). `trySpend` succeeds while any Souffle remains — overspending drops to 0 and **exhausts** (`SouffleState.EPUISE`: -20 % speed modifier `holyngots:souffle_exhausted`, no spending, 1.5 s regen pause then half regen, recovers at 40 %). `HALETANT` (≤ 25 %) only plays a panting sound. Attacks and sprint are free. |
| `mechanic/DodgeService` | Active dodge on the **swap-hands key (F)** — the swap is cancelled. **Sustained** dash along WASD input (`player.inputs()`), backwards when idle: velocity 20 b/s re-applied every tick for 5 ticks (a one-shot impulse is eaten by ground friction), then 35 % kept for a short slide — ~6 blocks; a temporary `MOVEMENT_SPEED` modifier (`holyngots:dodge_fov`) widens the client FOV for the speed feel, cloud trail + `entity.breeze.wind_burst`; one air dodge per jump; 10-tick min interval; blocked when dying / stunned / exhausted. Cost `25 × 100 / (100 + AGILITY)`. I-frames 300 ms are honoured by `CombatEngine` through `DodgeService.absorbs(victim)` (melee, telegraphed, projectiles — not DOT/environment). A hit absorbed in the first 200 ms is a **perfect dodge**: +15 Souffle, chime + particles, and `consumeRiposte` makes the next swing within 1 s count as `PERFECT` charge (`CombatListener`). The old random `DODGE` stat is gone — `AGILITY` replaces it. Opt-in **double-tap** (player option `DoubleTapDodge`: `OFF` / `SIDES_AND_BACK` / `ALL_DIRECTIONS` — forward is separate because double-tap forward is also vanilla sprint): rising edges of `ClientInputPacket` (global `PlayerPacketEvent`) within 250 ms dodge in that key's direction. |
| `mechanic/HitImmunity` | Who may not be hit (players only). **Post-hit window**: a creature's blow (mob melee in `CombatListener`, mob projectiles, `TelegraphedAttackGoal`, `ChargeGoal`, `BossFight.strike` / `strikeTrue`) asks `immune(victim)` before striking — skipping knockback and on-hit hooks too — and calls `hit(victim)` once landed, opening `combat/coups.json5 → hits.immunityMs` (500 ms) during which no other creature's blow lands (no more juggling by a pack); damage over time (acid, fire, clouds, traps) neither opens nor respects it. **Always-immune rules** `addImmunity(Predicate<Player>)` (god mode, `AdminToggleService`). Its `EntityDamageEvent` listener is registered **first** (`GameLifecycle`, before `CombatListener`): it cancels damage aimed at an always-immune player, and creature damage inside a window — a cancelled event skips every later listener, so `PlayerDeathService` never starts a death sequence for a god-mode player. |
| `mechanic/RiposteBuff` | One-shot bonus on a player's next melee swing (`damageMultiplier`, `stabilityDamage`, expiry). Armed by `gem:riposte`; `CombatListener.performCleaveAttack` consumes it once per swing and applies it to every victim. |
| `mechanic/StabilityManager` | The **Garde** (stat `MAX_STABILITY`, design `docs/design/combat/garde.md`, values `combat/garde.json5`). Mobs only — players have none. Impact (`STABILITY_BREAK`) wears it down: player melee applies `meleeImpact(attacker, charge)` = (weapon Impact + `baseImpact`) × charge factor from `performCleaveAttack` — same `AttackSpeedManager` charge as damage: 0 below `minChargeForImpact`, ramp `^chargeExponent` up to the perfect window, `perfectImpactFactor` inside, ×1 beyond (spam never breaks a guard); mobs and projectiles apply raw Impact from the `EntityDamageEvent` listener. Shown as a line of the mob's nameplate (`MobHealthBarService`, bosses too — the old boss bar is gone): hidden while intact, `◆◇ Garde` once worn, `BRÈCHE` while broken; plus cues: sparks at `sparkRatio`, stagger smoke at `staggerRatio`. `forceBreach(victim, ms)` breaks it for a given time (a charge into a wall, a Guardian's cords); `addImpactListener` hears every Impact with its source (boss threat). At 100 % → **Brèche** for `breachMs`: speed root modifier `holyngots:guard_breach`, navigator cleared, **no attacks** (gated in `CombatListener` mob melee, `MobRangedAttackGoal`, `TelegraphedAttackGoal` via `isInBreach`), `breachDamageMultiplier` applied by `CombatEngine` on every path, shield-break sound + `FloatingCombatText.showBreach`. Regen after `regenDelayMs`. |
| `mechanic/HpRegenService` | Passive out-of-combat HP regen for players. Ticks once per second; heals `1 + HP_REGEN` HP if the player took no damage in the last 8 s (`DamageTracker.getLastDamageTimestamp`). Skips dying / creative / spectator. Mobs are intentionally excluded — zone leashing already restores them on aggro loss. Late-game scaling lives entirely in the `HP_REGEN` stat (item bonuses / level rewards). |
| `mechanic/HeartbeatService` | Low-HP ambience: ticks every 16 ticks (~800 ms) and plays `entity.warden.heartbeat` to any player whose `HP / maxHP < 0.25`. Audible only to the affected player (`Sound.Emitter.self()` — not broadcast). No state: when HP rises back above the threshold the next tick stops playing. Skips dying / dead / creative / spectator. |
| `mechanic/EquipmentStatsService` | Bakes the `HEALTH` stat of every equipped item into the entity's `MAX_HEALTH` attribute via a single replaceable `AttributeModifier` (key `holyngots:equipment_health`). Listens to `EntityEquipEvent` — fires for both mobs (`LivingEntity.setEquipment`) and players (`PlayerInventory.UNSAFE_itemInsert` covers armor/offhand/main-hand changes). Other stats (`ATTACK`, `ARMOR`, …) are queried per-event via `StatUtils.getTotal` and don't need baking; only `HEALTH` does, because Minestom uses `MAX_HEALTH` to clamp `setHealth`. Consequence: `StatUtils.getTotal(entity, HEALTH)` skips the per-item sum — equipment HEALTH is already in the attribute. Caveat: hotbar slot switches don't fire `EntityEquipEvent`; a weapon granting `HEALTH` won't refresh on a held-slot change (rare case — re-equip to fix). |
| `mechanic/FireBurnService` | Ignites entities that walk into a `FireDecayService`-tracked fire block and ticks a FIRE-element DOT routed to the original placing source. Per-fire metadata (`igniteTicks`, `tickDamage`, `tickInterval`) is frozen at ignition; victim `RES_FIRE` is applied at each tick (hybrid model). Source is held weakly — if it dies/disconnects, DOT continues with the frozen base and is attributed positionally as `ON_FIRE`. Self-ignition (mob walking on its own fire) is suppressed. Dying players are exempt. Use `FireBurnService.ignite(victim, source, ticks, dmg, interval)` to apply ignition programmatically (skills/powers) without a block. |
| `mechanic/damage/` | `DamageType` (PHYSICAL/MAGICAL/TRUE_DAMAGE), `DamageElement`. |
| `history/DamageTracker` | Records recent damage sources per victim (for kill attribution, loot). |
| `ui/MobHealthBarService` | Per-mob nameplate: one `TextDisplay` mounted as a passenger of the mob, shown for the mob's lifetime. At full HP it shows just the styled name; below max it renders `name\nhearts` (10-segment heart bar + numeric HP); a worn Garde adds a `◆◆◆◇◇ Garde` line (or `BRÈCHE`) between the two. The display is **not auto-viewable**: it is spawned to a player only together with its mob (Minestom's vehicle chain) or by `syncViewers` every 2 ticks with the passenger packet — shown on its own, the client loses the passenger link and the nameplate stays frozen. For the same reason a player who got it through the chain is not a manual viewer, so `dispose` sends the destroy packet itself to every viewer of the display and of its mob (`remove()` only reaches manual viewers — the nameplate of a mob killed in front of a player stayed floating). `attach(entity)` is called by `MobSpawnService` at spawn — vanilla `customName` is not used (it can't render newlines, and a passenger occludes it anyway). Predicts post-hit HP from `EntityDamageEvent` to avoid the one-strike lag (event fires before the health field mutates). |
| `ui/FloatingCombatText` | Damage numbers floating above hit entities. Visual encoding is two-axis: **timing** (`HitQuality`) drives scale + decoration (`WEAK` = small italic, `NORMAL` = medium, `PERFECT` = large bold); **crit** overlays a gold `✦` marker on each side of the number — the number itself keeps its element/type colour, so a fire crit still reads as red. Number colour: `element != NEUTRAL` → `DamageElement.getColor()`; else `PHYSICAL` → white, `MAGICAL` → light_purple, `TRUE_DAMAGE` → dark_gray. **Trajectory**: each indicator gets a random horizontal nudge + an upward kick that decays with simulated gravity + air friction — successive hits scatter into a small arc instead of stacking. **Combo stacking**: hits arriving on the same victim within 300 ms re-use the existing `TextDisplay` — total damage sums and a `×N` suffix is appended; visual properties follow the latest hit; lifetime resets per stack. **Killing-blow flourish**: `showKill(victim)` spawns a separate, non-stacked "☠ ÉLIMINÉ" indicator (scale 1.8, bold dark_red); fired from the `EntityDamageEvent` listener when `victim.getHealth() - damage.amount ≤ 0`. Environmental / DOT damage uses the no-quality overload (`NORMAL`, no crit). API takes our `DamageType` + `DamageElement` (not Minestom's `RegistryKey<DamageType>`) so callers must pass them explicitly. |
| `ui/CombatFx` | Audio impact layer played at the moment of a confirmed hit. Two stacked layers: an element/type-flavoured note (`FIRE` → `block.fire.extinguish`, `WATER` → `entity.generic.splash`, `EARTH` → `block.stone.hit`, `AIR` → `entity.breeze.shoot`, `LIGHT` → `block.amethyst_block.chime`, `DARKNESS` → `block.sculk.charge`, `MAGICAL` type when element is NEUTRAL → `entity.evoker.cast_spell`; `PHYSICAL+NEUTRAL` and `TRUE_DAMAGE` are silent here and rely on the weapon's `attackSounds`), plus a `entity.player.attack.crit` accent with randomised pitch on crits. Called from `CombatListener` (mob melee + player cleave) and `CombatProjectileListener`. |
| `ui/HitQuality` | Enum classifying an attack's timing — `WEAK` / `NORMAL` / `PERFECT`. `fromCharge(double)` maps the `AttackSpeedManager` charge to a band: `< 0.95` → WEAK, `[0.95, 1.15]` → PERFECT, `> 1.15` → NORMAL. Asymmetric around 1.0 — tapping before full charge is a real mistake, late is just patience. Populated in `CombatResult` by `CombatEngine.calculateDamageWithCharge`; projectile path always returns `NORMAL` (no charge concept). `CombatListener` propagates `result.hitQuality()` only for the player-cleave path — mob attacks show on the victim's HUD as `NORMAL` regardless, since the timing reflects mob attack-speed scheduling, not player skill. `CombatEngine.computeCDFactor` uses the same band boundaries: WEAK → `0.70 × charge²` penalty, PERFECT → `×1.05` bonus, NORMAL → flat (visual feedback and damage formula are aligned). |
| `util/StatUtils` | Resolve `StatType` totals (attribute first, transient mob-stat tag fallback). |
| `util/HealthUtils` | `damage()`, `heal()`, `resolveMaxHealth()`, `baseDisplayName()`. Nameplate rendering moved to `MobHealthBarService` — this util no longer touches `customName`. |
| `util/KnockbackUtils` | Pushes victim away from attacker. Falls back to the attacker's facing when the attacker→victim XZ delta is < 0.5 blocks **or** points backward relative to facing — fixes the "mob teleports behind me" case when a charging mob's eye→body vector is mostly vertical. |
| `util/CombatFeedback` | Action-bar helpers: `showDodge` (victim), `showCrit` (both), `showHeal` (target). The victim-side `-N PV [TYPE]` line was removed — the floating combat text + vanilla HP bar carry that info now. |

When adding combat behaviour, prefer extending the engine or adding a `mechanic/` rather than handling damage events directly.

### Items (`mmo/item/`)

Define a new item by creating a class in `mmo/item/items/<CATEGORY>/`. The static block runs at bootstrap:

```java
public final class MyItem {
    public static final GameItem ITEM;
    static {
        ITEM = new GameItem.Builder("my_item", Component.text("Mon Item", NamedTextColor.WHITE))
                .material(Material.IRON_SWORD)
                .rarity(Rarity.RARE)
                .category(Category.WEAPON)
                .stat(StatType.ATTACK, 25)
                .skill(SkillDefinition.builder("core:dash")
                        .addTrigger(SkillTrigger.RIGHT_CLICK_AIR)
                        .cooldown(Duration.ofSeconds(3))
                        .build())
                .build();
        ItemRegistry.register(ITEM);
    }
}
```

No manual registration needed — `ItemBootstrap` finds it via ClassGraph.

`GameItem.Builder` also has `.look(UnaryOperator<ItemStack>)` (extra components on the stack: dye, armour trim, a vanilla behaviour stripped) and `.effect("…")` — renders a clear **Effet** lore section (used by gems to spell out their active/triggered effect with numeric values; passive stat gems already show their `StatMap`).

**Drop/Pickup**: handled globally by `ItemEventsCustom`. Items drop with 2s pickup delay and look-direction velocity. Skills with `SkillTrigger.PICKUP` or `SkillTrigger.DROP` can override the default behavior by calling `event.setCancelled(true)`.

### Vials & liquids (`mmo/alchemy/`)

Design `docs/design/fioles-et-ichon.md`, values `config/alchimie/`. A **vial** is a `Category.CONTAINER` item with a capacity in doses (`AlchemyTuning.vials`, by item id); what it holds is **data on the stack**, not another item: tags `Vials.LIQUID` (liquid id from `AlchemyTuning.liquids`) + `Vials.DOSES`. `Vials.render(item, liquid, doses, amount)` draws it — empty: the item's glass bottle (stacks by 16) with a « Vide · contenance N doses » line; filled: `Material.POTION` without `CONSUMABLE` (can't be drunk), `POTION_CONTENTS` custom colour = the liquid's, max stack 1, name + liquid `suffix`, a `Liquid · d/c doses` line with a gauge. `ItemData` persists `liquid`/`doses` (`PlayerDataService` writes them and re-renders vials on load); `LootChest` renders vials too. Use `Vials.isVial / liquid / doses / capacity / refresh`. Built for future alchemy (potions = another liquid in the same vials). Vials today: `petite_fiole` (1), `grande_fiole` (2), `fiole_alchimiste` (4), `petite_fiole_cristal` (6), `grande_fiole_cristal` (10). Liquids: `ichon`, `eau`, `vie`, `acide` (only the crystal vials hold it: `Liquid.holdsSafely(vialId)`; another vial may crack, `crackChance`). Filled at dungeon basins (`DungeonBasins`). **Drinking** (`Drinking`, design `equipement.md` §6): a liquid with a `drink` (`soin`, the « Potion de soin ») makes the filled vial a `CONSUMABLE` (drink animation, `drinkSeconds`) with a `USE_COOLDOWN` group `holyngots:drink`; `PlayerFinishItemUseEvent` drinks one dose: `instantPercent` of `healPerDose` at once, the rest in 4 steps over `healSeconds`, then `drinking.cooldownSeconds` before the next gulp (any vial; refused at full HP, while dying, or on cooldown, in the action bar); the vial keeps its other doses and turns back into an empty vial. **Item references** (`ItemRefs`): `id` or `id@liquid` = a vial filled to the brim (`petite_fiole@soin`) — used by loot drops (`Drop.items()`), loot fillers, `PendingItemService.give(player, ref)` / `PlayerData.pendingItems`, and shop entries (buy + display).

### Bags (`mmo/bag/`)

Design `docs/design/sacs.md`, values `config/sacs.json5`. Six `Category.SAC` items (`items/BAG/BagItems`: `besace_recrue` … `ventre_sans_fond`, one per rarity COMMON → MYTHIC, a dyed bundle with `BUNDLE_CONTENTS` stripped), 1×9 to 6×9 (`BagTuning.rows`). **Contents live on the stack** (`Bags.CONTENTS` tag = JSON list of `ItemData`, slot = place in the bag) and in `ItemData.contents` when saved — `Bags.toData` / `toStack` convert any stack (vials and bags included) and are what `PlayerDataService` uses. A bag in the inventory is a closed object (thrown or handed over with its contents); only the **worn** bag opens: `PlayerData.bags` (index = bag slot, `bagSlots` = 1 for now), put on / taken off in the Journal's « Sac » window (`BagGui`, entry `bag`: the bag slots, the worn bag's powers, the inventory's bags — click = wear, click the worn one = open, shift-click = take off) and opened with sneak + swap-hands (`BagService.tryQuickOpen`, called first by `DodgeService`'s swap listener). `BagService` builds the worn bag's `Inventory` on demand, bound to the `PlayerData` it came from, writes it back on close, on every power and before each save (`PlayerDataService.BEFORE_SAVE` hook: disconnect, change of world group); a bag that slips into a bag is ejected the next tick. **Powers** by rarity (`powers`, each switchable in `SettingsGui`, fields `PlayerData.bagMagnet/bagStore/bagSort/bagBelt/bagQuickSearch/bagQuickOpen` = `BagToggle` `ACTIF`/`COUPE`, `bagDigest` = `DigestRank` `AUCUNE`…`RARE`): magnet (2-tick task: pickable `ItemEntity`s within `magnetRadius` get a velocity towards the player), store (`onPickup`, called by `ItemEventsCustom`'s pickup listener before the inventory: whatever fits in the bag — a stack to complete or a free slot — goes in, the rest to the inventory; a full inventory leaves the item on the ground), sort on close (category, best rarity, id), belt vials (sneak + right-click with an item that has no use: one gulp of the bag's first drinkable vial via `Drinking.refusal` / `gulp`), quick search (`DungeonChests.search` while sneaking → `BagService.quickSearch`: coins to the purse, the rest to the bag then the inventory, what does not fit stays in the chest), digestion (picked-up or quick-searched items up to `bagDigest` turn into `BagService.resale` copper, except `excludedCategories`). Sources: the Forge (`besace_recrue`, `sacoche_guilde`, not bought back), `SAC` draws in `cadavre_aventurier` (5 %), `cadavre_marchand` (25 %), `caverne_coeur` (10 %), and a pierced-then-killed Sac-Vorbace (`SacVorbaceService.dropPocket`).

### Powers (`mmo/item/skill/`, `mmo/item/power/`)

Powers are reusable abilities attached to items via skills. To add a new power:

```java
@PowerId("mynamespace:my_power")
public final class MyPower implements Power {
    public static final String ID = "mynamespace:my_power";

    @Override
    public void execute(PowerContext context, PowerParameters parameters) {
        if (!(context.entity() instanceof Player player)) return;
        double radius = parameters.get("radius", 3.0);
        // ... do something
    }
}
```

`PowerBootstrap` (ClassGraph) auto-discovers and registers it. The `ID` constant is just for readability — the actual key is the `@PowerId` annotation value.

`SkillTriggerData` is a **sealed interface** — adding a new trigger requires updating the `permits` clause.

### Skill Gems (`mmo/gem/`) — « Cercles » in game

> **Terminology**: code says *gem*, players see **Cercle** (Aetheidos: engraved disks of the Science des Cercles). Never show "joyau"/"gemme" in player-facing text. Names follow the lore (`Cercle de …`, or lore names like *Frappe de Feu*, *Pavois Arcanique*); `GemRegistry.shortName(id)` strips the `Cercle de/du/d'` prefix for compact HUDs (spell bar, sidebar).

Equippable, fusable ability gems — the planned replacement for fixed classes (full design in `docs/design/cercles-et-reputation.md`). **Phases 1–4 are implemented (equip + effects + activation); fusion, drops and rank-gated slot unlocks are not yet built.**

| File / package | Role |
|---|---|
| `GemType` | `ACTIF` (manual, cooldown) / `PASSIF` (always-on; may carry a `SkillTrigger` to fire on an event — triggered passives are not a third type). |
| `GemDefinition` | Gem mechanics, keyed by the same id as the gem's `GameItem`: type, diminishing-returns `family`, the `powerId`/params/cooldown/trigger, and the Circle **`source`** (`CircleSource`: `VOLONTE` costs `souffleCost` Souffle per cast via `.volonte(cost)`; `ANCRE` (default) is cooldown-only; `AMBIANT` reserved). `GemLoadoutService.fireGem` spends the Souffle before the power runs (refused → no cooldown consumed). Show the source in the gem lore with `CircleSource.X.loreLine(cost)`. Passive *stat* gems carry no power — their effect is the GameItem's `StatMap`. |
| `GemRegistry` / `GemBootstrap` | Registry + ClassGraph scan of `mmo/gem/gems` (runs each gem's static block, which registers both a `GameItem` in `ItemRegistry` and a `GemDefinition`). |
| `GemTags` | `GEM_STATS` transient tag — the per-entity source of non-attribute passive stats; `StatUtils.getTotal` sums it. |
| `GemLoadoutService` | The engine. 8 slots: `0,1=ACTIF · 2,3=PASSIF · 4-7=LIBRE`. Bakes attribute-backed passive stats (ATTACK/ARMOR/HEALTH/KNOCKBACK/KNOCKBACK_RES) as replaceable `AttributeModifier`s (key `holyngots:gem_*`); routes all other stats into `GEM_STATS`. Diminishing returns per family (100/60/30/15%). **Active activation (no modifier key):** the player's equipped actives form an ordered spell bar; the `n` rightmost hotbar keys cast them (n = active count, max 6). A `PlayerChangeHeldSlotEvent` in the spell zone is cancelled (keeps the weapon in hand) and fires the active; the left `9-n` slots stay normal item slots. Triggered passives fire on `EntityDamageEvent` / `EntityAttackEvent`, and on `SkillTrigger.PERFECT_DODGE` via `GemLoadoutService.onPerfectDodge` (called by `DodgeService`). Per-gem cooldowns throughout. An action-bar reminder of the key→spell mapping shows on equip change / spawn / cast. `equip`/`unequip` gated on out-of-combat (`DamageTracker`, 8 s). `recompute` runs on `PlayerSpawnEvent` and every equip change. |
| `ui/GemEquipGui` | CHEST_5_ROW panel: row 1 type headers, row 2 the 8 equip slots, rows 4-5 the gems found in the player's inventory. Cancel-all + route-by-slot (ShopGui model): click an inventory gem → equip; click an equipped slot → unequip. |

Equipped gems persist on `PlayerData.equippedGems` (slot→gemId) + `PlayerData.unlockedGemSlots` (MVP: 8). Opened via the `gems` player-menu entry. Define a témoin gem by dropping a class in `mmo/gem/gems/` (assign `ID` inside the static block — see the static-block pitfall).

### Economy (`mmo/economy/`)

**Currency**: stored as `long currency` (copper value) in `PlayerData`. Coins exist as physical `GameItem`s with `DepositCurrencyPower` — picked up automatically via the skill system.

Conversion: `1 vermeil (PV) = 100 gold (PO) = 10 000 silver (PA) = 1 000 000 copper (PC)`.

**Displaying amounts**: always `Currency.formatComponent(long)` — units are UPPERCASE (`PC/PA/PO/PV`) and each metal segment is painted in its own colour (copper/silver/gold/vermeil), sourced from `UiTheme`. Never embed the plain `Currency.format(...)` string inside a single-colour `Component`. The `💰` marker is the sanctioned currency icon. See DA §3.5.

**Shops**: declare in `mmo/economy/shop/shops/`, one file per shop. Link to NPC in the NPC file:
```java
// In the shop file — ID must be assigned in static block (see pitfall above)
public static final String ID;
static {
    ID = "my_shop";
    ShopRegistry.registerShop(new ShopDefinition(ID, title, entries));
}

// In the NPC file
ShopRegistry.linkNpc(MyNpc.INSTANCE.id(), MyShop.ID);
```
Multiple shops can be linked to one NPC; one shop can be shared across multiple NPCs.

### NPCs (`mmo/npc/`)

```java
public final class MyNpc {
    public static final NPC INSTANCE;
    static {
        INSTANCE = new NPC("my_npc",
                Component.text("Nom du PNJ", NamedTextColor.YELLOW),
                new Pos(x, y, z, yaw, pitch),
                List.of(Component.text("Bonjour aventurier.")));
        NpcRegistry.register(INSTANCE);
    }
}
```

NPC dialog is handled by `NpcDialogService`. Buttons use `DialogAction.Custom` (key `holyngots:npc_dialog`, NBT payload `{session, action}`) caught by a `PlayerCustomClickEvent` listener — no chat command is involved, so nothing leaks into players' tab completion. The main dialog shows:
- NPC name + current dialogue in the body (cycles randomly on "Parler")
- Shop buttons (gold+bold) — only if shops are linked
- Quest buttons (aqua+bold+italic) — only if active quest steps are available

### Mobs (`mmo/mob/`)

Mob definitions are **fully declarative**. One file per mob in `mmo/mob/archetype/archetypes/`, picked up automatically by `MobBootstrap` (ClassGraph).

```java
public final class MyMob {
    public static final MobArchetype ARCHETYPE = MobArchetype.builder("my_mob", "Mon Mob", EntityType.ZOMBIE)
            .stat(StatType.HEALTH, 100)
            .stat(StatType.ATTACK, 15)
            .stat(StatType.ARMOR, 10)
            .stat(StatType.MAX_STABILITY, 100)     // tag-stored, not a vanilla attribute
            .tag(MobTag.AGGRESSIVE)
            .movementSpeed(0.25)
            .equip(EquipmentSlot.MAIN_HAND, "my_sword_item_id")
            .ai(MobAi.telegraphed().range(2.5).windup(30).cooldown(40).damageMultiplier(2.0))
            .skill(MobSkills.dash(8.5, 0.05, Duration.ofSeconds(5), SkillTrigger.ENTITY_AGGRO))
            .loot(MyLootTable.TABLE)
            .register();

    private MyMob() {}
}
```

**Builder methods**

| Category | Methods |
|---|---|
| Stats | `.stat(StatType, value)`, `.stats(Map)` |
| Tags | `.tag(MobTag)`, `.tags(Set)` |
| Display | `.displayName(Component)` *(optional, defaults to `Component.text(name)`)* |
| AI | `.ai(MobAiFactory)` — see below |
| Attributes | `.movementSpeed(d)`, `.attribute(Attribute, d)` |
| Equipment | `.equip(slot, itemId)` *(GameItem id)* |
| Skills (powers) | `.skill(SkillDefinition)` — see `MobSkills` for helpers |
| Loot | `.loot(MobLootTable)`, `.questLoot(MobQuestLootTable)`, `.lootContributionThreshold(d)` |
| Lifecycle hooks | `.onSpawn(Consumer<LivingEntity>)`, `.onDamaged(BiConsumer<LivingEntity,Damage>)`, `.onDeath(BiConsumer<LivingEntity,Entity>)`, `.onMeleeHit(BiConsumer<mob,victim>)` (after each landed basic melee hit) |
| Config-driven | `.tunedStats(Supplier<Map<StatType,Double>>)` (merged over `.stat`, read at each spawn via `resolvedStats()`), `.movementSpeed(DoubleSupplier)` — use them with a config POJO (e.g. `BestiaryTuning`) so `/reloadconfig` affects new spawns |
| Melee damage | `.meleeDamage(DamageType, DamageElement)` — type of the basic melee hit (default PHYSICAL/NEUTRAL), read by `CombatListener` |
| Water | `.water(WaterMovement)` — `FLOTTE` (default: rises to the surface and bobs, hops out onto a bank) or `COULE` (walks the bottom; `sunken_guardian`). Minestom has no fluid physics: `WaterMovement.tick` (from `MobAiService`'s tick) pushes floating mobs up while their feet are in water; `CrowdAwareGroundNodeFollower` hops when swimming against a bank or towards a higher path point, and counts a path point on the bottom as reached from the surface above it; every mob with its feet in water moves at `bestiaire/commun.json5 → waterSpeedPercent` of its speed (applied in `CrowdAwareGroundNodeFollower.moveTowards`); for a `FLOTTE` mob `FirePermissiveGroundNodeGenerator` treats the top of the water as a floor (paths run on the surface — from the bottom a bank more than one block up is unreachable) |
| One-shot reaction | `.onLowHealth(ratio, Consumer<LivingEntity>)` — fires once at HP threshold |
| Escape hatches | `.behaviour(Function<LivingEntity, MobBehaviour>)`, `.entityFactory(MobEntityFactory)` |
| Terminal | `.build()` — returns archetype; `.register()` — build + register |

**AI modes (`MobAi`)**

| Mode | Config | Use case |
|---|---|---|
| `MobAi.melee()` | `.attackSpeed(d)` `.attackDelay(t)` `.detectionRange(f)` | Zombies, wolves, basic melee |
| `MobAi.ranged()` | `.projectile(EntityType)` `.aimTime(t)` `.attackDelay(t)` `.range(i)` `.desirableRange(i)` `.speed(d)` `.spread(d)` `.precision(0..1)` `.gravity(b)` `.shootWhileMoving(b)` | Archers, casters, anything firing projectiles. `precision(1)` = pinpoint, `precision(0)` = max scatter. Engagement range is auto-capped to the projectile's ballistic reach when `gravity` is on. By default the mob **stops to shoot** (`MobRangedAttackGoal` halts the navigator during the wind-up, fires, then resumes chasing during the cooldown) — `shootWhileMoving(true)` reverts to the classic kite-while-firing behaviour. `aimTime` controls how many ticks pass between the mob halting and the shot leaving the bow (default 20 = 1 s); `attackDelay` is the cooldown between two shots. |
| `MobAi.telegraphed()` | `.range(d)` `.windup(t)` `.cooldown(t)` `.damageMultiplier(d)` `.detectionRange(f)` `.pathRefresh(d)` `.targets(Targets)` `.tracking(Tracking)` | Heavy hit-and-recover boss-style. `Targets`: `PLAYERS` / `ALL` / `HOSTILE` (no friendly fire on same archetype). `Tracking`: `LOCKED` / `WINDUP` (default) / `STRIKE` — controls how the strike direction follows the target during wind-up. |
| `MobAi.passive()` | — | Standing sentries, doesn't engage |
| `MobAi.custom(MobAiFactory)` | — | Build your own `EntityAIGroup`. Reusable goals in `mob/ai/goal/`: `FleeGoal(creature, predicate, distance)` (put first: interrupts attacks while the predicate holds), `ChargeGoal(creature, Supplier<Settings>)` (telegraphed straight charge + recovery; with `wallBreach`, ramming a solid block calls `StabilityManager.forceBreach`). |

**Stat flow into combat**

`MobSpawnService.applyStats()` writes the archetype's stat map to a `Tag.Transient` on the entity (`MobMetadataKeys.MOB_STATS`) **and** maps HEALTH/ATTACK/ARMOR/KNOCKBACK/KNOCKBACK_RES to their Minestom attributes. `StatUtils.getTotal(entity, stat)` reads from attributes first, then from the tag for stats with no vanilla counterpart (MAX_STABILITY, STABILITY_BREAK, resistances). This means all mob stats are honoured by `CombatEngine`.

Spawning: via `MobSpawnService.spawn(archetype, instance, pos)` or zone-based `MobSpawningZoneService` (auto-init'd from `MobZoneBootstrap`).

**Crowd-aware pathfinding** — every spawned `EntityCreature` gets a `CrowdAwareGroundNodeFollower` (set on the navigator in `MobSpawnService.applyAi()`). It overlays boid-style XZ separation against other mobs (1.6-block radius, mob-vs-mob only — players/items/projectiles ignored) on top of the path direction, then runs the combined vector through `CollisionUtils.handlePhysics` so 1-wide corridors and walls collapse the lateral nudge instead of pushing the mob into geometry. Effect: no more conga-line stacking, but mobs still close in on the target. Minestom has no step height: on a horizontal collision the follower tries a vanilla-style **step-up** (lift ≤ 0.6, move, settle). The node generator (`FirePermissiveGroundNodeGenerator`, set in `MobSpawnService.applyAi`) lets paths through any non-solid block (water, fire with a cost penalty, carpets, plants — not lava; vanilla only allows air), raises a node standing in a low collision shape (moss carpet, thin snow) onto it, and checks moves a hair above the higher point (flush with a carpet, Minestom's sweep catches the next carpet's edge).

**Aggro selector** (`AggroTargetSelector`) — four guards on top of nearest-player: LOS on first detection, leash at `2 × detectionRange`, an 8 s LOS-grace window, and an 8 s **pursuit re-acquire** that widens the search radius to the full leash distance just after the lock drops (prevents chases from collapsing when the mob briefly falls outside detection). The selector mirrors its lock onto `EntityCreature.setTarget()` so external systems (zone leash, admin AI visualisation) can observe aggro state — Minestom's Melee/Ranged goals call `findTarget()` directly and never set it themselves.

**Zone leash** (`MobSpawningZoneService`) — every tick, mobs registered to a spawning zone that are outside their zone's radius **and** have no aggro target for ≥ 5 s are teleported back to a random in-zone position and fully healed. Mobs with an active target are never leashed — combat keeps priority over containment.

### Quests (`mmo/quest/`)

Quests are auto-registered by `QuestBootstrap`. Each quest is a `Quest` with `QuestStep`s, each step having `IQuestObjective`s and `IQuestReward`s. Player progress lives in `PlayerData.quests` (active) and `PlayerData.completedQuests` / `failedQuests`. Counters and repeatable-quest cooldowns are persisted in `PlayerData.questCounters` and `PlayerData.questCooldowns`.

### Death & respawn (`mmo/player/death/`, `mmo/player/respawn/`)

`PlayerDeathService` replaces the vanilla death screen with a 5-second custom flow. Fatal damage is intercepted in `EntityDamageEvent` *before* HP hits zero, then:

1. The player is set invulnerable + invisible + no-gravity, velocity is zeroed.
2. Lock position is picked 2–3 blocks above the death spot when the air column allows it (better view), falling back to the exact spot.
3. `PlayerMoveEvent` is intercepted: rotation packets pass through (so the player can look around), but x/y/z is pinned to the lock — yaw/pitch is preserved when rewriting `newPosition` to avoid the rubber-band fight that pure cancellation produced.
4. A bold red→dark-red title with a `Tué par <killer> — Respawn dans Ns` subtitle is refreshed 4×/s from a real-time deadline.
5. After 5 s the player is healed, no-gravity is cleared, and they're teleported via `RespawnStoneService`'s respawn point.

Hooks: `addDeathListener(Consumer<Player>)` (death sequence starts) and `addRespawnOverride(Function<Player, RespawnTarget>)` (first non-null wins over the respawn stone — used by the arena).

Other systems must consult `PlayerDeathService.isDying(player)` before targeting / damaging / handing items to a player — the aggro selector, combat listeners, and pickup events already do so.

**Creative invincibility**: `EntityDamageEvent` is cancelled outright for `GameMode.CREATIVE` and `GameMode.SPECTATOR` players, so `/gamemode creative` is a real escape hatch.

`RespawnStoneService` handles respawn-stone registration and the per-player respawn point persisted on `PlayerData.respawnPosition/Instance/StoneId`. Status notices ("déjà utilisée", "impossible d'enregistrer") go through the action bar, not chat.

### World interaction hints (`mmo/world/`)

`BlockInteractionHintService` shows an action bar hint when the player looks at a registered block within 4 blocks. Default vanilla blocks (doors, trapdoors, fence gates, containers, workstations, mechanisms — ~80 blocks) are pre-registered by `WorldInteractionBootstrap.init()`.

```java
// By block type (all states of that block)
BlockInteractionHintService.register(Block.OAK_DOOR,
        BlockInteractionHintService.hint("Ouvrir", "Clic droit"));

// By exact position (dynamic, overrides type hint)
BlockInteractionHintService.registerAt(new Vec(10, 64, -5),
        player -> QuestManager.hasActive(player, "find_chest")
                ? BlockInteractionHintService.hint("Fouiller", "Clic droit")
                : Component.text("Un vieux coffre...", NamedTextColor.GRAY));

// Remove a position hint
BlockInteractionHintService.unregisterAt(pos);
```

Checks every 4 ticks (~200ms) per player. Position hints take priority over type hints.

`VanillaBlockHandlers.init()` (first thing in `Main`, before any world loads) registers block handlers for vanilla block entities found in hand-built maps — signs, hanging signs, banners, skulls, decorated pots, Jigsaws — listing the NBT keys the client needs. Without them the Anvil loader assigns a dummy handler and Minestom sends the client **none** of the block's data (blank signs). A new decorative block entity that shows up empty in game → add it there.

### Player menu (`mmo/player/menu/`)

Repurpose of the vanilla **recipe book** panel (the knowledge-book button at the top-left of the survival inventory) as the player's main hub — referred to as the **Journal d'aventurier** (team terminology only; the recipe-book button and panel are client-rendered chrome and can't be titled server-side, so the name appears in no in-game text). Each `PlayerMenuEntry` registers a fake shapeless recipe in `RecipeManager`; the icon ItemStack is stamped with `PlayerMenuRegistry.ENTRY_TAG` so that `ClientPlaceRecipePacket` clicks route back to the entry via a `PlayerPacketEvent` listener (default ghost-recipe response is cancelled).

Add a new entry by dropping a class in `mmo/player/menu/entries/`:

```java
public final class MyEntry implements PlayerMenuEntry {
    public static final String ID;
    static { ID = "my_entry"; PlayerMenuRegistry.register(new MyEntry()); }
    @Override public String id() { return ID; }
    @Override public ItemStack icon() { /* material + TextStyles name + lore */ }
    @Override public void onClick(Player p) { /* open GUI, send message, ... */ }
}
```

`PlayerMenuBootstrap` (ClassGraph) auto-discovers it, registers the recipe, and pushes the recipe book to the player on spawn. Current entries: `stats` (opens `StatsGui`), `active_quests` (opens `ActiveQuestsGui`), `gems` (opens `GemEquipGui`), `group` (opens the group window, `GroupDialogs`), `admin_panel` (opens `AdminPanelGui`), `scoreboard_config` (opens `ScoreboardConfigGui` — picks the sidebar tab), `bag` (opens `bag/BagGui`, the bag slot), `settings` (opens `player/settings/SettingsGui` — per-player options persisted on `PlayerData`: the double-tap dodge mode, and on a second row the bag powers, cycled by click).

Caveats: entries live in the `CRAFTING_MISC` recipe-book tab (no custom tab without forking Minestom); the recipe book is only visible when an inventory with a crafting grid is open (survival inv, crafting table, furnace).

### Scoreboard (`mmo/scoreboard/`)

Per-player sidebar (`Sidebar`) with switchable tabs. `ScoreboardTab` (enum): `QUESTS` / `GEMS` / `GROUP` / `HIDDEN`. Picked via `ScoreboardConfigGui` — a small container panel (4 buttons) opened from the `scoreboard_config` player-menu entry; clicks call `ScoreboardService.setTab`. (A container is used rather than cycling on the recipe-book button because the recipe book only fires one click per inventory-open — its ghost recipe blocks repeats; a real container fires every click.) `ScoreboardService` shows the sidebar on `PlayerSpawnEvent` (default `QUESTS`), cleans up on disconnect, and refreshes the active tab on a shared 10-tick task; line updates are diffed by stable ids (`l0`..`l14`) via `updateLineContent`/`createLine`/`removeLine` (no full rebuild → no flicker). **GEMS tab** lists equipped gems with live state: actives show `[key] prêt/Ns` (cooldown via `GemLoadoutService.cooldownRemainingMs`), triggered passives `⟳ Ns / réactif`, plain passives `passif`. **GROUP tab** lists the members (`GroupDialogs.memberLine`, short form) and the appeal count. **QUESTS tab** mirrors `ActiveQuestsGui`'s quest/objective resolution (`QuestRegistry`, `QuestProgress`); it is the **single** quest HUD (the old standalone `QuestScoreboard` was removed to avoid two sidebars fighting for the slot). `PlayerQuestListener` calls `ScoreboardService.refresh(player)` on quest events for instant updates. Tab choice is in-memory (per session). Add a tab: a value in `ScoreboardTab` + a render method in `ScoreboardService`.

### Admin panel (`mmo/admin/`)

**Who is admin** — `AdminRegistry` reads `config/admins.json5` through `ConfigService` (at boot and on `/reloadconfig`) (`{"admins": ["<uuid>", "<username>"]}`; created empty on first run, git-ignored; the console is always admin). Dev commands are wrapped with `AdminRegistry.adminOnly(cmd)` in `CommandRegister` — the condition also hides them from non-admins' tab completion. The `admin_panel` menu entry overrides `PlayerMenuEntry.visibleTo` so it is only declared to admins (recipes are added with a per-player predicate). New dev command → register it through `adminOnly(...)`; only player-facing commands (`/quests`) stay open. `/admin off|on` lets a *listed* admin suspend their own rights in-memory (until `/admin on` or restart) to test as a normal player: it clears the panel toggles, drops creative/spectator to survival, and re-sends commands (`refreshCommands`) and the recipe book (`PlayerMenuService.refreshEntries`). Gate admin checks on `isAdmin` (respects suspension); `isListed` is only for `/admin` itself.

In-memory dev toggles, opened via the `admin_panel` player-menu entry. State is per-player and reset on disconnect / server restart (nothing persists to `PlayerData`).

| Toggle | Effect |
|---|---|
| Gamemode swap | Flips between `SURVIVAL` and `CREATIVE`. |
| God mode | Cancels every incoming `EntityDamageEvent` for the player (through `HitImmunity.addImmunity`, before the death sequence sees the hit) and creatures' blows skip them. |
| Vanish | `setInvisible(true)` **and** `updateViewableRule(v -> false)` so the player is fully invisible (skin, name, equipment) to others — not just the translucent vanilla potion effect. |
| Visu zones | Draws each `MobSpawningZone` ring (HAPPY_VILLAGER particles + END_ROD at the centre) — only to the opted-in viewer. |
| Visu IA | Draws each `EntityCreature`'s path nodes (END_ROD), current path goal (SOUL_FIRE_FLAME), and current target (FLAME above head) — opt-in viewer only. |
| Visu salles | Dungeon build worlds only: room boxes, doors, selection and names (`mmo/dungeon/RoomVisualizer`, also `/donjon salle visu`). |

Particles run on a 5-tick (~250 ms) shared scheduler in `AdminVisualizationTick`. Adding a new toggle: add a `Set<UUID>` + getter/setter in `AdminToggleService`, a slot in `AdminPanelGui`, and (if visualised) a branch in `AdminVisualizationTick.tick()`. The panel UI uses `TextStyles.actionInv` / `dangerInv` for the on/off colouring.

### Arena (`mmo/arena/`) — la Fosse de la Guilde

Design `docs/design/arene.md`. `ArenaWorld` creates the arena instance on boot: the hand-built map `worlds/<place.world>` through a **read-only** Anvil loader (legacy `region/` or 26.x `dimensions/minecraft/overworld/region` layout; `saveChunk` is a no-op, so fight damage never persists), or — when `place.world` is empty or missing — a generated fallback (round pit r=20 at y=64, 4 pillars, 4 gates, gallery at y=70 with a bell). All positions (`gallerySpawn`, `pitSpawns`, `gates`, `center`) are strings `"x y z [yaw pitch]"` in `arene/lieu.json5` (F3 format accepted; integer x/z are block-centred), read at use time; their defaults match the fallback. Any bell in the instance starts a run. `ArenaDayCycle` freezes the clock (`instance.defaultClock().pause()`) on an `ArenaPhase` (`AURORE`/`ZENITH`/`CREPUSCULE`/`MINUIT`): first wave random (`dayCycle.firstPhase`), +1 phase per cleared wave, `idlePhase` between runs; a change resumes the clock at a rate that reaches the target in `transitionSeconds`, then pauses it, tolls a bell and flips the `lit` property of every lightable block scanned at boot (`scanRadiusChunks` around the centre) per the glob rules in `dayCycle.lights`. The arena is registered via `InstanceRegistry.registerGameplayInstance` — gameplay events fire there (`isGameInstance`), it is part of `gameplayInstances()` (used by HP regen / heartbeat / damage tracker), and `InstanceRegistry.groupFor` maps it to the **game group**, so the player's `PlayerData` and inventory stay loaded across the trip (no reload from disk, nothing gained or spent is lost); it has no name, so `PlayerDataService` never saves a position inside it (the last persistent-world position is kept). Throwing items (`ItemDropEvent`) is cancelled in the arena — anything on its floor would be lost on leaving. `ArenaService` runs one shared session: `/arene` enters the gallery (return point remembered), the bell or `/arene start` drops everyone in the gallery into the pit; waves from `arene/vagues.json5` loop with `cycleGrowth` and `extraPlayerBonus`; spawned mobs path to the centre; a wave is cleared when no archetype mob is alive in the instance (includes corpse-spawned Rampants); between waves the fallen are revived first, then Souffle refill + partial heal. **Loot** (`arene/butin.json5`, design §4 bis): reward waves (`rewardFirstWave` + `rewardEveryWaves`) roll `LootRoller.roll("arene", loot.table, tier)` (tier = index of the reward wave in the run) into a per-player in-memory `ArenaPot` (copper + item ids) the player never touches until cash-out, staged by `LootRoulette` during the pause (the cash-out dialog is shown only after the roulette ends; roulettes are skipped when the next wave spawns or the run ends); on cash-out waves (`cashOutFirstWave` + `cashOutEveryWaves`, longer `cashOutPauseSeconds`) each fighter with a pot gets a `Dialog.Confirmation` (key `holyngots:arena_choice`, payload `{token, choice}`; Esc / no answer = continue, closed when the wave spawns). Cashing out adds the money to `PlayerData.currency` and hands the items over via `PendingItemService` and sends the player to the gallery, out of the run (record = waves cleared then). The pot is lost when the run ends, on `/arene quitter` or on disconnect. A death in the pit respawns in the gallery (`PlayerDeathService.addRespawnOverride`) and is tracked via `addDeathListener`; the run ends when no fighter is left, with a chat recap and `PlayerData.arenaBestWave`.

### Dungeons (`mmo/dungeon/`) — le Donjon Vivant

Design `docs/design/donjon.md` (jalon 2; tasks 1–6 done: runs, room tool, generator, markers, victory + traps, groups; the Guardian l'Ostiaire on the boss engine). Rooms are **built in singleplayer** (Minestom has no vanilla block placement), the world folder is copied to `worlds/<world>`, and rooms are declared in `donjons/liste/<id>.json5 → rooms` (`name`, `type` = `RoomType` `GUEULE`/`COULOIR`/`PUITS`/`ESCALIER`/`CARREFOUR`/`SALLE`/`CUVE`/`ESTOMAC`/`COEUR`/`MUR`, `corner1`/`corner2` = the box **including a 1-block outer layer that is ignored**, `Room.inner()`). `DungeonService` loads each build world on first use through `bootstrap/ReadOnlyAnvil` (shared with the arena) and registers it with `InstanceRegistry.registerBuildInstance` (build group: build inventory, no gameplay events). `/donjon entrer <id> [taille] [graine]` loads every declared room as a `RoomTemplate` (`RoomSnapshot.capture`: loads the chunks, copies blocks with their NBT, side Jigsaws → `wallBlock`, vertical Jigsaws (holes) and signs → air; plus the valid doors of its `RoomScan`, relative to the room corner; cached per build world until `RoomTool.version` changes) and lays the run out with **`DungeonGenerator`** (pure logic, seeded): Gueule at `DungeonRun.ORIGIN`, main path of `SizeRule.mainPath` rooms (Gueule and Cœur included, rhythm corridor ↔ room) ending with the Cœur, then `branches` × `branchLength` (crossroads first; they end on the Cuves until enough are placed, then on the Estomacs; one Gueule and one Cœur; **organs per size** (design `estomac.md` §4): `SizeRule.drawOrgans` draws, once per seed, how many Cuves and Estomacs the run gets (`cuve` / `estomac` in %, 150 = one + 50 % of a second; `organs = UN_SEUL` = one of the two, the Cuve at its %), and **what is drawn is placed**: extra strict branches per missing organ (straight onto a free door, then behind 1–2 rooms, no ordinary room in its place) until it fits, else another attempt — after `ORGAN_ATTEMPTS` = 20 the layout missing the fewest; each `Placed` remembers its `parent` and `entryDoor`, copied onto `RunRoom` for the smell and the gas), rooms placed so the two Jigsaws touch face to face (`RoomTemplate.Door.fits`: opposite facing, matching or empty labels), refused if their box overlaps one already placed or leaves y ∈ [-60, 300]; a door facing UP is only followed out of an `ESCALIER` (climbable; the room above is entered through its floor, never a `PUITS`); a `PUITS` (one-way drop) is main-path only, and on a branch a DOWN exit may only lead to an `ESCALIER` (entered from above, side exits at the bottom, climbable) so dead ends never trap the player. **Loops** are sought (`Dungeon.loopChance`, %): `attach` prefers, with that chance, a placement whose other side doors land on free side doors (`loopsOf`), and `bridge()` gives free side doors a one-room bridge to another free door; then `close()` joins free doors that face each other, plugs the others with a fitting single-door `MUR`, else (a neighbour right behind leaves no room for one) fills the opening, flood in the face plane, each cell copying the nearest plain rock of the face around it (`wallBlock` only if there is none), so the patch blends in. A failed main path restarts with a derived seed, up to `generationAttempts`; a seed gives the same run after a restart (no `Set.of`/hash iteration in the generator: their order changes per JVM); total failure = Gueule only. Without any Gueule (or world) → `RoomSnapshot.testRoom()`. Sizes `DungeonSize` `PETIT`/`MOYEN`/`GRAND`/`GEANT` → `Dungeon.sizes` (`"min-max"` strings, `DungeonTuning.Range`), default `defaultSize`. Admins get the seed + a summary + the main path on entry. The layout goes into a new `DungeonRun`: its own instance whose chunk generator pastes the placements and the fill blocks, registered as a gameplay instance (game group: inventory kept), never saved. Arrival = column nearest the room centre with a floor and 2 free blocks. Death respawns at the Gueule (`addRespawnOverride`); when every player of the run is down at once and `groupWipe = ECHEC`, the run fails and everyone respawns at their return point. Falling `voidFallDepth` below the lowest room of the run (`DungeonRun.lowestY`) teleports back to the Gueule. Items may be thrown in runs (junk, gear handed to a mate; what lies on the floor is lost when the run closes); breaking blocks is cancelled there except in creative (`PlayerBlockBreakEvent`). A run with no player is closed after `closeEmptySeconds` (`unregisterRuntimeInstance` + `unregisterInstance`). Return points (instance, position, game mode) are remembered when entering any dungeon world from outside. **Groups** (`mmo/group/`): in a group with other members online only the leader may `/donjon entrer`, which calls `GroupService.readyCheck`; once all are ready the run opens for the whole team (`DungeonService.open`, `run.groupId`); `DungeonService` adds a group-window button « Rejoindre le groupe dans … » (`GroupService.addAction`, while the run is neither won nor failed) and the « dans <donjon> » label (`addWhereLabel`). **Difficulty**: `DungeonMarkers` reads the players of the run standing at room activation / each repeated spawn and applies `groupe.json5 → difficulty` (count × factor, fraction rounded at random; spawner `max` × factor; HP via a `holyngots:group_health` `ADD_MULTIPLIED_BASE` modifier, Guardian its own factor). Commands: `/donjon entrer <id>`, `quitter`, `liste` (open to everyone until the in-world Gueules of jalon 4); `rejoindre <joueur>` (testing), `construire <id>` (build world in creative) and `recharger` (drop cached build worlds nobody stands in) for admins. **Room tool** (`RoomTool`, `/donjon salle …`, admins, inside a build world): `coin1`/`coin2` take the targeted block (8 blocks) or the feet block; `ajouter <nom> <TYPE>`, `modifier <nom>` (box = selection), `renommer`, `type`, `retirer`, `liste`, `aller`, `verifier [nom]` edit the live `DungeonTuning` and write it back with `ConfigService.save`. Doors and markers are **never saved**: `RoomScan.scan(world, inner box)` lists Jigsaws (`Facing` from the `orientation` property, label = Jigsaw NBT `name` without namespace, `"empty"` → none; valid only on the inner-box face it points out of) and signs (lines of `front_text`/`back_text`); scans are cached per room, dropped on any change and on `/donjon recharger` (`RoomTool.forget`). `RoomVisualizer` (« Visu salles », toggled by `/donjon salle visu` or the admin panel, in-memory per player): every 10 ticks, for viewers in a build world, long-distance particles for each declared box within 64 blocks (DUST in the type colour), doors (green / red column + arrow), the selection (white), overlaps between inner boxes (flames), plus one `TextDisplay` name per room visible only to viewers and an action bar for the room you stand in. **Markers** (design §3): signs whose first line is `[kind]` (`MarkerSpec.parse`: lines 2+ as one word stream, accents/case folded; a sign not in brackets is decoration and stays in the run): `[mob] <id> [n|min-max] [unique|repete <Ns>] [max N] [rayon N] [source <nom>]`, `[coffre] <table>|<cat>/<table>`, `[gardien] <id>`, `[source] <kind> [nom <nom>]`, `[piege] claqueur|bulbe` (`MarkerSpec.TrapKind`; a `bulbe` sign becomes a honey block fill, `DungeonTraps.BULBE_BLOCK`), `[ancre] coeur|noeud` (`MarkerSpec.AnchorKind`: where the Guardian anchors in front of the heart, where its Nœuds grow), `[bassin] <liquide> [source <nom>]` (`MarkerSpec.Basin`: the water connected to the sign is a basin), `[cadavre] [monstre|aventurier|marchand]` (`MarkerSpec.Corpse`: maybe a searchable corpse). Defaults in `donjons/panneaux.json5`, source kinds in `→ sources` (`SourceKind`: name, entity, health, size, message). `RoomTemplate.markers` (relative) become `DungeonRun.RunRoom`s (box + `PlacedMarker`s in run coordinates); a `[coffre]` turns into a CHEST fill facing like the sign (`RoomScan.signFacing`). `DungeonMarkers` (ticked with the run): a room **activates** when a non-dying player first stands in its box → sources (tagged `DungeonMarkers.SOURCE`; `look = AFFICHEE` → `DisplayedSource`: a `Pulse` block display beating faster as it is hurt + a `HitBox` relaying to an invisible armour-stand body with the HP and nameplate, ticked every tick by its own task; `ENTITE` → an `EntityCreature` with no AI), its basins (`DungeonBasins.activate`), its corpses and those of the rooms hanging from it (`DungeonCorpses.lay`, one room ahead so they are there when one looks in), `UNIQUE` mobs (free spot within the radius, else the sign), `REPETE` spawners (`DungeonRun.Spawner`: paused while nobody is in the room, capped at `max` alive, stopped for good once their source dies — `EntityDeathEvent` → `destroyedSources`, keyed by `DungeonRun.sourceKey(room, name)` since a template laid twice (two `cuve`s) repeats its source names), the Guardian (tagged `GUARDIAN`, then given its room as a `BossArena` with `BossService.bind`: room box, `[ancre] coeur` anchor facing the room centre, `[ancre] noeud` spots, summons added to `run.spawned`; the traps of its room are armed only when it enters its last phase). **Basins** (`DungeonBasins`, design `fioles-et-ichon.md` §2–3): each `[bassin]` sign = the water flood-connected to it (seeds within 2 blocks, up to `radius`), or with no sign all the water of a `CUVE` (`cuveLiquid`); a stock of doses **shared by the run** = `capacity` × `groupe.json5 → difficulty.basinCapacity` (players standing at activation); fed by its source (the sign's `source`, else the room's): starts at `startFillPercent`, +1 dose every `rechargeSeconds` while the source lives (not after victory), each dose harvested then has `disturbChance` % to spawn `disturbMob`, and the source bursting pours `burstDoses` (`sourceDestroyed`, from the source death listener); without a source = full fixed stock. Right-click with a vial (`PlayerUseItemEvent` / `PlayerBlockInteractEvent`, own raycast that stops on liquids, 250 ms de-dupe) fills it as far as it can (no mixing; a stack of empties gives one filled vial in the inventory); hint resolver « Récolter : Ichon (N doses) ». The water drops in `steps` steps (cells ordered top layer first, then rim inwards; a dried cell = air above another cell, else `crust`). A `FIXE` basin (`level`, the Estomac's acid) never drops (`show` does nothing): its stock shows as bubbles on its `surface` cells, players with their feet in it are burnt (`contactDamagePerSecond`, every 10 ticks) and slowed (`contactSlowPercent`, `holyngots:acid_slow`, worn off 1 s after by `tickSlows`), an empty one answers its `emptyMessage`; a vial the liquid does not hold safely may crack (`crackChance`: one vial lost, `crackDamage`, the basin keeps its doses) and the hint warns of it. Basin rooms are tinted: one biome per liquid (`holyngots:bassin_<id>`, water colour = the liquid's) registered at boot (clients get registries on login: a new colour needs a restart), set over the room box by the run's chunk generator (`RunRoom.liquid`). **The Estomac** (design `estomac.md`): `DungeonStomach` (own 2-tick task) — `markSmell` gives each room its distance to the Estomac down its branch (`RunRoom.smell`, up to `smellRooms`); every 10 ticks players in such a room (and in the Estomac) see green specks around them (sent to them only), hear a gurgle now and then, and get `smellMessage` once per run in the room right before; every `gasEverySeconds` (±50 %), while a player is within 48 blocks, an Estomac breathes out a `Gas`: a harmless particle cloud following the Estomac → its door → the next room's centre → its door … for `gasRooms` rooms, slowing and thinning. **Corpses** (`DungeonCorpses`): `lay` picks `corpsesPerStomach` of the room's `[cadavre]` signs (seeded by the run), draws each one's `CorpseKind` (`MONSTRE` / `AVENTURIER` / `MARCHAND`, `corpseChances`, unless the sign forces it) and one of 3 models — monster remains in block / item displays (bones, ribcage, Rampant shell), adventurers and merchants as `MANNEQUIN`s (`SLEEPING` / `SWIMMING` pose, description hidden, invulnerable, worn gear) with their weapon / pack / crate / spilled goods — plus an `INTERACTION` box; every piece is tagged `CORPSE` (`PlayerEntityInteractEvent` → `DungeonChests.search` with the kind's table, tier = `DungeonSize.ordinal()`), the hint resolver answers for blocks within 1.6 of a corpse; pieces live in `run.corpseParts`, removed when the run closes. **Searched chests** (`DungeonChests`, design `butin.md` §9 bis — no roulette in dungeon chests): `PlayerBlockInteractEvent` on a chest of `run.chests` → `search(player, run, pos, category, table, tier, title, emptied)` (shared with corpses): the first time, one roll per player per chest laid out by `loot/LootChest.layout` (real loot + money as coin stacks, each stack cut into 1–3 piles of random sizes while the loot keeps to 18 slots, mixed at random over the 27 slots with the table's `filler`) in a CHEST_3_ROW `Inventory` kept in `run.chestLoot` (chest → player → inventory) that the player empties at their own pace; sound + particles of `LootChest.bestRarity`, for the opener only; per player state `A_FOUILLER` / `FOUILLE` / `VIDE` (hint « Fouiller » / « Déjà fouillé — reprendre » / « Vide »); the lid stays open for whoever opened it (`BlockActionPacket` to that player, re-sent every 2 s within 48 blocks since chunk resends close it); coins are cashed in the tick after any click in / close of such a chest (`ShopService.depositCurrencyFromInventory`); loot beyond 27 stacks goes through `PendingItemService`; what is left is lost when the run closes. Every spawned entity is removed when the run closes (`DungeonMarkers.clear`). **Victory** (`DungeonVictory`): the death of the `GUARDIAN`-tagged mob → `win(run, pos)`: title, all spawners stopped (and no new ones), every monster, source and boss part left in the instance removed with a puff (no loot, no corpse) and the traps cleared, so the Cœur's roulette is safe, every player in the run queued in `run.heartLoot` (rolled with the roulette once not dying: `Dungeon.heartTable` in `markers.chestCategory`, tier = `DungeonSize.ordinal()`), an exit column of light + `TextDisplay` « Sortie » where it fell (`victory.exitRadius`: walking in = `DungeonService.quit`), reminders 60/30/10 s and everyone sent out after `victory.closeSeconds`; an empty won run closes at once. **Traps** (`DungeonTraps`, own 2-tick task over `DungeonService.runs()`, armed with their room, players only — mobs never trigger nor suffer them): Claqueur = the sign's floor cell, a dust puff now and then (`dustEverySeconds`), stepping on it → evoker fangs + `damage` + a `-100 %` speed root (`holyngots:claqueur_root`, `rootSeconds`, released by any dodge via `DodgeService.addDodgeListener`), rearmed after `rearmSeconds`; Bulbe Aigre = honey block, a player within `triggerRadius` → swells `fuseSeconds` → bursts (block removed) into an acid cloud (`cloudRadius`, `cloudSeconds`, `damagePerSecond`), single use, `PlayerStartDiggingEvent` on it bursts it at once. A Claqueur bites each player once per run (`Trap.bitten`; `traps.claqueur.bites` = `UNE_FOIS_PAR_JOUEUR` / `TOUJOURS`). Values `donjons/victoire.json5`, `donjons/pieges.json5`. Admins get marker counts + problems on entry (`DungeonMarkers.problems`); `/donjon salle verifier` describes each sign. Builder-facing catalogue of signs with examples: `docs/guides/panneaux-donjon.md` (keep it in sync with `MarkerSpec`).

**Test dungeon**: `TestWorldGenerator` (dev `main`, run with the server stopped: `java -cp build/libs/Minestom-Holyngots-1.0-SNAPSHOT.jar org.example.mmo.dungeon.TestWorldGenerator`) rewrites `worlds/donjon_test` — on a 9-block grid (door sides multiples of 9, doors mid-cell: what makes loops) — 21 open concrete cubes (edges + floor, one colour per type, MURs solid), Jigsaw doors on every side used incl. a `PUITS` chain, a 3×3 water basin in the `cuve`, a 3×3 acid pit + `[bassin] acide` and two `[cadavre]` (one `marchand`) in the `estomac` (UP/DOWN; the puits has no floor, a floor door opens a 3×3 hole) and an `ESCALIER` with a scaffolding column + `salle_trappe_2` for branch descents, marker signs — on a superflat ground (each box is emptied first, since Windows keeps the files of a running server from being deleted), and declares them as dungeon `test` in `donjons/liste/test.json5`. **La Caverne** (first biome, design §6): `CaverneWorldGenerator` (same command, class `CaverneWorldGenerator`) sculpts `worlds/donjon_caverne` — 48 closed cave rooms declared as dungeon `caverne` (other settings of that dungeon kept): Gueule (dripstone teeth, Guild camp, décor sign, a Claqueur), 10 couloirs (straight, elbows, two slopes in half-steps), 3 carrefours, 13 salles (stalagmite forest, lake with causeways, azalea tree, mangrove-root pillars, rampant nest, a floor-hole room ×2, a ceiling-hole landing room with a pool ×2, 4 one-door chest caches), 2 puits, 2 escaliers (half-slab spiral round an open shaft, landing, ladder through the ceiling hole), 2 Cuves (`cuve`: one mucus pit; `cuve_longue`: two pits, Poche `cuve2` — the pits are its Ichon basin, Poche + slime spawner signs), 2 Estomacs entered high in the wall (`stomach(...)`: a round ragged pit, a ledge at the door, a ramp two blocks wide spiralling down the wall in half-steps, open on the inside; `estomac_fosse` 18×22×18, door 11 blocks above the bottom, two acid pits; `estomac_gouffre` 13×30×13, 20 blocks deep, two turns of ramp, one pit; `[bassin] acide` per pit, 5–6 `[cadavre]` on the bottom, Bulbes on the walls; a few more traps in other rooms), Cœur (geode with a flesh heart in the back wall, `[gardien] ostiaire`, `[ancre] coeur` in front of the heart, 5 `[ancre] noeud` on the walls, 2 Claqueurs armed in phase 3), 12 `MUR`s (rubble / roots: one per side, plus a floor plug `*_sol` (door facing up, under an unused floor hole) and a ceiling plug `*_plafond` (door facing down) — `plug` takes any single-door `MUR` that fits, vertical ones too). Sign placement `POINT` (`R.signAt(x, z, …)`: the floor spot nearest to x, z; `signAt(x, z, high, …)` prefers the highest floor there — a ramp — or the lowest — the bottom). Styles `MINERAL` / `VIVANT` / `CRISTAL` / `CHAIR` = palettes for floor / wall / ceiling (noise patches) + decoration (dripstone, glow lichen, moss, cave vines, hanging roots, amethyst buds, weeping vines…); light = invisible `light` blocks on a grid. Sign placements `Where` `CENTRE` / `MUR` / `FOND` (standing signs), `PASSAGE` (on a path between doors, away from them and from the centre — Claqueurs, so they get stepped on) and `PAROI` (a wall sign 2+ blocks above the floor, for Bulbes); the generator warns when a room ends up with fewer signs than planned. Room rules (class javadoc): side-door Jigsaws in floor row `D` = 2 with a 3×3 opening, offsets ≡ 4 mod 9; a floor hole has a ladder on its west edge (the way up from an `ESCALIER`, whose ladder is in the same column); the outer layer of each inner box is solid except the openings. `RoomCanvas` = the per-room block grid (rock placeholder, `keep` cells and paths that decoration avoids, value noise, palettes, dripstone/lichen helpers). Both generators write through **`DevWorld`**: the Anvil world (superflat ground) for the server **and, on request, a singleplayer datapack** `worlds/<world>/datapacks/<world>` (git-ignored; `TestWorldGenerator` always, `CaverneWorldGenerator` only with the argument `datapack`) — `/function donjon:test` or `donjon:caverne` forceloads the area, then 3 s later runs `<name>_1`, `_2`… (20 000 commands per tick, rows of identical blocks merged into `/fill`s, block NBT kept): the vanilla client may refuse Minestom-written region files and regenerate them, commands always work. `pack.mcmeta` declares `min_format` 88 / `max_format` 999. `DevWorld.declare` writes the rooms into `donjons/`.

### Groups (`mmo/group/`)

Design `docs/design/groupe.md`, values `config/groupe.json5`. 1–`maxSize` players around a **leader**, anywhere (not tied to dungeons), **in memory only**. `GroupService`: `invite` (leader only, or anyone without a group; `Invite` per invitee → inviter, expires after `inviteSeconds`), `accept` (creates the group on the first acceptance, leaves the old one), `decline`, `leave`, `kick`, `promote`; a disconnected member keeps their place `disconnectGraceSeconds` (`Group.offlineSince`), the lead passes to the next online member, a group left with one player dissolves. Queries: `groupOf`, `mates` (online others), `areMates(a, b)` (used by `CombatListener.performCleaveAttack` and `CombatProjectileListener`: no damage between mates), `questSharers(killer)` (mates in the same instance within `questShareRadius`: `QuestCombatService` fires a `PlayerKillEntityEvent` for each, `MobAiService` gives each their quest loot — loot bundles stay personal). **Appeal** `readyCheck(leader, what, onReady)` (`ReadyCheck`: answers `ATTENTE`/`PRET`/`REFUS`, the leader ready at once; all online members `PRET` → `onReady(team)`, leader first; a refusal, `readySeconds` or any membership change cancels; runs at once when nobody else is online). Extension points so the group knows no other system: `addAction(player → List<Action>)` (extra buttons of the group window) and `addWhereLabel(player → String)` (« dans la Caverne »). **Windows** `GroupDialogs` (dialogs like the NPCs', `DialogAction.Custom` key `holyngots:group`, payload `{a, t: uuid, k: appeal token, i: extra button}`, listener on the global handler so it works in build worlds too): main window (members via `memberLine` — `★` leader, colour per place, `❤` HP, distance + arrow relative to the viewer's yaw, or the where-label, or « hors ligne (m:ss) » — appeal line `✔ ⌛ ✘`, buttons), invite (one button per online player, nearest first, + a `DialogInput.Text` read through `DialogAction.DynamicCustom`), invitations, manage a member, leave confirmation, the appeal (`Dialog.Confirmation`). The invitation and the appeal are also chat lines with `ClickEvent.custom` buttons (same key and payloads). `GroupLocator`: every second, one locator-bar waypoint (`TrackedWaypointPacket`, id = mate UUID, colour `colors[place]`) per mate in the same instance (`locator = BARRE`); reset on spawn. Opened by the `group` Journal entry and `/groupe` (`inviter|accepter|refuser|quitter|exclure|chef`). Sidebar tab `GROUP`.

### Bosses (`mmo/mob/boss/`)

Design `docs/design/gardien.md`, values `config/gardiens/`. A reusable engine: a boss archetype calls `BossService.start(creature, script)` from its `onSpawn` (no `.ai(...)`: the fight drives it); a dungeon then gives it its room with `BossService.bind(boss, BossArena)` (else `BossArena.around`, a test ring of `common.testArenaRadius` — `/spawnmob <id>` works anywhere). `BossService` ticks one `BossFight` per living boss every tick, feeds threat (damage, and Impact × `threatImpactWeight` through `StabilityManager.addImpactListener`, over `threatSeconds`), remembers who hits its parts (`PART` tag → `fight.focus`), ends the fight on death, and exposes `damageTakenFactor` (multiplied in by `CombatEngine` next to the Brèche bonus). `BossFight`: phases in order (`BossPhase`: attacks, `until` → next phase, `attackWhen`, `chaseWhen`, `speedBonus`, `telegraph` factor, `onEnter` / `onTick`), picks a usable attack by weight once its cooldown is over and `attackGapTicks` passed, cancels it on a Brèche or a phase change; target = Fixation, else most threat (×1.1 stickiness), else nearest; players = in the arena box, standing, survival/adventure; `lock(ticks, after)` (invulnerable, frozen: emerging, roars), `pose`, `root`, `damageTaken`, `walkTo`, `strike` (the boss's melee through `CombatEngine`, dodge i-frames apply), `strikeTrue` (unless `DodgeService.absorbs`), `summon`, `randomFloorSpot`, `title` (three per fight at most); an Adventure boss bar (phase colour, `BossScript.barExtra`) for players in the arena, kept while they wait nearby; when the arena stays empty `resetSeconds` and `reset = REINITIALISE` it resets (pieces dropped, `BossScript.onReset`, full HP, back to its spawn, phase 1). `BossScript` (one instance per fight): name, phases, hooks. **Attacks** (`attack/`, values read at use): `Sweep` (cone, aims for 2/3 of the announcement), `Slam` (widening ring that hits players on the ground), `Fixate` (sniff, then chase the most threatening player, faster), `Spit` (lobbed displayed globules → `Puddle`), `Eruption` (circle under a player → tendril throws up), `Summon`, `Charge` (line telegraph, ramming a wall = `forceBreach(ms)`), `Combo` (steps in a row). **Pieces** (`fx/`, all `BossFx`, ticked and removed by the fight): `Telegraph` (dark-red DUST zones, bright red on the strike: cone, disc, ring, line), `Displays` (block displays, interpolated transformations, quaternion helpers), `Pulse` (a beating displayed cube), `Tendril` (a chain of stretched displayed segments between two points, sag + wobble, `snap`), `DisplayProjectile` (moved by the server, own collisions), `Puddle`, `HitBox` (an `INTERACTION` entity following its owner at an offset, relaying hits to it with factors — see `CombatListener`; `enabled(false)` shrinks it to nothing).

**L'Ostiaire** (`archetypes/gardiens/OstiaireMob`, script `ostiaire/OstiaireScript`): a Warden at `SCALE` `ostiaire.scale` with its server bounding box scaled to match, no vanilla power, anger level raised each phase (chest pulse). Phase « éveil » (EMERGING lock, Fauche / Martèlement / Fixation) → at `anchorAt` HP « ancrage » (roar lock, walks to the anchor or is teleported after `anchorWalkSeconds`, rooted, `FleshNode`s = displayed pustule + invisible armour-stand body with the HP and a nameplate + hitbox + cord, `nodesBase` + `nodesPerExtraPlayer` per extra player within the anchor signs; `anchoredDamageTaken`, regen per node capped at `anchorAt`; Crachat / Vrille (on `focus`) / Appel / Fauche; the last Nœud → cords snap, `cordsBreachSeconds` Brèche) → « arrachement » (speed and telegraph factors, Combo, Charge, `HeartPulse` every `pulse.everySeconds`: three beats on the displayed heart, ❤ in the action bar, then `maxHealthRatio` of max HP as true damage to whoever is not dodging; `BossArena.onRage` arms the room's traps). Hitboxes: its back (Impact × `backImpactFactor`), its chest during a Brèche (damage × `chestDamageFactor`). A Nœud body is no corpse for the Rampant swarm (`SwarmService` skips `PART`).

### Loot by rarity (`mmo/loot/`)

Design `docs/design/butin.md`, values `config/butin/`. Tables are filed by **category → name** (`LootTuning.categories`, e.g. `arene > vague`; `LootTuning.get().table(cat, name)`). A `LootTable` = `rarityChances` (%), `luckGrowthPerTier` (luck = growth^tier, unbounded), `quantities` (copies per pull, `"min-max"` or a number: UPPERCASE key = item `Category`, lowercase key = item id, which wins; unlisted = 1) with `quantityGrowthPerTier` (× per tier, `LootRoller.amount`), and a list of `Draw`s: `type` (`DrawKind` `ARGENT`/`CERCLE`/`OBJET`), `chance` (%), `count`, `money` (ARGENT: `baseCopper × growthPerTier^tier × (1 ± margin)`), `itemCategories` (OBJET pool), `items` (explicit ids, replaces the auto pool, any rarity), `excluded`, `liquid` (the vials of this draw come filled with it). `LootRoller.roll(cat, name, tier)` (null + warning if the table is missing) or `roll(table, tier)` returns a `Drop` of `Pull`s (draw index, kind, hit, copper, item, amount, pool) with `copper()` / `items()` (one id per copy): each Circle/item draws a rarity **top-down** (MYTHIC → LEGENDARY → EPIC → RARE → UNCOMMON, first success wins, else COMMON; every chance × luck, so a rate above 100 % becomes the floor), then a random GameItem of that rarity from the pool — Circles = every `GemRegistry` gem, items = the draw's categories minus gems; `USELESS`/`UNIC` are never in an auto pool. An empty rarity steps down the ladder, then up. The roller only says *what* is won; the caller decides where it goes. New loot source → add a file to `butin/tables/<catégorie>/` and call `LootRoller.roll`. `LootText.describe(copper, ids)` renders a loot summary. A table may carry a `filler` (`stacks` `"min-max"`, `items` = id / weight / amount) used only by searched chests (`LootChest`, see Dungeons); `caverne_salle` has one (with small vials), a 25 % `CONTAINER` draw and a 30 % `petite_fiole` filled with `soin`. The Estomac's corpses (`cadavre_monstre` / `cadavre_aventurier` / `cadavre_marchand`): junk and commons; equipment uncommon → epic (+ 40 % healing vial); rare → legendary, mythic rarely (+ a large healing vial).

`LootRoulette.play(player, title, drop, onDone)` stages a drop (rolled beforehand) in a CHEST_3_ROW, one phase per pull: an announce frame (chest title `· i/n Cercle`, icon with the draw's chance), then a money counter, "Pas de … cette fois" for a missed draw, or a case-opening strip per Circle/item (middle row, sampled with the table's real odds via `LootRoller.sample`, slowing onto the result; top/bottom rows = rarity glass named after the rarity, hoppers mark the centre; on reveal the rest goes dark and the result stays framed in its rarity colour, sound grows with rarity); a final "Résultat" frame lines up everything won. Clicks are cancelled globally while it plays; Esc, disconnect or `LootRoulette.skip(player)` end it, and `onDone` always runs exactly once. `butin/roulette.json5` (`mode` `COFFRE`/`AUCUNE`, `spinSteps`, `slowestStepTicks`, `holdTicks`). Admin testing: `/butin liste`, `/butin simuler <cat> <table> [palier] [tirages]` (stats per draw), `/butin tirer <cat> <table> [palier]` (roulette, then given via `PendingItemService`). Planned: item **provenance** tags to filter pools per dungeon (design §10).

### Projectiles (`mmo/projectile/`)

`ProjectileLauncher` + `ProjectileLaunchConfig` provide a unified API to spawn projectiles with custom physics/damage. Used by ranged weapons and powers.

### Dev / debug UIs (`mmo/dev/`)

- `QuestEntitySpawner.spawnPersistentEntities(instances)` — places quest-marker entities at world load.

---

## Conventions

> **Art direction**: any player-facing text, interface, colour, symbol or sound follows `docs/guides/direction-artistique.md` (the DA — *guide de référence*). It codifies the tone (French, tutoiement, "aventure héroïque"), the hybrid colour grammar (fixed state semantics + contextual `TextStyles` gradients), the symbol glossary, the channel hierarchy (title / action bar / chat / lore / GUI) and the `CombatFx` sound palette. Consult it before adding content; keep it in sync in the same commit when a documented convention changes.

- **Logging**: SLF4J only — `LoggerFactory.getLogger(MyClass.class)`. Never `System.out`.
- **Text**: Adventure `Component` everywhere. Always `.decoration(TextDecoration.ITALIC, false)` on custom item lore lines (Minecraft italicises item text by default).
- **Styled text** (`utils/TextStyles.java`): per-character gradient + bold helpers. Use the named entry points so the palette stays consistent — `title()` (gold→aqua) for page headers, `talk()` (green→aqua) for talk buttons, `shop()` (gold→light-purple), `quest()` (light-purple→aqua), `primary()` (gold→yellow) for neutral actions. Light-bg inventories have a separate palette: `titleInv()`, `primaryInv()`, `actionInv()`, `dangerInv()`. Mob name banners and NPC labels are rendered through `gradientBold(...)` too — don't hardcode raw colours when one of the named gradients fits.
- **Shared UI constants** (`utils/UiTheme.java`): single source of truth for non-text chrome — the inventory `FILLER` (grey stained-glass, empty name) and the currency metal colours (`COPPER/SILVER/GOLD/VERMEIL`). GUIs alias `UiTheme.FILLER` rather than building their own pane; change it once and every panel follows. A visual value reused by ≥ 2 interfaces goes here, not duplicated. `TextStyles` owns text gradients; `UiTheme` owns the rest.
- **Player data**: access via `GameContext.get().playerDataService().get(player)`. Never store `PlayerData` statically.
- **Stats**: never read a raw `Attribute`; always go through `StatUtils.getTotal(entity, StatType)` so item/buff modifiers stack correctly.
- **Dying players** are off-limits: gate aggro / damage / pickup / interaction code on `!PlayerDeathService.isDying(player)`.
- **Status notices** go to the action bar, not chat (out-of-ammo, cooldown, loot-bundle contents, respawn-stone messages, etc.). Chat is reserved for player-visible game events.
- **Events**: register on the most specific node available (`playerNode` > `gameNode`).
- **Packages**: one concern per package. New content goes in the appropriate subpackage; ClassGraph will find it.
- **Branches**: `master` stays stable and playable. Work happens on one branch per jalon (`jalon-N/<nom>`), merged into `master` when the jalon's exit criterion is met. Before deleting a system, tag the commit (`archive/<context>`) and log it in `docs/archive/code-retire.md` — don't keep dead code in `src/`.
- **No comments on obvious code.** Add a comment only when the *why* is non-obvious.
- **CLAUDE.md is part of every change.** Before each commit that adds a new system, package, builder option, event-node, convention, item/mob/NPC/shop/power/command, or that changes a documented behaviour, update CLAUDE.md in the **same commit**. The relevant section table, current-content list, or convention bullet should reflect the change. If nothing in CLAUDE.md needs to move, the change probably wasn't user-visible — double-check before skipping.

---

## Current content

### Items (auto-scanned, `mmo/item/items/`)
**Gear catalogue** (`mmo/item/gear/`, design `docs/design/equipement.md`, registered by `items/GEAR/GearItems` → `GearCatalog.registerAll`, stats computed from `config/equipement/`): `WEAPON` (30) = 6 `WeaponFamily` (`EPEE` 1 s, `DAGUE` 0.6 s + crit, `HACHE` 1.3 s wide, `MASSE` 1.8 s high Impact, `LANCE` 1.2 s long and narrow + perforation — vanilla spears with their lunge / charge components stripped, `ARC` bow + arrows) × 5 steps COMMON → LEGENDARY (`lame_recrue` … `aube_profondeurs`; names, ids and materials in the enum, a story line on legendaries); `ARMOR` (60) = 3 `ArmorWeight` (`LEGER` dyed leather + Agility / Souffle, `MOYEN`, `LOURD` + knockback resistance, −5 Agility per piece) × 5 outfits × 4 `ArmorPiece`s (ids `GearCatalog.armorId`: `capuche_recrue`, `haubert_guilde`, `greves_rempart`…; rare+ wear a trim in their rarity colour). Each step = × `growthPerRarity` (1.25).
`DEV` weapon: AdminSlayer (`admin_slayer`, out of every loot pool)
`CURRENCY` (4): CopperCoin, SilverCoin, GoldCoin, VermeilCoin
`AMMO` (2): MysticEssence, SteelArrowBundle
`MATERIALS` (6): BanditCoin, BanditOrders, Bone, SunkenGuardianEmber, WolfFang, WolfPelt
`DEV` (5): AdminSlayer, BlinkRune, EmberTotem, StormrunnerSigil, WindstepCharm
`CONTAINER` (5, vials — `mmo/alchemy/Vials`): SmallVial `petite_fiole`, LargeVial `grande_fiole`, AlchemistVial `fiole_alchimiste`, SmallCrystalVial `petite_fiole_cristal`, LargeCrystalVial `grande_fiole_cristal`
`MISC` (5, USELESS junk for searched chests, sold later to travelling merchants): GnawedBone `os_ronge`, ChitinShard `fragment_chitine`, RottenTooth `dent_cariee`, RustyBuckle `boucle_rouillee`, IchonCrust `croute_ichon`
`SAC` (6, bags — `mmo/bag/`): `besace_recrue`, `sacoche_guilde`, `sac_pisteur`, `sac_vorbace`, `poche_vorbace`, `ventre_sans_fond`
`TEST` (1): MythicTestShard (`test_eclat_mythique` — placeholder so MYTHIC loot is not empty)

### Mobs (`mmo/mob/archetype/archetypes/`)
**Bestiaire v1** (design `docs/design/combat/bestiaire-v1.md`, values `config/bestiaire.json5` → `mob/bestiary/BestiaryTuning`): `gregane` *Grégane* (baby zombie — pack courage via `PackCourage` + `FleeGoal`, grab slow via `GrabService`, released by any dodge), `sac_vorbace` *Sac-Vorbace* (hoglin — `ChargeGoal` + telegraphed bite; pocket weak point / burst → zoglin / escape with cargo in `SacVorbaceService`), `rampant` *Rampant* (silverfish — TRUE_DAMAGE bite, more spawn from nearby corpses via `SwarmService`).
**Gardiens** (`archetypes/gardiens/`, boss engine `mmo/mob/boss/`): `ostiaire` *L'Ostiaire* (Warden, Guardian of the Caverne's Cœur, 3 phases — design `docs/design/gardien.md`, values `config/gardiens/`).
**Dungeon**: `slime_ichon` *Slime d'Ichon* (slime size 2, fixed stats — spawned by the Cuve's `[mob] … source` sign; joins the bestiary when designed).
**Legacy** (`archetypes/legacy/`, still registered and `/spawnmob`-able, kept as reference): BanditArcher, BanditSkirmisher, BanditSlinger, CultPyromancer, ForestWolf, KnightZombie, SunkenGuardian (tagged `BOSS` for now to test the Garde bar), TidalTrident

### NPCs (`mmo/npc/npcs/`)
Blacksmith (Forge: common + uncommon gear), Guide, Hunter, Priest (healing potions), Wizard

### Shops (`mmo/economy/shop/shops/`)
BlacksmithShop (`blacksmith_shop`, la Forge de la Guilde: common and uncommon steps of the catalogue, buys back at 25 %), PriestShop (`priest_shop`: `petite_fiole@soin`, `grande_fiole@soin`, empty vials). A `ShopEntry.itemId` may be an `ItemRefs` reference (bought filled vials come one per slot; not sellable back)

### Powers (`mmo/item/power/powers/`)
`core:dash`, `core:teleport`, `core:ignite_burst`, `currency:deposit`, `gem:bulwark` (temp ARMOR + particles), `gem:frenzy` (temp ATTACK/speed under low HP + particles), `gem:riposte` (arms a `RiposteBuff`), `core:shockwave` (radial push + Stability damage, no HP damage, skips players). The `gem:*` buffs work on any `LivingEntity` — `MobSkills.frenzy/bulwark` use them for mobs too.

> Gem actives use **stat-based** powers, not vanilla potion effects: the custom combat engine reads `StatType` via `StatUtils`, so RESISTANCE/STRENGTH/SPEED potions are inert. Temporary buffs apply refresh-safe `AttributeModifier`s through `GemBuffs` (`mmo/gem/`).

### Gems (`mmo/gem/gems/`)
`gem_dash` *Cercle de Ruée* (actif/mobilité, Volonté 20 Souffle), `gem_ember` *Frappe de Feu* (actif/feu, Ancre), `gem_bulwark` *Pavois Arcanique* (actif/défense, Ancre), `gem_vigor` *Cercle de Vigueur* (passif PV+armure), `gem_predator` *Cercle du Prédateur* (passif crit+vol de vie+attaque), `gem_second_wind` *Cercle du Second Souffle* (passif déclenché — frénésie quand touché), `gem_pas_de_vent` *Cercle de Pas-de-Vent* (passif +30 Agilité +10 Souffle), `gem_contre_taille` *Cercle de Contre-Taille* (passif déclenché `PERFECT_DODGE` → `RiposteBuff`), `gem_rupture` *Cercle de Rupture* (actif, Volonté 35 — onde de choc `core:shockwave`). Placeholders for empty loot rarities (`gems/placeholder/`, replace with real Circles): `gem_test_commun`, `gem_test_legendaire`, `gem_test_mythique`

### Commands (`mmo/commands/`)
Public: `/quests`, `/arene [start|quitter]`, `/donjon entrer <id> [taille]|quitter|liste` (+ admin `entrer <id> <taille> <graine>`, `rejoindre <joueur>`, `construire|recharger|salle …`), `/groupe [inviter|accepter|refuser|quitter|exclure|chef]`. Listed admins: `/admin on|off`. Admin-only: `/giveitem`, `/equip [commun|peu_commun|rare|epique|legendaire] [leger|moyen|lourd]` (dungeon test kit: that step's armour worn, its 6 weapons, arrows, 2 large crystal healing vials; default commun / moyen), `/gamemode`, `/stop`, `/tpworld`, `/setquest`, `/removequest`, `/spawnmob`, `/debugcombat`, `/currency`, `/dropitem`, `/reloadconfig`, `/butin liste|simuler|tirer`.

---

## Player data (`org.example.data.data_class.PlayerData`)

> ⚠️ `PlayerData` lives in `org.example.data.data_class`, **not** in `mmo/player/data/` (that subpackage only holds the service/repository). All access goes through `GameContext.get().playerDataService().get(player)`.

JSON-persisted at `playerdata/games/<uuid>.json` via GSON. Public fields:

| Field | Type | Notes |
|---|---|---|
| `uuid` | `UUID` | |
| `level` | `int` | Legacy — to be replaced by reputation/rank (jalon 3, `docs/plan/vision-et-roadmap.md`) |
| `experience` | `int` | Legacy — same |
| `inventory` | `List<ItemData>` | Serialized item snapshots (id, amount, slot, a vial's `liquid` / `doses`, a bag's `contents`) — `Bags.toData` / `toStack` |
| `quests` | `List<QuestProgress>` | Active quests |
| `completedQuests` | `List<String>` | Quest IDs |
| `failedQuests` | `List<String>` | Quest IDs |
| `position` | `Pos` | Last logout position |
| `lastInstance` | `String` | Instance ID for the last position |
| `respawnPosition` | `Pos` | Respawn-stone position |
| `respawnInstance` | `String` | |
| `respawnStoneId` | `String` | |
| `currency` | `long` | Wallet in copper units |
| `questCounters` | `Map<String, Integer>` | Generic counters keyed by quest |
| `questCooldowns` | `Map<String, Long>` | Repeatable-quest completion timestamps |
| `equippedGems` | `Map<Integer, String>` | Loadout slot (0–7) → gem id |
| `unlockedGemSlots` | `int` | Unlocked gem slots (MVP 8; later rank-driven) |
| `doubleTapDodge` | `DoubleTapDodge` | Option: double-tap dodge mode (default `OFF`) |
| `arenaBestWave` | `int` | Best number of arena waves cleared |
| `bags` | `List<ItemData>` | Worn bags (index = bag slot) with their `contents` — `mmo/bag/BagService` |
| `bagSlots` | `int` | Bag slots (1 for now) |
| `bagMagnet` … `bagQuickOpen`, `bagDigest` | `BagToggle` / `DigestRank` | Options: the bag powers (`SettingsGui`) |
| `pendingItems` | `List<String>` | GameItem ids owed but not fitting in the inventory — `mmo/player/data/PendingItemService` (`give(player, item)`) retries every second; use it for any reward that must never be dropped on the ground |

Helpers: `getQuestCounter`, `setQuestCounter`, `incrementQuestCounter`, `hasCompletedQuest`, `hasFailedQuest`, `hasReachedQuestStep`.

GSON serialises all public fields automatically. Adding a new public field with a default value is safe — existing saves just won't have it and the default applies.
