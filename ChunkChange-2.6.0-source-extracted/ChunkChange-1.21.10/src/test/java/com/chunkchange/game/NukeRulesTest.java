package com.chunkchange.game;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Nuke rules: every bought nuke runs, and the queue never drops a nuke. */
class NukeRulesTest {

    private static EventQueue queue(int inbox, int pending, int maxWait) {
        return new EventQueue(new EventQueue.Limits() {
            public int inboxCapacity() { return inbox; }
            public int pendingCapacity() { return pending; }
            public int maxPerTick() { return 100; }
            public double maxPerSecond() { return 1000; }
            public int minIntervalTicks(String id) { return 0; }
            public int maxWaitTicks() { return maxWait; }
        });
    }

    @Test
    void boughtNukesAreNeverCappedDroppedOrExpired() {
        // tiny caps on purpose; priority is how GameManager marks every nuke
        EventQueue q = queue(10, 5, 10);
        for (int i = 0; i < 300; i++) {
            assertTrue(q.submit(new EventQueue.Request("nuke", Map.of(), "tiktok:gift", "u", 0, true)), "nuke " + i + " accepted");
        }
        q.poll(0, r -> false);                                     // everything waits in pending
        assertEquals(300, q.pendingSize());
        int ran = 0;
        for (long t = 1000; t < 1000 + 20 * 60 && ran < 300; t++) ran += q.poll(t, r -> true).size();
        assertEquals(300, ran);
        assertEquals(0, q.droppedTotal());
    }

    @Test
    void gifttoNukeMappingIsUncappedAndIgnoresCooldown() {
        TriggerEngine.Mapping m = new TriggerEngine.Mapping("gift", "Galaxy", "nuke");
        m.maxRepeat = 10;
        m.cooldownSeconds = 60;
        TriggerEngine te = new TriggerEngine();
        int bought = 0;
        for (TriggerEngine.Fired f : te.handle(
                new TriggerEngine.LiveEvent("gift", "a", "Galaxy", "1", "", 200, true, true, "big"), List.of(m), 0)) {
            bought += f.times();
        }
        assertEquals(200, bought, "a 200-nuke purchase is never capped");
        bought = 0;
        for (TriggerEngine.Fired f : te.handle(
                new TriggerEngine.LiveEvent("gift", "a", "Galaxy", "1", "", 3, true, true, "again"), List.of(m), 1_000)) {
            bought += f.times();
        }
        assertEquals(3, bought, "the mapping cooldown does not drop a bought nuke");
    }

    @Test
    void giftToOtherEventStillUsesTheCap() {
        TriggerEngine.Mapping m = new TriggerEngine.Mapping("gift", "Rose", "lightning");
        m.maxRepeat = 10;
        int fired = 0;
        for (TriggerEngine.Fired f : new TriggerEngine().handle(
                new TriggerEngine.LiveEvent("gift", "a", "Rose", "1", "", 50, true, true, "x"), List.of(m), 0)) {
            fired += f.times();
        }
        assertEquals(10, fired, "non-nuke gift mappings keep their configured cap");
    }
}
