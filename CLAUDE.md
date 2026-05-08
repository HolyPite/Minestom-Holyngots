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

Define via `MobArchetype.Builder` in `mmo/mob/archetype/archetypes/`. Add behaviors and AI factory:
```java
MobArchetype.Builder builder = new MobArchetype.Builder("my_mob")
        .entityType(EntityType.ZOMBIE)
        .stat(StatType.MAX_HP, 100)
        .behaviour(new EquipItemBehaviour(...))
        .aiBehaviour(MeleeChargerAi.FACTORY)
        .loot(myLootTable);
MobRegistry.register(builder.build());
```

Spawning: via `MobSpawnService` or zone-based `MobSpawningZoneService`.

### Quests (`mmo/quest/`)

Quests are auto-registered by `QuestBootstrap`. Each quest is a `Quest` with `QuestStep`s, each step having `IQuestObjective`s and `IQuestReward`s.

### World interaction hints (`mmo/world/`)

`BlockInteractionHintService` shows an action bar hint when the player looks at a registered block within 4 blocks:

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

---

## Conventions

- **Logging**: SLF4J only — `LoggerFactory.getLogger(MyClass.class)`. Never `System.out`.
- **Text**: Adventure `Component` everywhere. Always `.decoration(TextDecoration.ITALIC, false)` on custom item lore lines (Minecraft italicises item text by default).
- **Player data**: access via `GameContext.get().playerDataService().get(player)`. Never store `PlayerData` statically.
- **Events**: register on the most specific node available (`playerNode` > `gameNode`).
- **Packages**: one concern per package. New content goes in the appropriate subpackage; ClassGraph will find it.
- **No comments on obvious code.** Add a comment only when the *why* is non-obvious.

---

## Current content

### Items (auto-scanned)
`WEAPON`: Excalibur, FireBrand, IceWand, WarHammer, + others  
`ARMOR`: Polstron, SunkenGuardianPlate  
`CURRENCY`: CopperCoin, SilverCoin, GoldCoin, VermeilCoin  
`AMMO`: MysticEssence, SteelArrowBundle  
`MATERIALS`: BanditCoin, WolfFang, Bone, + others  
`DEV`: BlinkRune, EmberTotem, StatsGrimoire  

### Mobs
Bandit (variants), ForestWolf, KnightZombie, SunkenGuardian, TidalTrident, CultPyromancer

### NPCs
Guide, Hunter, Priest, Wizard, Blacksmith (has shop)

### Powers
`core:dash`, `core:teleport`, `core:ignite_burst`, `core:frenzy_buff`, `core:bulwark_shield`, `core:stats_display`, `currency:deposit`

### Commands
`/giveitem`, `/gamemode`, `/stop`, `/teleport`, `/quests`, `/setquest`, `/removequest`, `/advancementui`, `/spawnmob`, `/debugcombat`, `/currency`, `/dropitem`

---

## Player data (`PlayerData.java`)

Key fields stored as JSON in `playerdata/games/<uuid>.json`:
- `long currency` — wallet in copper units
- `Map<String, QuestProgress> activeQuests`
- `Set<String> completedQuests`
- `long[] inventory` — item IDs
- `double x, y, z, yaw, pitch` — last position
- `String respawnInstance`

GSON serialises all public fields automatically. Adding a field with a default value is safe — existing saves just won't have it and the default applies.
