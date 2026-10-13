package org.example.mmo.item.power.powers;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.minestom.server.entity.Player;
import org.example.bootstrap.GameContext;
import org.example.data.data_class.PlayerData;
import org.example.mmo.economy.Currency;
import org.example.mmo.economy.shop.ShopService;
import org.example.mmo.item.ItemUtils;
import org.example.mmo.item.power.PowerId;
import org.example.mmo.item.skill.Power;
import org.example.mmo.item.skill.PowerContext;
import org.example.mmo.item.skill.PowerParameters;
import org.example.mmo.item.skill.SkillTrigger;
import org.example.mmo.item.skill.SkillTriggerData;

@PowerId(DepositCurrencyPower.ID)
public final class DepositCurrencyPower implements Power {

    public static final String ID = "currency:deposit";

    @Override
    public void execute(PowerContext context, PowerParameters parameters) {
        if (!(context.entity() instanceof Player player)) return;
        PlayerData data = GameContext.get().playerDataService().get(player);
        if (data == null) return;

        if (context.trigger() == SkillTrigger.PICKUP
                && context.triggerData() instanceof SkillTriggerData.PickupData pickup) {
            var event = pickup.event();
            event.setCancelled(true);

            String itemId = ItemUtils.getId(event.getItemEntity().getItemStack());
            long value = Currency.itemValue(itemId);
            if (value <= 0) return;

            long total = value * event.getItemEntity().getItemStack().amount();
            data.currency += total;
            event.getItemEntity().remove();

            player.sendActionBar(Component.text("+", NamedTextColor.GOLD)
                    .decoration(TextDecoration.ITALIC, false)
                    .append(Currency.formatComponent(total)));

        } else if (context.trigger() == SkillTrigger.RIGHT_CLICK_AIR) {
            ShopService.depositCurrencyFromInventory(player, data);
        }
    }
}
