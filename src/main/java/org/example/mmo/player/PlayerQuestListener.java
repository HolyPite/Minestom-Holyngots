package org.example.mmo.player;

import net.minestom.server.event.EventNode;
import net.minestom.server.event.trait.PlayerEvent;
import org.example.mmo.quest.event.*;
import org.example.mmo.scoreboard.ScoreboardService;

/**
 * Refreshes the sidebar's QUESTS tab on quest events so quest progress updates instantly (the
 * periodic 10-tick tick covers the rest). The actual rendering lives in {@link ScoreboardService};
 * there is a single, unified scoreboard — no separate quest sidebar.
 */
public class PlayerQuestListener {

    private PlayerQuestListener() {}

    public static void init(EventNode<PlayerEvent> eventNode) {
        eventNode.addListener(QuestStartEvent.class, event -> ScoreboardService.refresh(event.getPlayer()));
        eventNode.addListener(QuestStepAdvanceEvent.class, event -> ScoreboardService.refresh(event.getPlayer()));
        eventNode.addListener(QuestObjectiveProgressEvent.class, event -> ScoreboardService.refresh(event.getPlayer()));
        eventNode.addListener(QuestObjectiveCompleteEvent.class, event -> ScoreboardService.refresh(event.getPlayer()));
        eventNode.addListener(QuestFailEvent.class, event -> ScoreboardService.refresh(event.getPlayer()));
    }
}
