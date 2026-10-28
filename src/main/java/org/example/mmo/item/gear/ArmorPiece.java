package org.example.mmo.item.gear;

import net.minestom.server.entity.EquipmentSlot;

/** The four armour pieces; their share of a full outfit is in {@code equipement/budget.json5}. */
public enum ArmorPiece {
    CASQUE(EquipmentSlot.HELMET),
    PLASTRON(EquipmentSlot.CHESTPLATE),
    JAMBIERES(EquipmentSlot.LEGGINGS),
    BOTTES(EquipmentSlot.BOOTS);

    public final EquipmentSlot slot;

    ArmorPiece(EquipmentSlot slot) {
        this.slot = slot;
    }
}
