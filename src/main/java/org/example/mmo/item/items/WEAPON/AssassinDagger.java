package org.example.mmo.item.items.WEAPON;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.minestom.server.item.Material;
import org.example.mmo.item.GameItem;
import org.example.mmo.item.ItemRegistry;
import org.example.mmo.item.datas.Category;
import org.example.mmo.item.datas.Rarity;
import org.example.mmo.item.datas.StatType;

import java.time.Duration;

public final class AssassinDagger {

    public static final GameItem ITEM;

    static {
        ITEM = new GameItem.Builder("assassin_dagger",
                Component.text("Dague d'Assassin", NamedTextColor.DARK_PURPLE))
                .rarity(Rarity.EPIC)
                .category(Category.WEAPON)
                .material(Material.IRON_SWORD)
                .stat(StatType.ATTACK, 15)
                .stat(StatType.CRIT_CHANCE, 25)
                .stat(StatType.CRIT_VALUE, 150) // +150% dmg on crit
                .stat(StatType.STABILITY_BREAK, 5)
                .attackShape(2.0, 100)
                .baseAttackSpeed(Duration.ofMillis(500))
                .attackSounds("entity.player.attack.sweep", 1.5f, "entity.player.attack.weak", 1.2f)
                .stackSize(1)
                .story("Rapide et mortelle.")
                .build();
        ItemRegistry.register(ITEM);
    }

    private AssassinDagger() {
    }
}
