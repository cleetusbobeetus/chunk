package com.chunkchange.effects;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

import java.util.Map;

/**
 * Everything an effect needs to start.
 *
 * @param level    world the effect happens in
 * @param target   impact / centre point (block centre, feet height)
 * @param victim   player the effect is aimed at (may be null, e.g. /nuke at a looked-at block)
 * @param viewer   player whose camera is taken over (may be null = no cinematic camera)
 * @param label    viewer / gifter name shown in the world (already sanitised), "" for none
 * @param source   who asked: "command", "rng", "event", "test"...
 * @param params   per-request overrides (e.g. radius)
 * @param test     test mode: full visuals and sounds, but no block changes and no damage
 */
public record EffectRequest(ServerLevel level, Vec3 target, ServerPlayer victim, ServerPlayer viewer, String label,
                            String source, Map<String, String> params, boolean test) {

    public int intParam(String key, int def, int lo, int hi) {
        String v = params == null ? null : params.get(key);
        if (v == null || v.isBlank()) return def;
        try {
            return Math.max(lo, Math.min(hi, Integer.parseInt(v.trim())));
        } catch (NumberFormatException e) {
            return def;
        }
    }
}
