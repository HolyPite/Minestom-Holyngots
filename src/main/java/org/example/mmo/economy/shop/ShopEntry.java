package org.example.mmo.economy.shop;

public record ShopEntry(
        String itemId,
        int    quantity,
        long   buyPrice,
        long   sellPrice
) {
    public ShopEntry(String itemId, long buyPrice, long sellPrice) {
        this(itemId, 1, buyPrice, sellPrice);
    }

    public boolean isBuyable()  { return buyPrice  > 0; }
    public boolean isSellable() { return sellPrice > 0; }
}
