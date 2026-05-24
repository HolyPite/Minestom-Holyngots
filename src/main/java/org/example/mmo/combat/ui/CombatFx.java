package org.example.mmo.combat.ui;

import net.kyori.adventure.key.Key;
import net.kyori.adventure.sound.Sound;
import net.minestom.server.coordinate.Pos;
import net.minestom.server.instance.Instance;
import org.example.mmo.combat.mechanic.damage.DamageElement;
import org.example.mmo.combat.mechanic.damage.DamageType;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.concurrent.ThreadLocalRandom;

/**
 * Audio-only "punch" feedback on combat impact. Layered on top of weapon-driven
 * swing/hit sounds (which live on {@code GameItem.attackSounds}): this helper adds
 * an element/type-flavoured impact note, plus a dedicated crit accent.
 *
 * <p>Designed to be called at the moment of impact — after the hit has been
 * resolved as a real hit (not dodged), regardless of whether it was a melee
 * cleave, an EntityAttackEvent (mob) or a projectile collision.</p>
 */
public final class CombatFx {

    private CombatFx() {}

    public static void playImpact(@NotNull Instance instance,
                                  @NotNull Pos pos,
                                  @NotNull DamageType type,
                                  @NotNull DamageElement element,
                                  boolean isCrit) {
        Sound elemental = elementalLayer(type, element);
        if (elemental != null) {
            instance.playSound(elemental, pos.x(), pos.y(), pos.z());
        }
        if (isCrit) {
            instance.playSound(critLayer(), pos.x(), pos.y(), pos.z());
        }
    }

    private static @Nullable Sound elementalLayer(DamageType type, DamageElement element) {
        if (element != DamageElement.NEUTRAL) {
            return switch (element) {
                case FIRE     -> sound("block.fire.extinguish", 0.8f, 1.4f);
                case WATER    -> sound("entity.generic.splash", 0.7f, 1.2f);
                case EARTH    -> sound("block.stone.hit", 0.9f, 0.9f);
                case AIR      -> sound("entity.breeze.shoot", 0.6f, 1.1f);
                case LIGHT    -> sound("block.amethyst_block.chime", 0.9f, 1.5f);
                case DARKNESS -> sound("block.sculk.charge", 0.7f, 1.0f);
                default       -> null;
            };
        }
        return switch (type) {
            case MAGICAL                 -> sound("entity.evoker.cast_spell", 0.7f, 1.2f);
            case TRUE_DAMAGE, PHYSICAL   -> null;
        };
    }

    private static Sound critLayer() {
        float pitch = 1.15f + ThreadLocalRandom.current().nextFloat() * 0.1f;
        return sound("entity.player.attack.crit", 1.0f, pitch);
    }

    private static Sound sound(String id, float volume, float pitch) {
        return Sound.sound(Key.key(id), Sound.Source.PLAYER, volume, pitch);
    }
}
