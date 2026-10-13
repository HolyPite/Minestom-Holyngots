package org.example.mmo.gem;

import org.example.mmo.item.skill.PowerParameters;
import org.example.mmo.item.skill.SkillTrigger;

import java.time.Duration;
import java.util.Objects;

/**
 * Gem mechanics, keyed by the same id as the gem's {@link org.example.mmo.item.GameItem}.
 *
 * <p>Display, rarity and passive stats live on the GameItem; this record only holds the
 * gem-specific behaviour: type, diminishing-returns family, and the power fired (for actives and
 * triggered passives). Passive stat gems carry no power — their effect is the GameItem's stat map.</p>
 */
public record GemDefinition(String id,
                            GemType type,
                            String family,
                            String powerId,
                            PowerParameters parameters,
                            Duration cooldown,
                            SkillTrigger trigger,
                            CircleSource source,
                            double souffleCost) {

    public GemDefinition {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(type, "type");
        parameters = parameters == null ? PowerParameters.builder().build() : parameters;
        cooldown = cooldown == null ? Duration.ZERO : cooldown;
        source = source == null ? CircleSource.ANCRE : source;
    }

    /** Souffle paid on cast — only Volonté-source actives cost any. */
    public double effectiveSouffleCost() {
        return isActive() && source == CircleSource.VOLONTE ? Math.max(0, souffleCost) : 0;
    }

    public boolean isActive() {
        return type == GemType.ACTIF;
    }

    public boolean isTriggeredPassive() {
        return type == GemType.PASSIF && trigger != null;
    }

    public static Builder builder(String id, GemType type) {
        return new Builder(id, type);
    }

    public static final class Builder {
        private final String id;
        private final GemType type;
        private String family;
        private String powerId;
        private PowerParameters parameters = PowerParameters.builder().build();
        private Duration cooldown = Duration.ZERO;
        private SkillTrigger trigger;
        private CircleSource source = CircleSource.ANCRE;
        private double souffleCost;

        private Builder(String id, GemType type) {
            this.id = id;
            this.type = type;
        }

        /** Gems sharing a family suffer diminishing returns when stacked. */
        public Builder family(String family) {
            this.family = family;
            return this;
        }

        public Builder power(String powerId) {
            this.powerId = powerId;
            return this;
        }

        public Builder parameters(PowerParameters parameters) {
            this.parameters = parameters;
            return this;
        }

        /** Active cooldown, or internal cooldown for a triggered passive. */
        public Builder cooldown(Duration cooldown) {
            this.cooldown = cooldown;
            return this;
        }

        /** Event that fires this gem's power (triggered passives only). */
        public Builder trigger(SkillTrigger trigger) {
            this.trigger = trigger;
            return this;
        }

        /** Energy source of an active Circle (default {@link CircleSource#ANCRE}: cooldown only). */
        public Builder source(CircleSource source) {
            this.source = source;
            return this;
        }

        /** Shortcut for a Volonté-source Circle costing {@code cost} Souffle per cast. */
        public Builder volonte(double cost) {
            this.source = CircleSource.VOLONTE;
            this.souffleCost = cost;
            return this;
        }

        public GemDefinition build() {
            return new GemDefinition(id, type, family, powerId, parameters, cooldown, trigger, source, souffleCost);
        }
    }
}
