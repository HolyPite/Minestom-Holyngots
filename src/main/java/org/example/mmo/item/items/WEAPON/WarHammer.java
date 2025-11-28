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

public final class WarHammer {

    public static final GameItem ITEM;

    static {
        ITEM = new GameItem.Builder("war_hammer",
                Component.text("Marteau de Guerre", NamedTextColor.RED))
                .rarity(Rarity.RARE)
                .category(Category.WEAPON)
                .material(Material.IRON_SHOVEL) // Looks blunt
                .stat(StatType.ATTACK, 50)
                .stat(StatType.KNOCKBACK, 40) // Huge knockback
                .stat(StatType.STABILITY_BREAK, 40)
                .attackShape(3.0, 360) // Spin attack!
                .baseAttackSpeed(Duration.ofMillis(2500))
                .attackSounds("entity.iron_golem.attack", 0.8f, "entity.zombie.break_wooden_door", 0.7f)
                .stackSize(1)
                .story("Ecrasez vos ennemis.")
                .build();
        ItemRegistry.register(ITEM);
    }

    private WarHammer() {
    }
}
