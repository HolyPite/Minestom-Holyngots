package org.example.mmo.commands;

import net.minestom.server.command.builder.Command;
import net.minestom.server.command.builder.CommandContext;
import net.minestom.server.command.builder.CommandExecutor;
import net.minestom.server.command.builder.arguments.ArgumentType;
import net.minestom.server.command.builder.suggestion.SuggestionEntry;
import net.minestom.server.entity.Player;
import org.example.bootstrap.GameContext;
import org.example.mmo.mob.MobArchetype;
import org.example.mmo.mob.MobRegistry;
import org.example.mmo.mob.MobSpawnService;

public final class SpawnMobCommand extends Command {

    public SpawnMobCommand() {
        super("spawnmob", "sm");

        var mobIdArg = ArgumentType.Word("mobId");
        mobIdArg.setSuggestionCallback((sender, context, suggestion) ->
                MobRegistry.all().keySet().forEach(id -> suggestion.addEntry(new SuggestionEntry(id))));

        var amountArg = ArgumentType.Integer("amount").min(1).max(64);

        setDefaultExecutor((sender, ctx) -> sender.sendMessage("Usage: /spawnmob <mobId> [amount]"));

        var executor = (CommandExecutor) (sender, ctx) -> {
            String mobId = ctx.get(mobIdArg);
            MobArchetype archetype = MobRegistry.get(mobId);

            if (archetype == null) {
                sender.sendMessage("Unknown mob id: " + mobId);
                return;
            }
            if (!(sender instanceof Player player)) {
                sender.sendMessage("This command can only be used by a player.");
                return;
            }
            
            int amount = ctx.has(amountArg) ? ctx.get(amountArg) : 1;

            MobSpawnService spawnService = GameContext.get().mobSpawnService();
            for (int i = 0; i < amount; i++) {
                spawnService.spawn(archetype, player.getInstance(), player.getPosition());
            }
            sender.sendMessage("Spawned " + amount + "x " + archetype.name() + " (" + archetype.id() + ")");
        };

        addSyntax(executor, mobIdArg, amountArg);
        addSyntax(executor, mobIdArg);
    }
}
