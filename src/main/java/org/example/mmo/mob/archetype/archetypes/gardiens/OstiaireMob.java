package org.example.mmo.mob.archetype.archetypes.gardiens;

import net.minestom.server.entity.EntityCreature;
import net.minestom.server.entity.EntityPose;
import net.minestom.server.entity.EntityType;
import net.minestom.server.entity.attribute.Attribute;
import org.example.mmo.item.datas.StatType;
import org.example.mmo.mob.MobArchetype;
import org.example.mmo.mob.MobTag;
import org.example.mmo.mob.boss.BossService;
import org.example.mmo.mob.boss.GardienTuning;
import org.example.mmo.mob.boss.ostiaire.OstiaireScript;

import java.util.EnumMap;
import java.util.Map;

/**
 * L'Ostiaire — Guardian of the Caverne's Cœur (docs/design/gardien.md). A Warden scaled up, with no vanilla
 * power: its whole fight is {@link OstiaireScript} on the boss engine. Values: {@code gardiens.json5 → ostiaire}.
 */
public final class OstiaireMob {

    public static final String ID;
    public static final MobArchetype ARCHETYPE;

    static {
        ID = "ostiaire";
        ARCHETYPE = MobArchetype.builder(ID, "L'Ostiaire", EntityType.WARDEN)
                .tunedStats(OstiaireMob::stats)
                .movementSpeed(() -> t().speed)
                .tag(MobTag.BOSS)
                .onSpawn(entity -> {
                    if (!(entity instanceof EntityCreature creature)) return;
                    double scale = Math.max(0.5, t().scale);
                    creature.getAttribute(Attribute.SCALE).setBaseValue(scale);
                    // The client scales the model and its own hitbox; the server box must follow (reach checks).
                    creature.setBoundingBox(0.9 * scale, 2.9 * scale, 0.9 * scale);
                    creature.getAttribute(Attribute.KNOCKBACK_RESISTANCE).setBaseValue(1);
                    creature.setPose(EntityPose.EMERGING);
                    BossService.start(creature, new OstiaireScript());
                })
                .register();
    }

    private static GardienTuning.Ostiaire t() {
        return GardienTuning.get().ostiaire;
    }

    private static Map<StatType, Double> stats() {
        GardienTuning.Ostiaire o = t();
        Map<StatType, Double> map = new EnumMap<>(StatType.class);
        map.put(StatType.HEALTH, o.health);
        map.put(StatType.ATTACK, o.attack);
        map.put(StatType.ARMOR, o.armor);
        map.put(StatType.MAX_STABILITY, o.guard);
        return map;
    }

    private OstiaireMob() {}
}
