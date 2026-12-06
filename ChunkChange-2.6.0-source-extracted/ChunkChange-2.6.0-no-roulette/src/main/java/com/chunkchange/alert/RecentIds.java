package com.chunkchange.alert;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Bounded "seen recently" set for event message ids (TikFinity msgId). A re-delivered event with the same id
 * inside the window is ignored; different ids (legitimate repeat gifts) always pass. Thread-safe, pure.
 */
public final class RecentIds {
    private final int max;
    private final long ttlMs;
    private final LinkedHashMap<String, Long> seen = new LinkedHashMap<>(256, 0.75f, false) {
        @Override protected boolean removeEldestEntry(Map.Entry<String, Long> e) { return size() > max; }
    };

    public RecentIds(int max, long ttlMs) { this.max = max; this.ttlMs = ttlMs; }

    /** @return true the first time an id is seen (within the window); always true for blank ids. */
    public synchronized boolean firstTime(String id, long nowMs) {
        if (id == null || id.isBlank()) return true;
        Long at = seen.get(id);
        if (at != null && nowMs - at < ttlMs) return false;
        seen.remove(id);
        seen.put(id, nowMs);
        return true;
    }

    public synchronized int size() { return seen.size(); }

    /** Shared instance for command-delivered events (rng spin / chunkchange run ... msgid=). */
    public static final RecentIds COMMANDS = new RecentIds(5000, 10 * 60_000L);
}
