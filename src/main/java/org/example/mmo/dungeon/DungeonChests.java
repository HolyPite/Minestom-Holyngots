package org.example.mmo.dungeon;

import net.kyori.adventure.sound.Sound;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.minestom.server.MinecraftServer;
import net.minestom.server.color.Color;
import net.minestom.server.coordinate.Vec;
import net.minestom.server.entity.Player;
import net.minestom.server.event.Event;
import net.minestom.server.event.EventNode;
import net.minestom.server.event.inventory.InventoryClickEvent;
import net.minestom.server.event.inventory.InventoryCloseEvent;
import net.minestom.server.event.player.PlayerBlockInteractEvent;
import net.minestom.server.instance.block.Block;
import net.minestom.server.inventory.AbstractInventory;
import net.minestom.server.inventory.Inventory;
import net.minestom.server.inventory.InventoryType;
import net.minestom.server.item.ItemStack;
import net.minestom.server.network.packet.server.play.BlockActionPacket;
import net.minestom.server.network.packet.server.play.ParticlePacket;
import net.minestom.server.particle.Particle;
import net.minestom.server.timer.TaskSchedule;
import org.example.bootstrap.GameContext;
import org.example.data.data_class.PlayerData;
import org.example.mmo.economy.shop.ShopService;
import org.example.mmo.item.GameItem;
import org.example.mmo.item.ItemUtils;
import org.example.mmo.item.datas.Rarity;
import org.example.mmo.loot.LootChest;
import org.example.mmo.loot.LootRoller;
import org.example.mmo.player.data.PendingItemService;
import org.example.mmo.world.BlockInteractionHintService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Searched chests of a run (design {@code butin.md} §9 bis). Each player gets their own roll the first time they
 * open a {@code [coffre]}, laid out with filler in a real chest they empty at their own pace; coins taken out are
 * cashed in at once. Per player: « Fouiller » (never opened), « Déjà fouillé » (items left), « Vide »; the lid stays
 * open for whoever opened it. The first opening plays a sound and particles of the best rarity found.
 */
final class DungeonChests {

    private static final Logger LOG = LoggerFactory.getLogger(DungeonChests.class);

    /** What a chest is for one player. */
    enum State { A_FOUILLER, FOUILLE, VIDE }

    private static final Set<AbstractInventory> CHESTS = Collections.synchronizedSet(Collections.newSetFromMap(new WeakHashMap<>()));
    private static final int LID_RANGE = 48;

    private DungeonChests() {}

    static void init(EventNode<Event> gameNode) {
        BlockInteractionHintService.addResolver((player, instance, pos) -> {
            DungeonRun run = DungeonService.runAt(instance);
            if (run == null) return null;
            Vec at = new Vec(pos.blockX(), pos.blockY(), pos.blockZ());
            if (!run.chests.containsKey(at)) return null;
            return switch (state(run, at, player)) {
                case A_FOUILLER -> BlockInteractionHintService.hint("Fouiller", "Clic droit");
                case FOUILLE -> BlockInteractionHintService.hint("Déjà fouillé — reprendre", "Clic droit");
                case VIDE -> Component.text("Vide", NamedTextColor.GRAY);
            };
        });
        gameNode.addListener(PlayerBlockInteractEvent.class, e -> {
            DungeonRun run = DungeonService.runAt(e.getInstance());
            if (run == null) return;
            Vec at = new Vec(e.getBlockPosition().blockX(), e.getBlockPosition().blockY(), e.getBlockPosition().blockZ());
            MarkerSpec.Chest chest = run.chests.get(at);
            if (chest == null) return;
            e.setCancelled(true);
            e.setBlockingItemUse(true);
            search(e.getPlayer(), run, at, chest.category(), chest.table(), Math.max(0, DungeonTuning.get().markers.chestTier - 1),
                    Component.text("Coffre — " + run.dungeonName), "Tu as vidé ce coffre");
        });
        // Coins taken out of a chest are cashed in (the next tick: the click has moved them by then).
        var global = MinecraftServer.getGlobalEventHandler();
        global.addListener(InventoryClickEvent.class, e -> {
            if (CHESTS.contains(e.getInventory()) || CHESTS.contains(e.getPlayer().getOpenInventory())) {
                e.getPlayer().scheduleNextTick(p -> cashIn((Player) p));
            }
        });
        global.addListener(InventoryCloseEvent.class, e -> {
            if (CHESTS.contains(e.getInventory())) e.getPlayer().scheduleNextTick(p -> cashIn((Player) p));
        });
        MinecraftServer.getSchedulerManager().buildTask(DungeonChests::lids).repeat(TaskSchedule.tick(40)).schedule();
    }

    static State state(DungeonRun run, Vec at, Player player) {
        Map<UUID, Inventory> opened = run.chestLoot.get(at);
        Inventory inv = opened == null ? null : opened.get(player.getUuid());
        if (inv == null) return State.A_FOUILLER;
        for (ItemStack stack : inv.getItemStacks()) if (!stack.isAir()) return State.FOUILLE;
        return State.VIDE;
    }

