package org.example.mmo.bag;

import org.example.mmo.item.datas.Rarity;

/** Up to which rarity a mythic bag digests what is picked up (design {@code sacs.md} §3). */
public enum DigestRank {
    AUCUNE("Rien", null),
    CAMELOTE("Camelote", Rarity.USELESS),
    COMMUN("Jusqu'au commun", Rarity.COMMON),
    PEU_COMMUN("Jusqu'au peu commun", Rarity.UNCOMMON),
    RARE("Jusqu'au rare", Rarity.RARE);

    public final String label;
    /** The highest rarity digested, null = nothing. */
    public final Rarity upTo;

    DigestRank(String label, Rarity upTo) {
        this.label = label;
        this.upTo = upTo;
    }

    public boolean digests(Rarity rarity) {
        return upTo != null && rarity != null && rarity.ordinal() <= upTo.ordinal();
    }

    public DigestRank next() {
        DigestRank[] all = values();
        return all[(ordinal() + 1) % all.length];
    }
}
