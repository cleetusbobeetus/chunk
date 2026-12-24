package com.chunkchange.rng;

import com.google.gson.Gson;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.function.Predicate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The wheel in percent (owner, 2026-12-24): defaults, saved files of older versions, and what the dashboard may save. */
class WheelTest {
    static final Predicate<String> ALL = e -> !e.equals("nope");
    static final Predicate<String> NO_JENNY = e -> !e.equals("nope") && !e.equals("jenny");
    static final Predicate<String> NO_ADDONS = e -> NO_JENNY.test(e) && !e.equals("twerk") && !e.equals("orbital_strike");
    static final Gson GSON = new Gson();

    static double pct(RngConfig c, String id) { return c.probability(c.find(id)) * 100; }
    static double sum(RngConfig c) { return c.totalWeight(); }

    static RngConfig fresh(Predicate<String> events) {
        RngConfig c = new RngConfig();
        c.outcomes = RngConfig.defaultOutcomes(events);
        assertTrue(c.validate(events).isEmpty(), "defaults valid");
        return c;
    }

    /** What the last version before the percent wheel saved: relative weights, the add-ons at 6% and 0.1%. */
    static RngConfig old() {
        RngConfig c = new RngConfig();
        c.configVersion = RngConfig.CONFIG_VERSION - 1;
        c.outcomes = RngConfig.defaultWeights();
        double others = 0;
        for (RngConfig.Outcome o : c.outcomes) if (!RngConfig.FIXED.containsKey(o.id)) others += o.weight;
        c.outcomes.add(new RngConfig.Outcome("twerk", "TWERK", RngConfig.Kind.DANGER, false, "minecraft:stone", "twerk", 0));
        c.outcomes.add(new RngConfig.Outcome("orbital_strike", "ORBITAL STRIKE", RngConfig.Kind.RARE, false, "minecraft:stone", "orbital_strike", 0));
        double t = others / (1 - 0.04 - 0.001 - 0.06 - 0.001);
        for (RngConfig.Outcome o : c.outcomes) {
            if (RngConfig.BIG_FOUR.contains(o.id)) o.weight = t * 0.01;
            if (o.id.equals("twerk")) o.weight = t * 0.06;
            if (o.id.equals("orbital_strike") || o.id.equals(RngConfig.ADMIN_SWORD)) o.weight = t * 0.001;
        }
        c.addonSlots.addAll(List.of("twerk", "orbital_strike"));
        return c;
    }

    static void assertFixed(RngConfig c) {
        for (String id : RngConfig.BIG_FOUR) assertEquals(1, pct(c, id), 1e-9, id);
        assertEquals(0.1, pct(c, RngConfig.ADMIN_SWORD), 1e-9);
        assertEquals(6, pct(c, "twerk"), 1e-9);
        assertEquals(0.5, pct(c, "orbital_strike"), 1e-9);
    }

    @Test
    void defaultWheelIsExactlyAHundred() {
        RngConfig c = fresh(ALL);
        assertEquals(100, sum(c), 1e-9);
        assertFixed(c);
        assertEquals(3, pct(c, "jenny"), 1e-9);
        for (RngConfig.Outcome o : c.outcomes) assertEquals(Math.round(o.weight * 100), o.weight * 100, 1e-6, o.id + " has two decimals");
        RngConfig n = fresh(NO_JENNY);
        assertNull(n.find("jenny"), "no Jenny without her mod");
        assertEquals(100, sum(n), 1e-9);
        assertFixed(n);
        assertEquals(100, sum(fresh(NO_ADDONS)), 1e-9);
    }

    @Test
    void anUntouchedOldWheelBecomesTheNewDefault() {
        RngConfig c = old();
        assertEquals(0.1, pct(c, "orbital_strike"), 1e-9);
        c.validate(ALL);
        assertEquals(100, sum(c), 1e-9);
        assertFixed(c);
        assertEquals(3, pct(c, "jenny"), 1e-9);
        RngConfig d = fresh(ALL);
        for (RngConfig.Outcome o : d.outcomes) assertEquals(o.weight, c.find(o.id).weight, 0.011, o.id);
        String saved = GSON.toJson(c);
        RngConfig again = GSON.fromJson(saved, RngConfig.class);
        assertTrue(again.validate(ALL).isEmpty(), "converted once");
        assertEquals(saved, GSON.toJson(again));
    }

    @Test
    void whatTheStreamerChangedStays() {
        RngConfig c = old();
        c.find("tnt_rain").weight = 200;
        c.find("lightning").enabled = false;
        c.find("nuke").weight *= 5;
        double tnt = pct(c, "tnt_rain"), nuke = pct(c, "nuke");
        c.validate(ALL);
        assertEquals(tnt, pct(c, "tnt_rain"), 0.011);
        assertEquals(nuke, pct(c, "nuke"), 0.011);
        assertFalse(c.find("lightning").enabled);
        assertEquals(0.5, pct(c, "orbital_strike"), 1e-9, "the old default, although the other changes moved it off 0.1%");
        assertEquals(3, pct(c, "jenny"), 1e-9);
        assertEquals(100, sum(c), 1e-9);

        RngConfig own = old();   // a chance for ORBITAL STRIKE the streamer chose
        own.find("orbital_strike").weight *= 20;
        double strike = pct(own, "orbital_strike");
        own.validate(ALL);
        assertEquals(strike, pct(own, "orbital_strike"), 0.011);

        RngConfig off = old();   // switched off: stays off
        off.find("orbital_strike").enabled = false;
        off.validate(ALL);
        assertFalse(off.find("orbital_strike").enabled);
        assertEquals(100, sum(off), 1e-9);
    }

