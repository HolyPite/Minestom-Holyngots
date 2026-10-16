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
import org.example.mmo.loot.LootTuning.DrawKind;
import org.example.utils.UiTheme;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Shows a {@link Drop} as a case-opening roulette in a 3-row chest (design {@code docs/design-loot.md}):
 * the middle row scrolls items sampled with the table's real odds and slows down onto the result, the
 * rows above and below show each column's rarity. The drop is rolled <em>before</em> — the roulette only
 * stages it. Esc, a disconnect or {@link #skip} end it at once; {@code onDone} always runs exactly once.
 */
public final class LootRoulette {

    private static final int CENTRE = 4;
    private static final ItemStack MARKER = ItemStack.of(Material.HOPPER).withCustomName(Component.empty());
    private static final Sound TICK = Sound.sound(Key.key("block.note_block.hat"), Sound.Source.MASTER, 0.6f, 1f);
    private static final Sound COIN = Sound.sound(Key.key("entity.experience_orb.pickup"), Sound.Source.MASTER, 0.4f, 1f);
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
            this.drop = drop;
            this.cfg = cfg;
            this.onDone = onDone;
            this.inventory = new Inventory(InventoryType.CHEST_3_ROW, title);
            for (Pull pull : drop.pulls()) addFrames(pull);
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

        void addFrames(Pull pull) {
            int hold = Math.max(1, cfg.holdTicks);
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
                return;
            }
            if (pull.kind() == DrawKind.ARGENT) {
                addMoneyFrames(pull.copper(), hold);
            } else {
                addSpinFrames(pull, hold);
            }
        }

        void addMoneyFrames(long copper, int hold) {
            int steps = 12;
            for (int i = 1; i <= steps; i++) {
                double t = i / (double) steps;
                long shown = Math.round(copper * (1 - Math.pow(1 - t, 2)));
                boolean first = i == 1, last = i == steps;
                float pitch = 0.8f + 0.8f * (float) t;
                frames.add(new Frame(() -> {
                    if (first) clearRows(UiTheme.FILLER);
                    inventory.setItemStack(9 + CENTRE, ItemStack.of(Material.GOLD_NUGGET)
                            .withCustomName(Component.text("💰 ", NamedTextColor.GOLD).append(Currency.formatComponent(shown))
                                    .decoration(TextDecoration.ITALIC, false)));
                    if (last) {
                        clearRows(glass(Rarity.LEGENDARY));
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
            for (int i = 0; i < strip.length; i++) {
                GameItem g = LootRoller.sample(drop.table(), pull.pool(), luck);
                strip[i] = g != null ? g : pull.item();
            }
            strip[steps + CENTRE] = pull.item();
            int slowest = Math.max(1, cfg.slowestStepTicks);
            for (int k = 0; k <= steps; k++) {
                int offset = k;
                boolean last = k == steps;
                double t = k / (double) steps;
                int delay = last ? hold : 1 + (int) Math.floor((slowest - 1) * Math.pow(t, 3));
                float pitch = 0.7f + 1.0f * (float) t;
                frames.add(new Frame(() -> {
                    for (int c = 0; c < 9; c++) {
                        GameItem g = strip[offset + c];
                        inventory.setItemStack(9 + c, g.toItemStack());
                        ItemStack side = c == CENTRE ? MARKER : glass(g.rarity);
                        inventory.setItemStack(c, side);
                        inventory.setItemStack(18 + c, side);
                    }
                    if (last) {
                        reveal(pull.item());
                    } else {
                        player.playSound(Sound.sound(TICK.name(), TICK.source(), TICK.volume(), pitch));
                    }
                }, delay));
            }
        }

        void reveal(GameItem item) {
            for (int c = 0; c < 9; c++) {
                if (c == CENTRE) continue;
                inventory.setItemStack(c, glass(item.rarity));
                inventory.setItemStack(18 + c, glass(item.rarity));
            }
            for (Sound s : revealSounds(item.rarity)) player.playSound(s);
        }

        void clearRows(ItemStack side) {
            for (int c = 0; c < 9; c++) {
                inventory.setItemStack(c, side);
                inventory.setItemStack(9 + c, UiTheme.FILLER);
                inventory.setItemStack(18 + c, side);
            }
        }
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
        return ItemStack.of(m).withCustomName(Component.empty());
    }

    /** Grows with the rarity, so a good pull is heard before it is read. */
    private static List<Sound> revealSounds(Rarity rarity) {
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
