package org.example.mmo.mob.bestiary;

import net.minestom.server.entity.LivingEntity;
import net.minestom.server.instance.Instance;
import net.minestom.server.tag.Tag;
import org.example.mmo.mob.MobMetadataKeys;

/**
 * Grégane pack courage (design §1): a Grégane with fewer than {@code packMin} kin (itself included)
 * within {@code packRadius} is cowardly and flees. Re-evaluated at most once per second per mob.
 */
public final class PackCourage {

    private static final long RECHECK_MS = 1_000;
    private static final Tag<Long> CHECKED_AT = Tag.Long("holyngots:pack_checked_at").defaultValue(0L);
    private static final Tag<Boolean> ALONE = Tag.Boolean("holyngots:pack_alone").defaultValue(false);

    private PackCourage() {}

    public static boolean isAlone(LivingEntity mob) {
        long now = System.currentTimeMillis();
        if (now - mob.getTag(CHECKED_AT) < RECHECK_MS) return mob.getTag(ALONE);
        mob.setTag(CHECKED_AT, now);

        Instance instance = mob.getInstance();
        String id = mob.getTag(MobMetadataKeys.ARCHETYPE_ID);
        BestiaryTuning.Gregane t = BestiaryTuning.get().gregane;
        boolean alone = true;
        if (instance != null && id != null) {
            long kin = instance.getNearbyEntities(mob.getPosition(), t.packRadius).stream()
                    .filter(e -> e instanceof LivingEntity l && !l.isDead() && id.equals(e.getTag(MobMetadataKeys.ARCHETYPE_ID)))
                    .count();
            alone = kin < t.packMin;
        }
        mob.setTag(ALONE, alone);
        return alone;
    }
}
