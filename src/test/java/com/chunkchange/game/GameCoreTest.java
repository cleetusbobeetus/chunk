package com.chunkchange.game;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GameCoreTest {

    static EventQueue.Limits limits(int inbox, int pending, int perTick, double perSec, Map<String, Integer> interval, int maxWait) {
        return new EventQueue.Limits() {
            public int inboxCapacity() { return inbox; }
            public int pendingCapacity() { return pending; }
            public int maxPerTick() { return perTick; }
            public double maxPerSecond() { return perSec; }
            public int minIntervalTicks(String id) { return interval.getOrDefault(id, 0); }
            public int maxWaitTicks() { return maxWait; }
        };
    }

    static EventQueue.Request req(String id) { return new EventQueue.Request(id, Map.of(), "test", "u"); }

    // ------------------------------------------------------------- queue
    @Test
    void queueIsBoundedAndCountsDrops() {
        EventQueue q = new EventQueue(limits(10, 5, 100, 1000, Map.of(), 0));
        int accepted = 0;
        for (int i = 0; i < 50; i++) if (q.submit(req("lightning"))) accepted++;
        assertEquals(10, accepted);
        assertEquals(40, q.dropped(EventQueue.Drop.INBOX_FULL));
        q.setPaused(true);
        q.poll(0, r -> true);
        assertEquals(5, q.pendingSize(), "pending capacity respected");
        assertEquals(5, q.dropped(EventQueue.Drop.PENDING_FULL));
    }

    @Test
    void globalRateLimit() {
        EventQueue q = new EventQueue(limits(1000, 1000, 100, 4, Map.of(), 0));
        for (int i = 0; i < 100; i++) q.submit(req("e" + i));
        int ran = 0;
        for (long t = 0; t < 20 * 10; t++) ran += q.poll(t, r -> true).size();   // 10 seconds
        // 4 burst + 4/s * ~10s
        assertTrue(ran >= 40 && ran <= 45, "ran " + ran);
    }

    @Test
    void perEventCooldownDropsSpam() {
        EventQueue q = new EventQueue(limits(1000, 1000, 100, 1000, Map.of("nuke", 200), 0));
        for (int i = 0; i < 10; i++) q.submit(req("nuke"));
        List<EventQueue.Request> first = q.poll(0, r -> true);
        assertEquals(1, first.size());
        assertEquals(9, q.dropped(EventQueue.Drop.COOLDOWN));
        q.submit(req("nuke"));
        assertEquals(0, q.poll(100, r -> true).size());
        q.submit(req("nuke"));
        assertEquals(1, q.poll(200, r -> true).size());
    }

    @Test
    void disasterGateMakesEventsWaitNotDrop() {
        EventQueue q = new EventQueue(limits(100, 100, 100, 1000, Map.of(), 0));
        q.submit(req("meteor_shower"));
        q.submit(req("lightning"));
        boolean[] busy = {true};
        List<EventQueue.Request> got = q.poll(0, r -> !(busy[0] && r.eventId().equals("meteor_shower")));
        assertEquals(1, got.size());
        assertEquals("lightning", got.get(0).eventId());
        assertEquals(1, q.pendingSize());
        busy[0] = false;
        assertEquals("meteor_shower", q.poll(1, r -> true).get(0).eventId());
    }

    @Test
    void delayedRequestsAndExpiry() {
        EventQueue q = new EventQueue(limits(100, 100, 100, 1000, Map.of(), 100));
        q.submit(new EventQueue.Request("nuke", Map.of(), "seq", "", 60));
        assertEquals(0, q.poll(0, r -> true).size());
        assertEquals(0, q.poll(59, r -> true).size());
        assertEquals(1, q.poll(60, r -> true).size());
        q.submit(req("tnt_rain"));
        assertEquals(0, q.poll(61, r -> false).size());       // blocked
        q.poll(400, r -> false);
        assertEquals(1, q.dropped(EventQueue.Drop.EXPIRED));
        assertEquals(0, q.pendingSize());
    }

    @Test
    void pauseAndClear() {
        EventQueue q = new EventQueue(limits(100, 100, 100, 1000, Map.of(), 0));
        q.setPaused(true);
        q.submit(req("a"));
        assertEquals(0, q.poll(0, r -> true).size());
        assertEquals(1, q.pendingSize());
        q.clear();
        q.setPaused(false);
        assertEquals(0, q.poll(1, r -> true).size());
    }

    /** Simulated load: 8 threads x 25,000 submissions while the "server thread" polls. */
    @Test
    void concurrentLoadStaysBounded() throws Exception {
        EventQueue q = new EventQueue(limits(2000, 200, 4, 8, Map.of(), 2400));
        int threads = 8, each = 25_000;
        CountDownLatch start = new CountDownLatch(1), done = new CountDownLatch(threads);
        AtomicInteger accepted = new AtomicInteger();
        for (int t = 0; t < threads; t++) {
            int id = t;
            new Thread(() -> {
                try {
                    start.await();
                    for (int i = 0; i < each; i++) if (q.submit(req("e" + (i % 30)))) accepted.incrementAndGet();
                } catch (InterruptedException ignored) {
                } finally { done.countDown(); }
            }, "load-" + id).start();
        }
        start.countDown();
        long tick = 0;
        int executed = 0, maxPending = 0;
        long t0 = System.nanoTime();
        while (done.getCount() > 0 || q.inboxSize() > 0) {
            executed += q.poll(tick++, r -> true).size();
            maxPending = Math.max(maxPending, q.pendingSize());
            assertTrue(q.inboxSize() <= 2000 + threads, "inbox counter may overshoot by at most one in-flight submit per thread");
        }
        double ms = (System.nanoTime() - t0) / 1e6;
        assertTrue(maxPending <= 200);
        assertEquals(threads * each, q.submittedCount());
        long accounted = executed + q.pendingSize() + q.droppedTotal();
        assertEquals((long) threads * each, accounted, "every submission is executed, pending or counted as dropped");
        assertTrue(ms < 10_000, "poll loop stayed fast: " + ms + " ms");
        System.out.println("load test: " + threads * each + " submissions, accepted " + accepted + ", executed "
                + executed + ", dropped " + q.droppedTotal() + ", maxPending " + maxPending + ", " + (int) ms + " ms");
    }

    // ------------------------------------------------------------- triggers
    static final String ROSE_STREAK_MID = "{\"event\":\"gift\",\"data\":{\"uniqueId\":\"alice\",\"giftName\":\"Rose\",\"giftId\":5655,\"repeatCount\":3,\"repeatEnd\":false,\"giftType\":1,\"msgId\":\"m1\"}}";
    static final String ROSE_STREAK_END = "{\"event\":\"gift\",\"data\":{\"uniqueId\":\"alice\",\"giftName\":\"Rose\",\"giftId\":5655,\"repeatCount\":5,\"repeatEnd\":true,\"giftType\":1,\"msgId\":\"m1\"}}";

    @Test
    void parsesTikFinityPayloads() {
        TriggerEngine.LiveEvent g = TriggerEngine.fromTikFinityJson(ROSE_STREAK_END);
        assertNotNull(g);
        assertEquals("gift", g.type());
        assertEquals("Rose", g.giftName());
        assertEquals("5655", g.giftId());
        assertEquals(5, g.count());
        assertTrue(g.streakable() && g.streakEnd());
        TriggerEngine.LiveEvent c = TriggerEngine.fromTikFinityJson("{\"event\":\"chat\",\"data\":{\"uniqueId\":\"bob\",\"comment\":\"!lava now\"}}");
        assertEquals("chat", c.type());
        assertEquals("!lava now", c.text());
        TriggerEngine.LiveEvent l = TriggerEngine.fromTikFinityJson("{\"event\":\"like\",\"data\":{\"likeCount\":15}}");
        assertEquals(15, l.count());
        assertEquals("subscribe", TriggerEngine.fromTikFinityJson("{\"event\":\"subscribe\",\"data\":{}}").type());
        assertNull(TriggerEngine.fromTikFinityJson("{\"event\":\"roomUser\",\"data\":{}}"));
        assertNull(TriggerEngine.fromTikFinityJson("not json"));
        assertNull(TriggerEngine.fromTikFinityJson("[1,2]"));
    }

    @Test
    void giftStreaksFireOnlyAtEndWithRepeatCount() {
        TriggerEngine te = new TriggerEngine();
        List<TriggerEngine.Mapping> maps = List.of(new TriggerEngine.Mapping("gift", "rose", "spawn_hostiles"));
        assertTrue(te.handle(TriggerEngine.fromTikFinityJson(ROSE_STREAK_MID), maps, 0).isEmpty());
        List<TriggerEngine.Fired> f = te.handle(TriggerEngine.fromTikFinityJson(ROSE_STREAK_END), maps, 1);
        assertEquals(1, f.size());
        assertEquals(5, f.get(0).times());
        assertTrue(te.handle(TriggerEngine.fromTikFinityJson(ROSE_STREAK_END), maps, 2).isEmpty(), "duplicate msg ignored");
    }

    @Test
    void giftStreakMinimumAndGiftIdMatch() {
        TriggerEngine te = new TriggerEngine();
        TriggerEngine.Mapping m = new TriggerEngine.Mapping("gift_streak", "5655", "nuke");
        m.minCount = 10;
        TriggerEngine.LiveEvent five = new TriggerEngine.LiveEvent("gift", "a", "Rose", "5655", "", 5, true, true, "x1");
        TriggerEngine.LiveEvent ten = new TriggerEngine.LiveEvent("gift", "a", "Rose", "5655", "", 10, true, true, "x2");
        assertTrue(te.handle(five, List.of(m), 0).isEmpty());
        assertEquals(1, te.handle(ten, List.of(m), 0).size());
    }

    @Test
    void likeMilestones() {
        TriggerEngine te = new TriggerEngine();
        TriggerEngine.Mapping m = new TriggerEngine.Mapping("like", "", "launch");
        m.everyN = 50;
        int fired = 0;
        for (int i = 0; i < 30; i++) {           // 30 x 15 likes = 450 -> 9 milestones
            for (TriggerEngine.Fired f : te.handle(new TriggerEngine.LiveEvent("like", "u", "", "", "", 15, false, true, ""), List.of(m), i))
                fired += f.times();
        }
        assertEquals(9, fired);
        List<TriggerEngine.Fired> big = te.handle(new TriggerEngine.LiveEvent("like", "u", "", "", "", 150, false, true, ""), List.of(m), 99);
        assertEquals(3, big.get(0).times(), "150 likes crossing 3 milestones");
    }

    @Test
    void cooldownsChatCommandsAndSimpleTypes() {
        TriggerEngine te = new TriggerEngine();
        TriggerEngine.Mapping follow = new TriggerEngine.Mapping("follow", "", "blindness");
        follow.cooldownSeconds = 10;
        TriggerEngine.Mapping cmd = new TriggerEngine.Mapping("command", "lava", "lava_chunk");
        TriggerEngine.Mapping chat = new TriggerEngine.Mapping("chat", "boom", "lightning");
        TriggerEngine.Mapping share = new TriggerEngine.Mapping("share", "*", "levitation");
        List<TriggerEngine.Mapping> maps = List.of(follow, cmd, chat, share);
        TriggerEngine.LiveEvent fol = new TriggerEngine.LiveEvent("follow", "a", "", "", "", 1, false, true, "");
        assertEquals(1, te.handle(fol, maps, 0).size());
        assertEquals(0, te.handle(fol, maps, 5_000).size(), "cooldown");
        assertEquals(1, te.handle(fol, maps, 10_000).size());
        assertEquals("lava_chunk", te.handle(new TriggerEngine.LiveEvent("chat", "b", "", "", "!LAVA please", 1, false, true, ""), maps, 0).get(0).mapping().event);
        assertEquals(0, te.handle(new TriggerEngine.LiveEvent("chat", "b", "", "", "lava!", 1, false, true, ""), maps, 0).size());
        assertEquals("lightning", te.handle(new TriggerEngine.LiveEvent("chat", "b", "", "", "go BOOM", 1, false, true, ""), maps, 0).get(0).mapping().event);
        assertEquals(1, te.handle(new TriggerEngine.LiveEvent("share", "b", "", "", "", 1, false, true, ""), maps, 0).size());
        TriggerEngine.Mapping nukeGift = new TriggerEngine.Mapping("gift", "Galaxy", "nuke");
        nukeGift.maxRepeat = 10;
        nukeGift.cooldownSeconds = 60;
        int bought = 0;
        for (TriggerEngine.Fired f : te.handle(new TriggerEngine.LiveEvent("gift", "a", "Galaxy", "1", "", 200, true, true, "big"), List.of(nukeGift), 0))
            bought += f.times();
        assertEquals(200, bought, "a 200-nuke purchase is never capped");
        bought = 0;
        for (TriggerEngine.Fired f : te.handle(new TriggerEngine.LiveEvent("gift", "a", "Galaxy", "1", "", 3, true, true, "again"), List.of(nukeGift), 1_000))
            bought += f.times();
        assertEquals(3, bought, "mapping cooldown does not drop nuke purchases");
        TriggerEngine.Mapping off = new TriggerEngine.Mapping("share", "", "nuke");
        off.enabled = false;
        assertEquals(0, te.handle(new TriggerEngine.LiveEvent("share", "b", "", "", "", 1, false, true, ""), List.of(off), 0).size());
    }

    // ------------------------------------------------------------- chaos
    @Test
    void chaosMeterFillsDecaysAndCoolsDown() {
        Chaos.Meter m = new Chaos.Meter();
        assertFalse(m.add(60, 100, 0, 30));
        m.decay(10, 2);
        assertEquals(40, m.value(), 1e-9);
        assertTrue(m.add(60, 100, 1000, 30));
        assertEquals(0, m.value(), 1e-9);
        assertFalse(m.add(500, 100, 2000, 30), "cooldown after explosion");
        assertEquals(0, m.value(), 1e-9);
        assertTrue(m.add(100, 100, 31_001, 30));
    }

    @Test
    void chaosTugOfWarFiresEitherSideAndDecaysToMiddle() {
        Chaos.Meter m = new Chaos.Meter();
        assertEquals(Chaos.Meter.NONE, m.shift(-60, 100, 0, 30));
        assertEquals(-60, m.value(), 1e-9);
        assertEquals(Chaos.Meter.NONE, m.shift(50, 100, 0, 30));          // back toward the middle
        assertEquals(-10, m.value(), 1e-9);
        m.decay(5, 1);                                                     // negative side drifts up toward 0
        assertEquals(-5, m.value(), 1e-9);
        assertEquals(Chaos.Meter.CALM_FULL, m.shift(-100, 100, 1000, 30)); // calm side full: ALL CLEAR
        assertEquals(0, m.value(), 1e-9);
        assertEquals(Chaos.Meter.NONE, m.shift(500, 100, 2000, 30), "cooldown ignores input");
        assertEquals(Chaos.Meter.CHAOS_FULL, m.shift(100, 100, 31_001, 30)); // chaos side full: WITHER STORM
        assertEquals(0, m.value(), 1e-9);
    }

    @Test
    void helpfulEventsAreNeverChaosAndBlackHoleIsInTheCatalog() {
        assertTrue(Chaos.HELPFUL.contains("heal"));
        assertFalse(Chaos.HELPFUL.contains("nuke"));
        assertTrue(EventCatalog.exists("black_hole"));
        assertTrue(EventCatalog.exists("wither_storm"));
        assertEquals("wither_storm", new EventsConfig().chaosEvent);
        assertEquals("clear_mobs", new EventsConfig().calmEvent);
    }

    @Test
    void rouletteRespectsWeightsAndFilter() {
        Map<String, Integer> w = new HashMap<>();
        w.put("a", 1);
        w.put("b", 3);
        w.put("c", 0);
        Random r = new Random(42);
        Map<String, Integer> counts = new HashMap<>();
        for (int i = 0; i < 40_000; i++) counts.merge(Chaos.roulette(w, k -> true, r), 1, Integer::sum);
        assertNull(counts.get("c"));
        double ratio = counts.get("b") / (double) counts.get("a");
        assertTrue(ratio > 2.7 && ratio < 3.3, "ratio " + ratio);
        assertEquals("a", Chaos.roulette(w, k -> !k.equals("b"), r));
        assertNull(Chaos.roulette(w, k -> false, r));
    }

    @Test
    void combosNeedOrderAndWindowAndFireOnce() {
        Chaos.ComboDetector d = new Chaos.ComboDetector();
        List<Chaos.ComboRule> rules = List.of(new Chaos.ComboRule("Storm", List.of("lightning", "levitation"), 10, "gravity_chaos"));
        assertTrue(d.record("levitation", 0, rules).isEmpty(), "wrong order");
        assertTrue(d.record("lightning", 1000, rules).isEmpty());
        assertEquals(1, d.record("levitation", 5000, rules).size());
        assertTrue(d.record("levitation", 6000, rules).isEmpty(), "consumed");
        d.record("lightning", 20_000, rules);
        assertTrue(d.record("levitation", 31_000, rules).isEmpty(), "outside window");
    }

    // ------------------------------------------------------------- survival + config
    @Test
    void survivalTracking() {
        SurvivalStats s = new SurvivalStats();
        s.challengeDisasters = 2;
        s.onJoin("Zane", 0);
        s.onDisasterStart(List.of("Zane"));
        assertTrue(s.onDisasterEnd(List.of("Zane"), 10_000).isEmpty());
        s.onDisasterStart(List.of("Zane"));
        assertEquals(List.of("Zane"), s.onDisasterEnd(List.of("Zane"), 20_000));
        s.onDisasterStart(List.of("Zane"));
        s.onDeath("Zane", 60_000);
        assertTrue(s.onDisasterEnd(List.of("Zane"), 61_000).isEmpty());
        SurvivalStats.Player p = s.view("zane");
        assertEquals(1, p.deaths);
        assertEquals(60, p.bestStreakSeconds);
        assertEquals(2, p.disastersSurvived);
        assertEquals(1, p.challengesCompleted);
        assertEquals(5, p.currentStreakSeconds(65_000));
    }

    @Test
    void eventsConfigValidation() {
        EventsConfig c = new EventsConfig();
        assertTrue(c.validate().isEmpty(), "defaults are valid: " + c.validate());
        for (EventCatalog.Def d : EventCatalog.all()) assertTrue(c.isEnabled(d.id()));
        c.mappings.add(new TriggerEngine.Mapping("gift", "x", "not_an_event"));
        c.mappings.add(new TriggerEngine.Mapping("dance", "x", "nuke"));
        c.maxEventsPerTick = 0;
        c.chaosEvent = "nope";
        c.tikfinityUrl = "ws://evil.example.com/";
        c.roulette.put("bogus", 5);
        c.sequences.put("bad", new ArrayList<>(List.of(new Chaos.Step("nope", 1), new Chaos.Step("nuke", -5))));
        List<String> fixes = c.validate();
        assertFalse(fixes.isEmpty());
        assertEquals(EventsConfig.defaultMappings().size(), c.mappings.size());
        assertEquals(1, c.maxEventsPerTick);
        assertEquals("roulette", c.chaosEvent);
        assertEquals("ws://127.0.0.1:21213/", c.tikfinityUrl);
        assertFalse(c.roulette.containsKey("bogus"));
        assertEquals(1, c.sequences.get("bad").size());
        assertEquals(0, c.sequences.get("bad").get(0).delaySeconds, 1e-9);
    }

    @Test
    void catalogIsConsistent() {
        assertTrue(EventCatalog.all().size() >= 38);
        for (String id : Chaos.defaultRoulette().keySet()) assertTrue(EventCatalog.get(id).disaster(), id);
        for (List<Chaos.Step> seq : Chaos.defaultSequences().values()) for (Chaos.Step s : seq) assertTrue(EventCatalog.exists(s.event));
        for (Chaos.ComboRule r : Chaos.defaultCombos()) assertTrue(EventCatalog.exists(r.then));
        assertEquals("6", EventCatalog.get("lava_chunk").param(Map.of(), "below"));
        assertEquals("9", EventCatalog.get("lava_chunk").param(Map.of("below", "9"), "below"));
    }

    @Test
    void paidNukesAreNeverDroppedByCapacityExpiryOrCooldown() {
        // tiny caps on purpose: 10 inbox, 5 pending, 2 min-wait of 10 ticks
        EventQueue q = new EventQueue(limits(10, 5, 100, 1000, Map.of("nuke", 200), 10));
        for (int i = 0; i < 300; i++) {
            assertTrue(q.submit(new EventQueue.Request("nuke", Map.of(), "chat", "u", 0, true)), "nuke " + i + " accepted");
        }
        q.poll(0, r -> false);                                   // drain inbox into pending, nothing may start yet
        assertEquals(300, q.pendingSize());
        int ran = 0;
        for (long t = 1000; t < 1000 + 20 * 60 && ran < 300; t++) ran += q.poll(t, r -> true).size();
        assertEquals(300, ran);
        assertEquals(0, q.droppedTotal());
    }

    @Test
    void priorityRequestsIgnoreCooldownRateAndExpiryButRespectGate() {
        EventQueue q = new EventQueue(limits(10, 1, 100, 0.1, Map.of("nuke", 100000), 10));
        q.submit(req("nuke"));
        assertEquals(1, q.poll(0, r -> true).size());            // uses the only rate token + starts cooldown
        q.addPriority(new EventQueue.Request("nuke", Map.of(), "rng", "v", 0, true), 1);
        q.addPriority(new EventQueue.Request("tnt_rain", Map.of(), "rng", "v", 0, true), 1);
        assertEquals(0, q.poll(2, r -> false).size(), "waits for the disaster gate");
        List<EventQueue.Request> got = q.poll(500, r -> true);    // long past maxWait: still not expired
        assertEquals(2, got.size());
        assertEquals(0, q.dropped(EventQueue.Drop.EXPIRED));
        assertEquals(0, q.dropped(EventQueue.Drop.COOLDOWN));
    }
}
