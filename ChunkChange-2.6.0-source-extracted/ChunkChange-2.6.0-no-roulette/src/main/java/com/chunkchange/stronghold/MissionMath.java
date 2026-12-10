package com.chunkchange.stronghold;

import java.util.Locale;

/** Pure helpers for the objective tracker (unit-tested, no Minecraft classes). */
public final class MissionMath {
    public static final int HIDE = 0, LOCATE = 1, PORTAL_ROOM = 2, ACTIVATE = 3, ENTER_END = 4, CRYSTALS = 5, DRAGON = 6, VICTORY = 7;
    public static final int FRAMES = 12;

    private MissionMath() {}

    /** Overworld stage from real state: eyes = eyes seen in frames (-1 = portal room not loaded/unknown). */
    public static int overworldStage(boolean inStronghold, boolean inPortalRoom, int eyes) {
        if (eyes >= FRAMES) return ENTER_END;
        if (inPortalRoom && eyes >= 0) return ACTIVATE;
        if (inStronghold) return PORTAL_ROOM;
        return LOCATE;
    }

    /** End stage: dragon alive -> crystals first, then dragon; killed -> victory only if this player saw the fight. */
    public static int endStage(boolean dragonKilled, int crystalsAlive, int previousStage) {
        if (!dragonKilled) return crystalsAlive > 0 ? CRYSTALS : DRAGON;
        return previousStage == CRYSTALS || previousStage == DRAGON || previousStage == VICTORY ? VICTORY : HIDE;
    }

    /** Within this many metres (flat) of the stronghold it counts as found. */
    public static final double REACHED_M = 5;
    /** Once found, it stays found until the player is this far away again (no flicker at the edge). */
    public static final double LEAVE_M = 40;

    /** Has the player reached the stronghold: within 5 m, and kept until they go back beyond 40 m. */
    public static boolean reached(double flatMeters, boolean before) {
        return flatMeters <= REACHED_M || (before && flatMeters < LEAVE_M);
    }

    /** "1,038m" */
    public static String meters(long m) { return String.format(Locale.ROOT, "%,dm", Math.max(0, m)); }

    /** "+250m" / "-100m", rounded to 10 m. */
    public static String delta(double d) {
        long r = Math.round(d / 10.0) * 10;
        return (r > 0 ? "+" : "") + r + "m";
    }

    /** Distance colour: white far away, yellow mid, green close (smooth). */
    public static int color(double m) {
        if (m >= 1500) return 0xFFFFFF;
        if (m >= 300) return lerp(0xFFE155, 0xFFFFFF, (float) ((m - 300) / 1200));
        if (m >= 50) return lerp(0x55FF6E, 0xFFE155, (float) ((m - 50) / 250));
        return 0x55FF6E;
    }

    public static int lerp(int a, int b, float t) {
        t = Math.max(0f, Math.min(1f, t));
        int r = Math.round(((a >> 16) & 255) + (((b >> 16) & 255) - ((a >> 16) & 255)) * t);
        int g = Math.round(((a >> 8) & 255) + (((b >> 8) & 255) - ((a >> 8) & 255)) * t);
        int bl = Math.round((a & 255) + ((b & 255) - (a & 255)) * t);
        return (r << 16) | (g << 8) | bl;
    }

    /** "2:05:09" / "5:09" */
    public static String duration(long seconds) {
        long h = seconds / 3600, m = seconds / 60 % 60, s = seconds % 60;
        return h > 0 ? String.format(Locale.ROOT, "%d:%02d:%02d", h, m, s) : String.format(Locale.ROOT, "%d:%02d", m, s);
    }
}
