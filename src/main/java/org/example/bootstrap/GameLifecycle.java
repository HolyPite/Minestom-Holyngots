package org.example.bootstrap;

import net.minestom.server.MinecraftServer;
import net.minestom.server.entity.Entity;
import net.minestom.server.event.Event;
import net.minestom.server.event.EventFilter;
import net.minestom.server.event.EventNode;
import net.minestom.server.event.GlobalEventHandler;
import net.minestom.server.event.trait.EntityEvent;
import net.minestom.server.event.trait.InventoryEvent;
import net.minestom.server.event.trait.PlayerEvent;
import net.minestom.server.instance.Instance;
import org.example.mmo.mob.boss.BossService;
import org.example.mmo.admin.AdminToggleService;
import org.example.mmo.commands.CommandRegister;
import org.example.mmo.player.data.JsonPlayerDataRepository;
import org.example.mmo.player.data.PlayerDataService;
import org.example.mmo.combat.CombatListener;
import org.example.mmo.combat.history.DamageTracker;
import org.example.mmo.combat.ui.MobHealthBarService;
import org.example.mmo.dev.QuestEntitySpawner;
import org.example.mmo.gem.GemBootstrap;
import org.example.mmo.gem.GemLoadoutService;
import org.example.mmo.inventory.InventoryListener;
import org.example.mmo.item.ItemBootstrap;
import org.example.mmo.item.ItemEventsCustom;
import org.example.mmo.item.ItemEventsGlobal;
import org.example.mmo.item.power.PowerBootstrap;
import org.example.mmo.npc.NpcBootstrap;
import org.example.mmo.mob.MobAiService;
import org.example.mmo.mob.MobBootstrap;
import org.example.mmo.arena.ArenaService;
import org.example.mmo.dungeon.DungeonService;
import org.example.mmo.group.GroupService;
import org.example.mmo.player.data.PendingItemService;
import org.example.mmo.loot.LootRoulette;
import org.example.mmo.mob.MobSpawnService;
import org.example.mmo.mob.zone.MobSpawningZoneService;
import org.example.mmo.mob.zone.MobZoneBootstrap;
import org.example.mmo.npc.dialog.NpcDialogService;
import org.example.mmo.player.PlayerQuestListener;
import org.example.mmo.player.menu.PlayerMenuBootstrap;
import org.example.mmo.scoreboard.ScoreboardService;
import org.example.mmo.world.BlockInteractionHintService;
import org.example.mmo.world.FireDecayService;
import org.example.mmo.world.WorldInteractionBootstrap;
import org.example.mmo.quest.QuestManager;
import org.example.mmo.quest.registry.QuestBootstrap;
import org.example.mmo.player.death.PlayerDeathService;
import org.example.mmo.player.respawn.RespawnStoneService;
import org.example.mmo.combat.CombatProjectileListener;
import org.example.mmo.combat.mechanic.EquipmentStatsService;
import org.example.mmo.combat.mechanic.FireBurnService;
import org.example.mmo.combat.mechanic.HeartbeatService;
import org.example.mmo.combat.mechanic.HpRegenService;
import org.example.mmo.combat.mechanic.DodgeService;
import org.example.mmo.combat.mechanic.RiposteBuff;
import org.example.mmo.combat.mechanic.SouffleService;
import org.example.mmo.combat.mechanic.StabilityManager;
import org.example.mmo.mob.bestiary.GrabService;
import org.example.mmo.mob.bestiary.SacVorbaceService;
import org.example.mmo.mob.bestiary.SwarmService;
import java.util.Objects;

/**
 * Configures the Minestom event graph and registers gameplay systems.
 */
public final class GameLifecycle {

    private final EventNode<Event> gameNode = EventNode.all("gameNode");
    private final EventNode<PlayerEvent> playerNode;
    private final EventNode<EntityEvent> entityNode;
    private final EventNode<InventoryEvent> inventoryNode;
    private final PlayerDataService playerDataService;
    private final MobSpawnService mobSpawnService = new MobSpawnService();
    private final MobSpawningZoneService mobSpawningZoneService = new MobSpawningZoneService(mobSpawnService);

