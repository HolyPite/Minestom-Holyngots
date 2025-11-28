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

public final class FireBrand {

    public static final GameItem ITEM;

    static {
        ITEM = new GameItem.Builder("fire_brand",
                Component.text("Lame de Feu", NamedTextColor.RED))
                .rarity(Rarity.EPIC)
                .category(Category.WEAPON)
                .material(Material.GOLDEN_SWORD)
                .stat(StatType.ATTACK, 40)
                .damageType(DamageType.PHYSICAL)
                .element(DamageElement.FIRE)
                .baseAttackSpeed(Duration.ofMillis(1000))
                .attackSounds("item.firecharge.use", 1.0f, "block.fire.extinguish", 0.8f)
                .stackSize(1)
                .story("Brulez les tous !")
                .build();
        ItemRegistry.register(ITEM);
    }

    private FireBrand() {
    }
}
