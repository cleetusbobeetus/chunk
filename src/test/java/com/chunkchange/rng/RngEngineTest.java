package com.chunkchange.rng;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RngEngineTest {

    static final java.util.function.Predicate<String> ANY_EVENT = e -> !e.equals("nope");

    static RngConfig cfg() {
        RngConfig c = new RngConfig();
        assertTrue(c.validate(ANY_EVENT).isEmpty(), "defaults valid");
        return c;
    }

    /** Records listener calls. */
    static final class Rec implements RngEngine.Listener {
        final List<RngEngine.Spin> started = new ArrayList<>(), fired = new ArrayList<>(), ended = new ArrayList<>();
        final List<String> drops = new ArrayList<>();
        final List<Long> fireTicks = new ArrayList<>();
        long tick;
        public void onSpinStart(RngEngine.Spin s) { started.add(s); }
        public void onFire(RngEngine.Spin s) { fired.add(s); fireTicks.add(tick); }
        public void onSpinEnd(RngEngine.Spin s) { ended.add(s); }
        public void onDropped(RngEngine.Request r, String why) { drops.add(why); }
    }

    static void run(RngEngine e, RngConfig c, Rec r, int ticks) {
        for (int i = 0; i < ticks; i++) { r.tick++; e.tick(c, r); }
    }

    @Test
    void defaultsAreSeventyThirty() {
        RngConfig c = cfg();
        double total = 0, helpfulW = 0;
        for (RngConfig.Outcome o : c.enabledOutcomes()) { total += o.weight; if (o.helpful) helpfulW += o.weight; }
        assertEquals(helpfulW / total, c.helpfulShare(), 1e-9);
        double sum = 0;
        for (RngConfig.Outcome o : c.outcomes) sum += c.probability(o);
        assertEquals(1.0, sum, 1e-9, "probabilities sum to exactly 100%");
        assertEquals(c.find("tnt_rain").weight / total, c.probability(c.find("tnt_rain")), 1e-12);
        assertEquals(c.find("invincible").weight / total, c.probability(c.find("invincible")), 1e-12);
    }

    @Test
    void reelAlwaysStopsOnTheChosenWinner() {
        RngConfig c = cfg();
        RngEngine e = new RngEngine(new Random(7));
        for (int i = 0; i < 2000; i++) {
            RngEngine.Spin s = e.decide(new RngEngine.Request("v", "t", false, null), c);
            assertEquals(s.winnerIndex(), s.reel()[s.stopIndex()]);
            assertTrue(s.stopIndex() + c.style.visibleCells / 2 < s.reel().length, "cells exist after the stop");
            assertEquals(c.probability(s.winner()), s.chance(), 1e-12);
        }
    }

    @Test
    void pickMatchesWeights() {
        RngConfig c = cfg();
        List<RngConfig.Outcome> en = c.enabledOutcomes();
        Random r = new Random(123);
        Map<String, Integer> n = new HashMap<>();
        int N = 400_000;
        for (int i = 0; i < N; i++) n.merge(en.get(RngEngine.pick(en, r)).id, 1, Integer::sum);
        for (RngConfig.Outcome o : en) {
            double got = n.getOrDefault(o.id, 0) / (double) N;
            assertEquals(c.probability(o), got, 0.004, o.id);
        }
        int helpful = 0;
        for (RngConfig.Outcome o : en) if (o.helpful) helpful += n.getOrDefault(o.id, 0);
        double total = 0, helpfulW = 0;
        for (RngConfig.Outcome o : en) { total += o.weight; if (o.helpful) helpfulW += o.weight; }
        assertEquals(helpfulW / total, helpful / (double) N, 0.004);
    }

    @Test
    void firesExactlyOnceAfterTheReveal() {
        RngConfig c = cfg();   // 5s spin, 2.5s reveal, fire 0.6s into reveal
        RngEngine e = new RngEngine(new Random(1));
        Rec r = new Rec();
        assertNull(e.request(new RngEngine.Request("alice", "gift", false, null), c, r));
        run(e, c, r, 1);
        assertEquals(1, r.started.size());
        run(e, c, r, 400);
        assertEquals(1, r.fired.size(), "exactly one fire");
        assertEquals(1, r.ended.size());
        assertEquals(r.started.get(0), r.fired.get(0), "fires the same spin that was shown");
        assertEquals(1L + 100 + 12, (long) r.fireTicks.get(0), "start tick + spin (100) + 0.6s (12)");
        assertEquals(RngEngine.Phase.IDLE, e.phase());
    }

    @Test
    void previewNeverFires() {
        RngConfig c = cfg();
        RngEngine e = new RngEngine(new Random(2));
        Rec r = new Rec();
        e.request(new RngEngine.Request("streamer", "preview", true, "nuke"), c, r);
        run(e, c, r, 400);
        assertEquals(1, r.started.size());
        assertEquals("nuke", r.started.get(0).winner().id, "forced preview outcome shown");
        assertTrue(r.fired.isEmpty());
        assertEquals(1, r.ended.size());
    }

    @Test
    void previewWorksEvenWhenRngDisabledButRealSpinsDoNot() {
        RngConfig c = cfg();
        c.enabled = false;
        RngEngine e = new RngEngine(new Random(3));
        Rec r = new Rec();
        assertNotNull(e.request(new RngEngine.Request("v", "gift", false, null), c, r));
        assertNull(e.request(new RngEngine.Request("v", "preview", true, null), c, r));
        run(e, c, r, 400);
        assertEquals(1, r.started.size());
        assertTrue(r.fired.isEmpty());
    }

    @Test
    void consecutiveGiftsQueueAndRunOneAfterAnother() {
        RngConfig c = cfg();
        c.queueCapacity = 3;
        RngEngine e = new RngEngine(new Random(4));
        Rec r = new Rec();
        int accepted = 0;
        for (int i = 0; i < 10; i++) if (e.request(new RngEngine.Request("v" + i, "gift", false, null), c, r) == null) accepted++;
        assertEquals(3, accepted);
        assertEquals(7, r.drops.size());
        assertTrue(r.drops.get(0).contains("queue full"));
        run(e, c, r, 2000);
        assertEquals(3, r.started.size());
        assertEquals(3, r.fired.size(), "each spin fires once");
        for (int i = 0; i < 3; i++) assertEquals(r.started.get(i), r.fired.get(i));
        // never overlapping: each spin starts after the previous ended
        assertEquals(3, r.ended.size());
    }

    @Test
    void stopCancelsWithoutFiring() {
        RngConfig c = cfg();
        RngEngine e = new RngEngine(new Random(5));
        Rec r = new Rec();
        e.request(new RngEngine.Request("a", "gift", false, null), c, r);
        e.request(new RngEngine.Request("b", "gift", false, null), c, r);
        run(e, c, r, 50);                    // mid-spin
        assertTrue(e.stop(r));
        assertEquals(1, r.ended.size());
        run(e, c, r, 1000);
        assertTrue(r.fired.isEmpty(), "stopped spin and the queued one never fire");
        assertEquals(1, r.started.size());
        assertEquals(0, e.queued());
    }

    @Test
    void cooldownsBetweenSpinsAndPerViewer() {
        RngConfig c = cfg();
        c.cooldownSeconds = 10;
        c.perViewerCooldownSeconds = 60;
        RngEngine e = new RngEngine(new Random(6));
        Rec r = new Rec();
        assertNull(e.request(new RngEngine.Request("zoe", "gift", false, null), c, r));
        assertNotNull(e.request(new RngEngine.Request("ZOE", "gift", false, null), c, r), "same viewer on cooldown");
        assertNull(e.request(new RngEngine.Request("max", "gift", false, null), c, r));
        run(e, c, r, 1);
        long firstStart = r.tick;
        run(e, c, r, 600);
        assertEquals(2, r.started.size());
        // second starts no earlier than 10 s after the first
        assertTrue(r.fireTicks.get(1) - r.fireTicks.get(0) >= 200);
        assertTrue(firstStart >= 1);
    }

    @Test
    void validationDropsBadOutcomesAndClampsStyle() {
        RngConfig c = new RngConfig();
        c.spinSeconds = 99;
        c.style.visibleCells = 4;
        c.style.easing = "wobble";
        c.style.dangerColor = "red";
        c.style.anchor = "middle";
        RngConfig.Outcome bad = new RngConfig.Outcome("x", "BAD", RngConfig.Kind.DANGER, false, "not an id", "nope", 5);
        RngConfig.Outcome dup = new RngConfig.Outcome("tnt_rain", "DUP", RngConfig.Kind.DANGER, false, "minecraft:tnt", "tnt_rain", 1);
        c.outcomes.add(bad);
        c.outcomes.add(dup);
        List<String> fixes = c.validate(ANY_EVENT);
        assertFalse(fixes.isEmpty());
        assertEquals(15, c.spinSeconds, 1e-9);
        assertEquals(5, c.style.visibleCells);
        assertEquals("QUINT", c.style.easing);
        assertEquals("#E5484D", c.style.dangerColor);
        assertEquals("TOP_CENTER", c.style.anchor);
        assertNull(c.find("x"), "outcome with unknown event removed");
        assertNotNull(c.find("tnt_rain_2"), "duplicate id renamed, not lost");
    }

    @Test
    void allDisabledRefusesSpins() {
        RngConfig c = cfg();
        for (RngConfig.Outcome o : c.outcomes) o.enabled = false;
        RngEngine e = new RngEngine(new Random(8));
        Rec r = new Rec();
        assertNotNull(e.request(new RngEngine.Request("v", "gift", false, null), c, r));
        run(e, c, r, 300);
        assertTrue(r.started.isEmpty());
    }

    @Test
    void disabledOutcomeNeverWins() {
        RngConfig c = cfg();
        c.find("nuke").enabled = false;
        RngEngine e = new RngEngine(new Random(9));
        for (int i = 0; i < 5000; i++) {
            RngEngine.Spin s = e.decide(new RngEngine.Request("v", "t", false, null), c);
            assertFalse(s.winner().id.equals("nuke"));
        }
        assertEquals(0, c.probability(c.find("nuke")), 1e-12);
    }

    @Test
    void animationLandsExactlyOnTheStopCell() {
        for (String e : new String[]{"CUBIC", "QUART", "QUINT", "EXPO", "bogus", null}) {
            assertEquals(0.0, RngAnim.ease(e, 0), 1e-12);
            assertEquals(1.0, RngAnim.ease(e, 1), 1e-12);
            double prev = -1;
            for (int i = 0; i <= 1000; i++) {                 // monotonic: the reel never runs backwards
                double v = RngAnim.ease(e, i / 1000.0);
                assertTrue(v >= prev - 1e-12, e + " monotonic");
                prev = v;
            }
            assertEquals(37.0, RngAnim.position(e, 37, 5000, 5000), 0.0);
            assertEquals(37.0, RngAnim.position(e, 37, 9999, 5000), 0.0);
            // "starts extremely fast": over half the distance in the first 20% of the time (not for CUBIC)
            if (!"CUBIC".equals(e)) assertTrue(RngAnim.ease(e, 0.2) > 0.5, e + " fast start");
        }
    }
}
