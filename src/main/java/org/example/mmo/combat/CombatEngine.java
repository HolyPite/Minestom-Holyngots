package org.example.mmo.combat;

import net.minestom.server.entity.LivingEntity;
import org.example.mmo.mob.boss.BossService;
import org.example.mmo.combat.mechanic.AttackSpeedManager;
import org.example.mmo.combat.mechanic.damage.DamageElement;
import org.example.mmo.combat.mechanic.damage.DamageType;
import org.example.mmo.combat.mechanic.DodgeService;
import org.example.mmo.combat.mechanic.StabilityManager;
import org.example.mmo.combat.ui.HitQuality;
import org.example.mmo.mob.bestiary.SacVorbaceService;
import org.example.mmo.combat.util.StatUtils;
import org.example.mmo.item.datas.StatType;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;

/**
 * A pure calculation engine for combat.
 * Its only responsibility is to calculate the final damage amount based on stats.
 */
public final class CombatEngine {

    public static CombatResult calculateDamage(LivingEntity attacker, LivingEntity victim, DamageType type, DamageElement element) {
        return calculateDamage(attacker, victim, type, element, true);
    }

    public static CombatResult calculateDamage(LivingEntity attacker, LivingEntity victim, DamageType type, DamageElement element, boolean consumeCharge) {
        double charge = 1.0;
        if (consumeCharge) {
            charge = AttackSpeedManager.getCharge(attacker);
            AttackSpeedManager.markAttack(attacker);
        }
        return calculateDamageWithCharge(attacker, victim, type, element, charge);
    }

    public static CombatResult calculateDamageWithCharge(LivingEntity attacker, LivingEntity victim, DamageType type, DamageElement element, double charge) {
        List<String> logs = new ArrayList<>();
        logs.add("--- COMBAT LOG ---");
        logs.add("Attacker: " + attacker.getUuid().toString().substring(0,8));
        logs.add("Victim: " + victim.getUuid().toString().substring(0,8));
        logs.add("Type: " + type + " | Element: " + element);
        logs.add("Charge: " + String.format("%.2f", charge));

        /* ---------- Stats ---------- */
        double baseAtk = 0;
        double defense = 0;
        
        // 1. Resolve Base Attack & Defense based on Damage Type
        if (type == DamageType.PHYSICAL) {
            baseAtk = StatUtils.getTotal(attacker, StatType.ATTACK);
            defense = StatUtils.getTotal(victim, StatType.ARMOR); // ARMOR is Physical Defense
        } else if (type == DamageType.MAGICAL) {
            baseAtk = StatUtils.getTotal(attacker, StatType.MAGIC_ATTACK);
            defense = StatUtils.getTotal(victim, StatType.DEF_MAGICAL); // Needs to be mapped/added
        } else if (type == DamageType.TRUE_DAMAGE) {
            baseAtk = StatUtils.getTotal(attacker, StatType.ATTACK); // True damage scales with Atk usually? Or fixed. Let's say Atk.
            defense = 0;
        }
        logs.add("[STATS] BaseAtk: " + baseAtk + " | Def: " + defense);

        double pen        = StatUtils.getTotal(attacker, StatType.ARMOR_PEN)   / 100.0;
        double critChance = StatUtils.getTotal(attacker, StatType.CRIT_CHANCE) / 100.0;
        double critValue  = 1 + StatUtils.getTotal(attacker, StatType.CRIT_VALUE) / 100.0;
        double kbBonus    = StatUtils.getTotal(attacker, StatType.KNOCKBACK)   / 100.0;
        double kbRes      = StatUtils.getTotal(victim  , StatType.KNOCKBACK_RES)/ 100.0;

        /* ---------- Attack Charge ---------- */
        double cdFactor = computeCDFactor(charge);

        ThreadLocalRandom rnd = ThreadLocalRandom.current();

        /* ---------- 1. Dodge (active i-frames) ---------- */
        if (DodgeService.absorbs(victim)) {
            logs.add("[RESULT] DODGED (i-frames)");
            return new CombatResult(0, false, false, HitQuality.NORMAL, 0, logs);
        }

        /* ---------- 2. Damage Calculation (Hyperbolic Mitigation) ---------- */
        // Apply Pen to Defense (Pen reduces defense by %)
        double effectiveDef = Math.max(0, defense * (1 - pen));
        
        // Standard MMO Formula: Dmg = Atk * (100 / (100 + Def))
        double mitigationMultiplier = 100.0 / (100.0 + effectiveDef);
        
        double dmg = baseAtk * mitigationMultiplier * cdFactor;
        logs.add(String.format("[CALC] Base: %.1f * Mitig: %.2f (Def: %.1f) * Charge: %.2f = %.1f", 
                baseAtk, mitigationMultiplier, effectiveDef, cdFactor, dmg));
        
        // True Damage ignores defense
        if (type == DamageType.TRUE_DAMAGE) {
            dmg = baseAtk * cdFactor;
            logs.add("[TRUE] Defense ignored. Dmg reset to: " + dmg);
        }

        /* ---------- 3. Critical Hit ---------- */
        double critRollThreshold = critChance * cdFactor;
        boolean isCrit = rnd.nextDouble() < critRollThreshold;

        if (isCrit) {
            dmg *= critValue;
            logs.add(String.format("[CRIT] YES (x%.2f) -> %.1f", critValue, dmg));
        } else {
            logs.add("[CRIT] NO");
        }
        
        /* ---------- 4. Elemental Resistance ---------- */
        if (element != DamageElement.NEUTRAL) {
            StatType resStat = getResistanceStat(element);
            if (resStat != null) {
                double resPercent = StatUtils.getTotal(victim, resStat);
                // Resistance is percentage reduction (e.g. 20 = 20% less damage)
                dmg *= (1.0 - (resPercent / 100.0));
                logs.add(String.format("[ELEM] %s Res: %.0f%% -> %.1f", element.name(), resPercent, dmg));
            }
        }

        /* ---------- 5. Knockback ---------- */
        double kbFactor = (1 + kbBonus) * (1 - kbRes) * cdFactor;
        kbFactor = Math.max(0, kbFactor);
        
        double breachMult = StabilityManager.breachDamageMultiplier(victim)
                * SacVorbaceService.damageMultiplier(attacker, victim)    // Brèche + weak point
                * BossService.damageTakenFactor(victim);                  // a Guardian held by its cords
        if (breachMult != 1.0) {
            dmg *= breachMult;
            logs.add(String.format("[BRECHE/POINT FAIBLE] x%.2f -> %.1f", breachMult, dmg));
        }

        HitQuality quality = HitQuality.fromCharge(charge);
        logs.add(String.format("[FINAL] %.1f Dmg | KB: %.2f | Quality: %s", dmg, kbFactor, quality));

        return new CombatResult(dmg, true, isCrit, quality, kbFactor, logs);
    }

