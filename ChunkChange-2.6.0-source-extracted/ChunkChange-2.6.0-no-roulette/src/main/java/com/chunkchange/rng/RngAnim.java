package com.chunkchange.rng;

/** Reel animation maths shared by the client overlay (and mirrored in the dashboard preview). Pure Java. */
public final class RngAnim {
    private RngAnim() {}

    /** Easing: very fast start, smooth stop. Exactly 0 at x=0 and exactly 1 at x=1. */
    public static double ease(String type, double x) {
        x = Math.max(0, Math.min(1, x));
        return switch (type == null ? "QUINT" : type) {
            case "CUBIC" -> 1 - Math.pow(1 - x, 3);
            case "QUART" -> 1 - Math.pow(1 - x, 4);
            case "EXPO" -> x >= 1 ? 1 : (1 - Math.pow(2, -10 * x)) / (1 - Math.pow(2, -10));
            default -> 1 - Math.pow(1 - x, 5);
        };
    }

    /** Reel position (in cells) at time tMs; equals stopIndex exactly once the spin time has passed. */
    public static double position(String easing, int stopIndex, double tMs, double spinMs) {
        if (tMs >= spinMs) return stopIndex;
        return stopIndex * ease(easing, tMs / Math.max(1, spinMs));
    }
}
