package org.example.mmo.player.settings;

/**
 * Per-player opt-in: dodge by double-tapping a movement key, on top of the swap-hands key.
 * Forward is its own tier because double-tapping forward is also vanilla's sprint.
 */
public enum DoubleTapDodge {
    OFF("Désactivé", "Esquive uniquement avec la touche « Échanger les mains »."),
    SIDES_AND_BACK("Côtés + arrière", "Double-tap Q, D ou S pour esquiver dans cette direction."),
    ALL_DIRECTIONS("Toutes directions", "Comme ci-dessus, plus double-tap Z pour esquiver en avant (lance aussi le sprint).");

    public final String label;
    public final String description;

    DoubleTapDodge(String label, String description) {
        this.label = label;
        this.description = description;
    }

    public DoubleTapDodge next() {
        DoubleTapDodge[] all = values();
        return all[(ordinal() + 1) % all.length];
    }
}
