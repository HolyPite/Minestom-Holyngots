package org.example.mmo.scoreboard;

/**
 * The selectable tabs of the sidebar scoreboard. Cycled by the player-menu "Tableau de bord"
 * button. {@link #HIDDEN} removes the sidebar entirely. Add a tab here + a render method in
 * {@link ScoreboardService} to extend.
 */
public enum ScoreboardTab {
    QUESTS("Quêtes"),
    GEMS("Cercles"),
    GROUP("Groupe"),
    HIDDEN("Masqué");

    private final String label;

    ScoreboardTab(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }

    public ScoreboardTab next() {
        ScoreboardTab[] values = values();
        return values[(ordinal() + 1) % values.length];
    }
}
