package com.chunkchange.game;

import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** A gift a viewer paid for is never dropped for age or a full pending list (perf audit 2026-12-19). */
class PaidQueueTest {
    static EventQueue queue(int pending, int maxWait) {
        return new EventQueue(new EventQueue.Limits() {
            public int inboxCapacity() { return 10_000; }
            public int pendingCapacity() { return pending; }
            public int maxPerTick() { return 100; }
            public double maxPerSecond() { return 1000; }
            public int minIntervalTicks(String id) { return 0; }
            public int maxWaitTicks() { return maxWait; }
            public boolean keep(EventQueue.Request r) { return r.params().containsKey("_att"); }
        });
    }
    static EventQueue.Request paid(String id) { return new EventQueue.Request(id, Map.of("_att", "7"), "command", "viewer"); }
    static EventQueue.Request free(String id) { return new EventQueue.Request(id, Map.of(), "command", "streamer"); }

    @Test
    void paidGiftsSurviveALongPause() {
        EventQueue q = queue(200, 20 * 120);
        for (int i = 0; i < 5; i++) { q.submit(paid("god_kit")); q.submit(free("heal")); }
        q.setPaused(true);
        q.poll(0, r -> true);
        q.setPaused(false);
        int ran = q.poll(20 * 300, r -> true).size();        // resumed 5 minutes later
        assertEquals(5, ran, "the 5 paid kits still run");
        assertEquals(5, q.dropped(EventQueue.Drop.EXPIRED), "the unpaid ones expire as before");
    }

    @Test
    void paidGiftsSurviveAFullPendingList() {
        EventQueue q = queue(3, 0);
        q.setPaused(true);
        for (int i = 0; i < 10; i++) q.submit(free("heal"));
        for (int i = 0; i < 10; i++) q.submit(paid("cheap_kit"));
        q.poll(0, r -> true);
        assertEquals(13, q.pendingSize());
        assertEquals(7, q.dropped(EventQueue.Drop.PENDING_FULL));
    }
}