    public GameLifecycle(InstanceRegistry instances) {
        this.playerDataService = new PlayerDataService(new JsonPlayerDataRepository(), instances);
        this.playerNode = EventNode.event("playerNode", EventFilter.PLAYER, event -> {
            Instance inst = event.getPlayer().getInstance();
            return inst != null && instances.isGameInstance(inst);
        });
        this.entityNode = EventNode.event("entityNode", EventFilter.ENTITY, event -> {
            Instance inst = event.getEntity().getInstance();
            return inst != null && instances.isGameInstance(inst);
        });
        this.inventoryNode = EventNode.event("inventoryNode", EventFilter.INVENTORY, event -> event.getInventory().getViewers().stream()
                .map(Entity::getInstance)
                .filter(Objects::nonNull)
                .anyMatch(instances::isGameInstance));

        gameNode.addChild(playerNode);
        gameNode.addChild(entityNode);
        gameNode.addChild(inventoryNode);

        GlobalEventHandler globalEvents = MinecraftServer.getGlobalEventHandler();
        globalEvents.addChild(gameNode);

        playerDataService.startAutoSave();
        playerDataService.init(gameNode);

        registerGameplay(instances, globalEvents);
    }

    private void registerGameplay(InstanceRegistry instances, GlobalEventHandler globalEvents) {
        DamageTracker.init();
        MobAiService.init(entityNode);
        mobSpawningZoneService.init(entityNode);
        org.example.mmo.combat.mechanic.HitImmunity.init(gameNode);   // first damage listener: god mode and post-hit windows cancel before anyone else
        CombatListener.init(gameNode);
        CombatProjectileListener.init(gameNode);
        MobHealthBarService.init(gameNode);
        
        // Mechanics
        EquipmentStatsService.init(gameNode);
        SouffleService.init(gameNode);
        DodgeService.init(gameNode);
        RiposteBuff.init(gameNode);
        StabilityManager.init(gameNode);
        BossService.init(gameNode);
        GrabService.init(gameNode);
        SacVorbaceService.init(gameNode);
        SwarmService.init(gameNode);
        FireBurnService.init(gameNode);
        HpRegenService.init();
        HeartbeatService.init();
        GemLoadoutService.init(gameNode);
        PowerBootstrap.init();
        ItemEventsGlobal.init(gameNode);
        ItemEventsCustom.init(gameNode);
        QuestManager.init(gameNode);
        NpcDialogService.init(playerNode);
        org.example.mmo.alchemy.Drinking.init(playerNode);
        org.example.mmo.bag.BagService.init(gameNode);
        PlayerQuestListener.init(playerNode);
        RespawnStoneService.init(playerNode, instances, playerDataService);
        PlayerDeathService.init(gameNode, instances, playerDataService);
        InventoryListener.init(inventoryNode);
        BlockInteractionHintService.init(entityNode);
        WorldInteractionBootstrap.init();
        FireDecayService.init();

        CommandRegister.init();

        ItemBootstrap.init();
        GemBootstrap.init();
        QuestBootstrap.init();
        NpcBootstrap.init();
        MobBootstrap.init();
        ArenaService.init(gameNode, instances);
        GroupService.init();
        DungeonService.init(gameNode, instances);
        PendingItemService.init();
        LootRoulette.init();
        MobZoneBootstrap.init(instances, mobSpawningZoneService);

        QuestEntitySpawner.spawnPersistentEntities(instances);

        PlayerMenuBootstrap.init(gameNode, playerNode);
        ScoreboardService.init(gameNode);

        AdminToggleService.init(gameNode, mobSpawningZoneService);
    }

    public EventNode<Event> gameNode() {
        return gameNode;
    }

    public EventNode<PlayerEvent> playerNode() {
        return playerNode;
    }

    public EventNode<InventoryEvent> inventoryNode() {
        return inventoryNode;
    }

    public PlayerDataService playerDataService() {
        return playerDataService;
    }

    public MobSpawnService mobSpawnService() {
        return mobSpawnService;
    }

    public MobSpawningZoneService mobSpawningZoneService() {
        return mobSpawningZoneService;
    }
}

