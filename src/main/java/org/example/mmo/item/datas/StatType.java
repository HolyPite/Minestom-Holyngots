package org.example.mmo.item.datas;

import static org.example.mmo.item.datas.StatType.ValueKind.FLAT;
import static org.example.mmo.item.datas.StatType.ValueKind.PERCENT;
import static org.example.mmo.item.datas.StatType.ValueKind.PROBA;

public enum StatType {

    /* -------- FLAT -------- */
    ATTACK("Attaque", FLAT),
    ARMOR("Armure",  FLAT),
    HEALTH("Santé",  FLAT),
    HP_REGEN("Régén. PV", FLAT),
    STAMINA("Endurance", FLAT),
    STAMINA_REGEN("Régén. Endu.", FLAT),
    MANA("Mana", FLAT),
    MANA_REGEN("Régén. Mana", FLAT),
    MAGIC_ATTACK("Atk. Magique", FLAT),
    DEF_MAGICAL("Déf. Magique", FLAT),
    ATTACK_RANGE("Portée", FLAT),
    ATTACK_ANGLE("Angle d'attaque", FLAT),
    
    MAX_STABILITY("Stabilité Max", FLAT),
    STABILITY_BREAK("Impact", FLAT),

    /* -------- DEFENSE (FLAT) -------- */
    // ARMOR is Physical Defense
    // MAGIC_DEFENSE is Magical Defense

    /* -------- RESISTANCES (PERCENT) -------- */
    RES_FIRE("Res. Feu", PERCENT),
    RES_WATER("Res. Eau", PERCENT),
    RES_EARTH("Res. Terre", PERCENT),
    RES_AIR("Res. Air", PERCENT),
    RES_LIGHT("Res. Lumière", PERCENT),
    RES_DARKNESS("Res. Obscurité", PERCENT),

    /* -------- PROBA ------- */
    CRIT_CHANCE("Chance crit.",  PROBA),
    KNOCKBACK_RES("Anti-recul",  PROBA),
    DODGE("Esquive",            PROBA),
    STUN_CHANCE("Chance étourdir", PROBA),
    ARMOR_PEN("Perforation",    PROBA),
    LIFESTEAL("Vol de vie",     PROBA),

    /* -------- PERCENT ----- */
    KNOCKBACK("Recul",  PERCENT),
    CRIT_VALUE("Dégâts crit.",  PERCENT),
    ATTACK_SPEED("Vit. attaque",PERCENT);


    /* champs --------------------------------------------------- */
    public final String    label;
    public final ValueKind kind;

    StatType(String label, ValueKind kind) {
        this.label = label;
        this.kind  = kind;
    }

    /** Catégorie logico-mathématique de la statistique */
    public enum ValueKind {
        FLAT,          // somme directe
        PROBA,       // 0–100 %
        PERCENT     // ≥ 0, souvent > 100 %
    }

}
