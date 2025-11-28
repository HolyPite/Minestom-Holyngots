package org.example.mmo.item.items.WEAPON;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.minestom.server.item.Material;
import org.example.mmo.combat.mechanic.damage.DamageElement;
import org.example.mmo.combat.mechanic.damage.DamageType;
import org.example.mmo.item.GameItem;
import org.example.mmo.item.ItemRegistry;
import org.example.mmo.item.datas.Category;
import org.example.mmo.item.datas.Rarity;
import org.example.mmo.item.datas.StatType;

import java.time.Duration;

public final class VoidBlade {

    public static final GameItem ITEM;

    static {
        ITEM = new GameItem.Builder("void_blade",
                Component.text("Lame du Néant", NamedTextColor.DARK_PURPLE))
                .rarity(Rarity.LEGENDARY)
                .category(Category.WEAPON)
                .material(Material.NETHERITE_SWORD)
                .stat(StatType.ATTACK, 60) // Used as base for True Damage
                .damageType(DamageType.TRUE_DAMAGE)
                .element(DamageElement.DARKNESS)
                .baseAttackSpeed(Duration.ofMillis(800))
                .stackSize(1)
                .story("Ignore toutes les defenses.")
                .build();
        ItemRegistry.register(ITEM);
    }

    private VoidBlade() {
    }
}
