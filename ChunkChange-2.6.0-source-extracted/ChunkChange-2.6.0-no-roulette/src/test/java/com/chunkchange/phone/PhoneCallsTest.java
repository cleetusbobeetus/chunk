package com.chunkchange.phone;

import com.chunkchange.game.TriggerEngine;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class PhoneCallsTest {
    private static TriggerEngine.LiveEvent gift(String id, long coins, boolean streakable, boolean end) {
        return new TriggerEngine.LiveEvent("gift", "viewer", "Lion", "", "", 1, streakable, end, id, "Viewer", coins);
    }

    @Test
    void thresholdIsAtLeastMinAndWaitsForStreakEnd() {
        assertFalse(PhoneCalls.qualifies(gift("a", 999, false, true), 1000));
        assertTrue(PhoneCalls.qualifies(gift("a", 1000, false, true), 1000));
        assertFalse(PhoneCalls.qualifies(gift("a", 5000, true, false), 1000));   // streak update
        assertTrue(PhoneCalls.qualifies(gift("a", 5000, true, true), 1000));     // streak final
        assertFalse(PhoneCalls.qualifies(new TriggerEngine.LiveEvent("chat", "v", "", "", "hi", 1, false, true, "x", "", 99999), 1000));
    }

    @Test
    void sameGiftShowsOnce() {
        long t = 5_000_000L;
        assertTrue(PhoneCalls.firstTime(gift("g1", 30000, false, true), t));
        assertFalse(PhoneCalls.firstTime(gift("g1", 30000, false, true), t + 50));
        assertTrue(PhoneCalls.firstTime(gift("g2", 30000, false, true), t + 60));
    }
}
