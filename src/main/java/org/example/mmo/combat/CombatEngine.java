package org.example.mmo.combat;

import net.minestom.server.entity.LivingEntity;
import org.example.mmo.combat.mechanic.AttackSpeedManager;
import org.example.mmo.combat.util.StatUtils;
import org.example.mmo.item.datas.StatType;

import java.util.concurrent.ThreadLocalRandom;

/**
 * A pure calculation engine for combat.
 * Its only responsibility is to calculate the final damage amount based on stats.
 */
public final class CombatEngine {

    public static CombatResult calculateDamage(LivingEntity attacker, LivingEntity victim) {
        return calculateDamage(attacker, victim, true);
    }

    public static CombatResult calculateDamage(LivingEntity attacker, LivingEntity victim, boolean consumeCharge) {
        double charge = 1.0;
        if (consumeCharge) {
            charge = AttackSpeedManager.getCharge(attacker);
            AttackSpeedManager.markAttack(attacker);
        }
        return calculateDamageWithCharge(attacker, victim, charge);
    }

    public static CombatResult calculateDamageWithCharge(LivingEntity attacker, LivingEntity victim, double charge) {
        /* ---------- Stats ---------- */
        double atk        = StatUtils.getTotal(attacker, StatType.ATTACK);
        double armor      = StatUtils.getTotal(victim  , StatType.ARMOR);
        double pen        = StatUtils.getTotal(attacker, StatType.ARMOR_PEN)   / 100.0;
        double critChance = StatUtils.getTotal(attacker, StatType.CRIT_CHANCE) / 100.0;
        double critValue  = 1 + StatUtils.getTotal(attacker, StatType.CRIT_VALUE) / 100.0;
        double dodge      = StatUtils.getTotal(victim  , StatType.DODGE)       / 100.0;
        double kbBonus    = StatUtils.getTotal(attacker, StatType.KNOCKBACK)   / 100.0;
        double kbRes      = StatUtils.getTotal(victim  , StatType.KNOCKBACK_RES)/ 100.0;

        /* ---------- Attack Charge ---------- */
        double cdFactor = computeCDFactor(charge);

        ThreadLocalRandom rnd = ThreadLocalRandom.current();

        /* ---------- 1. Dodge ---------- */
        if (rnd.nextDouble() < dodge) {
            return CombatResult.dodged();
        }

        /* ---------- 2. Base Damage ---------- */
        double effArmor = Math.max(0, armor * Math.max(0, 1 - pen));
        double dmg      = Math.max(0, atk - effArmor / 2.0) * cdFactor;

        /* ---------- 3. Critical Hit ---------- */
        double critRollThreshold = critChance * cdFactor;
        boolean isCrit = rnd.nextDouble() < critRollThreshold;

        if (isCrit) {
            dmg *= critValue;
        }

        /* ---------- 4. Knockback ---------- */
        double kbFactor = (1 + kbBonus) * (1 - kbRes) * cdFactor;
        // We clamp kbFactor to 0 if negative, though logic implies it shouldn't be
        kbFactor = Math.max(0, kbFactor);

        return new CombatResult(dmg, true, isCrit, kbFactor);
    }

    public static CombatResult calculateProjectileDamage(LivingEntity attacker, LivingEntity victim, double baseProjectileDamage, boolean isCritical) {
        /* ---------- Stats ---------- */
        // For projectiles, we add the projectile's base damage to the attacker's flat attack stat.
        double atk        = StatUtils.getTotal(attacker, StatType.ATTACK) + baseProjectileDamage;
        double armor      = StatUtils.getTotal(victim  , StatType.ARMOR);
        double pen        = StatUtils.getTotal(attacker, StatType.ARMOR_PEN)   / 100.0;
        double critChance = StatUtils.getTotal(attacker, StatType.CRIT_CHANCE) / 100.0;
        double critValue  = 1 + StatUtils.getTotal(attacker, StatType.CRIT_VALUE) / 100.0;
        double dodge      = StatUtils.getTotal(victim  , StatType.DODGE)       / 100.0;
        double kbBonus    = StatUtils.getTotal(attacker, StatType.KNOCKBACK)   / 100.0;
        double kbRes      = StatUtils.getTotal(victim  , StatType.KNOCKBACK_RES)/ 100.0;

        ThreadLocalRandom rnd = ThreadLocalRandom.current();

        /* ---------- 1. Dodge ---------- */
        if (rnd.nextDouble() < dodge) {
            return CombatResult.dodged();
        }

        /* ---------- 2. Base Damage ---------- */
        double effArmor = Math.max(0, armor * Math.max(0, 1 - pen));
        double dmg      = Math.max(0, atk - effArmor / 2.0);

        /* ---------- 3. Critical Hit ---------- */
        // Projectiles might be guaranteed crits (fully charged bows) OR random crits based on stats.
        boolean isCrit = isCritical || rnd.nextDouble() < critChance;

        if (isCrit) {
            dmg *= critValue;
        }

        /* ---------- 4. Knockback ---------- */
        // Projectiles usually have their own knockback, but we can add bonus knockback here.
        double kbFactor = (1 + kbBonus) * (1 - kbRes);
        kbFactor = Math.max(0, kbFactor);

        return new CombatResult(dmg, true, isCrit, kbFactor);
    }

    private static double computeCDFactor(double charge) {
        if (charge < 0.20)        return 0;
        if (charge < 0.99)        return 0.70 * charge * charge;
        if (charge <= 1.01)       return 1.05;
        return 1.0;
    }

    private CombatEngine() {}
}
