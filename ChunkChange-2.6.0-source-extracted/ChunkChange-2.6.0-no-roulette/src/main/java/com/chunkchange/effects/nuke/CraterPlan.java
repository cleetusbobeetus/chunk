package com.chunkchange.effects.nuke;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Random;

/**
 * Crater geometry from NukeStrike (pure Java, unit-tested): a wobbly bowl whose centre reaches the world
 * floor, plus a scorched rim out to 1.7x the radius. Columns are sorted centre-outward so the blast visibly
 * "eats" its way out.
 */
public final class CraterPlan {

    /** t = 0 at the centre, 1 at the edge (crater) / 0 at the edge, 1 at the outer rim (rim). */
    public record Column(int dx, int dz, double t) {}

    public final List<Column> crater = new ArrayList<>();
    public final List<Column> rim = new ArrayList<>();
    /** Where rubble comes down: t = 0 at the crater's edge, 1 at {@link #FIELD} times the radius. */
    public final List<Column> field = new ArrayList<>();
    public static final double FIELD = 2.4;
    public final int radius;

    private CraterPlan(int radius) { this.radius = radius; }

    public static CraterPlan of(int radius, Random rnd) {
        CraterPlan p = new CraterPlan(radius);
        double p1 = rnd.nextDouble() * Math.PI * 2, p2 = rnd.nextDouble() * Math.PI * 2;
        int reach = (int) Math.ceil(radius * FIELD * 1.12);
        for (int dx = -reach; dx <= reach; dx++) {
            for (int dz = -reach; dz <= reach; dz++) {
                double d = Math.sqrt(dx * dx + dz * dz);
                double th = Math.atan2(dz, dx);
                double edge = edge(radius, th, p1, p2);
                if (d <= edge) p.crater.add(new Column(dx, dz, d / edge));
                else if (d <= edge * 1.7) p.rim.add(new Column(dx, dz, (d - edge) / (edge * 0.7)));
                if (d > edge && d <= edge * FIELD) p.field.add(new Column(dx, dz, (d - edge) / (edge * (FIELD - 1))));
            }
        }
        p.crater.sort(Comparator.comparingDouble(Column::t));
        p.rim.sort(Comparator.comparingDouble(Column::t));
        p.field.sort(Comparator.comparingDouble(Column::t));
        return p;
    }

    /** Organic outline instead of a perfect circle (never more than 11% off the radius). */
    static double edge(int radius, double theta, double p1, double p2) {
        return radius * (1 + 0.07 * Math.sin(3 * theta + p1) + 0.04 * Math.sin(7 * theta + p2));
    }

    /** Paraboloid bowl: world floor at the centre, ground level at the edge, jitter of -1..+1. */
    public static int floorY(double t, int groundY, int bottom, int jitter) {
        int floor = (int) Math.round(bottom + (groundY - bottom) * Math.pow(t, 2.0)) + jitter;
        return Math.max(bottom, floor);
    }

    /** Terrain/trees above ground are blown away too, dome-shaped. */
    public static int topY(double t, int groundY, int radius, int maxY) {
        int top = groundY + (int) (radius * 0.7 * Math.sqrt(Math.max(0, 1 - t * t))) + 4;
        return Math.min(top, maxY - 1);
    }

    /** Upper bound of positions the crater phase may visit (for logs/estimates). */
    public long volumeBound(int groundY, int bottom, int maxY) {
        long v = 0;
        for (Column c : crater) v += topY(c.t(), groundY, radius, maxY) - floorY(c.t(), groundY, bottom, -1) + 1;
        return v;
    }
}
