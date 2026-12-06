package com.chunkchange.effects.nuke;

import com.chunkchange.effects.EffectsConfig;

/** One strike's settings, frozen at launch (config + per-request radius + test mode). */
public record NukeSettings(int radius, int blocksPerTick, boolean destroyBlocks, boolean preserveBlockEntities,
                           double missileScale, double fallHeight, double startSpeed, double acceleration,
                           double maxSpeed, boolean damageEntities, double maxDamage, int debrisCount,
                           boolean scorch, boolean fire, boolean lavaCore, int cloudDuration,
                           double announceRadius, boolean bossBar, boolean test) {

    public static NukeSettings from(EffectsConfig.Nuke n, Integer radiusOverride, boolean test) {
        int r = radiusOverride == null ? n.radius : Math.max(5, Math.min(n.maxRadius, radiusOverride));
        return new NukeSettings(r, n.blocksPerTick, n.destroyBlocks && !test, n.preserveBlockEntities,
                n.missileScale, n.fallHeight, n.startSpeed, n.acceleration, n.maxSpeed,
                n.damageEntities && !test, n.maxDamage, n.debrisCount, n.scorch, n.fire, n.lavaCore,
                n.cloudDurationTicks, Math.max(n.announceRadius, r * 3.0), n.bossBar, test);
    }
}
