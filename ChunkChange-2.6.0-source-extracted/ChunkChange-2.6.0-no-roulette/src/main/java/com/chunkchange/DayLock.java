package com.chunkchange;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.GameRules;

/**
 * Keeps the overworld at daytime with clear weather (config: alwaysDayClear). Checked once a second, so it
 * survives server restarts and WorldRegen resets (a fresh level.dat gets the rules re-applied within 1 s).
 * Only touches time/weather/the two game rules: no chunk, gift or player changes.
 */
public final class DayLock {
    private static final long DAY = 1000;   // morning
    private DayLock() {}

    public static void tick(MinecraftServer server) {
        if (server.getTickCount() % 20 != 0) return;
        ConfigData cfg = ChunkChangeConfig.get();
        if (cfg == null || !cfg.alwaysDayClear) return;
        ServerLevel level = server.overworld();
        if (level == null) return;
        GameRules rules = level.getGameRules();
        if (rules.getBoolean(GameRules.RULE_DAYLIGHT)) rules.getRule(GameRules.RULE_DAYLIGHT).set(false, server);
        if (rules.getBoolean(GameRules.RULE_WEATHER_CYCLE)) rules.getRule(GameRules.RULE_WEATHER_CYCLE).set(false, server);
        long t = level.getDayTime() % 24000;
        if (t > 11000 && t < 23500 || t < 0) level.setDayTime(level.getDayTime() - t + 24000 + DAY);   // night/dusk -> next morning
        if (level.isRaining() || level.isThundering()) level.setWeatherParameters(1_000_000, 0, false, false);
    }
}