    @Test
    void aRemovedSlotStaysRemoved() {
        RngConfig c = old();
        c.outcomes.removeIf(o -> o.id.equals("orbital_strike"));
        c.validate(ALL);
        assertNull(c.find("orbital_strike"));
        assertNotNull(c.find("jenny"));
        c.outcomes.removeIf(o -> o.id.equals("jenny"));
        c.find("tnt_rain").weight += 3;
        assertNull(c.saveProblem(ALL));
        assertTrue(c.validate(ALL).isEmpty());
        assertNull(c.find("jenny"));
    }

    @Test
    void anAddOnThatComesLaterGetsItsChance() {
        RngConfig c = fresh(NO_ADDONS);
        c.validate(ALL);
        assertFixed(c);
        assertEquals(3, pct(c, "jenny"), 1e-9);
        assertEquals(100, sum(c), 1e-9);
        c.validate(NO_JENNY);   // the mod is gone: the rest is 100% again, and she returns with her mod
        assertNull(c.find("jenny"));
        assertEquals(100, sum(c), 1e-9);
        c.validate(ALL);
        assertEquals(3, pct(c, "jenny"), 1e-9);
    }

    @Test
    void smallAndOddWheels() {
        RngConfig c = old();
        for (RngConfig.Outcome o : c.outcomes) o.enabled = false;
        c.validate(ALL);
        assertEquals(0, sum(c), 1e-12, "Jenny does not become the whole wheel");
        assertFalse(c.find("jenny").enabled);

        c = old();
        for (RngConfig.Outcome o : c.outcomes) o.enabled = o.id.equals("nuke");
        c.validate(ALL);
        assertEquals(97, pct(c, "nuke"), 1e-9);

        c = old();
        c.find("tnt_rain").weight = 0.0005 / 100 * c.totalWeight();
        c.outcomes.get(1).id = null;
        c.validate(ALL);
        assertTrue(c.find("tnt_rain").weight > 0, "a tiny chance does not become 0");
        assertEquals(100, sum(c), 1e-9);
    }

    @Test
    void onlyAFullWheelCanBeSaved() {
        RngConfig c = fresh(ALL);
        assertNull(c.saveProblem(ALL));
        RngConfig.Outcome t = c.outcomes.get(0);
        double w = t.weight;
        t.weight = w - 3.5;
        assertEquals("You are at 96.5%. Add 3.5% to any outcome to reach 100%.", c.saveProblem(ALL));
        t.weight = w + 0.05;
        assertEquals("You are at 100.05%. Take 0.05% off any outcome to reach 100%.", c.saveProblem(ALL));
        t.weight = w - 0.01;
        assertNull(c.saveProblem(ALL), "rounding is fine");
        t.weight = w;
        t.enabled = false;
        assertEquals("You are at " + WheelPercents.fmt(100 - w) + "%. Add " + WheelPercents.fmt(w) + "% to any outcome to reach 100%.", c.saveProblem(ALL));
        t.enabled = true;
        t.weight = Double.POSITIVE_INFINITY;
        assertNotNull(c.saveProblem(ALL));
        t.weight = w;
        assertNotNull(c.saveProblem(NO_JENNY), "an outcome this server cannot run does not count");
        c.configVersion--;
        assertTrue(c.saveProblem(ALL).contains("before the update"));
        // a saved wheel keeps the typed numbers
        RngConfig s = fresh(ALL);
        s.find("tnt_rain").weight -= 0.05;
        s.find("orbital_strike").weight = 0.55;
        assertNull(s.saveProblem(ALL));
        assertTrue(s.validate(ALL).isEmpty());
        assertEquals(0.55, s.find("orbital_strike").weight, 1e-12);
    }

    @Test
    void aMillionRolls() {
        RngConfig c = fresh(ALL);
        List<RngConfig.Outcome> en = c.enabledOutcomes();
        Map<String, Integer> n = new HashMap<>();
        Random r = new Random(24);
        for (int i = 0; i < 1_000_000; i++) n.merge(en.get(RngEngine.pick(en, r)).id, 1, Integer::sum);
        assertEquals(0.5, n.get("orbital_strike") / 1e4, 0.03);
        assertEquals(3, n.get("jenny") / 1e4, 0.07);
        assertEquals(1, n.get("nuke") / 1e4, 0.05);
        System.out.println("1,000,000 rolls: orbital " + n.get("orbital_strike") + ", jenny " + n.get("jenny") + ", nuke " + n.get("nuke"));
    }
}
