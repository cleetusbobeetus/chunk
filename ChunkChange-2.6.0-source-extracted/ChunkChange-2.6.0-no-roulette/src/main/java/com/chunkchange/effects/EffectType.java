package com.chunkchange.effects;

/**
 * Factory + rules for one kind of cinematic effect. Register new disasters with
 * {@link EffectEngine#register(EffectType)}; the engine handles cooldowns, concurrency limits,
 * emergency stop, shutdown, crash cleanup and undo for every type the same way.
 */
public interface EffectType {

    /** Stable id, e.g. "nuke", "meteor", "black_hole". */
    String id();

    boolean enabled(EffectsConfig cfg);

    int cooldownSeconds(EffectsConfig cfg);

    /** Does this effect change terrain (needs protection checks + backup space)? */
    boolean destructive(EffectRequest req, EffectsConfig cfg);

    /** @return null if the request may run, otherwise a reason shown to whoever triggered it. */
    default String precheck(EffectRequest req, EffectsConfig cfg) { return null; }

    CinematicEffect create(EffectRequest req, EffectsConfig cfg, long strikeId);
}
