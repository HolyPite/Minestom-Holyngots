package org.example.mmo.commands;

import net.minestom.server.command.builder.Command;
import net.minestom.server.command.builder.CommandExecutor;
import net.minestom.server.command.builder.arguments.ArgumentType;
import net.minestom.server.command.builder.suggestion.SuggestionEntry;
import net.minestom.server.entity.ItemEntity;
import net.minestom.server.entity.Player;
import net.minestom.server.item.ItemStack;
import org.example.mmo.item.GameItem;
import org.example.mmo.item.ItemRegistry;

public final class DropItemCommand extends Command {

    public DropItemCommand() {
        super("dropitem", "drop", "di");

        var idArg = ArgumentType.Word("id");
        idArg.setSuggestionCallback((sender, context, suggestion) ->
                ItemRegistry.all().keySet().forEach(id -> suggestion.addEntry(new SuggestionEntry(id))));

        var amountArg = ArgumentType.Integer("amount").min(1).max(1024);

        setDefaultExecutor((sender, ctx) -> sender.sendMessage("Usage: /dropitem <id> [amount]"));

        var executor = (CommandExecutor) (sender, ctx) -> {
            if (!(sender instanceof Player player)) {
                sender.sendMessage("Cette commande ne peut être utilisée que par un joueur.");
                return;
            }
            String id = ctx.get(idArg);
            GameItem item = ItemRegistry.byId(id);
            if (item == null) {
                sender.sendMessage("Item inconnu : " + id);
                return;
            }

            int total = ctx.has(amountArg) ? ctx.get(amountArg) : 1;
            dropStacks(player, item.toItemStack(), total);
            sender.sendMessage("Drop : " + total + "× " + id);
        };

        addSyntax(executor, idArg, amountArg);
        addSyntax(executor, idArg);
    }

    private static void dropStacks(Player player, ItemStack template, int total) {
        int remaining = total;
        while (remaining > 0) {
            int stackSize = Math.min(remaining, template.maxStackSize());
            ItemEntity entity = new ItemEntity(template.withAmount(stackSize));
            entity.setInstance(player.getInstance(), player.getPosition().add(0, 1, 0));
            remaining -= stackSize;
        }
    }
}
