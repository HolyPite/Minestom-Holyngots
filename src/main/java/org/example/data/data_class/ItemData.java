package org.example.data.data_class;

/**
 * Identifier of an item and its amount for storage.
 */
public class ItemData {
    public String itemId;
    public int amount;
    /** Inventory slot, or -1 if unspecified (legacy data). */
    public int slot = -1;
    /** What a vial holds (liquid id), null when empty or not a vial — {@code mmo/alchemy/Vials}. */
    public String liquid;
    /** Doses of {@link #liquid}. */
    public int doses;
    /** What a bag holds (slot = its place in the bag), null when not a bag — {@code mmo/bag/Bags}. */
    public java.util.List<ItemData> contents;

    public ItemData() {}

    public ItemData(String itemId, int amount) {
        this(itemId, amount, -1);
    }

    public ItemData(String itemId, int amount, int slot) {
        this.itemId = itemId;
        this.amount = amount;
        this.slot = slot;
    }
}
