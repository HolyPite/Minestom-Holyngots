package org.example.mmo.player.death;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.title.Title;
import net.minestom.server.entity.Entity;
import net.minestom.server.entity.LivingEntity;
import net.minestom.server.entity.damage.Damage;
import net.minestom.server.event.EventNode;
import net.minestom.server.event.player.PlayerDeathEvent;
import net.minestom.server.event.trait.PlayerEvent;
import org.example.mmo.combat.util.HealthUtils;
import org.example.utils.TextStyles;

import java.time.Duration;

/**
 * Replaces vanilla's chat-broadcast death message with a per-player title + subtitle.
 * The death-screen text is also styled, and the public chat line is suppressed.
 */
public final class PlayerDeathService {

    private static final Component MAIN_TITLE =
            TextStyles.gradientBold("Vous êtes mort", NamedTextColor.RED, NamedTextColor.DARK_RED);

    private static final Title.Times TIMES = Title.Times.times(
            Duration.ofMillis(250),
            Duration.ofSeconds(3),
            Duration.ofMillis(500));

    private PlayerDeathService() {
    }

    public static void init(EventNode<PlayerEvent> playerNode) {
        playerNode.addListener(PlayerDeathEvent.class, event -> {
            event.setChatMessage(null);

            Component killerName = resolveKillerName(event.getPlayer().getLastDamageSource());
            Component subtitle = killerName == null
                    ? Component.text("...", NamedTextColor.GRAY).decoration(TextDecoration.ITALIC, true)
                    : Component.text()
                            .append(Component.text("Tué par ", NamedTextColor.GRAY))
                            .append(killerName)
                            .build();

            event.setDeathText(subtitle);
            event.getPlayer().showTitle(Title.title(MAIN_TITLE, subtitle, TIMES));
        });
    }

    private static Component resolveKillerName(Damage source) {
        if (source == null) return null;
        Entity attacker = source.getAttacker();
        if (!(attacker instanceof LivingEntity living)) return null;
        return HealthUtils.baseDisplayName(living);
    }
}
