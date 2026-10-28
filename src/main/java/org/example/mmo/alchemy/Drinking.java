package org.example.mmo.alchemy;

import net.kyori.adventure.key.Key;
import net.kyori.adventure.sound.Sound;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.minestom.server.MinecraftServer;
import net.minestom.server.entity.GameMode;
import net.minestom.server.entity.Player;
import net.minestom.server.entity.PlayerHand;
import net.minestom.server.event.EventNode;
import net.minestom.server.event.item.PlayerFinishItemUseEvent;
import net.minestom.server.event.player.PlayerUseItemEvent;
import net.minestom.server.event.trait.PlayerEvent;
import net.minestom.server.item.ItemStack;
import net.minestom.server.network.packet.server.play.SetCooldownPacket;
import net.minestom.server.particle.Particle;
import net.minestom.server.timer.TaskSchedule;
import org.example.mmo.combat.util.HealthUtils;
import org.example.mmo.item.GameItem;
import org.example.mmo.item.ItemUtils;
import org.example.mmo.player.death.PlayerDeathService;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Drinking from a vial (design {@code equipement.md} §6): a filled vial whose liquid has a {@code drink} is a
 * consumable; holding right-click for {@code drinkSeconds} drinks one dose. Part of the heal lands at once, the rest
 * in 4 ticks over {@code healSeconds}; one shared cooldown between gulps. The vial keeps its other doses and turns
 * back into an empty vial after the last one.
 */
public final class Drinking {

    /** The client-side cooldown group of every drinkable vial (shown on the item). */
    public static final String COOLDOWN_GROUP = "holyngots:drink";
    private static final int HEAL_STEPS = 4;
    private static final Map<UUID, Long> READY_AT = new ConcurrentHashMap<>();

    private Drinking() {}

    public static void init(EventNode<PlayerEvent> playerNode) {
        playerNode.addListener(PlayerUseItemEvent.class, e -> {
            if (e.isCancelled()) return;   // a basin took the click
            AlchemyTuning.Drink drink = drink(e.getItemStack());
            if (drink == null) return;
            String refusal = refusal(e.getPlayer());
            if (refusal != null) {
                e.setCancelled(true);
                e.getPlayer().sendActionBar(Component.text(refusal, NamedTextColor.GRAY));
            }
        });
        playerNode.addListener(PlayerFinishItemUseEvent.class, e -> {
            Player player = e.getPlayer();
            PlayerHand hand = e.getHand();
            ItemStack stack = player.getItemInHand(hand);
            AlchemyTuning.Drink drink = drink(stack);
            if (drink == null || refusal(player) != null) {
                player.getInventory().update();
                return;
            }
            GameItem item = ItemUtils.resolve(stack);
            String liquid = Vials.liquid(stack);
            int left = Vials.doses(stack) - 1;
            player.setItemInHand(hand, Vials.render(item, left > 0 ? liquid : null, Math.max(0, left), 1));
            gulp(player, drink);
        });
        playerNode.addListener(net.minestom.server.event.player.PlayerDisconnectEvent.class,
                e -> READY_AT.remove(e.getPlayer().getUuid()));
    }

    /** What a gulp of this stack does, null when it is not a drinkable filled vial. */
    private static AlchemyTuning.Drink drink(ItemStack stack) {
        if (stack == null || stack.isAir() || !Vials.isVial(stack)) return null;
        AlchemyTuning.Liquid l = AlchemyTuning.get().liquid(Vials.liquid(stack));
        return l == null ? null : l.drink;
    }

    /** Why the player may not drink now, null when they may. */
    private static String refusal(Player player) {
        if (PlayerDeathService.isDying(player) || player.getGameMode() == GameMode.SPECTATOR) return "Tu ne peux pas boire maintenant";
        long wait = READY_AT.getOrDefault(player.getUuid(), 0L) - System.currentTimeMillis();
        if (wait > 0) return "Pas si vite : encore " + (wait + 999) / 1000 + " s avant la prochaine gorgée";
        if (player.getHealth() >= HealthUtils.resolveMaxHealth(player)) return "Tu n'as pas besoin de soin";
        return null;
    }

    private static void gulp(Player player, AlchemyTuning.Drink drink) {
        double cooldown = Math.max(0, AlchemyTuning.get().drinking.cooldownSeconds);
        READY_AT.put(player.getUuid(), System.currentTimeMillis() + (long) (cooldown * 1000));
        player.sendPacket(new SetCooldownPacket(COOLDOWN_GROUP, (int) Math.round(cooldown * 20)));

        double total = Math.max(0, drink.healPerDose);
        double now = total * Math.max(0, Math.min(100, drink.instantPercent)) / 100;
        HealthUtils.heal(player, now);
        player.sendActionBar(Component.text("+" + Math.round(total) + " PV", NamedTextColor.GREEN));
        player.playSound(Sound.sound(Key.key("entity.player.burp"), Sound.Source.PLAYER, 0.5f, 1.3f));
        hearts(player);

        double rest = (total - now) / HEAL_STEPS;
        if (rest <= 0) return;
        long stepTicks = Math.max(1, Math.round(Math.max(0, drink.healSeconds) * 20 / HEAL_STEPS));
        for (int i = 1; i <= HEAL_STEPS; i++) {
            MinecraftServer.getSchedulerManager().buildTask(() -> {
                if (!player.isOnline() || PlayerDeathService.isDying(player)) return;
                HealthUtils.heal(player, rest);
                hearts(player);
            }).delay(TaskSchedule.tick((int) (stepTicks * i))).schedule();
        }
    }

    private static void hearts(Player player) {
        net.minestom.server.network.packet.server.play.ParticlePacket packet = new net.minestom.server.network.packet.server.play.ParticlePacket(
                Particle.HEART, player.getPosition().add(0, 1.6, 0), new net.minestom.server.coordinate.Vec(0.3, 0.2, 0.3), 0, 2);
        player.sendPacketToViewersAndSelf(packet);
    }
}
