package org.example.mmo.item.items.WEAPON;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.minestom.server.entity.EntityType;
import net.minestom.server.item.Material;
import org.example.mmo.combat.mechanic.damage.DamageElement;
import org.example.mmo.combat.mechanic.damage.DamageType;
import org.example.mmo.item.GameItem;
import org.example.mmo.item.ItemRegistry;
import org.example.mmo.item.datas.AmmoType;
import org.example.mmo.item.datas.Category;
import org.example.mmo.item.datas.Rarity;
import org.example.mmo.item.datas.StatType;

public final class IceWand {

    public static final GameItem ITEM;

    static {
        ITEM = new GameItem.Builder("ice_wand",
                Component.text("Baguette de Givre", NamedTextColor.AQUA))
                .rarity(Rarity.RARE)
                .category(Category.WEAPON)
                .material(Material.STICK)
                .stat(StatType.MAGIC_ATTACK, 25)
                .damageType(DamageType.MAGICAL)
                .element(DamageElement.WATER)
                .projectile(opt -> opt
                        .projectileType(EntityType.SNOWBALL)
                        .speed(1.5)
                        .baseDamage(10)
                        .cooldownTicks(10)
                        .ammoRequirement(AmmoType.MAGIC, 1)
                )
                .stackSize(1)
                .story("Glacez le sang de vos ennemis.")
                .build();
        ItemRegistry.register(ITEM);
    }

    private IceWand() {
    }
}
