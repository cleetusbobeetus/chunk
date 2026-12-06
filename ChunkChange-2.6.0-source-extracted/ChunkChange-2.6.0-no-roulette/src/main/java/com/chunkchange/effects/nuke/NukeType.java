package com.chunkchange.effects.nuke;

import com.chunkchange.effects.CinematicEffect;
import com.chunkchange.effects.EffectRequest;
import com.chunkchange.effects.EffectType;
import com.chunkchange.effects.EffectsConfig;

/** Registers the nuke with the effects engine. Params: "radius". */
public final class NukeType implements EffectType {
    public static final String ID = "nuke";

    @Override public String id() { return ID; }

    @Override public boolean enabled(EffectsConfig cfg) { return cfg.nuke.enabled; }

    @Override public int cooldownSeconds(EffectsConfig cfg) { return cfg.nuke.cooldownSeconds; }

    @Override public boolean destructive(EffectRequest req, EffectsConfig cfg) { return cfg.nuke.destroyBlocks; }

    @Override
    public String precheck(EffectRequest req, EffectsConfig cfg) {
        if (req.target().y < req.level().getMinY() || req.target().y > req.level().getMaxY()) return "target is outside the world height";
        return null;
    }

    @Override
    public CinematicEffect create(EffectRequest req, EffectsConfig cfg, long strikeId) {
        Integer radius = req.params() != null && req.params().containsKey("radius")
                ? req.intParam("radius", cfg.nuke.radius, 5, cfg.nuke.maxRadius) : null;
        return new NukeEffect(strikeId, req, NukeSettings.from(cfg.nuke, radius, req.test()));
    }
}
