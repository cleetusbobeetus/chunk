package com.chunkchange;

import java.util.HashMap;
import java.util.Map;

/** Per-event global cooldowns measured in server ticks. Pure Java (unit-tested). */
public final class Cooldowns {
    private final Map<String, Long> readyAt = new HashMap<>();

    /** @return ticks still remaining (0 = ready). */
    public long remaining(String event, long nowTick) {
        Long r = readyAt.get(event);
        return r == null ? 0 : Math.max(0, r - nowTick);
    }

    public void use(String event, long nowTick, int cooldownSeconds) {
        if (cooldownSeconds <= 0) { readyAt.remove(event); return; }
        readyAt.put(event, nowTick + cooldownSeconds * 20L);
    }

    public void clear() { readyAt.clear(); }
}
