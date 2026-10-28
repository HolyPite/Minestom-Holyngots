package org.example.mmo.commands;

import net.minestom.server.MinecraftServer;
import net.minestom.server.command.CommandManager;

import static org.example.mmo.admin.AdminRegistry.adminOnly;

public final class CommandRegister {

    private CommandRegister() {
    }

    public static void init() {
        CommandManager commands = MinecraftServer.getCommandManager();

        commands.register(new QuestsCommand());
        commands.register(new ArenaCommand());
        commands.register(new DungeonCommand());
        commands.register(new GroupCommand());
        commands.register(new AdminCommand());

        commands.register(adminOnly(new GiveItemCommand()));
        commands.register(adminOnly(new EquipCommand()));
        commands.register(adminOnly(new GamemodeCommand()));
        commands.register(adminOnly(new StopCommand()));
        commands.register(adminOnly(new TeleportCommand()));
        commands.register(adminOnly(new SetQuestCommand()));
        commands.register(adminOnly(new RemoveQuestCommand()));
        commands.register(adminOnly(new SpawnMobCommand()));
        commands.register(adminOnly(new DebugCombatCommand()));
        commands.register(adminOnly(new CurrencyCommand()));
        commands.register(adminOnly(new DropItemCommand()));
        commands.register(adminOnly(new ReloadConfigCommand()));
        commands.register(adminOnly(new LootCommand()));
    }
}
