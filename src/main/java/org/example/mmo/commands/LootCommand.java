package org.example.mmo.commands;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.format.NamedTextColor;
import net.minestom.server.command.CommandSender;
import net.minestom.server.command.builder.Command;
import net.minestom.server.command.builder.CommandContext;
import net.minestom.server.command.builder.arguments.ArgumentType;
import net.minestom.server.command.builder.arguments.ArgumentWord;
import net.minestom.server.command.builder.arguments.number.ArgumentInteger;
import net.minestom.server.command.builder.suggestion.SuggestionEntry;
import net.minestom.server.entity.Player;
import org.example.bootstrap.GameContext;
import org.example.data.data_class.PlayerData;
import org.example.mmo.economy.Currency;
import org.example.mmo.item.GameItem;
import org.example.mmo.item.datas.Rarity;
import org.example.mmo.loot.LootRoller;
import org.example.mmo.loot.LootRoulette;
import org.example.mmo.loot.LootText;
import org.example.mmo.loot.LootTuning;
import org.example.mmo.loot.LootTuning.Draw;
import org.example.mmo.loot.LootTuning.DrawKind;
import org.example.mmo.loot.LootTuning.LootTable;
import org.example.mmo.player.data.PendingItemService;

import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Admin loot testing on any table of {@code butin.json5}: {@code /butin liste},
 * {@code /butin simuler <catégorie> <table> [palier] [tirages]} (statistics, no animation),
 * {@code /butin tirer <catégorie> <table> [palier]} (one real roll, with the roulette, given to you).
 */
public final class LootCommand extends Command {

    private static final int DEFAULT_SIMULATIONS = 1000;

    public LootCommand() {
        super("butin");

        ArgumentWord category = ArgumentType.Word("categorie");
        category.setSuggestionCallback((sender, ctx, suggestion) -> {
            Map<String, Map<String, LootTable>> all = LootTuning.get().categories;
            if (all != null) all.keySet().forEach(k -> suggestion.addEntry(new SuggestionEntry(k)));
        });
        ArgumentWord table = ArgumentType.Word("table");
        table.setSuggestionCallback((sender, ctx, suggestion) -> {
            Map<String, Map<String, LootTable>> all = LootTuning.get().categories;
            String cat = ctx.getRaw("categorie");
            Map<String, LootTable> tables = all == null || cat == null ? null : all.get(cat.trim());
            if (tables != null) tables.keySet().forEach(k -> suggestion.addEntry(new SuggestionEntry(k)));
        });
        ArgumentInteger tier = (ArgumentInteger) ArgumentType.Integer("palier").min(1).max(1000);
        ArgumentInteger runs = (ArgumentInteger) ArgumentType.Integer("tirages").min(1).max(100_000);

        setDefaultExecutor((sender, ctx) -> sender.sendMessage(Component.text(
                "/butin liste · /butin simuler <catégorie> <table> [palier] [tirages] · /butin tirer <catégorie> <table> [palier]",
                NamedTextColor.GRAY)));

        addSyntax((sender, ctx) -> list(sender), ArgumentType.Literal("liste"));

        var simulate = ArgumentType.Literal("simuler");
        addSyntax((sender, ctx) -> simulate(sender, ctx.get(category), ctx.get(table), 1, DEFAULT_SIMULATIONS),
                simulate, category, table);
        addSyntax((sender, ctx) -> simulate(sender, ctx.get(category), ctx.get(table), ctx.get(tier), DEFAULT_SIMULATIONS),
                simulate, category, table, tier);
        addSyntax((sender, ctx) -> simulate(sender, ctx.get(category), ctx.get(table), ctx.get(tier), ctx.get(runs)),
                simulate, category, table, tier, runs);

        var draw = ArgumentType.Literal("tirer");
        addSyntax((sender, ctx) -> draw(sender, ctx, category, table, 1), draw, category, table);
        addSyntax((sender, ctx) -> draw(sender, ctx, category, table, ctx.get(tier)), draw, category, table, tier);
    }

    private static void list(CommandSender sender) {
        Map<String, Map<String, LootTable>> all = LootTuning.get().categories;
        if (all == null || all.isEmpty()) {
            sender.sendMessage(Component.text("Aucune table dans butin.json5.", NamedTextColor.GRAY));
            return;
        }
        sender.sendMessage(Component.text("Tables de butin (butin.json5) :", NamedTextColor.GOLD));
        all.forEach((cat, tables) -> sender.sendMessage(Component.text(" " + cat + " : ", NamedTextColor.YELLOW)
                .append(Component.text(tables == null ? "—" : String.join(", ", tables.keySet()), NamedTextColor.WHITE))));
    }

    private static LootTable find(CommandSender sender, String category, String name) {
        LootTable t = LootTuning.get().table(category, name);
        if (t == null) {
            sender.sendMessage(Component.text("Table inconnue : " + category + " > " + name + " (voir /butin liste)", NamedTextColor.RED));
        }
        return t;
    }

    /* simulation ------------------------------------------------------- */

    private static final class DrawStats {
        long launches, hits, copperSum, copperMin = Long.MAX_VALUE, copperMax;
        final Map<Rarity, Long> rarities = new EnumMap<>(Rarity.class);
    }

