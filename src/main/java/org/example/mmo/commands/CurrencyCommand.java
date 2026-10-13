package org.example.mmo.commands;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.minestom.server.MinecraftServer;
import net.minestom.server.command.builder.Command;
import net.minestom.server.command.builder.arguments.ArgumentType;
import net.minestom.server.command.builder.suggestion.SuggestionEntry;
import net.minestom.server.entity.Player;
import org.example.bootstrap.GameContext;
import org.example.data.data_class.PlayerData;
import org.example.mmo.economy.Currency;

public final class CurrencyCommand extends Command {

    public CurrencyCommand() {
        super("currency", "money", "monnaie");

        var playerArg = ArgumentType.String("player");
        playerArg.setSuggestionCallback((sender, context, suggestion) ->
                MinecraftServer.getConnectionManager().getOnlinePlayers()
                        .forEach(p -> suggestion.addEntry(new SuggestionEntry(p.getUsername()))));

        var actionArg = ArgumentType.Word("action").from("add", "remove", "set");

        var amountArg = ArgumentType.Long("amount").min(1L);

        setDefaultExecutor((sender, ctx) ->
                sender.sendMessage("Usage: /currency <joueur> <add|remove|set> <montant>  (montant en pièces de cuivre)"));

        addSyntax((sender, ctx) -> {
            String playerName = ctx.get(playerArg);
            Player target = MinecraftServer.getConnectionManager().getOnlinePlayerByUsername(playerName);
            if (target == null) {
                sender.sendMessage(Component.text("Joueur introuvable : " + playerName, NamedTextColor.RED));
                return;
            }

            PlayerData data = GameContext.get().playerDataService().get(target);
            if (data == null) {
                sender.sendMessage(Component.text("Données du joueur non chargées.", NamedTextColor.RED));
                return;
            }

            String action = ctx.get(actionArg);
            long amount = ctx.get(amountArg);
            long before = data.currency;

            switch (action) {
                case "add"    -> data.currency += amount;
                case "remove" -> data.currency = Math.max(0, data.currency - amount);
                case "set"    -> data.currency = amount;
            }

            long after = data.currency;
            long delta = after - before;
            String sign = delta >= 0 ? "+" : "-";

            target.sendMessage(Component.text("Ta bourse a été modifiée par un administrateur : " + sign, NamedTextColor.GOLD)
                    .append(Currency.formatComponent(Math.abs(delta)))
                    .append(Component.text("  (solde : ", NamedTextColor.GOLD))
                    .append(Currency.formatComponent(after))
                    .append(Component.text(")", NamedTextColor.GOLD)));

            sender.sendMessage(Component.text(target.getUsername() + " : ", NamedTextColor.GREEN)
                    .append(Currency.formatComponent(before))
                    .append(Component.text(" → ", NamedTextColor.GREEN))
                    .append(Currency.formatComponent(after)));
        }, playerArg, actionArg, amountArg);
    }
}
