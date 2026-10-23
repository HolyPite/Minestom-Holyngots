package org.example.mmo.mob.archetype.archetypes;

import net.minestom.server.entity.EntityType;
import org.example.mmo.combat.mechanic.damage.DamageElement;
import org.example.mmo.combat.mechanic.damage.DamageType;
import org.example.mmo.mob.MobArchetype;
import org.example.mmo.mob.MobTag;
import org.example.mmo.mob.ai.MobAi;
import org.example.mmo.mob.bestiary.BestiaryTuning;
import org.example.mmo.mob.bestiary.SwarmService;

/**
 * Rampant — the swarm (docs/design/combat/bestiaire-v1.md §3). Fragile and fast; its bite ignores armour
 * (TRUE_DAMAGE). More crawl out of corpses near them ({@link SwarmService}).
 */
public final class RampantMob {

    public static final MobArchetype ARCHETYPE = MobArchetype.builder(SwarmService.ARCHETYPE_ID, "Rampant", EntityType.SILVERFISH)
            .tunedStats(() -> t().stats.toStatMap())
            .movementSpeed(() -> t().stats.speed)
            .tag(MobTag.AGGRESSIVE)
            .meleeDamage(DamageType.TRUE_DAMAGE, DamageElement.NEUTRAL)
            .ai(entity -> MobAi.melee().range(t().attackRange).attackDelay(t().attackDelayTicks).detectionRange(14f).build(entity))
            .register();

    private static BestiaryTuning.Rampant t() {
        return BestiaryTuning.get().rampant;
    }

    private RampantMob() {}
}
