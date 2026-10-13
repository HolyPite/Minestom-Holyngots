package org.example.mmo.item.power.powers;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.minestom.server.entity.Player;
import org.example.mmo.combat.mechanic.RiposteBuff;
import org.example.mmo.item.power.PowerId;
import org.example.mmo.item.skill.Power;
import org.example.mmo.item.skill.PowerContext;
import org.example.mmo.item.skill.PowerParameters;

/** Arms a {@link RiposteBuff}: the next swing deals bonus damage and Stability damage. */
@PowerId(GemRipostePower.ID)
public final class GemRipostePower implements Power {

    public static final String ID = "gem:riposte";

    @Override
    public void execute(PowerContext context, PowerParameters parameters) {
        if (!(context.entity() instanceof Player player)) return;
        double damageMultiplier = parameters.get("damage_multiplier", 1.5);
        double stability = parameters.get("stability_damage", 60.0);
        long windowMs = (long) parameters.get("window_ms", 1500.0);
        RiposteBuff.arm(player, new RiposteBuff.Bonus(damageMultiplier, stability), windowMs);
        player.sendActionBar(Component.text("Contre-Taille prête !", NamedTextColor.LIGHT_PURPLE));
    }
}
