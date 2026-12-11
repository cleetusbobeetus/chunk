package com.worldregen;

import java.util.ArrayList;
import java.util.List;

/**
 * Pure placement math for instant fresh worlds (no Minecraft classes, unit tested).
 *
 * A fresh round moves everyone to an untouched part of the world: a stronghold far from every stronghold an earlier
 * round used, with the spawn exactly {@link SpawnPlacer#DISTANCE} blocks from it, on the side away from the world centre.
 */
public final class RegenMath {
    /** A new round's stronghold is at least this far (X/Z blocks) from every stronghold an earlier round used. */
    public static final double MIN_GAP = 3000;
    /** How many points around the stronghold are tried for dry land (spread evenly, outward side first). */
    public static final int ANGLE_SAMPLES = 36;

    private RegenMath() {}

    static double dist(long ax, long az, long bx, long bz) {
        double dx = ax - bx, dz = az - bz;
        return Math.sqrt(dx * dx + dz * dz);
    }

    /**
     * Index of the stronghold for the next round, or -1 when there is none.
     * Prefers the first one (ring order) that is at least MIN_GAP from every used one; otherwise the one farthest
     * from all used ones. Strongholds in {@code skip} (no dry land found) and used ones are never picked.
     */
    public static int pickHold(List<long[]> holds, List<long[]> used, List<long[]> skip) {
        int best = -1;
        double bestGap = -1;
        for (int i = 0; i < holds.size(); i++) {
            long[] h = holds.get(i);
            if (contains(skip, h) || contains(used, h)) continue;
            double gap = Double.MAX_VALUE;
            for (long[] u : used) gap = Math.min(gap, dist(h[0], h[1], u[0], u[1]));
            if (gap >= MIN_GAP) return i;
            if (gap > bestGap) { bestGap = gap; best = i; }
        }
        return best;
    }

    static boolean contains(List<long[]> list, long[] p) {
        for (long[] q : list) if (q[0] == p[0] && q[1] == p[1]) return true;
        return false;
    }

    /**
     * Up to ANGLE_SAMPLES offsets on the exact circle of radius r, starting at the outward direction of the stronghold
     * (holdX, holdZ) and alternating left/right in even steps. Every offset is exactly r blocks from the centre.
     */
    public static List<int[]> sampleCircle(int r, long holdX, long holdZ) {
        List<int[]> circle = SpawnPlacer.exactCirclePoints(r);
        double outward = (holdX == 0 && holdZ == 0) ? 0 : Math.atan2(holdZ, holdX);
        List<int[]> out = new ArrayList<>();
        double step = 2 * Math.PI / ANGLE_SAMPLES;
        for (int k = 0; k < ANGLE_SAMPLES; k++) {
            int n = (k + 1) / 2;
            double want = outward + (k % 2 == 0 ? n : -n) * step;
            int[] best = null;
            double bestDiff = Double.MAX_VALUE;
            for (int[] c : circle) {
                double diff = angleDiff(Math.atan2(c[1], c[0]), want);
                if (diff < bestDiff) { bestDiff = diff; best = c; }
            }
            if (best != null && !containsInt(out, best)) out.add(best);
        }
        return out;
    }

    static double angleDiff(double a, double b) {
        double d = Math.abs(a - b) % (2 * Math.PI);
        return d > Math.PI ? 2 * Math.PI - d : d;
    }

    static boolean containsInt(List<int[]> list, int[] p) {
        for (int[] q : list) if (q[0] == p[0] && q[1] == p[1]) return true;
        return false;
    }

    /** True when {@code hold} is the nearest of all strongholds to (x, z), so the tracker points players at it. */
    public static boolean isNearest(List<long[]> holds, long[] hold, long x, long z) {
        double mine = dist(x, z, hold[0], hold[1]);
        for (long[] h : holds) {
            if (h[0] == hold[0] && h[1] == hold[1]) continue;
            if (dist(x, z, h[0], h[1]) <= mine) return false;
        }
        return true;
    }

    /** More than this share of ocean on the walk from spawn to the stronghold rejects the spot (owner, 2026-12-10). */
    public static final double MAX_OCEAN_SHARE = 0.15;

    /** Points (x, z) every {@code step} blocks on the line from a to b, both ends included. */
    public static List<long[]> line(long ax, long az, long bx, long bz, int step) {
        int n = Math.max(1, (int) Math.ceil(dist(ax, az, bx, bz) / Math.max(1, step)));
        List<long[]> out = new ArrayList<>(n + 1);
        for (int i = 0; i <= n; i++) {
            double t = i / (double) n;
            out.add(new long[]{Math.round(ax + (bx - ax) * t), Math.round(az + (bz - az) * t)});
        }
        return out;
    }

    /** True when the share of ocean samples is above {@link #MAX_OCEAN_SHARE}. */
    public static boolean tooMuchOcean(int oceanSamples, int samples) {
        return samples > 0 && oceanSamples / (double) samples > MAX_OCEAN_SHARE;
    }
}
