package org.example.mmo.combat.mechanic.damage;

import net.kyori.adventure.text.format.NamedTextColor;
import net.minestom.server.particle.Particle;

public enum DamageElement {
    NEUTRAL(NamedTextColor.GRAY, Particle.SWEEP_ATTACK),
    FIRE(NamedTextColor.RED, Particle.FLAME),
    WATER(NamedTextColor.BLUE, Particle.SPLASH), // SPLASH requires logic usually, maybe DRIPPING_WATER or BUBBLE? Let's try SPLASH
    EARTH(NamedTextColor.DARK_GREEN, Particle.BLOCK), // Block requires extra data, maybe just HAPPY_VILLAGER (green) or COMPOSTER
    AIR(NamedTextColor.WHITE, Particle.CLOUD),
    LIGHT(NamedTextColor.YELLOW, Particle.END_ROD),
    DARKNESS(NamedTextColor.DARK_PURPLE, Particle.LARGE_SMOKE);

    private final NamedTextColor color;
    private final Particle particle;

    DamageElement(NamedTextColor color, Particle particle) {
        this.color = color;
        this.particle = particle;
    }

    public NamedTextColor getColor() {
        return color;
    }

    public Particle getParticle() {
        return particle;
    }
}
