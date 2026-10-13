package org.example.mmo.gem;

import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.minestom.server.entity.Player;
import net.minestom.server.entity.attribute.Attribute;
import net.minestom.server.entity.attribute.AttributeInstance;
import net.minestom.server.entity.attribute.AttributeModifier;
import net.minestom.server.entity.attribute.AttributeOperation;
import net.minestom.server.event.Event;
import net.minestom.server.event.EventNode;
import net.minestom.server.event.entity.EntityAttackEvent;
import net.minestom.server.event.entity.EntityDamageEvent;
import net.minestom.server.event.player.PlayerChangeHeldSlotEvent;
import net.minestom.server.event.player.PlayerSpawnEvent;
import net.minestom.server.inventory.PlayerInventory;
import net.minestom.server.item.ItemStack;
import org.example.bootstrap.GameContext;
import org.example.data.data_class.PlayerData;
import org.example.mmo.combat.history.DamageTracker;
import org.example.mmo.combat.mechanic.SouffleService;
import org.example.mmo.combat.util.StatUtils;
import org.example.mmo.item.GameItem;
import org.example.mmo.item.ItemRegistry;
import org.example.mmo.item.ItemUtils;
import org.example.mmo.item.datas.StatType;
import org.example.mmo.item.skill.Power;
import org.example.mmo.item.skill.PowerContext;
import org.example.mmo.item.skill.PowerRegistry;
import org.example.mmo.item.skill.SkillTrigger;
import org.example.mmo.item.skill.SkillTriggerData;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Drives equipped skill gems: applies passive stats, dispatches active gems (adaptive hotbar keys)
 * and triggered passives (combat events), and exposes the equip/unequip API used by the gem GUI.
 *
 * <p>Slot layout (8 slots): {@code 0,1 = ACTIF · 2,3 = PASSIF · 4-7 = LIBRE (any)}.</p>
 *
 * <p><b>Active activation</b> — no modifier key. The player's equipped actives form an ordered
 * "spell bar"; the {@code n} rightmost hotbar keys cast them (n = active count, max 6). Pressing
 * such a key fires the active and the held-slot change is cancelled, so the player keeps their
 * weapon in hand. The left {@code 9-n} hotbar slots stay normal item/weapon slots.</p>
 *
 * <p>Passive stats are honoured by combat two ways: attribute-backed stats (ATTACK, ARMOR, HEALTH,
 * KNOCKBACK, KNOCKBACK_RES) are baked as replaceable {@link AttributeModifier}s (key
 * {@code holyngots:gem_*}); all other stats land in the {@link GemTags#GEM_STATS} tag that
 * {@code StatUtils.getTotal} sums.</p>
 */
public final class GemLoadoutService {

    public static final int SLOT_COUNT = 8;

    private static final long COMBAT_LOCK_MS = 8_000L;
    private static final StatType[] ATTR_STATS = {
            StatType.ATTACK, StatType.ARMOR, StatType.HEALTH, StatType.KNOCKBACK_RES, StatType.KNOCKBACK
    };

    /** Cooldown deadlines, keyed by {@code <uuid>:<gemId>}. */
    private static final Map<String, Long> COOLDOWNS = new ConcurrentHashMap<>();

    private GemLoadoutService() {}

    /* ------------------------------------------------------------------ */
    /* wiring                                                             */
    /* ------------------------------------------------------------------ */
    public static void init(EventNode<Event> node) {
        node.addListener(PlayerSpawnEvent.class, e -> {
            recompute(e.getPlayer());
            showSpellBar(e.getPlayer());
        });

        node.addListener(PlayerChangeHeldSlotEvent.class, e -> {
            Player player = e.getPlayer();
            PlayerData data = data(player);
            if (data == null) return;
            List<GemDefinition> actives = activeGems(data);
            int n = actives.size();
            if (n == 0) return;
            int spellZoneStart = 9 - n;       // the n rightmost hotbar slots are spells
            int newSlot = e.getNewSlot();
            if (newSlot < spellZoneStart) return;   // left part: normal item/weapon switch
            e.setCancelled(true);             // keep the player on their current weapon slot
            fireGem(player, actives.get(newSlot - spellZoneStart), SkillTrigger.RIGHT_CLICK_AIR);
            showSpellBar(player);
        });

        node.addListener(EntityDamageEvent.class, e -> {
            if (e.getEntity() instanceof Player p) fireTriggered(p, SkillTrigger.ENTITY_DAMAGED);
        });

        node.addListener(EntityAttackEvent.class, e -> {
            if (e.getEntity() instanceof Player p) fireTriggered(p, SkillTrigger.LEFT_CLICK_ENTITY);
        });
    }

    /* ------------------------------------------------------------------ */
    /* slot helpers                                                       */
    /* ------------------------------------------------------------------ */

    /** The fixed type a slot accepts, or {@code null} for a free (any-type) slot. */
    public static GemType slotType(int slot) {
        if (slot == 0 || slot == 1) return GemType.ACTIF;
        if (slot == 2 || slot == 3) return GemType.PASSIF;
        return null;
    }

    public static boolean accepts(int slot, GemType gemType) {
        GemType st = slotType(slot);
        return st == null || st == gemType;
    }

    /* ------------------------------------------------------------------ */
    /* equip / unequip                                                    */
    /* ------------------------------------------------------------------ */

    /** Equips one gem of the given id from the player's inventory into the first compatible slot. */
    public static boolean equip(Player player, String gemId) {
        PlayerData data = data(player);
        if (data == null) return false;
        GemDefinition def = GemRegistry.byId(gemId);
        if (def == null) return false;
        if (isCombatLocked(player)) {
            notice(player, "Impossible de changer de joyau en combat (8s).");
            return false;
        }
        int slot = findFreeSlot(data, def.type());
        if (slot < 0) {
            notice(player, "Aucun slot libre pour ce type de joyau.");
            return false;
        }
        if (!removeOneGem(player, gemId)) return false;
        data.equippedGems.put(slot, gemId);
        recompute(player);
        showSpellBar(player);
        return true;
    }

    /** Removes the gem in a loadout slot and returns it to the player's inventory. */
    public static boolean unequip(Player player, int slot) {
        PlayerData data = data(player);
        if (data == null) return false;
        if (isCombatLocked(player)) {
            notice(player, "Impossible de changer de joyau en combat (8s).");
            return false;
        }
        String gemId = data.equippedGems.get(slot);
        if (gemId == null) return false;
        GameItem gi = ItemRegistry.byId(gemId);
        if (gi != null && !player.getInventory().addItemStack(gi.toItemStack())) {
            notice(player, "Inventaire plein — impossible de retirer le joyau.");
            return false;
        }
        data.equippedGems.remove(slot);
        recompute(player);
        showSpellBar(player);
        return true;
    }

    public static String equippedGemId(Player player, int slot) {
        PlayerData data = data(player);
        return data == null ? null : data.equippedGems.get(slot);
    }

    /** 1-based hotbar key that casts the active in {@code loadoutSlot}, or -1 if it isn't an active. */
    public static int hotbarKeyFor(Player player, int loadoutSlot) {
        PlayerData data = data(player);
        if (data == null) return -1;
        List<GemDefinition> actives = activeGems(data);
        int n = actives.size();
        int index = 0;
        for (int s = 0; s < SLOT_COUNT && index < n; s++) {
            String gemId = data.equippedGems.get(s);
            if (gemId == null) continue;
            GemDefinition def = GemRegistry.byId(gemId);
            if (def == null || !def.isActive()) continue;
            if (s == loadoutSlot) return 10 - n + index;
            index++;
        }
        return -1;
    }

    private static int findFreeSlot(PlayerData data, GemType type) {
        for (int s = 0; s < SLOT_COUNT; s++) {
            if (s >= data.unlockedGemSlots) break;
            if (!data.equippedGems.containsKey(s) && slotType(s) == type) return s;
        }
        for (int s = 0; s < SLOT_COUNT; s++) {
            if (s >= data.unlockedGemSlots) break;
            if (!data.equippedGems.containsKey(s) && slotType(s) == null) return s;
        }
        return -1;
    }

    private static boolean removeOneGem(Player player, String gemId) {
        PlayerInventory inv = player.getInventory();
        for (int i = 0; i < inv.getSize(); i++) {
            ItemStack stack = inv.getItemStack(i);
            if (stack.isAir()) continue;
            if (gemId.equals(ItemUtils.getId(stack))) {
                int amount = stack.amount();
                inv.setItemStack(i, amount <= 1 ? ItemStack.AIR : stack.withAmount(amount - 1));
                return true;
            }
        }
        return false;
    }

    /* ------------------------------------------------------------------ */
    /* passive stats                                                      */
    /* ------------------------------------------------------------------ */

    /** Recomputes all passive contributions of the player's equipped gems. */
    public static void recompute(Player player) {
        PlayerData data = data(player);
        if (data == null) return;

        EnumMap<StatType, Double> totals = computeStatTotals(data);

        for (StatType st : ATTR_STATS) {
            Attribute attr = StatUtils.attributeFor(st);
            AttributeInstance inst = attr == null ? null : player.getAttribute(attr);
            if (inst == null) continue;
            Key key = modifierKey(st);
            inst.removeModifier(key);
            double value = totals.getOrDefault(st, 0.0);
            if (value != 0) {
                inst.addModifier(new AttributeModifier(key, value, AttributeOperation.ADD_VALUE));
            }
        }

        EnumMap<StatType, Double> extra = new EnumMap<>(StatType.class);
        totals.forEach((st, value) -> {
            if (value != 0 && StatUtils.attributeFor(st) == null) extra.put(st, value);
        });
        if (extra.isEmpty()) {
            player.removeTag(GemTags.GEM_STATS);
        } else {
            player.setTag(GemTags.GEM_STATS, extra);
        }

        AttributeInstance maxHp = player.getAttribute(Attribute.MAX_HEALTH);
        if (maxHp != null && player.getHealth() > maxHp.getValue()) {
            player.setHealth((float) maxHp.getValue());
        }
    }

    private static EnumMap<StatType, Double> computeStatTotals(PlayerData data) {
        EnumMap<StatType, Double> totals = new EnumMap<>(StatType.class);
        Map<String, Integer> familyIndex = new java.util.HashMap<>();
        for (int slot = 0; slot < SLOT_COUNT; slot++) {
            String gemId = data.equippedGems.get(slot);
            if (gemId == null) continue;
            GemDefinition def = GemRegistry.byId(gemId);
            GameItem gi = ItemRegistry.byId(gemId);
            if (def == null || gi == null || gi.stats == null || gi.stats.isEmpty()) continue;
            double factor = 1.0;
            if (def.family() != null) {
                int index = familyIndex.merge(def.family(), 1, Integer::sum) - 1;
                factor = diminishingFactor(index);
            }
            final double f = factor;
            gi.stats.forEach((st, val) -> totals.merge(st, val * f, Double::sum));
        }
        return totals;
    }

    /** Diminishing returns within a family: 100% / 60% / 30% / 15%+. */
    private static double diminishingFactor(int indexInFamily) {
        return switch (indexInFamily) {
            case 0 -> 1.0;
            case 1 -> 0.6;
            case 2 -> 0.3;
            default -> 0.15;
        };
    }

    private static Key modifierKey(StatType st) {
        return Key.key("holyngots", "gem_" + st.name().toLowerCase(Locale.ROOT));
    }

    /* ------------------------------------------------------------------ */
    /* active / triggered dispatch                                        */
    /* ------------------------------------------------------------------ */

    /** The player's equipped active gems, in loadout-slot order (max 6). Index 0 = leftmost spell key. */
    private static List<GemDefinition> activeGems(PlayerData data) {
        List<GemDefinition> list = new ArrayList<>();
        for (int slot = 0; slot < SLOT_COUNT && list.size() < 6; slot++) {
            String gemId = data.equippedGems.get(slot);
            if (gemId == null) continue;
            GemDefinition def = GemRegistry.byId(gemId);
            if (def != null && def.isActive()) list.add(def);
        }
        return list;
    }

    /** Action-bar reminder of which hotbar key casts which active (greyed when on cooldown). */
    private static void showSpellBar(Player player) {
        PlayerData data = data(player);
        if (data == null) return;
        List<GemDefinition> actives = activeGems(data);
        if (actives.isEmpty()) return;
        int n = actives.size();
        long now = System.currentTimeMillis();
        Component bar = Component.text("Sorts ", NamedTextColor.GRAY);
        for (int i = 0; i < n; i++) {
            GemDefinition def = actives.get(i);
            int key = 10 - n + i;   // the n rightmost keys
            boolean ready = now >= COOLDOWNS.getOrDefault(player.getUuid() + ":" + def.id(), 0L);
            NamedTextColor color = ready ? NamedTextColor.AQUA : NamedTextColor.DARK_GRAY;
            bar = bar.append(Component.text("[" + key + "]" + niceName(def.id()) + " ", color));
        }
        player.sendActionBar(bar);
    }

    private static void fireTriggered(Player player, SkillTrigger trigger) {
        PlayerData data = data(player);
        if (data == null) return;
        for (int slot = 0; slot < SLOT_COUNT; slot++) {
            String gemId = data.equippedGems.get(slot);
            if (gemId == null) continue;
            GemDefinition def = GemRegistry.byId(gemId);
            if (def != null && def.isTriggeredPassive() && def.trigger() == trigger) {
                fireGem(player, def, trigger);
            }
        }
    }

    private static void fireGem(Player player, GemDefinition def, SkillTrigger trigger) {
        if (def.powerId() == null) return;
        Power power = PowerRegistry.resolve(def.powerId());
        if (power == null) return;

        String key = player.getUuid() + ":" + def.id();
        long now = System.currentTimeMillis();
        long until = COOLDOWNS.getOrDefault(key, 0L);
        if (now < until) {
            if (def.isActive()) {
                double seconds = (until - now) / 1000.0;
                notice(player, "[" + niceName(def.id()) + "] Recharge "
                        + String.format(Locale.US, "%.1f", seconds) + "s");
            }
            return;
        }

        double souffle = def.effectiveSouffleCost();
        if (souffle > 0 && !SouffleService.trySpend(player, souffle)) {
            notice(player, "[" + niceName(def.id()) + "] Trop essoufflé");
            return;
        }

        GameItem gi = ItemRegistry.byId(def.id());
        ItemStack stack = gi != null ? gi.toItemStack() : ItemStack.AIR;
        PowerContext context = new PowerContext(player, stack, trigger, new SkillTriggerData.SimpleData(), 1);
        power.execute(context, def.parameters());

        long cooldown = def.cooldown().toMillis();
        if (cooldown > 0) COOLDOWNS.put(key, now + cooldown);
    }

    /* ------------------------------------------------------------------ */
    /* misc                                                               */
    /* ------------------------------------------------------------------ */

    /** Remaining cooldown for a gem (active CD or triggered ICD), in ms; 0 if ready. */
    public static long cooldownRemainingMs(Player player, String gemId) {
        Long until = COOLDOWNS.get(player.getUuid() + ":" + gemId);
        if (until == null) return 0L;
        return Math.max(0L, until - System.currentTimeMillis());
    }

    public static boolean isCombatLocked(Player player) {
        long last = DamageTracker.getLastDamageTimestamp(player);
        return last > 0 && System.currentTimeMillis() - last < COMBAT_LOCK_MS;
    }

    private static PlayerData data(Player player) {
        return GameContext.get().playerDataService().get(player);
    }

    private static void notice(Player player, String message) {
        player.sendActionBar(Component.text(message, NamedTextColor.GRAY));
    }

    private static String niceName(String id) {
        int colon = id.indexOf(':');
        String tail = colon >= 0 ? id.substring(colon + 1) : id;
        tail = tail.replace('_', ' ');
        return tail.isEmpty() ? "Joyau" : Character.toUpperCase(tail.charAt(0)) + tail.substring(1);
    }
}