    private static StatType getResistanceStat(DamageElement element) {
        return switch (element) {
            case FIRE -> StatType.RES_FIRE;
            case WATER -> StatType.RES_WATER;
            case EARTH -> StatType.RES_EARTH;
            case AIR -> StatType.RES_AIR;
            case LIGHT -> StatType.RES_LIGHT;
            case DARKNESS -> StatType.RES_DARKNESS;
            default -> null;
        };
    }

    public static CombatResult calculateProjectileDamage(LivingEntity attacker, LivingEntity victim, double baseProjectileDamage, boolean isCritical) {
        return calculateProjectileDamage(attacker, victim, baseProjectileDamage, isCritical, DamageType.PHYSICAL, DamageElement.NEUTRAL, Map.of());
    }

    public static CombatResult calculateProjectileDamage(LivingEntity attacker, LivingEntity victim, double baseProjectileDamage, boolean isCritical, DamageType type, DamageElement element) {
        return calculateProjectileDamage(attacker, victim, baseProjectileDamage, isCritical, type, element, Map.of());
    }

    /**
     * Overload accepting {@code bonusStats} — typically aggregated from the consumed ammunition.
     * Each entry is added to the corresponding stat resolved from the attacker (item slots, attributes, mob tags).
     */
    public static CombatResult calculateProjectileDamage(LivingEntity attacker, LivingEntity victim, double baseProjectileDamage, boolean isCritical, DamageType type, DamageElement element, Map<StatType, Integer> bonusStats) {
        List<String> logs = new ArrayList<>();
        logs.add("--- PROJECTILE COMBAT LOG ---");
        Map<StatType, Integer> bonus = bonusStats == null ? Map.of() : bonusStats;
        if (!bonus.isEmpty()) {
            logs.add("[AMMO] " + bonus);
        }

        /* ---------- Stats ---------- */
        // Same logic but baseAtk includes projectile damage AND ammo bonus on that stat.
        double baseAtk = 0;
        double defense = 0;

        if (type == DamageType.PHYSICAL) {
            baseAtk = resolveAttacker(attacker, StatType.ATTACK, bonus) + baseProjectileDamage;
            defense = StatUtils.getTotal(victim, StatType.ARMOR);
        } else if (type == DamageType.MAGICAL) {
            baseAtk = resolveAttacker(attacker, StatType.MAGIC_ATTACK, bonus) + baseProjectileDamage;
            defense = StatUtils.getTotal(victim, StatType.DEF_MAGICAL);
        } else {
             baseAtk = resolveAttacker(attacker, StatType.ATTACK, bonus) + baseProjectileDamage;
        }
        logs.add("[STATS] BaseAtk: " + baseAtk + " (incl. Proj: " + baseProjectileDamage + ") | Def: " + defense);

        double pen        = resolveAttacker(attacker, StatType.ARMOR_PEN,   bonus) / 100.0;
        double critChance = resolveAttacker(attacker, StatType.CRIT_CHANCE, bonus) / 100.0;
        double critValue  = 1 + resolveAttacker(attacker, StatType.CRIT_VALUE, bonus) / 100.0;
        double kbBonus    = resolveAttacker(attacker, StatType.KNOCKBACK,   bonus) / 100.0;
        double kbRes      = StatUtils.getTotal(victim  , StatType.KNOCKBACK_RES)/ 100.0;

        ThreadLocalRandom rnd = ThreadLocalRandom.current();

        if (DodgeService.absorbs(victim)) {
            logs.add("[RESULT] DODGED (i-frames)");
            return new CombatResult(0, false, false, HitQuality.NORMAL, 0, logs);
        }

        double effectiveDef = Math.max(0, defense * (1 - pen));
        double mitigationMultiplier = 100.0 / (100.0 + effectiveDef);
        double dmg = baseAtk * mitigationMultiplier;
        logs.add(String.format("[CALC] Base: %.1f * Mitig: %.2f (Def: %.1f) = %.1f", 
                baseAtk, mitigationMultiplier, effectiveDef, dmg));

         if (type == DamageType.TRUE_DAMAGE) {
            dmg = baseAtk;
            logs.add("[TRUE] Defense ignored.");
        }

        boolean isCrit = isCritical || rnd.nextDouble() < critChance;

        if (isCrit) {
            dmg *= critValue;
            logs.add(String.format("[CRIT] YES (x%.2f) -> %.1f", critValue, dmg));
        }
        
        if (element != DamageElement.NEUTRAL) {
            StatType resStat = getResistanceStat(element);
            if (resStat != null) {
                double resPercent = StatUtils.getTotal(victim, resStat);
                dmg *= (1.0 - (resPercent / 100.0));
                logs.add(String.format("[ELEM] %s Res: %.0f%% -> %.1f", element.name(), resPercent, dmg));
            }
        }

        double kbFactor = (1 + kbBonus) * (1 - kbRes);
        kbFactor = Math.max(0, kbFactor);
        
        logs.add(String.format("[FINAL] %.1f Dmg", dmg));

        dmg *= StabilityManager.breachDamageMultiplier(victim) * SacVorbaceService.damageMultiplier(attacker, victim)
                * BossService.damageTakenFactor(victim);
        return new CombatResult(dmg, true, isCrit, HitQuality.NORMAL, kbFactor, logs);
    }

    private static int resolveAttacker(LivingEntity attacker, StatType stat, Map<StatType, Integer> bonus) {
        return StatUtils.getTotal(attacker, stat) + bonus.getOrDefault(stat, 0);
    }

    private static double computeCDFactor(double charge) {
        // Bands align with HitQuality.fromCharge — WEAK penalised, PERFECT bonus, NORMAL flat.
        if (charge < 0.20)        return 0;
        if (charge < 0.95)        return 0.70 * charge * charge;
        if (charge <= 1.15)       return 1.05;
        return 1.0;
    }

    private CombatEngine() {}
}
