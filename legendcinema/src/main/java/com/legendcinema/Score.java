package com.legendcinema;

/**
 * The beat sheet: when things happen, in beats at 140 a minute. The pictures, the soundtrack (assets-src/score.mjs) and
 * the server's cues all read the same numbers, so a hit is on the beat everywhere.
 */
public final class Score {
    private Score() {}
    public static final double BPM = 140, BEAT = 60 / BPM;

    /** A movie: its whole length, the beat its effect happens on the server, and (nuke) the beat the picture moves into the real world. */
    public enum Movie {
        NUKE("nuke", 40, 40, 28), NUKE_QUICK("nuke_quick", 20, 20, 8), GOD_KIT("god_kit", 18, 15, 99), SANTA("santa", 82, 77, 99);
        public final String id;
        public final double beats, cue, world;
        Movie(String id, double beats, double cue, double world) { this.id = id; this.beats = beats; this.cue = cue; this.world = world; }
        /** The quick nuke is the full one with the middle cut out: its beat -> the beat of the full movie. */
        public double film(double b) { return this != NUKE_QUICK ? b : b < 4 ? b + 5 : b + 20; }
        public static Movie of(String id) { for (Movie m : values()) if (m.id.equals(id)) return m; return null; }
    }
    public static int ticks(double beats) { return (int) Math.round(beats * BEAT * 20); }
    public static double beats(double seconds) { return seconds / BEAT; }
}
