package org.example.mmo.item.items.GEAR;

import org.example.mmo.item.gear.GearCatalog;

/** The gear catalogue (30 weapons, 60 armour pieces), built from {@code config/equipement/} — see {@link GearCatalog}. */
public final class GearItems {

    static {
        GearCatalog.registerAll();
    }

    private GearItems() {}
}
