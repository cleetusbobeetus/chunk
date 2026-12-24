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
        NUKE("nuke", 40, 40, 28), NUKE_QUICK("nuke_quick", 20, 20, 8), GOD_KIT("god_kit", 18, 15, 99), SANTA("santa", 30, 27, 99),
        /** The other ride to the End, the shortest: hop in with Jenny. One of the two plays, and nobody knows which. */
        SANTA_HOP("santa_hop", 18, 15, 99),
        /** Clear Inventory: the elf wants it all. */
        ELF("elf", 18, 14, 99),
        /** TO THE MOON, the second nuke, and its short version. */
        MOON("moon", 48, 48, 40), MOON_QUICK("moon_quick", 20, 20, 12),
        /** The angry little ones: the elf rides a candy bomb, the leprechaun comes down the rainbow for his gold. */
        ELF_NUKE("elf_nuke", 40, 40, 32), ELF_NUKE_QUICK("elf_nuke_quick", 20, 20, 12), GOLD("gold", 40, 40, 32), GOLD_QUICK("gold_quick", 20, 20, 12),
        /** Clear Inventory again: the little elf who is gone in three seconds (in the player's own world), and the dragon. */
        ELF_ZIP("elf_zip", 8, 6, 0), DRAGON("dragon", 24, 17, 99),
        /** Caught, photographed, locked up; and Santa's trapdoor. */
        JAIL("jail", 18, 15, 99), NETHER("nether", 18, 15, 99);
        public final String id;
        public final double beats, cue, world;
        Movie(String id, double beats, double cue, double world) { this.id = id; this.beats = beats; this.cue = cue; this.world = world; }
        /** The quick nuke is the full one with the middle cut out: its beat -> the beat of the full movie. */
        public double film(double b) { return this == NUKE_QUICK ? (b < 4 ? b + 5 : b < 6 ? b + 14 : b + 20) : this == MOON_QUICK ? (b < 6 ? b + 8 : b < 10 ? b + 18 : b < 12 ? b + 22 : b + 28) : this == SANTA ? cut(b) : this == ELF_NUKE_QUICK ? (b < 4 ? b + 10 : b < 8 ? b + 12 : b + 20) : this == GOLD_QUICK ? (b < 3 ? b + 7 : b < 4 ? b + 11.4 : b < 8 ? b + 12 : b + 20) : b; }
        public boolean santa() { return this == SANTA || this == SANTA_HOP; }
        /** It ends with the bomb. */
        public boolean nuke() { return world > 0 && world < 99; }
        public boolean elfNuke() { return this == ELF_NUKE || this == ELF_NUKE_QUICK; }
        public boolean gold() { return this == GOLD || this == GOLD_QUICK; }
        /** Which movie this is the short version of (or itself). */
        public String kind() { return id.endsWith("_quick") ? id.substring(0, id.length() - 6) : id; }
        public boolean moon() { return this == MOON || this == MOON_QUICK; }
        public static Movie of(String id) { for (Movie m : values()) if (m.id.equals(id)) return m; return null; }
    }
    /** Santa's ride: {from this beat of the movie, plays this beat of its scenes}. The soundtrack has the same list. */
    public static final double[][] CUTS = {{0, 1.5}, {2, 6}, {7, 19}, {9, 41}, {12, 44}, {14, 50}, {16, 53}, {17, 56}, {18, 58}, {20, 66}, {22, 72}};
    private static double cut(double b) { double[] k = CUTS[0]; for (double[] c : CUTS) if (b >= c[0]) k = c; return b - k[0] + k[1]; }
    public static int ticks(double beats) { return (int) Math.round(beats * BEAT * 20); }
    public static double beats(double seconds) { return seconds / BEAT; }
}
