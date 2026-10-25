package org.example.mmo.group;

import net.minestom.server.entity.Player;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;

/**
 * An appeal before a group activity (design §5): every online member must answer Prêt, the leader is ready
 * from the start. Driven by {@link GroupService}.
 */
public final class ReadyCheck {

    public enum Answer { ATTENTE, PRET, REFUS }

    /** What the group is called for, e.g. "partir pour la Caverne". */
    final String what;
    final long deadlineMs;
    final Map<UUID, Answer> answers = new ConcurrentHashMap<>();
    final Consumer<List<Player>> onReady;
    final long token;

    ReadyCheck(String what, long deadlineMs, Consumer<List<Player>> onReady, long token) {
        this.what = what;
        this.deadlineMs = deadlineMs;
        this.onReady = onReady;
        this.token = token;
    }

    public String what() {
        return what;
    }

    public Answer answer(UUID member) {
        return answers.getOrDefault(member, Answer.ATTENTE);
    }

    public long secondsLeft(long now) {
        return Math.max(0, (deadlineMs - now + 999) / 1000);
    }
}
