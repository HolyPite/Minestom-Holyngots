package org.example.mmo.mob.skill;

import org.example.mmo.item.power.powers.GemBulwarkPower;
import org.example.mmo.item.power.powers.DashPower;
import org.example.mmo.item.power.powers.GemFrenzyPower;
import org.example.mmo.item.power.powers.IgniteBurstPower;
import org.example.mmo.item.power.powers.TeleportPower;
import org.example.mmo.item.skill.PowerParameters;
import org.example.mmo.item.skill.SkillDefinition;
import org.example.mmo.item.skill.SkillTrigger;

import java.time.Duration;
import java.util.Arrays;

public final class MobSkills {

    private MobSkills() {}

    public static SkillDefinition dash(double speed, double verticalScale, Duration cooldown, SkillTrigger... triggers) {
        SkillDefinition.Builder builder = SkillDefinition.builder(DashPower.ID)
                .level(1)
                .cooldown(cooldown)
                .parameters(PowerParameters.builder()
                        .put("speed", speed)
                        .put("vertical_scale", verticalScale)
                        .build());
        Arrays.stream(triggers).forEach(builder::addTrigger);
        return builder.build();
    }

    public static SkillDefinition teleport(double distance, double verticalOffset, Duration cooldown, SkillTrigger... triggers) {
        SkillDefinition.Builder builder = SkillDefinition.builder(TeleportPower.ID)
                .level(1)
                .cooldown(cooldown)
                .parameters(PowerParameters.builder()
                        .put("distance", distance)
                        .put("vertical_offset", verticalOffset)
                        .build());
        Arrays.stream(triggers).forEach(builder::addTrigger);
        return builder.build();
    }

    public static SkillDefinition ignite(double radius, double yOffset, Duration cooldown, SkillTrigger... triggers) {
        SkillDefinition.Builder builder = SkillDefinition.builder(IgniteBurstPower.ID)
                .level(1)
                .cooldown(cooldown)
                .parameters(PowerParameters.builder()
                        .put("radius", radius)
                        .put("y_offset", yOffset)
                        .build());
        Arrays.stream(triggers).forEach(builder::addTrigger);
        return builder.build();
    }

    /**
     * Full ignite variant with DOT params: fire patches placed by this skill set walkers on
     * fire for {@code igniteTicks}, dealing {@code tickDamage} FIRE damage every
     * {@code tickInterval} ticks (attributed to the mob casting the skill).
     * {@code lifetimeTicks} is how long each fire block itself persists.
     */
    public static SkillDefinition ignite(double radius, double yOffset,
                                         int lifetimeTicks,
                                         int igniteTicks, double tickDamage, int tickInterval,
                                         Duration cooldown, SkillTrigger... triggers) {
        return ignite(radius, yOffset, lifetimeTicks, igniteTicks, tickDamage, tickInterval,
                1.0, cooldown, triggers);
    }

    /**
     * Full variant adding {@code placeChance} (0..1) — per-block probability of placing a
     * fire block inside the radius (so the patch is patchy rather than a uniform circle).
     */
    public static SkillDefinition ignite(double radius, double yOffset,
                                         int lifetimeTicks,
                                         int igniteTicks, double tickDamage, int tickInterval,
                                         double placeChance,
                                         Duration cooldown, SkillTrigger... triggers) {
        SkillDefinition.Builder builder = SkillDefinition.builder(IgniteBurstPower.ID)
                .level(1)
                .cooldown(cooldown)
                .parameters(PowerParameters.builder()
                        .put("radius", radius)
                        .put("y_offset", yOffset)
                        .put("lifetime_ticks", lifetimeTicks)
                        .put("ignite_ticks", igniteTicks)
                        .put("tick_damage", tickDamage)
                        .put("tick_interval", tickInterval)
                        .put("place_chance", placeChance)
                        .build());
        Arrays.stream(triggers).forEach(builder::addTrigger);
        return builder.build();
    }

    /** Below {@code thresholdRatio} HP: temporary +attack and +movement speed (stat-based, honoured by the combat engine). */
    public static SkillDefinition frenzy(double thresholdRatio,
                                         double durationTicks,
                                         double attackBonus,
                                         double speedPercent,
                                         Duration cooldown,
                                         SkillTrigger... triggers) {
        SkillDefinition.Builder builder = SkillDefinition.builder(GemFrenzyPower.ID)
                .level(1)
                .cooldown(cooldown)
                .parameters(PowerParameters.builder()
                        .put("threshold_ratio", thresholdRatio)
                        .put("duration_ticks", durationTicks)
                        .put("attack_bonus", attackBonus)
                        .put("speed_percent", speedPercent)
                        .build());
        Arrays.stream(triggers).forEach(builder::addTrigger);
        return builder.build();
    }

    /** Temporary flat +armor (stat-based). */
    public static SkillDefinition bulwark(double armorBonus, double durationTicks, Duration cooldown, SkillTrigger... triggers) {
        SkillDefinition.Builder builder = SkillDefinition.builder(GemBulwarkPower.ID)
                .level(1)
                .cooldown(cooldown)
                .parameters(PowerParameters.builder()
                        .put("armor_bonus", armorBonus)
                        .put("duration_ticks", durationTicks)
                        .build());
        Arrays.stream(triggers).forEach(builder::addTrigger);
        return builder.build();
    }
}
