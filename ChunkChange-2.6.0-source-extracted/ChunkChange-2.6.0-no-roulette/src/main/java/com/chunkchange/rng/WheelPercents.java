package com.chunkchange.rng;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * The wheel in percent (owner, 2026-12-24): an outcome's {@code weight} is its chance in %, and the switched-on outcomes
 * add up to 100. The same file in every game with the wheel. Pure Java, unit-tested.
 */
final class WheelPercents {
    private WheelPercents() {}

    /** A wheel this close to 100 is full: typed chances are rounded (3 x 33.33). */
    static final double TOLERANCE = 0.01;
    /** Chances under this keep four decimals, the others two. */
    private static final double TINY = 0.05;

    static boolean lands(RngConfig.Outcome o) { return o != null && o.enabled && o.weight > 0; }

    static double total(List<RngConfig.Outcome> list) {
        double t = 0;
        for (RngConfig.Outcome o : list) if (lands(o)) t += o.weight;
        return t;
    }

    static boolean full(double total) { return Math.abs(total - 100) <= TOLERANCE + 1e-9; }

    /** What the streamer must do before this wheel can be saved, or null when it adds up to 100%. The dashboard says the same. */
    static String problem(double total) {
        if (Double.isNaN(total) || Double.isInfinite(total)) return "One of the chances is not a number.";
        if (full(total)) return null;
        double d = 100 - total;
        return "You are at " + fmt(total) + "%. " + (d > 0 ? "Add " + fmt(d) + "% to" : "Take " + fmt(-d) + "% off")
                + " any outcome to reach 100%.";
    }

    static String fmt(double v) {
        BigDecimal b = BigDecimal.valueOf(v).setScale(4, RoundingMode.HALF_UP).stripTrailingZeros();
        return b.signum() == 0 ? "0" : b.toPlainString();
    }

    /** The default wheel: each fixed outcome gets its own chance, the others share the rest in proportion to their weights. */
    static void share(List<RngConfig.Outcome> list, Map<String, Double> fixed) {
        double rest = 100, others = 0;
        for (RngConfig.Outcome o : list) {
            Double f = fixed.get(o.id);
            if (f == null) others += o.weight; else rest -= f;
        }
        for (RngConfig.Outcome o : list) {
            Double f = fixed.get(o.id);
            o.weight = f != null ? f : o.weight * rest / others;
        }
        tidy(list);
    }

    /**
     * Turns old relative weights into percent; every outcome keeps the chance it really had.
     * @param defaults the old default weights
     * @return ids of the outcomes that still had their default weight (never changed by the streamer)
     */
    static Set<String> fromWeights(List<RngConfig.Outcome> list, List<RngConfig.Outcome> defaults) {
        Map<String, Double> def = new HashMap<>();
        for (RngConfig.Outcome d : defaults) def.put(d.id, d.weight);
        double all = 0;
        for (RngConfig.Outcome o : list) {
            if (!(o.weight > 0)) o.weight = 0;
            o.weight = Math.min(o.weight, 1_000_000);
            all += o.weight;
        }
        double t = total(list);
        if (t <= 0) t = all;   // everything is switched off
        Set<String> untouched = new HashSet<>();
        for (RngConfig.Outcome o : list) {
            Double d = def.get(o.id);
            if (d != null && Math.abs(d - o.weight) <= 1e-6 * d) untouched.add(o.id);
            if (t > 0) o.weight = o.weight * 100 / t;
        }
        return untouched;
    }

    /**
     * Was this slot still at the old 0.1%? Its weight was set as 0.1% of the wheel at that moment, together with the ADMIN
     * SWORD (0.1%) and the big four (1%), so it still matches one of them when other outcomes were changed later.
     */
    static boolean atOldTenth(RngConfig.Outcome slot, List<RngConfig.Outcome> list) {
        double w = slot.weight, t = total(list);
        if (!(w > 0)) return false;
        if (t > 0 && Math.abs(w / t - 0.001) < 0.00002) return true;
        for (RngConfig.Outcome o : list) {
            if (o == slot || o.id == null) continue;
            double tenth = RngConfig.ADMIN_SWORD.equals(o.id) ? o.weight : RngConfig.BIG_FOUR.contains(o.id) ? o.weight / 10 : 0;
            if (tenth > 0 && Math.abs(w / tenth - 1) < 0.001) return true;
        }
        return false;
    }

    /**
     * Gives one outcome this chance and takes the room for it from the others in proportion: first from outcomes nobody
     * changed, then from every outcome without a fixed chance, then from all.
     */
    static void give(List<RngConfig.Outcome> list, RngConfig.Outcome target, double pct, Set<String> untouched, Set<String> fixed) {
        double need = pct - (lands(target) ? target.weight : 0);
        target.weight = pct;
        for (int tier = 0; tier < 3; tier++) {
            List<RngConfig.Outcome> from = new ArrayList<>();
            double have = 0;
            for (RngConfig.Outcome o : list) {
                if (o == target || !lands(o)) continue;
                if (tier == 0 && !untouched.contains(o.id) || tier < 2 && fixed.contains(o.id)) continue;
                from.add(o);
                have += o.weight;
            }
            if (have <= need * 1.5) continue;
            for (RngConfig.Outcome o : from) o.weight *= (have - need) / have;
            return;
        }
        target.enabled = false;   // nothing else is switched on: do not make this the whole wheel
    }

    /** Scales the switched-on outcomes so they add up to 100. */
    static void scale(List<RngConfig.Outcome> list) {
        double t = total(list);
        if (t <= 0) return;
        for (RngConfig.Outcome o : list) if (lands(o)) o.weight = o.weight * 100 / t;
        tidy(list);
    }

    /** Neat numbers that add up to exactly 100: two decimals (four for tiny chances), largest remainder first. */
    static void tidy(List<RngConfig.Outcome> list) {
        List<RngConfig.Outcome> big = new ArrayList<>();
        double rest = 100;
        for (RngConfig.Outcome o : list) {
            if (!lands(o)) { if (o != null) o.weight = o.weight > 0 ? Math.max(0.0001, Math.round(o.weight * (o.weight < TINY ? 1e4 : 100)) / (o.weight < TINY ? 1e4 : 100.0)) : 0; continue; }
            if (o.weight >= TINY) { big.add(o); continue; }
            o.weight = Math.max(1, Math.round(o.weight * 1e4)) / 1e4;
            rest -= o.weight;
        }
        if (big.isEmpty()) return;
        long left = (long) Math.floor(rest * 100 + 1e-6);
        double crumbs = rest - left / 100.0;
        Map<RngConfig.Outcome, Double> part = new java.util.IdentityHashMap<>();
        Map<RngConfig.Outcome, Long> units = new java.util.IdentityHashMap<>();
        for (RngConfig.Outcome o : big) {
            long u = (long) Math.floor(o.weight * 100 + 1e-6);
            units.put(o, u);
            part.put(o, o.weight * 100 - u);
            left -= u;
        }
        List<RngConfig.Outcome> order = new ArrayList<>(big);
        order.sort((a, b) -> Math.abs(part.get(a) - part.get(b)) < 1e-6 ? 0 : Double.compare(part.get(b), part.get(a)));
        for (int i = 0; left > 0; i++, left--) units.merge(order.get(i % order.size()), 1L, Long::sum);
        RngConfig.Outcome top = big.get(0);
        for (RngConfig.Outcome o : big) {
            o.weight = units.get(o) / 100.0;
            if (o.weight > top.weight) top = o;
        }
        if (crumbs > 1e-6) top.weight = Math.round((top.weight + crumbs) * 1e4) / 1e4;
    }
}
