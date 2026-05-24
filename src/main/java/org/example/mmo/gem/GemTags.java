package org.example.mmo.gem;

import net.minestom.server.tag.Tag;
import org.example.mmo.item.datas.StatType;

import java.util.Map;

/**
 * Shared tag keys for gem state. The gem-stats tag is the per-entity source of non-attribute
 * passive stats (crit, lifesteal, resistances…); {@code StatUtils.getTotal} reads it. Transient on
 * purpose — GemLoadoutService recomputes it on spawn / equip change, so it never needs persisting.
 */
public final class GemTags {

    private GemTags() {}

    public static final Tag<Map<StatType, Double>> GEM_STATS = Tag.<Map<StatType, Double>>Transient("mmo:gem_stats");
}