    /**
     * Opens what {@code at} holds for this player (a chest, a corpse): rolled from {@code category > table} the first
     * time, then the same window until it is empty.
     */
    static void search(Player player, DungeonRun run, Vec at, String category, String table, int tier, Component title, String emptied) {
        Map<UUID, Inventory> opened = run.chestLoot.computeIfAbsent(at, v -> new ConcurrentHashMap<>());
        Inventory inv = opened.get(player.getUuid());
        if (inv == null) {
            inv = fill(player, at, category, table, tier, title);
            if (inv == null) return;
            opened.put(player.getUuid(), inv);
        } else if (state(run, at, player) == State.VIDE) {
            player.sendActionBar(Component.text(emptied, NamedTextColor.GRAY));
            return;
        }
        // Sneaking with a legendary bag: take everything without opening the window (sacs.md §3).
        if (org.example.mmo.bag.BagService.quickSearch(player, inv)) return;
        lid(player, run, at);
        player.openInventory(inv);
    }

    /** The first opening: the roll, laid out with filler, and the cue of the best rarity found. */
    private static Inventory fill(Player player, Vec at, String category, String table, int tier, Component title) {
        LootRoller.Drop drop = LootRoller.roll(category, table, tier);
        if (drop == null) {
            LOG.warn("Dungeon search: loot table {} > {} not found", category, table);
            player.sendMessage(Component.text("Rien à fouiller ici : pas de table de butin (" + category + " > " + table + ").", NamedTextColor.RED));
            return null;
        }
        List<ItemStack> overflow = new ArrayList<>();
        ItemStack[] slots = LootChest.layout(drop, overflow);
        Inventory inv = new Inventory(InventoryType.CHEST_3_ROW, title);
        for (int i = 0; i < slots.length; i++) inv.setItemStack(i, slots[i]);
        CHESTS.add(inv);
        for (ItemStack stack : overflow) {
            String ref = org.example.mmo.alchemy.ItemRefs.of(stack);
            for (int i = 0; ref != null && i < stack.amount(); i++) PendingItemService.give(player, ref);
        }
        cue(player, at, LootChest.bestRarity(drop));
        return inv;
    }

    /** Sound and particles of the best find, for the player who opens only (each has their own roll). */
    private static void cue(Player player, Vec at, Rarity best) {
        for (Sound s : LootChest.findSounds(best)) player.playSound(s, at.x() + 0.5, at.y() + 0.5, at.z() + 0.5);
        if (best == null || best.ordinal() <= Rarity.COMMON.ordinal()) return;
        int tier = best.ordinal() - Rarity.COMMON.ordinal();   // UNCOMMON 1 … MYTHIC 5
        Particle dust = Particle.DUST.withProperties(new Color(best.color.value()), 1.2f + 0.2f * tier);
        double x = at.x() + 0.5, y = at.y() + 1.1, z = at.z() + 0.5;
        player.sendPacket(new ParticlePacket(dust, x, y, z, 0.35f, 0.25f, 0.35f, 0f, 8 + 8 * tier));
        if (tier >= 3) player.sendPacket(new ParticlePacket(Particle.END_ROD, x, y, z, 0.2f, 0.4f, 0.2f, 0.05f, 6 * tier));
        if (tier >= 4) player.sendPacket(new ParticlePacket(Particle.TOTEM_OF_UNDYING, x, y + 0.3, z, 0.3f, 0.3f, 0.3f, 0.4f, 30));
    }

    /** Keeps the lid open, for this player only, on the chest at {@code at}. */
    private static void lid(Player player, DungeonRun run, Vec at) {
        Block block = run.instance.getBlock(at);
        if (block.compare(Block.CHEST) || block.compare(Block.TRAPPED_CHEST)) {
            player.sendPacket(new BlockActionPacket(at, (byte) 1, (byte) 1, block));
        }
    }

    /** Lids are client state, lost when a chunk is sent again: open them again now and then for those who opened them. */
    private static void lids() {
        for (DungeonRun run : DungeonService.runs()) {
            if (run.chestLoot.isEmpty()) continue;
            for (Player p : run.instance.getPlayers()) {
                for (Map.Entry<Vec, Map<UUID, Inventory>> e : run.chestLoot.entrySet()) {
                    if (!e.getValue().containsKey(p.getUuid())) continue;
                    if (p.getPosition().distanceSquared(e.getKey()) > LID_RANGE * LID_RANGE) continue;
                    lid(p, run, e.getKey());
                }
            }
        }
    }

    private static void cashIn(Player player) {
        if (!player.isOnline()) return;
        PlayerData data = GameContext.get().playerDataService().get(player);
        if (data != null) ShopService.depositCurrencyFromInventory(player, data);
    }
}
