package com.chunkchange.game;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.function.Predicate;

/** Chaos meter, disaster roulette and combo detection. Pure Java (unit-tested). */
public final class Chaos {
    private Chaos() {}

    /** Events that pull the chaos meter toward calm when they run (they make the streamer's situation better). */
    public static final java.util.Set<String> HELPFUL = java.util.Set.of(
            "heal", "give_item", "effect", "invincibility", "regeneration", "protection", "diamond_gear",
            "clear_mobs", "god_kit");

    // =====================================================================
    //  Chaos meter
    // =====================================================================
    public static final class Meter {
        public static final int NONE = 0, CHAOS_FULL = 1, CALM_FULL = -1;
        private double value = 0;
        private long cooldownUntilMs = 0;

        /**
         * @return true when this addition filled the meter (caller then fires the big event).
         */
        public boolean add(double points, double max, long nowMs, int cooldownSeconds) {
            if (points <= 0 || max <= 0) return false;
            if (nowMs < cooldownUntilMs) return false;           // just exploded: ignore input for a moment
            value = Math.min(max, value + points);
            if (value >= max) {
                value = 0;
                cooldownUntilMs = nowMs + cooldownSeconds * 1000L;
                return true;
            }
            return false;
        }

        /**
         * Tug of war (like Snow Legends' chaos bar): {@code delta} moves the meter, positive toward chaos and negative
         * toward calm. Reaching +max returns {@link #CHAOS_FULL}, reaching -max returns {@link #CALM_FULL}; either side
         * resets to the middle and starts the cooldown.
         */
        public int shift(double delta, double max, long nowMs, int cooldownSeconds) {
            if (delta == 0 || max <= 0) return NONE;
            if (nowMs < cooldownUntilMs) return NONE;
            value = Math.max(-max, Math.min(max, value + delta));
            if (value >= max || value <= -max) {
                int side = value > 0 ? CHAOS_FULL : CALM_FULL;
                value = 0;
                cooldownUntilMs = nowMs + cooldownSeconds * 1000L;
                return side;
            }
            return NONE;
        }

        /** Both sides drift back toward the middle. */
        public void decay(double perSecond, double seconds) {
            double step = perSecond * seconds;
            if (value > 0) value = Math.max(0, value - step);
            else value = Math.min(0, value + step);
        }

        public double value() { return value; }
        public double fraction(double max) { return max <= 0 ? 0 : value / max; }
        public void reset() { value = 0; cooldownUntilMs = 0; }
    }

    // =====================================================================
    //  Weighted roulette
    // =====================================================================
    /** @return a weighted random key whose weight > 0 and that passes {@code allowed}, or null. */
    public static String roulette(Map<String, Integer> weights, Predicate<String> allowed, Random rnd) {
        long total = 0;
        for (Map.Entry<String, Integer> e : weights.entrySet()) {
            if (e.getValue() != null && e.getValue() > 0 && allowed.test(e.getKey())) total += e.getValue();
        }
        if (total <= 0) return null;
        long pick = (long) (rnd.nextDouble() * total);
        for (Map.Entry<String, Integer> e : weights.entrySet()) {
            if (e.getValue() == null || e.getValue() <= 0 || !allowed.test(e.getKey())) continue;
            pick -= e.getValue();
            if (pick < 0) return e.getKey();
        }
        return null;
    }

    public static Map<String, Integer> defaultRoulette() {
        Map<String, Integer> m = new LinkedHashMap<>();
        m.put("meteor_shower", 20);
        m.put("creeper_avalanche", 20);
        m.put("mob_tornado", 15);
        m.put("gravity_chaos", 15);
        m.put("tnt_rain", 10);
        m.put("anvil_rain", 15);
        m.put("nuke", 5);
        return m;
    }

