package org.example.data.data_class;

import org.example.mmo.player.settings.DoubleTapDodge;
import net.minestom.server.coordinate.Pos;
import org.example.mmo.quest.structure.QuestProgress;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Represents a player's persistent information.
 */
public class PlayerData {
    public UUID uuid;
    public int level;
    /**
     * Experience accumulated toward the next level.
     */
    public int experience;
    public List<ItemData> inventory = new ArrayList<>();
    public List<QuestProgress> quests = new ArrayList<>();
    public List<String> completedQuests = new ArrayList<>();
    public List<String> failedQuests = new ArrayList<>();
    public Pos position;
    public String lastInstance;
    public Pos respawnPosition;
    public String respawnInstance;
    public String respawnStoneId;

    public long currency = 0;

    public Map<String, Integer> questCounters = new HashMap<>();
    /**
     * Stores the completion timestamp for repeatable quests to manage cooldowns.
     * Key: Quest ID, Value: System.currentTimeMillis() of completion.
     */
    public Map<String, Long> questCooldowns = new HashMap<>();

    /**
     * Equipped skill gems, keyed by loadout slot index (0..7). Value is the gem id
     * (which is also its {@link org.example.mmo.item.GameItem} id). See GemLoadoutService for slot layout.
     */
    public Map<Integer, String> equippedGems = new HashMap<>();
    /** Number of unlocked gem slots. MVP: all 8 open; later driven by rank/ritual progression. */
    public int unlockedGemSlots = 8;
    /** Player option: dodge by double-tapping a movement key (see DodgeService). */
    public DoubleTapDodge doubleTapDodge = DoubleTapDodge.OFF;
    /** Best number of arena waves cleared (Fosse de la Guilde). */
    public int arenaBestWave = 0;
    /** Bags worn in the Journal's bag slots (index = slot), with their contents — {@code mmo/bag/BagService}. */
    public List<ItemData> bags = new ArrayList<>();
    /** Number of bag slots (1 for now; more with the ranks later). */
    public int bagSlots = 1;
    /** Bag powers the player may switch off (design sacs.md §4). */
    public org.example.mmo.bag.BagToggle bagMagnet = org.example.mmo.bag.BagToggle.ACTIF;
    public org.example.mmo.bag.BagToggle bagStore = org.example.mmo.bag.BagToggle.ACTIF;
    public org.example.mmo.bag.BagToggle bagSort = org.example.mmo.bag.BagToggle.ACTIF;
    public org.example.mmo.bag.BagToggle bagBelt = org.example.mmo.bag.BagToggle.ACTIF;
    public org.example.mmo.bag.BagToggle bagQuickSearch = org.example.mmo.bag.BagToggle.ACTIF;
    public org.example.mmo.bag.BagToggle bagQuickOpen = org.example.mmo.bag.BagToggle.ACTIF;
    public org.example.mmo.bag.DigestRank bagDigest = org.example.mmo.bag.DigestRank.CAMELOTE;
    /** GameItem ids owed to the player that did not fit in the inventory — handed over by {@code PendingItemService}. */
    public List<String> pendingItems = new ArrayList<>();

    public PlayerData() {}

    public PlayerData(UUID uuid) {
        this.uuid = uuid;
        this.level = 1;
        this.experience = 0;
    }

    // --- Quest Helpers ---

    public Integer getQuestCounter(String key) {
        return questCounters.getOrDefault(key, 0);
    }

    public void setQuestCounter(String key, int value) {
        questCounters.put(key, value);
    }

    public void incrementQuestCounter(String key, int amount) {
        questCounters.merge(key, amount, Integer::sum);
    }

    public boolean hasCompletedQuest(String questId) {
        return completedQuests.contains(questId);
    }

    public boolean hasFailedQuest(String questId) {
        return failedQuests.contains(questId);
    }

    public boolean hasReachedQuestStep(String questId, int stepNumber) {
        if (hasCompletedQuest(questId)) {
            return true;
        }

        if (stepNumber <= 0) {
            return hasCompletedQuest(questId);
        }

        int targetIndex = stepNumber - 1;
        return quests.stream()
                .filter(p -> p.questId.equals(questId))
                .anyMatch(p -> p.stepIndex >= targetIndex);
    }
}
