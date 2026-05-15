# Minestom-Holyngots — CLAUDE.md

Action-RPG MMO server built on [Minestom](https://github.com/Minestom/Minestom) (2025.10.18, Minecraft 1.21.10), Java 25, Gradle.

---

## Build & Run

```bash
./gradlew compileJava          # compile only (fast check)
./gradlew build                # full shadow jar → build/libs/
java -jar build/libs/Minestom-Holyngots-1.0-SNAPSHOT.jar
```

Server listens on `0.0.0.0:25565`. Player data saved to `playerdata/`, worlds in `worlds/`.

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
| `CombatListener` | Wires melee attacks (`EntityAttackEvent`) into `CombatEngine`. |
| `CombatProjectileListener` | Projectile hits → `CombatEngine`. |
| `CombatResult` | DTO: final damage, crit flag, mitigated amount, log lines. |
| `mechanic/AttackSpeedManager` | Per-entity charge value (0..1) that scales damage; rebuilds via attack-speed stat. |
| `mechanic/StaminaManager` | Per-player stamina pool (default 100, regen 5/s + `STAMINA_REGEN` stat). Wired and displayed, but no consumer right now — the sneak-dodge that drained it was removed. |
| `mechanic/StabilityManager` | Poise system: stability damage accumulates per `LivingEntity`; overflow → 2s stun (movement-speed modifier). Regen after 3s without hits. |
| `mechanic/damage/` | `DamageType` (PHYSICAL/MAGICAL/TRUE_DAMAGE), `DamageElement`. |
| `history/DamageTracker` | Records recent damage sources per victim (for kill attribution, loot). |
| `ui/CombatBossBarService` | Target-of-attention boss bar showing victim HP. |
| `ui/FloatingCombatText` | Damage numbers floating above hit entities. |
| `util/` | `StatUtils` (resolve `StatType` totals from entity + equipment), `HealthUtils`, `KnockbackUtils`, `CombatFeedback`, `CombatTags`. |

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

**Drop/Pickup**: handled globally by `ItemEventsCustom`. Items drop with 2s pickup delay and look-direction velocity. Skills with `SkillTrigger.PICKUP` or `SkillTrigger.DROP` can override the default behavior by calling `event.setCancelled(true)`.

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

### Economy (`mmo/economy/`)

**Currency**: stored as `long currency` (copper value) in `PlayerData`. Coins exist as physical `GameItem`s with `DepositCurrencyPower` — picked up automatically via the skill system.

Conversion: `1 gold = 100 silver = 10 000 copper`.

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

NPC dialog is handled by `NpcDialogService`. The main dialog shows:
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
| Lifecycle hooks | `.onSpawn(Consumer<LivingEntity>)`, `.onDamaged(BiConsumer<LivingEntity,Damage>)`, `.onDeath(BiConsumer<LivingEntity,Entity>)` |
| One-shot reaction | `.onLowHealth(ratio, Consumer<LivingEntity>)` — fires once at HP threshold |
| Escape hatches | `.behaviour(Function<LivingEntity, MobBehaviour>)`, `.entityFactory(MobEntityFactory)` |
| Terminal | `.build()` — returns archetype; `.register()` — build + register |

**AI modes (`MobAi`)**

| Mode | Config | Use case |
|---|---|---|
| `MobAi.melee()` | `.attackSpeed(d)` `.attackDelay(t)` `.detectionRange(f)` | Zombies, wolves, basic melee |
| `MobAi.ranged()` | `.projectile(EntityType)` `.attackDelay(t)` `.range(i)` `.desirableRange(i)` `.speed(d)` `.spread(d)` `.precision(0..1)` `.gravity(b)` | Archers, casters, anything firing projectiles. `precision(1)` = pinpoint, `precision(0)` = max scatter. Engagement range is auto-capped to the projectile's ballistic reach when `gravity` is on. |
| `MobAi.telegraphed()` | `.range(d)` `.windup(t)` `.cooldown(t)` `.damageMultiplier(d)` `.detectionRange(f)` `.pathRefresh(d)` `.targets(Targets)` `.tracking(Tracking)` | Heavy hit-and-recover boss-style. `Targets`: `PLAYERS` / `ALL` / `HOSTILE` (no friendly fire on same archetype). `Tracking`: `LOCKED` / `WINDUP` (default) / `STRIKE` — controls how the strike direction follows the target during wind-up. |
| `MobAi.passive()` | — | Standing sentries, doesn't engage |
| `MobAi.custom(MobAiFactory)` | — | Build your own `EntityAIGroup` |

**Stat flow into combat**

`MobSpawnService.applyStats()` writes the archetype's stat map to a `Tag.Transient` on the entity (`MobMetadataKeys.MOB_STATS`) **and** maps HEALTH/ATTACK/ARMOR/KNOCKBACK/KNOCKBACK_RES to their Minestom attributes. `StatUtils.getTotal(entity, stat)` reads from attributes first, then from the tag for stats with no vanilla counterpart (MAX_STABILITY, STABILITY_BREAK, resistances). This means all mob stats are honoured by `CombatEngine`.

Spawning: via `MobSpawnService.spawn(archetype, instance, pos)` or zone-based `MobSpawningZoneService` (auto-init'd from `MobZoneBootstrap`).

### Quests (`mmo/quest/`)

Quests are auto-registered by `QuestBootstrap`. Each quest is a `Quest` with `QuestStep`s, each step having `IQuestObjective`s and `IQuestReward`s. Player progress lives in `PlayerData.quests` (active) and `PlayerData.completedQuests` / `failedQuests`. Counters and repeatable-quest cooldowns are persisted in `PlayerData.questCounters` and `PlayerData.questCooldowns`.

### Death & respawn (`mmo/player/death/`, `mmo/player/respawn/`)

`PlayerDeathService` replaces the vanilla death screen with a 5-second custom flow. Fatal damage is intercepted in `EntityDamageEvent` *before* HP hits zero, then:

1. The player is set invulnerable + invisible + no-gravity, velocity is zeroed.
2. Lock position is picked 2–3 blocks above the death spot when the air column allows it (better view), falling back to the exact spot.
3. `PlayerMoveEvent` is intercepted: rotation packets pass through (so the player can look around), but x/y/z is pinned to the lock — yaw/pitch is preserved when rewriting `newPosition` to avoid the rubber-band fight that pure cancellation produced.
4. A bold red→dark-red title with a `Tué par <killer> — Respawn dans Ns` subtitle is refreshed 4×/s from a real-time deadline.
5. After 5 s the player is healed, no-gravity is cleared, and they're teleported via `RespawnStoneService`'s respawn point.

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

### Projectiles (`mmo/projectile/`)

`ProjectileLauncher` + `ProjectileLaunchConfig` provide a unified API to spawn projectiles with custom physics/damage. Used by ranged weapons and powers.

### Dev / debug UIs (`mmo/dev/`)

- `AdvancementUiService` — full-screen advancement-tree UI (driven by `/advancementui`).
- `QuestEntitySpawner.spawnPersistentEntities(instances)` — places quest-marker entities at world load.

---

## Conventions

- **Logging**: SLF4J only — `LoggerFactory.getLogger(MyClass.class)`. Never `System.out`.
- **Text**: Adventure `Component` everywhere. Always `.decoration(TextDecoration.ITALIC, false)` on custom item lore lines (Minecraft italicises item text by default).
- **Styled text** (`utils/TextStyles.java`): per-character gradient + bold helpers. Use the named entry points so the palette stays consistent — `title()` (gold→aqua) for page headers, `talk()` (green→aqua) for talk buttons, `shop()` (gold→light-purple), `quest()` (light-purple→aqua), `primary()` (gold→yellow) for neutral actions. Light-bg inventories have a separate palette: `titleInv()`, `primaryInv()`, `actionInv()`, `dangerInv()`. Mob name banners and NPC labels are rendered through `gradientBold(...)` too — don't hardcode raw colours when one of the named gradients fits.
- **Player data**: access via `GameContext.get().playerDataService().get(player)`. Never store `PlayerData` statically.
- **Stats**: never read a raw `Attribute`; always go through `StatUtils.getTotal(entity, StatType)` so item/buff modifiers stack correctly.
- **Dying players** are off-limits: gate aggro / damage / pickup / interaction code on `!PlayerDeathService.isDying(player)`.
- **Status notices** go to the action bar, not chat (out-of-ammo, cooldown, loot-bundle contents, respawn-stone messages, etc.). Chat is reserved for player-visible game events.
- **Events**: register on the most specific node available (`playerNode` > `gameNode`).
- **Packages**: one concern per package. New content goes in the appropriate subpackage; ClassGraph will find it.
- **No comments on obvious code.** Add a comment only when the *why* is non-obvious.

---

## Current content

### Items (auto-scanned, `mmo/item/items/`)
`WEAPON` (11): AdminSlayer, ArcaneWand, AssassinDagger, Excalibur, FireBrand, FrostcasterStaff, HunterShortbow, IceWand, SunkenGuardianHalberd, VoidBlade, WarHammer
`ARMOR` (2): Polstron, SunkenGuardianPlate
`CURRENCY` (4): CopperCoin, SilverCoin, GoldCoin, VermeilCoin
`AMMO` (2): MysticEssence, SteelArrowBundle
`MATERIALS` (6): BanditCoin, BanditOrders, Bone, SunkenGuardianEmber, WolfFang, WolfPelt
`DEV` (5): BlinkRune, EmberTotem, StatsGrimoire, StormrunnerSigil, WindstepCharm

### Mobs (`mmo/mob/archetype/archetypes/`)
BanditArcher, BanditSkirmisher, BanditSlinger, CultPyromancer, ForestWolf, KnightZombie, SunkenGuardian, TidalTrident

### NPCs (`mmo/npc/npcs/`)
Blacksmith (has shop), Guide, Hunter, Priest, Wizard

### Shops (`mmo/economy/shop/shops/`)
BlacksmithShop

### Powers (`mmo/item/power/powers/`)
`core:dash`, `core:teleport`, `core:ignite_burst`, `core:frenzy_buff`, `core:bulwark_shield`, `core:stats_display`, `currency:deposit`

### Commands (`mmo/commands/`)
`/giveitem`, `/gamemode`, `/stop`, `/teleport`, `/quests`, `/setquest`, `/removequest`, `/advancementui`, `/spawnmob`, `/debugcombat`, `/currency`, `/dropitem`

---

## Player data (`org.example.data.data_class.PlayerData`)

> ⚠️ `PlayerData` lives in `org.example.data.data_class`, **not** in `mmo/player/data/` (that subpackage only holds the service/repository). All access goes through `GameContext.get().playerDataService().get(player)`.

JSON-persisted at `playerdata/games/<uuid>.json` via GSON. Public fields:

| Field | Type | Notes |
|---|---|---|
| `uuid` | `UUID` | |
| `level` | `int` | |
| `experience` | `int` | Toward next level |
| `inventory` | `List<ItemData>` | Serialized item snapshots |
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

Helpers: `getQuestCounter`, `setQuestCounter`, `incrementQuestCounter`, `hasCompletedQuest`, `hasFailedQuest`, `hasReachedQuestStep`.

GSON serialises all public fields automatically. Adding a new public field with a default value is safe — existing saves just won't have it and the default applies.