    // =====================================================================
    //  Combos: "A then B within N seconds => C"
    // =====================================================================
    public static final class ComboRule {
        public boolean enabled = true;
        public String name = "";
        public List<String> events = new ArrayList<>();
        public int withinSeconds = 10;
        public String then = "";
        public int cooldownSeconds = 60;      // a combo can't fire again for this long
        public ComboRule() {}
        public ComboRule(String name, List<String> events, int within, String then) {
            this.name = name; this.events = new ArrayList<>(events); this.withinSeconds = within; this.then = then;
        }
    }

    public static List<ComboRule> defaultCombos() {
        List<ComboRule> l = new ArrayList<>();
        l.add(new ComboRule("Storm Front", List.of("lightning", "levitation"), 10, "gravity_chaos"));
        l.add(new ComboRule("Creeper Party", List.of("spawn_hostiles", "tnt_chunk"), 15, "creeper_avalanche"));
        l.add(new ComboRule("Doomsday", List.of("meteor_shower", "tnt_rain"), 30, "apocalypse"));
        return l;
    }

    /**
     * Only events viewers caused count towards combos. Events produced by a sequence or a combo never do,
     * otherwise a sequence containing a combo's events (apocalypse contains meteor_shower + tnt_rain = Doomsday)
     * would re-trigger itself forever.
     */
    public static boolean countsForCombos(String source) {
        if (source == null) return true;
        return !(source.startsWith("sequence:") || source.equals("combo") || source.startsWith("combo:"));
    }

    public static final class ComboDetector {
        private record Hit(String event, long atMs) {}
        private final ArrayDeque<Hit> recent = new ArrayDeque<>();
        private final java.util.Map<String, Long> cooldownUntil = new java.util.HashMap<>();

        /** Record an executed event. @return combos completed by it (their rule.then should be queued). */
        public List<ComboRule> record(String eventId, long nowMs, List<ComboRule> rules) {
            List<ComboRule> fired = new ArrayList<>();
            recent.addLast(new Hit(eventId, nowMs));
            while (recent.size() > 200) recent.removeFirst();
            long maxWindow = 0;
            for (ComboRule r : rules) maxWindow = Math.max(maxWindow, r.withinSeconds * 1000L);
            while (!recent.isEmpty() && nowMs - recent.peekFirst().atMs() > maxWindow) recent.removeFirst();

            for (ComboRule r : rules) {
                if (!r.enabled || r.events.isEmpty() || !r.events.get(r.events.size() - 1).equals(eventId)) continue;
                Long cd = cooldownUntil.get(r.name);
                if (cd != null && cd > nowMs) continue;
                // look for the events in order, all within the window, ending with this one
                long windowStart = nowMs - r.withinSeconds * 1000L;
                int idx = 0;
                List<Hit> used = new ArrayList<>();
                for (Hit h : recent) {
                    if (h.atMs() < windowStart) continue;
                    if (h.event().equals(r.events.get(idx))) {
                        used.add(h);
                        if (++idx == r.events.size()) break;
                    }
                }
                if (idx == r.events.size()) {
                    fired.add(r);
                    cooldownUntil.put(r.name, nowMs + Math.max(0, r.cooldownSeconds) * 1000L);
                    // consume so the same hits can't trigger the combo twice
                    for (Iterator<Hit> it = recent.iterator(); it.hasNext(); ) if (used.contains(it.next())) it.remove();
                }
            }
            return fired;
        }
    }

    // =====================================================================
    //  Sequences (Apocalypse etc.)
    // =====================================================================
    public static final class Step {
        public String event = "";
        public double delaySeconds = 0;     // after the sequence starts
        public Map<String, String> params = new LinkedHashMap<>();
        public Step() {}
        public Step(String event, double delay) { this.event = event; this.delaySeconds = delay; }
    }

    public static Map<String, List<Step>> defaultSequences() {
        Map<String, List<Step>> m = new LinkedHashMap<>();
        m.put("apocalypse", List.of(
                new Step("blindness", 0),
                new Step("lightning", 1),
                new Step("meteor_shower", 3),
                new Step("spawn_hostiles", 18),
                new Step("creeper_avalanche", 20),
                new Step("tnt_rain", 32),
                new Step("nuke", 46)));
        return m;
    }
}
