package org.example.mmo.loot;

import net.kyori.adventure.key.Key;
import net.kyori.adventure.sound.Sound;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.minestom.server.MinecraftServer;
import net.minestom.server.entity.Player;
import net.minestom.server.event.inventory.InventoryCloseEvent;
import net.minestom.server.event.inventory.InventoryPreClickEvent;
import net.minestom.server.event.player.PlayerDisconnectEvent;
import net.minestom.server.inventory.Inventory;
import net.minestom.server.inventory.InventoryType;
import net.minestom.server.item.ItemStack;
import net.minestom.server.item.Material;
import net.minestom.server.timer.Task;
import net.minestom.server.timer.TaskSchedule;
import org.example.mmo.economy.Currency;
import org.example.mmo.item.GameItem;
import org.example.mmo.item.datas.Rarity;
import org.example.mmo.loot.LootRoller.Drop;
import org.example.mmo.loot.LootRoller.Pull;
import org.example.mmo.loot.LootTuning.Draw;
import org.example.mmo.loot.LootTuning.DrawKind;
import org.example.utils.UiTheme;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Shows a {@link Drop} as a case-opening roulette in a 3-row chest (design {@code docs/design/butin.md}):
 * the middle row scrolls items sampled with the table's real odds and slows down onto the result, the
 * rows above and below show each column's rarity. The drop is rolled <em>before</em> — the roulette only
 * stages it. Esc, a disconnect or {@link #skip} end it at once; {@code onDone} always runs exactly once.
 */
public final class LootRoulette {

    private static final int CENTRE = 4;
    private static final ItemStack MARKER = ItemStack.of(Material.HOPPER).withCustomName(Component.empty());
    private static final Sound TICK = Sound.sound(Key.key("block.note_block.hat"), Sound.Source.MASTER, 0.6f, 1f);
    private static final Sound COIN = Sound.sound(Key.key("entity.experience_orb.pickup"), Sound.Source.MASTER, 0.4f, 1f);
    private static final Sound ANNOUNCE = Sound.sound(Key.key("block.note_block.pling"), Sound.Source.MASTER, 0.5f, 1.2f);
    private static final Sound MISS = Sound.sound(Key.key("block.note_block.bass"), Sound.Source.MASTER, 0.8f, 0.6f);

    private static final Map<UUID, Session> sessions = new ConcurrentHashMap<>();

    private LootRoulette() {}

    public static void init() {
        var events = MinecraftServer.getGlobalEventHandler();
        // Covers the player's own inventory too: nothing may be moved into the roulette chest.
        events.addListener(InventoryPreClickEvent.class, e -> {
            if (sessions.containsKey(e.getPlayer().getUuid())) e.setCancelled(true);
        });
        events.addListener(InventoryCloseEvent.class, e -> {
            Session s = sessions.get(e.getPlayer().getUuid());
            if (s != null && e.getInventory() == s.inventory) s.finish(false);
        });
        events.addListener(PlayerDisconnectEvent.class, e -> skip(e.getPlayer()));
    }

    /** Plays the roulette for {@code drop}, then runs {@code onDone}; runs it right away when there is nothing to show. */
    public static void play(Player player, Component title, Drop drop, Runnable onDone) {
        skip(player);
        LootTuning.Roulette cfg = LootTuning.get().roulette;
        if (cfg.mode == LootTuning.RouletteMode.AUCUNE || drop.pulls().isEmpty() || !player.isOnline()) {
            onDone.run();
            return;
        }
        Session s = new Session(player, title, drop, cfg, onDone);
        sessions.put(player.getUuid(), s);
        s.start();
    }

    /** Ends the player's roulette at once (its {@code onDone} still runs). */
    public static void skip(Player player) {
        Session s = sessions.get(player.getUuid());
        if (s != null) s.finish(true);
    }

    public static boolean isPlaying(Player player) {
        return sessions.containsKey(player.getUuid());
    }

    /* ------------------------------------------------------------------ */

    private record Frame(Runnable render, int waitTicks) {}

    private static final class Session {
        final Player player;
        final Component title;
        final Drop drop;
        final LootTuning.Roulette cfg;
        final Runnable onDone;
        final Inventory inventory;
        final List<Frame> frames = new ArrayList<>();
        int next;
        int wait;
        Task task;
        boolean done;

        Session(Player player, Component title, Drop drop, LootTuning.Roulette cfg, Runnable onDone) {
            this.player = player;
            this.title = title;
            this.drop = drop;
            this.cfg = cfg;
            this.onDone = onDone;
            this.inventory = new Inventory(InventoryType.CHEST_3_ROW, title);
            List<Pull> pulls = drop.pulls();
            for (int i = 0; i < pulls.size(); i++) addFrames(pulls.get(i), i + 1, pulls.size());
            addSummaryFrame();
        }

        void start() {
            clearRows(UiTheme.FILLER);
            player.openInventory(inventory);
            task = MinecraftServer.getSchedulerManager().buildTask(this::tick).repeat(TaskSchedule.tick(1)).schedule();
        }

        void tick() {
            if (done) return;
            if (!player.isOnline()) {
                finish(true);
                return;
            }
            if (wait > 0) {
                wait--;
                return;
            }
            if (next >= frames.size()) {
                finish(true);
                return;
            }
            Frame f = frames.get(next++);
            f.render().run();
            wait = f.waitTicks();
        }

        /** @param close true when the server ends it (the chest is still open) */
        void finish(boolean close) {
            if (done) return;
            done = true;
            sessions.remove(player.getUuid(), this);
            if (task != null) task.cancel();
            if (close && player.getOpenInventory() == inventory) player.closeInventory();
            onDone.run();
        }

        /* frames ----------------------------------------------------- */

        /** Each pull is announced first ("Tirage 2/3 · Cercle", with its chance), then played. */
        void addFrames(Pull pull, int index, int total) {
            int hold = Math.max(1, cfg.holdTicks);
            Component phase = Component.text(" · " + index + "/" + total + " " + kindLabel(pull.kind()));
            frames.add(new Frame(() -> {
                inventory.setTitle(title.append(phase));
                clearRows(UiTheme.FILLER);
                inventory.setItemStack(9 + CENTRE, announceIcon(pull, index, total));
                player.playSound(ANNOUNCE);
            }, Math.max(10, hold / 2)));

            if (!pull.hit()) {
                String what = switch (pull.kind()) {
                    case ARGENT -> "Pas d'argent cette fois";
                    case CERCLE -> "Pas de Cercle cette fois";
                    case OBJET -> "Pas d'objet cette fois";
                };
                frames.add(new Frame(() -> {
                    clearRows(UiTheme.FILLER);
                    inventory.setItemStack(9 + CENTRE, ItemStack.of(Material.BARRIER)
                            .withCustomName(Component.text(what, NamedTextColor.GRAY).decoration(TextDecoration.ITALIC, false)));
                    player.playSound(MISS);
                }, Math.max(10, hold * 3 / 4)));
            } else if (pull.kind() == DrawKind.ARGENT) {
                addMoneyFrames(pull.copper(), hold);
            } else {
                addSpinFrames(pull, hold);
            }
        }

        ItemStack announceIcon(Pull pull, int index, int total) {
            Material icon = switch (pull.kind()) {
                case ARGENT -> Material.GOLD_NUGGET;
                case CERCLE -> Material.ENDER_EYE;
                case OBJET -> Material.CHEST;
            };
            List<Draw> draws = drop.table().draws;
            Draw draw = draws != null && pull.draw() < draws.size() ? draws.get(pull.draw()) : null;
            List<Component> lore = new ArrayList<>();
            if (draw != null && draw.chance < 100) {
                lore.add(Component.text(LootText.number(draw.chance) + " % de chance", NamedTextColor.GRAY)
                        .decoration(TextDecoration.ITALIC, false));
            }
            return ItemStack.of(icon)
                    .withCustomName(Component.text("Tirage " + index + "/" + total + " : " + kindLabel(pull.kind()).toLowerCase(),
                            NamedTextColor.YELLOW).decoration(TextDecoration.ITALIC, false))
                    .withLore(lore);
        }

        void addMoneyFrames(long copper, int hold) {
            int steps = 12;
            for (int i = 1; i <= steps; i++) {
                double t = i / (double) steps;
                long shown = Math.round(copper * (1 - Math.pow(1 - t, 2)));
                boolean last = i == steps;
                float pitch = 0.8f + 0.8f * (float) t;
                frames.add(new Frame(() -> {
                    inventory.setItemStack(9 + CENTRE, moneyIcon(shown));
                    if (last) {
                        ItemStack gold = pane(Material.YELLOW_STAINED_GLASS_PANE, Component.text("Argent", NamedTextColor.GOLD));
                        for (int c = 0; c < 9; c++) {
                            inventory.setItemStack(c, gold);
                            inventory.setItemStack(18 + c, gold);
                        }
                        player.playSound(Sound.sound(Key.key("entity.player.levelup"), Sound.Source.MASTER, 0.5f, 1.6f));
                    } else {
                        player.playSound(Sound.sound(COIN.name(), COIN.source(), COIN.volume(), pitch));
                    }
                }, last ? hold : 1));
            }
        }

        void addSpinFrames(Pull pull, int hold) {
            int steps = Math.max(5, cfg.spinSteps);
            double luck = LootRoller.luck(drop.table(), drop.tier());
            GameItem[] strip = new GameItem[steps + 9];
            ItemStack[] stacks = new ItemStack[strip.length];
            for (int i = 0; i < strip.length; i++) {
                GameItem g = LootRoller.sample(drop.table(), pull.pool(), luck);
                strip[i] = g != null ? g : pull.item();
                stacks[i] = stack(strip[i], LootRoller.amount(drop.table(), strip[i], drop.tier()));
            }
            strip[steps + CENTRE] = pull.item();
            stacks[steps + CENTRE] = stack(pull, pull.amount());
            int slowest = Math.max(1, cfg.slowestStepTicks);
            for (int k = 0; k <= steps; k++) {
                int offset = k;
                boolean last = k == steps;
                double t = k / (double) steps;
                int delay = last ? hold : 1 + (int) Math.floor((slowest - 1) * Math.pow(t, 3));
                float pitch = 0.7f + 1.0f * (float) t;
                frames.add(new Frame(() -> {
                    if (last) {
                        reveal(pull.item(), stacks[steps + CENTRE]);
                        return;
                    }
                    for (int c = 0; c < 9; c++) {
                        GameItem g = strip[offset + c];
                        inventory.setItemStack(9 + c, stacks[offset + c]);
                        ItemStack side = c == CENTRE ? MARKER : glass(g.rarity);
                        inventory.setItemStack(c, side);
                        inventory.setItemStack(18 + c, side);
                    }
                    player.playSound(Sound.sound(TICK.name(), TICK.source(), TICK.volume(), pitch));
                }, delay));
            }
        }

        /** The result alone in the middle, framed by its rarity colour; the rest goes dark. */
        void reveal(GameItem item, ItemStack shown) {
            clearRows(UiTheme.FILLER);
            ItemStack frame = glass(item.rarity);
            inventory.setItemStack(9 + CENTRE, shown);
            for (int slot : new int[]{CENTRE - 1, CENTRE, CENTRE + 1, 9 + CENTRE - 1, 9 + CENTRE + 1, 18 + CENTRE - 1, 18 + CENTRE, 18 + CENTRE + 1}) {
                inventory.setItemStack(slot, frame);
            }
            for (Sound s : revealSounds(item.rarity)) player.playSound(s);
        }

        /** Everything won, side by side, before the chest closes. */
        void addSummaryFrame() {
            if (drop.pulls().size() < 2) return;
            List<ItemStack> won = new ArrayList<>();
            if (drop.copper() > 0) won.add(moneyIcon(drop.copper()));
            for (Pull p : drop.pulls()) if (p.item() != null) won.add(stack(p, p.amount()));
            frames.add(new Frame(() -> {
                inventory.setTitle(title.append(Component.text(" · Résultat")));
                clearRows(UiTheme.FILLER);
                if (won.isEmpty()) {
                    inventory.setItemStack(9 + CENTRE, ItemStack.of(Material.BARRIER)
                            .withCustomName(Component.text("Rien cette fois", NamedTextColor.GRAY).decoration(TextDecoration.ITALIC, false)));
                    return;
                }
                int start = 9 + CENTRE - won.size() / 2;
                for (int i = 0; i < won.size() && start + i < 18; i++) inventory.setItemStack(start + i, won.get(i));
                player.playSound(ANNOUNCE);
            }, Math.max(20, cfg.holdTicks * 2)));
        }

        void clearRows(ItemStack side) {
            for (int c = 0; c < 9; c++) {
                inventory.setItemStack(c, side);
                inventory.setItemStack(9 + c, UiTheme.FILLER);
                inventory.setItemStack(18 + c, side);
            }
        }
    }

    private static String kindLabel(DrawKind kind) {
        return switch (kind) {
            case ARGENT -> "Argent";
            case CERCLE -> "Cercle";
            case OBJET -> "Objet";
        };
    }

    /** The count shows on the slot (capped at 99, the client's limit); the real amount is in the name. */
    private static ItemStack stack(Pull pull, int amount) {
        ItemStack base = org.example.mmo.alchemy.ItemRefs.stack(pull.ref(), 1);
        if (base == null) return stack(pull.item(), amount);
        return amount <= 1 ? base : base.withAmount(Math.min(99, amount));
    }

    private static ItemStack stack(GameItem item, int amount) {
        ItemStack base = item.toItemStack();
        if (amount <= 1) return base;
        return base.withAmount(Math.min(99, amount));
    }

    private static ItemStack moneyIcon(long copper) {
        return ItemStack.of(Material.GOLD_NUGGET)
                .withCustomName(Component.text("💰 ", NamedTextColor.GOLD).append(Currency.formatComponent(copper))
                        .decoration(TextDecoration.ITALIC, false));
    }

    private static ItemStack pane(Material material, Component name) {
        return ItemStack.of(material).withCustomName(name.decoration(TextDecoration.ITALIC, false));
    }

    private static ItemStack glass(Rarity rarity) {
        Material m = switch (rarity) {
            case USELESS -> Material.LIGHT_GRAY_STAINED_GLASS_PANE;
            case COMMON -> Material.WHITE_STAINED_GLASS_PANE;
            case UNCOMMON -> Material.LIME_STAINED_GLASS_PANE;
            case RARE -> Material.BLUE_STAINED_GLASS_PANE;
            case EPIC -> Material.PURPLE_STAINED_GLASS_PANE;
            case LEGENDARY -> Material.ORANGE_STAINED_GLASS_PANE;
            case MYTHIC -> Material.RED_STAINED_GLASS_PANE;
            case UNIC -> Material.BLACK_STAINED_GLASS_PANE;
        };
        String label = LootText.rarityLabel(rarity);
        return pane(m, Component.text(Character.toUpperCase(label.charAt(0)) + label.substring(1), rarity.color));
    }

    /** Grows with the rarity, so a good pull is heard before it is read. */
    public static List<Sound> revealSounds(Rarity rarity) {
        return switch (rarity) {
            case USELESS, COMMON -> List.of(sound("entity.experience_orb.pickup", 0.6f, 1.2f));
            case UNCOMMON -> List.of(sound("entity.player.levelup", 0.5f, 1.4f));
            case RARE -> List.of(sound("entity.player.levelup", 0.6f, 1.0f), sound("block.amethyst_block.chime", 1f, 1f));
            case EPIC -> List.of(sound("ui.toast.challenge_complete", 0.7f, 1.2f));
            case LEGENDARY -> List.of(sound("item.totem.use", 0.6f, 1.0f), sound("ui.toast.challenge_complete", 0.6f, 1.0f));
            case MYTHIC, UNIC -> List.of(sound("item.totem.use", 0.7f, 0.8f), sound("entity.ender_dragon.growl", 0.5f, 1.2f));
        };
    }

    private static Sound sound(String key, float volume, float pitch) {
        return Sound.sound(Key.key(key), Sound.Source.MASTER, volume, pitch);
    }
}
