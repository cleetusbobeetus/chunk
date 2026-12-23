package com.chunkchange.game;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Owner 2026-12-09: no summon shows "FAILED"; every one eventually goes through. */
class SummonRetryTest {

    @Test
    void summonsAndDisastersAreNeverDropped() {
        for (String id : new String[]{"nuke", "jenny", "goku", "ender_dragon", "wither_storm", "black_hole", "spawn_wardens", "spawn_withers", "spawn_hostiles", "tnt_rain"})
            assertTrue(GameManager.neverDropped(id), id);
        assertFalse(GameManager.neverDropped("heal"));
        assertFalse(GameManager.neverDropped(null));
    }

    @Test
    void failuresThatWaitingFixesAreRetried() {
        for (String why : new String[]{"FAIL: boss limit reached (2 active)", "FAIL: limit reached for warden", "FAIL: no space to spawn",
                "FAIL: no living target player", "FAIL: protected: spawn", "FAIL: could not apply"})
            assertTrue(GameManager.retryable(why, 0), why);
        assertTrue(GameManager.retryable("FAIL: boss limit reached (2 active)", GameManager.MAX_TRIES - 1));
        assertFalse(GameManager.retryable("FAIL: boss limit reached (2 active)", GameManager.MAX_TRIES), "gives up after 10 minutes");
        assertTrue(GameManager.MAX_TRIES * GameManager.RETRY_TICKS >= 20 * 60 * 10, "keeps trying for at least 10 minutes");
    }

    @Test
    void failuresWaitingCannotFixShowAtOnce() {
        assertFalse(GameManager.retryable("OK: spawned 1 goku", 0));
        assertFalse(GameManager.retryable("FAIL: Goku is disabled in the event settings", 0));
        assertFalse(GameManager.retryable("FAIL: the Wither Storm mod is not on this server", 0));
        assertFalse(GameManager.retryable("FAIL: unknown disaster", 0));
        assertTrue(GameManager.retryable("FAIL: internal error: NullPointerException", 2));
        assertFalse(GameManager.retryable("FAIL: internal error: NullPointerException", 3), "a crash is not retried for 10 minutes");
    }
}
