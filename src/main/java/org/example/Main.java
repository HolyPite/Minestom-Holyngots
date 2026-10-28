package org.example;

import net.minestom.server.Auth;
import net.minestom.server.MinecraftServer;
import net.minestom.server.coordinate.Pos;
import net.minestom.server.entity.Player;
import net.minestom.server.event.GlobalEventHandler;
import net.minestom.server.event.player.AsyncPlayerConfigurationEvent;
import net.minestom.server.event.player.PlayerDisconnectEvent;
import net.minestom.server.event.player.PlayerSpawnEvent;
import org.example.bootstrap.GameContext;
import org.example.bootstrap.GameLifecycle;
import org.example.bootstrap.InstanceBootstrap;
import org.example.bootstrap.InstanceRegistry;
import org.example.bootstrap.InstancesSaving;
import org.example.bootstrap.motd.MotdService;
import org.example.mmo.admin.AdminRegistry;
import org.example.mmo.combat.CombatTuning;
import org.example.mmo.mob.bestiary.BestiaryTuning;
import org.example.mmo.mob.boss.GardienTuning;
import org.example.mmo.arena.ArenaTuning;
import org.example.mmo.loot.LootTuning;
import org.example.mmo.dungeon.DungeonTuning;
import org.example.mmo.alchemy.AlchemyTuning;
import org.example.mmo.group.GroupTuning;
import org.example.mmo.player.data.PlayerDataUtils;
import org.example.data.data_class.PlayerData;
import org.example.mmo.player.teleport.TeleportUtils;
import org.example.mmo.combat.mechanic.AttackSpeedManager;
import org.example.mmo.quest.QuestManager;
import org.example.mmo.quest.objectives.LocationObjective;
import org.example.mmo.quest.registry.QuestRegistry;
import org.example.mmo.quest.structure.Quest;
import org.example.mmo.quest.structure.QuestProgress;
import org.example.mmo.quest.structure.QuestStep;

import org.example.mmo.world.VanillaBlockHandlers;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

public class Main {
    private static final Set<UUID> connectedPlayers = new HashSet<>();

    public static void main(String[] args) {
        MinecraftServer server = MinecraftServer.init(new Auth.Online());

        GlobalEventHandler GLOBAL_EVENTS = MinecraftServer.getGlobalEventHandler();
        VanillaBlockHandlers.init();

        AdminRegistry.load();
        CombatTuning.init();
        BestiaryTuning.init();
        ArenaTuning.init();
        LootTuning.init();
        DungeonTuning.init();
        GroupTuning.init();
        AlchemyTuning.init();
        GardienTuning.init();
        org.example.mmo.item.gear.GearTuning.init();
        org.example.mmo.bag.BagTuning.init();

        // Bootstrap the world instances and game systems
        InstanceRegistry instanceRegistry = new InstanceBootstrap().createRegistry();
        GameLifecycle lifecycle = new GameLifecycle(instanceRegistry);
        GameContext.initialise(instanceRegistry, lifecycle);
        MotdService.register(GLOBAL_EVENTS);

        // --- Phase 1: Player Configuration ---
        GLOBAL_EVENTS.addListener(AsyncPlayerConfigurationEvent.class, event -> {
            event.setSpawningInstance(instanceRegistry.defaultInstance(instanceRegistry.gameInstances()));
        });

        // --- Phase 2: Player Spawning ---
        GLOBAL_EVENTS.addListener(PlayerSpawnEvent.class, event -> {
            Player player = event.getPlayer();

            // Check if this is the first spawn for this session
            if (!connectedPlayers.contains(player.getUuid())) {
                connectedPlayers.add(player.getUuid());

                // --- General Logic (runs for any instance group) ---
                PlayerDataUtils.loadLastData(player.getUuid(), instanceRegistry.gameInstances());
                PlayerData data = GameContext.get().playerDataService().get(player);
                if (data == null) return;

                TeleportUtils.Target target = TeleportUtils.lastPositionInInstanceGroup(player, instanceRegistry.gameInstances());
                if (target.instance() != null && target.instance() != player.getInstance()) {
                    player.setInstance(target.instance(), target.pos());
                } else {
                    player.teleport(target.pos());
                }

                Pos respawnPos = data.respawnPosition != null ? data.respawnPosition : target.pos();
                player.setRespawnPoint(respawnPos);

                // --- Game-Specific Logic ---
                if (instanceRegistry.isGameInstance(event.getSpawnInstance())) {
                    AttackSpeedManager.syncAttackSpeedAttribute(player);

                    for (QuestProgress progress : data.quests) {
                        Quest quest = QuestRegistry.byId(progress.questId);
                        if (quest != null && progress.stepIndex < quest.steps.size()) {
                            QuestStep currentStep = quest.steps.get(progress.stepIndex);
                            for (var objective : currentStep.objectives) {
                                if (objective instanceof LocationObjective && !progress.isObjectiveCompleted(objective)) {
                                    objective.onStart(player, data);
                                }
                            }
                        }
                    }

                    QuestRegistry.autoStartQuests().forEach(quest -> {
                        QuestManager.tryAutoStartQuest(player, data, quest);
                    });
                }
            }
        });

        // --- Player Disconnect ---
        GLOBAL_EVENTS.addListener(PlayerDisconnectEvent.class, event -> {
            connectedPlayers.remove(event.getPlayer().getUuid());
        });

        // World saving
        InstancesSaving.init();

        // Start the server
        server.start("0.0.0.0", 25565);
    }
}
