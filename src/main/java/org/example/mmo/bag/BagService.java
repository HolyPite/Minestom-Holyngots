package org.example.mmo.bag;

import net.kyori.adventure.key.Key;
import net.kyori.adventure.sound.Sound;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.minestom.server.MinecraftServer;
import net.minestom.server.component.DataComponents;
import net.minestom.server.coordinate.Pos;
import net.minestom.server.coordinate.Vec;
import net.minestom.server.entity.Entity;
import net.minestom.server.entity.ItemEntity;
import net.minestom.server.entity.Player;
import net.minestom.server.entity.PlayerHand;
import net.minestom.server.event.Event;
import net.minestom.server.event.EventNode;
import net.minestom.server.event.inventory.InventoryClickEvent;
import net.minestom.server.event.inventory.InventoryCloseEvent;
import net.minestom.server.event.player.PlayerUseItemEvent;
import net.minestom.server.instance.Instance;
import net.minestom.server.inventory.Inventory;
import net.minestom.server.inventory.InventoryType;
import net.minestom.server.inventory.TransactionOption;
import net.minestom.server.item.ItemStack;
import net.minestom.server.timer.TaskSchedule;
import org.example.bootstrap.GameContext;
import org.example.data.data_class.ItemData;
import org.example.data.data_class.PlayerData;
import org.example.mmo.alchemy.AlchemyTuning;
import org.example.mmo.alchemy.Drinking;
import org.example.mmo.alchemy.Vials;
import org.example.mmo.economy.Currency;
import org.example.mmo.item.GameItem;
import org.example.mmo.item.ItemRegistry;
import org.example.mmo.item.ItemUtils;
import org.example.mmo.item.datas.Rarity;
import org.example.mmo.player.data.PlayerDataService;
import org.example.mmo.player.death.PlayerDeathService;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The worn bag (design {@code sacs.md}): the bag in the first bag slot of {@link PlayerData#bags} is opened as a live
 * {@link Inventory}, written back to the player's data whenever it changes hands or closes and before every save.
 * Its powers grow with its rarity ({@link BagTuning#powers}), each switchable in the options: magnet, store, sort on
 * close, belt vials, quick search, digestion.
 */
public final class BagService {

    /** The worn bag's window, bound to the data it was built from (another world group = other data). */
    private record Live(PlayerData data, GameItem item, Inventory inv) {}

    private static final Map<UUID, Live> LIVE = new ConcurrentHashMap<>();

    private BagService() {}

    public static void init(EventNode<Event> gameNode) {
        PlayerDataService.BEFORE_SAVE.add(BagService::flush);
        var global = MinecraftServer.getGlobalEventHandler();
        // A bag never goes into a bag: whatever slipped in (shift-click, drag) goes back to the inventory.
        global.addListener(InventoryClickEvent.class, e -> {
            Live l = LIVE.get(e.getPlayer().getUuid());
            if (l != null && e.getPlayer().getOpenInventory() == l.inv) e.getPlayer().scheduleNextTick(p -> ejectBags((Player) p, l));
        });
        global.addListener(InventoryCloseEvent.class, e -> {
            Live l = LIVE.get(e.getPlayer().getUuid());
            if (l != null && e.getInventory() == l.inv) onClose(e.getPlayer(), l);
        });
        gameNode.addListener(PlayerUseItemEvent.class, BagService::belt);
        MinecraftServer.getSchedulerManager().buildTask(BagService::magnet).repeat(TaskSchedule.tick(2)).schedule();
    }

    // ------------------------------------------------------------------ worn bag

    private static PlayerData data(Player player) {
        return GameContext.get().playerDataService().get(player);
    }

    /** The bag worn in the first slot, null if none. */
    public static GameItem worn(Player player) {
        PlayerData data = data(player);
        if (data == null || data.bags == null || data.bags.isEmpty() || data.bags.getFirst() == null) return null;
        GameItem item = ItemRegistry.byId(data.bags.getFirst().itemId);
        return Bags.isBag(item) ? item : null;
    }

    private static Live live(Player player) {
        PlayerData data = data(player);
        GameItem item = worn(player);
        if (data == null || item == null) return null;
        Live l = LIVE.get(player.getUuid());
        if (l != null && l.data == data && l.item == item) return l;
        int rows = BagTuning.get().rows(item.rarity);
        Inventory inv = new Inventory(InventoryType.values()[InventoryType.CHEST_1_ROW.ordinal() + rows - 1], item.displayName);
        List<ItemData> contents = data.bags.getFirst().contents;
        if (contents != null) {
            for (ItemData d : contents) {
                ItemStack stack = Bags.toStack(d);
                if (stack == null || stack.isAir()) continue;
                if (d.slot >= 0 && d.slot < inv.getSize() && inv.getItemStack(d.slot).isAir()) inv.setItemStack(d.slot, stack);
                else inv.addItemStack(stack);
            }
        }
        l = new Live(data, item, inv);
        LIVE.put(player.getUuid(), l);
        return l;
    }

    private static void writeBack(Live l) {
        if (l.data.bags.isEmpty()) return;
        List<ItemData> out = new ArrayList<>();
        for (int i = 0; i < l.inv.getSize(); i++) {
            ItemStack stack = l.inv.getItemStack(i);
            if (!stack.isAir()) out.add(Bags.toData(stack, i));
        }
        l.data.bags.getFirst().contents = out;
    }

    /** Writes the worn bag back to the data and forgets its window (before a save, before the bag changes). */
    public static void flush(Player player) {
        Live l = LIVE.remove(player.getUuid());
        if (l == null) return;
        if (player.getOpenInventory() == l.inv) player.closeInventory();
        writeBack(l);
    }

    public static void open(Player player) {
        Live l = live(player);
        if (l == null) {
            player.sendActionBar(Component.text("Tu ne portes pas de sac (Journal → Sac)", NamedTextColor.GRAY));
            return;
        }
        player.openInventory(l.inv);
        player.playSound(Sound.sound(Key.key("item.bundle.drop_contents"), Sound.Source.PLAYER, 0.6f, 1.2f));
    }

    /** Sneak + swap hands (the dodge key): opens the worn bag. False when it does not apply (the dodge goes on). */
    public static boolean tryQuickOpen(Player player) {
        if (!player.isSneaking()) return false;
        PlayerData data = data(player);
        if (data == null || !data.bagQuickOpen.on() || worn(player) == null) return false;
        open(player);
        return true;
    }

    /** Puts the bag of inventory slot {@code slot} on; the one worn before goes to that slot with its contents. */
    public static void wear(Player player, int slot) {
        PlayerData data = data(player);
        ItemStack stack = player.getInventory().getItemStack(slot);
        if (data == null || !Bags.isBag(stack)) return;
        flush(player);
        ItemData before = data.bags.isEmpty() ? null : data.bags.getFirst();
        ItemStack back = before == null ? null : Bags.toStack(before);
        player.getInventory().setItemStack(slot, back == null ? ItemStack.AIR : back);
        ItemData now = Bags.toData(stack, -1);
        if (data.bags.isEmpty()) data.bags.add(now);
        else data.bags.set(0, now);
        player.playSound(Sound.sound(Key.key("item.armor.equip_leather"), Sound.Source.PLAYER, 0.8f, 1f));
    }

    /** Takes the worn bag off, into the inventory; refused when it is full. */
    public static void takeOff(Player player) {
        PlayerData data = data(player);
        if (data == null || data.bags.isEmpty()) return;
        flush(player);
        ItemStack stack = Bags.toStack(data.bags.getFirst());
        if (stack != null && !player.getInventory().addItemStack(stack)) {
            player.sendActionBar(Component.text("Inventaire plein : le sac reste porté", NamedTextColor.RED));
            return;
        }
        data.bags.removeFirst();
    }

    private static void onClose(Player player, Live l) {
        if (has(l, BagTuning.get().powers.sort) && l.data.bagSort.on()) sort(l.inv);
        writeBack(l);
    }

    private static void ejectBags(Player player, Live l) {
        for (int i = 0; i < l.inv.getSize(); i++) {
            ItemStack stack = l.inv.getItemStack(i);
            if (!Bags.isBag(stack)) continue;
            l.inv.setItemStack(i, ItemStack.AIR);
            if (!player.getInventory().addItemStack(stack)) player.dropItem(stack);
            player.sendActionBar(Component.text("Un sac ne va pas dans un sac", NamedTextColor.GRAY));
        }
    }

    private static boolean has(Live l, Rarity from) {
        return BagTuning.reaches(l.item.rarity, from);
    }

    // ------------------------------------------------------------------ powers

    /**
     * Called when a player picks an item up, before it goes to the inventory: digestion, then store. True when the
     * item was dealt with (its entity is removed); the entity's stack may have shrunk otherwise.
     */
    public static boolean onPickup(Player player, ItemEntity entity) {
        Live l = live(player);
        if (l == null) return false;
        ItemStack stack = entity.getItemStack();
        if (digest(player, l, stack)) {
            entity.remove();
            return true;
        }
        if (!has(l, BagTuning.get().powers.store) || !l.data.bagStore.on() || Bags.isBag(stack) || !holdsCopy(l.inv, stack)) return false;
        ItemStack rest = l.inv.addItemStack(stack, TransactionOption.ALL);
        if (rest.amount() == stack.amount() && !rest.isAir()) return false;
        player.playSound(Sound.sound(Key.key("item.bundle.insert"), Sound.Source.PLAYER, 0.5f, 1.1f));
        if (rest.isAir()) {
            entity.remove();
            return true;
        }
        entity.setItemStack(rest);
        return false;
    }

    private static boolean holdsCopy(Inventory inv, ItemStack stack) {
        for (ItemStack s : inv.getItemStacks()) if (!s.isAir() && s.isSimilar(stack)) return true;
        return false;
    }

    /** Digests {@code stack} if the bag can and the player wants it: its resale price goes to the purse. */
    private static boolean digest(Player player, Live l, ItemStack stack) {
        BagTuning t = BagTuning.get();
        if (!has(l, t.powers.digest)) return false;
        GameItem item = ItemUtils.resolve(stack);
        if (item == null || !l.data.bagDigest.digests(item.rarity)) return false;
        if (t.digestion.excludedCategories != null && t.digestion.excludedCategories.contains(item.category)) return false;
        long value = resale(item) * stack.amount();
        if (value <= 0) return false;
        l.data.currency += value;
        player.sendActionBar(Component.text("Digéré : ", NamedTextColor.DARK_RED)
                .append(item.displayName).append(Component.text(stack.amount() > 1 ? " ×" + stack.amount() : "", NamedTextColor.GRAY))
                .append(Component.text(" · +", NamedTextColor.GOLD)).append(Currency.formatComponent(value)));
        player.playSound(Sound.sound(Key.key("entity.generic.eat"), Sound.Source.PLAYER, 0.4f, 0.8f));
        return true;
    }

    /** What an item fetches when digested (and later at a travelling merchant), in copper. */
    public static long resale(GameItem item) {
        BagTuning.Digestion d = BagTuning.get().digestion;
        Long v = d.values == null ? null : d.values.get(item.id);
        if (v == null && d.valueByRarity != null) v = d.valueByRarity.get(item.rarity);
        return v == null ? 0 : Math.max(0, v);
    }

    /** Pulls the items lying within the worn bag's magnet radius towards the player. */
    private static void magnet() {
        double speed = BagTuning.get().magnetSpeed;
        for (Player player : MinecraftServer.getConnectionManager().getOnlinePlayers()) {
            Instance instance = player.getInstance();
            if (instance == null || PlayerDeathService.isDying(player)) continue;
            PlayerData data = data(player);
            if (data == null || !data.bagMagnet.on()) continue;
            GameItem bag = worn(player);
            double radius = bag == null ? 0 : BagTuning.get().magnet(bag.rarity);
            if (radius <= 0) continue;
            Pos target = player.getPosition().add(0, 0.6, 0);
            for (Entity e : instance.getNearbyEntities(target, radius)) {
                if (!(e instanceof ItemEntity item) || !item.isPickable()) continue;
                Vec delta = target.sub(item.getPosition()).asVec();
                if (delta.length() < 0.6) continue;
                item.setVelocity(delta.normalize().mul(speed));
            }
        }
    }

    /** Sneak + right-click with something that is not used on right-click: one gulp from the bag's first potion. */
    private static void belt(PlayerUseItemEvent e) {
        Player player = e.getPlayer();
        if (e.isCancelled() || e.getHand() != PlayerHand.MAIN || !player.isSneaking()) return;
        ItemStack held = e.getItemStack();
        GameItem heldItem = ItemUtils.resolve(held);
        if (Drinking.drink(held) != null || held.has(DataComponents.CONSUMABLE)
                || (heldItem != null && heldItem.projectileOptions != null)) return;
        Live l = live(player);
        if (l == null || !has(l, BagTuning.get().powers.belt) || !l.data.bagBelt.on()) return;
        for (int i = 0; i < l.inv.getSize(); i++) {
            ItemStack stack = l.inv.getItemStack(i);
            AlchemyTuning.Drink drink = Drinking.drink(stack);
            if (drink == null) continue;
            e.setCancelled(true);
            String refusal = Drinking.refusal(player);
            if (refusal != null) {
                player.sendActionBar(Component.text(refusal, NamedTextColor.GRAY));
                return;
            }
            GameItem vial = ItemUtils.resolve(stack);
            int left = Vials.doses(stack) - 1;
            l.inv.setItemStack(i, Vials.render(vial, left > 0 ? Vials.liquid(stack) : null, Math.max(0, left), 1));
            Drinking.gulp(player, drink);
            player.playSound(Sound.sound(Key.key("entity.generic.drink"), Sound.Source.PLAYER, 0.6f, 1.1f));
            writeBack(l);
            return;
        }
    }

    /**
     * Quick search (sneak + right-click on a searched chest or corpse): everything of {@code chest} goes to the bag,
     * then the inventory; coins to the purse, digestible items digested. False when the power does not apply.
     */
    public static boolean quickSearch(Player player, Inventory chest) {
        if (!player.isSneaking()) return false;
        Live l = live(player);
        if (l == null || !has(l, BagTuning.get().powers.quickSearch) || !l.data.bagQuickSearch.on()) return false;
        int taken = 0, left = 0;
        for (int i = 0; i < chest.getSize(); i++) {
            ItemStack stack = chest.getItemStack(i);
            if (stack.isAir()) continue;
            String id = ItemUtils.getId(stack);
            if (id != null && Currency.isCurrencyItem(id)) {
                l.data.currency += Currency.itemValue(id) * stack.amount();
                chest.setItemStack(i, ItemStack.AIR);
                taken++;
                continue;
            }
            if (digest(player, l, stack)) {
                chest.setItemStack(i, ItemStack.AIR);
                taken++;
                continue;
            }
            ItemStack rest = Bags.isBag(stack) ? stack : l.inv.addItemStack(stack, TransactionOption.ALL);
            if (!rest.isAir()) rest = player.getInventory().addItemStack(rest, TransactionOption.ALL);
            chest.setItemStack(i, rest);
            if (rest.isAir()) taken++;
            else left++;
        }
        writeBack(l);
        player.playSound(Sound.sound(Key.key("item.bundle.insert"), Sound.Source.PLAYER, 0.7f, 0.9f));
        player.sendActionBar(Component.text("Fouille rapide : " + taken + " pile" + (taken > 1 ? "s" : "") + " prise" + (taken > 1 ? "s" : ""),
                NamedTextColor.GREEN).append(left > 0 ? Component.text(" · il en reste " + left + " (sac et inventaire pleins)", NamedTextColor.YELLOW)
                : Component.empty()));
        return true;
    }

    /** Sort on close: stacks merged, then by category, best rarity first, then id. */
    private static void sort(Inventory inv) {
        List<ItemStack> stacks = new ArrayList<>();
        for (ItemStack s : inv.getItemStacks()) if (!s.isAir()) stacks.add(s);
        Comparator<ItemStack> order = Comparator.comparingInt((ItemStack s) -> {
                    GameItem g = ItemUtils.resolve(s);
                    return g == null || g.category == null ? Integer.MAX_VALUE : g.category.ordinal();
                }).thenComparing(s -> {
                    GameItem g = ItemUtils.resolve(s);
                    return g == null || g.rarity == null ? 0 : -g.rarity.ordinal();
                }).thenComparing(s -> {
                    String id = ItemUtils.getId(s);
                    return id == null ? "" : id;
                });
        stacks.sort(order);
        inv.clear();
        for (ItemStack s : stacks) inv.addItemStack(s);
    }
}
