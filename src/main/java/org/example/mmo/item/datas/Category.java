package org.example.mmo.item.datas;

public enum Category {
    MISC,
    WEAPON,
    ARMOR,
    MATERIAL,
    RESOURCE,
    AMMO,
    QUEST,
    DEV,
    CURRENCY,
    GEM,
    /** Fioles et récipients : leur contenu (liquide, doses) est porté par l'objet (mmo/alchemy/Vials). */
    CONTAINER,
    /** Sacs : leur contenu est porté par l'objet ; on en ouvre un depuis la case Sac du Journal (mmo/bag). */
    SAC
}
