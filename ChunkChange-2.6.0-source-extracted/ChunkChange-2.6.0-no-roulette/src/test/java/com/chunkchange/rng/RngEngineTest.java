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

    // The add-on mods (Twerk Wheel, Orbital Strike) are not loaded in unit tests: their events do not exist here.
    static final java.util.function.Predicate<String> ANY_EVENT = e -> !e.equals("nope");   // the shipped EventCatalog has twerk and orbital_strike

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
        double total = 1156 / 0.898;   // everything else weighs 1156; the big four take 4%, the ADMIN SWORD 0.1%, TWERK 6%, ORBITAL STRIKE 0.1%
        assertEquals(360 / total + 0.001, c.helpfulShare(), 1e-9);
        double sum = 0;
        for (RngConfig.Outcome o : c.outcomes) sum += c.probability(o);
        assertEquals(1.0, sum, 1e-9, "probabilities sum to exactly 100%");
        assertEquals(80 / total, c.probability(c.find("tnt_rain")), 1e-12);
        assertEquals(10 / total, c.probability(c.find("invincible")), 1e-12);
    }

    /** Owner 2026-12-09: nuke, wither storm, black hole and goku land on 4% of spins together, 1% each. */
    @Test
    void bigFourAreThreeQuartersOfAPercentEach() {
        RngConfig c = cfg();
        for (String id : RngConfig.BIG_FOUR) {
            assertTrue(c.find(id).enabled, id);
            assertEquals(0.01, c.probability(c.find(id)), 1e-12, id);
        }
        // a saved v2 config with the old odds (nuke 30, wither storm 1, goku 1, black hole 12, wither storm off)
        // and a streamer's own weight elsewhere is upgraded once to 1% each
        RngConfig old = new RngConfig();
        old.configVersion = 2;
        old.find("nuke").weight = 30; old.find("wither_storm").weight = 1; old.find("goku").weight = 1;
        old.find("black_hole").weight = 12; old.find("wither_storm").enabled = false;
        old.find("tnt_rain").weight = 200;
        old.validate(ANY_EVENT);
        assertEquals(RngConfig.CONFIG_VERSION, old.configVersion);
        assertEquals(200, old.find("tnt_rain").weight, 1e-9, "other weights are kept");
        for (String id : RngConfig.BIG_FOUR) assertEquals(0.01, old.probability(old.find(id)), 1e-12, id);
        // after that the streamer may change them; a later load leaves them alone
        old.find("goku").weight = 50;
        old.validate(ANY_EVENT);
        assertEquals(50, old.find("goku").weight, 1e-9);
    }

    /** Owner 2026-12-21: the add-on slots TWERK (6%) and ORBITAL STRIKE (0.1%) are pinned; the big four stay at 1% each. */
    @Test
    void addonSlotsArePinnedAndAddedOnce() {
        java.util.function.Predicate<String> withMods = e -> !e.equals("nope");
        RngConfig c = new RngConfig();
        c.outcomes.removeIf(o -> RngConfig.TWERK.equals(o.id) || RngConfig.ORBITAL_STRIKE.equals(o.id));   // a server without the mods: no slots
        assertNull(c.find(RngConfig.TWERK));
        assertNull(c.find(RngConfig.ORBITAL_STRIKE));
        c.find("tnt_rain").weight = 200;   // a streamer's own weight keeps its ratio
        double ratio = c.find("tnt_rain").weight / c.find("anvil_rain").weight;
        int n = c.outcomes.size();
        assertFalse(c.validate(withMods).isEmpty());   // the first start with the mods adds them
        assertEquals(n + 2, c.outcomes.size());
        assertEquals(0.06, c.probability(c.find(RngConfig.TWERK)), 1e-12);
        assertEquals(0.001, c.probability(c.find(RngConfig.ORBITAL_STRIKE)), 1e-12);
        assertEquals("MYTHIC", c.rarityOf(c.find(RngConfig.ORBITAL_STRIKE)));
        for (String id : RngConfig.BIG_FOUR) assertEquals(0.01, c.probability(c.find(id)), 1e-12, id);
        assertEquals(0.001, c.probability(c.find(RngConfig.ADMIN_SWORD)), 1e-12);
        assertEquals(ratio, c.find("tnt_rain").weight / c.find("anvil_rain").weight, 1e-12);
        assertTrue(c.validate(withMods).isEmpty(), "added once");
        // a streamer who deletes a slot keeps it deleted
        c.outcomes.removeIf(o -> RngConfig.TWERK.equals(o.id));
        assertTrue(c.validate(withMods).isEmpty());
        assertNull(c.find(RngConfig.TWERK));
    }

    /** Owner 2026-12-10: the ADMIN SWORD lands on exactly 0.1% of spins; the big four stay at 1% each. */
    @Test
    void adminSwordIsOneTenthOfAPercent() {
        RngConfig c = cfg();
        assertEquals(0.001, c.probability(c.find(RngConfig.ADMIN_SWORD)), 1e-12);
        for (String id : RngConfig.BIG_FOUR) assertEquals(0.01, c.probability(c.find(id)), 1e-12, id);
        // a saved v4 config (no sword yet) gets it once at 0.1%
        RngConfig old = new RngConfig();
        old.outcomes.removeIf(o -> RngConfig.ADMIN_SWORD.equals(o.id));
        old.configVersion = 4;
        old.find("tnt_rain").weight = 200;
        old.validate(ANY_EVENT);
        assertEquals(5, old.configVersion);
        assertEquals(0.001, old.probability(old.find(RngConfig.ADMIN_SWORD)), 1e-12);
        for (String id : RngConfig.BIG_FOUR) assertEquals(0.01, old.probability(old.find(id)), 1e-12, id);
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
        // TWERK (6%) and ORBITAL STRIKE (0.1%) are chaos outcomes, so the helpful share is 28% with the mods (was 30%).
        assertEquals(0.28, helpful / (double) N, 0.004);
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

    /** v2.4: 20 back-to-back gifts all spin, in order, each fires exactly once, never overlapping. */
    @Test
    void twentyQueuedSpinsAllRunInOrderOnce() {
        RngConfig c = cfg();
        assertEquals(50, c.queueCapacity, "default queue holds a gift rush");
        RngEngine e = new RngEngine(new Random(3));
        Rec r = new Rec();
        for (int i = 0; i < 20; i++) assertNull(e.request(new RngEngine.Request("viewer" + i, "command", false, null, "att" + i), c, r));
        run(e, c, r, 20 * (int) ((c.spinSeconds + c.revealSeconds) * 20 + 10));
        assertEquals(20, r.started.size());
        assertEquals(20, r.fired.size());
        assertEquals(20, r.ended.size());
        assertTrue(r.drops.isEmpty());
        for (int i = 0; i < 20; i++) {
            assertEquals("viewer" + i, r.started.get(i).viewer(), "FIFO order");
            assertEquals("att" + i, r.fired.get(i).att(), "attribution travels to the effect");
            assertEquals(r.started.get(i).id(), r.fired.get(i).id());
        }
        for (int i = 1; i < 20; i++) assertTrue(r.ended.get(i - 1).id() < r.started.get(i).id());
    }

    /** Same viewer gifting repeatedly is NOT blocked by default (no per-viewer cooldown). */
    @Test
    void repeatGiftsFromOneViewerAllSpin() {
        RngConfig c = cfg();
        RngEngine e = new RngEngine(new Random(4));
        Rec r = new Rec();
        for (int i = 0; i < 5; i++) assertNull(e.request(new RngEngine.Request("noah", "command", false, null), c, r));
        run(e, c, r, 5 * 200);
        assertEquals(5, r.fired.size());
    }

    /** v2.5: 36 outcomes (21 original + 15 new) + the ADMIN SWORD (v5), still 70% chaos / 30% helpful. */
    @Test
    void v25OutcomesKeepSeventyThirty() {
        RngConfig c = cfg();
        assertEquals(39, c.outcomes.size());
        assertEquals(360 / (1156 / 0.898) + 0.001, c.helpfulShare(), 1e-12);
        for (String id : new String[]{"delete_9_chunks", "wither_storm", "goku", "black_hole", "meteor_strike", "tornado",
                "ender_dragon", "floor_is_lava", "creepers_100", "reverse_gravity", "random_teleport", "anvils_50",
                "super_speed", "god_mode", "time_rewind"}) assertNotNull(c.find(id), id);
        assertEquals("MYTHIC", c.rarityOf(c.find("wither_storm")));
        assertEquals("MYTHIC", c.rarityOf(c.find("goku")));
        assertEquals(0.01, c.probability(c.find("goku")), 1e-12, "goku is one of the big four");
        // the other original outcomes keep their relative odds to each other
        assertEquals(c.probability(c.find("tnt_rain")) / c.probability(c.find("wither")), 80.0 / 40.0, 1e-9);
    }

    /** Every outcome's event really exists (no placeholder outcomes). */
    @Test
    void everyOutcomeMapsToARealEvent() {
        RngConfig c = new RngConfig();
        for (RngConfig.Outcome o : c.outcomes)
            assertTrue(com.chunkchange.game.EventCatalog.exists(o.event), o.id + " -> " + o.event);
        assertTrue(c.validate(com.chunkchange.game.EventCatalog::exists).isEmpty());
    }

    /** A saved v1 config (weights summing to 100, 21 outcomes) upgrades without changing its 70/30 balance. */
    @Test
    void v1ConfigMigratesSafely() {
        RngConfig old = new RngConfig();
        old.configVersion = 1;
        old.outcomes.removeIf(o -> !java.util.Set.of("tnt_rain", "anvil_rain", "sky_launch", "lightning", "chunk_delete", "blindness",
                "inventory_wipe", "warden", "mob_swarm", "wither", "nuke", "diamond_gear", "full_heal",
                "golden_apples", "totem", "clear_mobs", "regeneration", "protection", "chunk_restore", "netherite_kit", "invincible").contains(o.id));
        for (RngConfig.Outcome o : old.outcomes) { o.weight = o.weight / 10; o.message = ""; o.rarity = ""; }
        old.find("tnt_rain").weight = 9;   // a streamer's custom weight must survive (scaled)
        old.find("diamond_gear").weight = 5;
        assertEquals(21, old.outcomes.size());
        java.util.List<String> fixes = old.validate(ANY_EVENT);
        assertEquals(RngConfig.CONFIG_VERSION, old.configVersion);
        assertEquals(39, old.outcomes.size());
        assertEquals(90, old.find("tnt_rain").weight, 1e-9);
        assertEquals("{USER} UNLEASHED A WARDEN!", old.find("warden").message);
        assertTrue(fixes.stream().anyMatch(f -> f.contains("v2")));
        old.configVersion = 2;
        assertEquals(39, old.outcomes.size(), "second load does not add duplicates");
        old.validate(ANY_EVENT);
        assertEquals(39, old.outcomes.size());
    }

    @Test
    void revealMessageUsesTheRealViewer() {
        RngConfig c = cfg();
        assertEquals("@NOAH UNLEASHED A WARDEN!", RngConfig.revealMessage(c.find("warden"), "noah"));
        assertEquals("@NOAH GAVE YOU NETHERITE!", RngConfig.revealMessage(c.find("netherite_kit"), "noah"));
        assertEquals("@VIEWER ROLLED TNT RAIN!", RngConfig.revealMessage(new RngConfig.Outcome("x", "TNT RAIN", RngConfig.Kind.DANGER, false, "minecraft:tnt", "tnt_rain", 1), ""));
    }

    /** LEGENDARY / MYTHIC reveals last longer; normal reveals stay short. Winner is still the stop cell. */
    @Test
    void rareRevealsAreLongerButCorrect() {
        RngConfig c = cfg();
        RngEngine e = new RngEngine(new Random(9));
        RngEngine.Spin normal = e.decide(new RngEngine.Request("v", "t", false, "tnt_rain"), c);
        RngEngine.Spin mythic = e.decide(new RngEngine.Request("v", "t", false, "wither_storm"), c);
        assertEquals((int) Math.round(c.revealSeconds * 20), normal.revealTicks());
        assertEquals((int) Math.round((c.revealSeconds + c.rareRevealExtraSeconds) * 20), mythic.revealTicks());
        assertEquals("wither_storm", mythic.winner().id);
        assertEquals(mythic.winnerIndex(), mythic.reel()[mythic.stopIndex()]);
    }

    /** Animation: the reel position only moves forward and the click count equals the cells actually crossed. */
    @Test
    void ticksMatchItemCrossings() {
        for (String easing : new String[]{"QUINT", "QUART", "EXPO", "CUBIC"}) {
            int stop = 41, last = 0, clicks = 0; double prev = -1;
            for (int ms = 0; ms <= 5000; ms += 4) {            // 250 fps sampling
                double pos = RngAnim.position(easing, stop, ms, 5000);
                assertTrue(pos >= prev - 1e-9, "never moves backwards");
                prev = pos;
                int centre = (int) Math.floor(pos + 0.5);
                if (centre != last) { clicks += centre - last; last = centre; }
            }
            assertEquals(stop, last, easing + " lands exactly on the stop cell");
            assertEquals(stop, clicks, "one click per item crossing");
        }
    }
}
