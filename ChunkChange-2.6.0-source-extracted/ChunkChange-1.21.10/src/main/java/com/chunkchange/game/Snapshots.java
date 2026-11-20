package com.chunkchange.game;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunkSection;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Remembers what chunk sections looked like before ChunkChange first edited them, so "chunk_restore"
 * can put a chunk back (an undo, not real world-generation). LRU-capped by number of chunks.
 */
public final class Snapshots {
    public record Key(ServerLevel level, int cx, int cz) {}

    private static final LinkedHashMap<Key, Map<Integer, BlockState[]>> DATA = new LinkedHashMap<>(16, 0.75f, true);
    private static int maxChunks = 18;

    private Snapshots() {}

    public static void setMaxChunks(int n) { maxChunks = Math.max(0, n); trim(); }

    /** Save the section's states if this chunk/section has no snapshot yet. Server thread only. */
    public static void captureIfAbsent(ServerLevel level, int cx, int cz, int sectionIndex, LevelChunkSection section) {
        if (maxChunks <= 0) return;
        Map<Integer, BlockState[]> sections = DATA.computeIfAbsent(new Key(level, cx, cz), k -> new HashMap<>());
        if (sections.containsKey(sectionIndex)) return;
        BlockState[] states = new BlockState[4096];
        for (int y = 0; y < 16; y++)
            for (int z = 0; z < 16; z++)
                for (int x = 0; x < 16; x++)
                    states[(y << 8) | (z << 4) | x] = section.getBlockState(x, y, z);
        sections.put(sectionIndex, states);
        trim();
    }

    private static void trim() {
        while (DATA.size() > maxChunks) {
            Key eldest = DATA.keySet().iterator().next();
            DATA.remove(eldest);
        }
    }

    /** Remove and return the snapshot for a chunk (null if none). */
    public static Map<Integer, BlockState[]> take(ServerLevel level, int cx, int cz) {
        return DATA.remove(new Key(level, cx, cz));
    }

    public static boolean has(ServerLevel level, int cx, int cz) { return DATA.containsKey(new Key(level, cx, cz)); }
    public static int size() { return DATA.size(); }
    public static void clear() { DATA.clear(); }
}
