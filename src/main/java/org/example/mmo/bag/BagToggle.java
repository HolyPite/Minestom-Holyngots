package org.example.mmo.bag;

/** A bag power the player can switch off in the options (design {@code sacs.md} §4). */
public enum BagToggle {
    ACTIF, COUPE;

    public boolean on() {
        return this == ACTIF;
    }

    public BagToggle next() {
        return this == ACTIF ? COUPE : ACTIF;
    }
}