    private static void simulate(CommandSender sender, String category, String name, int palier, int n) {
        LootTable table = find(sender, category, name);
        if (table == null) return;
        List<Draw> draws = table.draws == null ? List.of() : table.draws;
        DrawStats[] stats = new DrawStats[draws.size()];
        for (int i = 0; i < stats.length; i++) stats[i] = new DrawStats();
        long empty = 0;

        for (int r = 0; r < n; r++) {
            LootRoller.Drop drop = LootRoller.roll(table, palier - 1);
            if (drop.isEmpty()) empty++;
            for (LootRoller.Pull p : drop.pulls()) {
                DrawStats s = stats[p.draw()];
                s.launches++;
                if (!p.hit()) continue;
                s.hits++;
                if (p.kind() == DrawKind.ARGENT) {
                    s.copperSum += p.copper();
                    s.copperMin = Math.min(s.copperMin, p.copper());
                    s.copperMax = Math.max(s.copperMax, p.copper());
                } else if (p.item() != null) {
                    s.rarities.merge(p.item().rarity, 1L, Long::sum);
                }
            }
        }

        double luck = LootRoller.luck(table, palier - 1);
        sender.sendMessage(Component.text("Simulation " + category + " > " + name + " — palier " + palier
                + " (chance ×" + number(luck) + "), " + n + " tirages", NamedTextColor.GOLD));
        for (int i = 0; i < draws.size(); i++) {
            Draw d = draws.get(i);
            DrawStats s = stats[i];
            if (d == null || d.type == null || s.launches == 0) continue;
            TextComponent.Builder line = Component.text()
                    .append(Component.text(" #" + (i + 1) + " " + d.type + " (" + number(d.chance) + " %"
                            + (d.count > 1 ? ", ×" + d.count : "")
                            + (d.type != DrawKind.ARGENT ? ", pool " + LootRoller.pool(d).size() : "") + ") : ", NamedTextColor.YELLOW))
                    .append(Component.text("obtenu " + percent(s.hits, s.launches), NamedTextColor.WHITE));
            if (d.type == DrawKind.ARGENT && s.hits > 0) {
                line.append(Component.text(" — moyenne ", NamedTextColor.GRAY)).append(Currency.formatComponent(s.copperSum / s.hits))
                        .append(Component.text(" · min ", NamedTextColor.GRAY)).append(Currency.formatComponent(s.copperMin))
                        .append(Component.text(" · max ", NamedTextColor.GRAY)).append(Currency.formatComponent(s.copperMax));
            } else if (s.hits > 0) {
                line.append(Component.text(" —", NamedTextColor.GRAY));
                for (Rarity r : Rarity.values()) {
                    Long c = s.rarities.get(r);
                    if (c == null) continue;
                    line.append(Component.text(" " + label(r) + " " + percent(c, s.hits), r.color));
                }
            }
            sender.sendMessage(line.build());
        }
        sender.sendMessage(Component.text(" Rien du tout : " + percent(empty, n), NamedTextColor.GRAY));
    }

    /* real roll -------------------------------------------------------- */

    private static void draw(CommandSender sender, CommandContext ctx, ArgumentWord categoryArg, ArgumentWord tableArg, int palier) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage("Commande réservée aux joueurs.");
            return;
        }
        String category = ctx.get(categoryArg), name = ctx.get(tableArg);
        LootTable table = find(sender, category, name);
        if (table == null) return;
        LootRoller.Drop drop = LootRoller.roll(table, palier - 1);
        Component title = Component.text("Butin — " + name + " (palier " + palier + ")");
        LootRoulette.play(player, title, drop, () -> give(player, drop));
    }

    private static void give(Player player, LootRoller.Drop drop) {
        if (!player.isOnline()) return;
        PlayerData data = GameContext.get().playerDataService().get(player);
        if (data != null) data.currency += drop.copper();
        int setAside = 0;
        for (LootRoller.Pull p : drop.pulls()) {
            GameItem item = p.item();
            if (item != null && !PendingItemService.give(player, item)) setAside++;
        }
        Component msg = Component.text("Tu reçois : ", NamedTextColor.GREEN).append(LootText.describe(drop.copper(), drop.items()));
        if (setAside > 0) {
            msg = msg.append(Component.text(" (inventaire plein : " + setAside + " mis de côté)", NamedTextColor.YELLOW));
        }
        player.sendMessage(msg);
    }

    /* formatting ------------------------------------------------------- */

    private static String label(Rarity r) {
        return switch (r) {
            case USELESS -> "inutile";
            case COMMON -> "commun";
            case UNCOMMON -> "peu commun";
            case RARE -> "rare";
            case EPIC -> "épique";
            case LEGENDARY -> "légendaire";
            case MYTHIC -> "mythique";
            case UNIC -> "unique";
        };
    }

    private static String percent(long part, long total) {
        return total == 0 ? "0 %" : number(100.0 * part / total) + " %";
    }

    private static String number(double v) {
        String pattern = v == Math.rint(v) ? "%.0f" : Math.abs(v) < 0.1 ? "%.3f" : "%.1f";
        return String.format(Locale.FRANCE, pattern, v);
    }
}
