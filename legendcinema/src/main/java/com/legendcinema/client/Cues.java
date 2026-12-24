package com.legendcinema.client;

import com.legendcinema.LegendCinema;
import net.minecraft.client.Minecraft;

/** What the picture takes from the soundtrack itself (written by assets-src/score.mjs): 100 times a second how hard it hits, and how loud each character speaks. */
final class Cues {
    static final int HIT = 0, SPEEDY = 1, SANTA = 2, BOSS = 3;
    private static byte[] data = new byte[0]; private static double now;
    private Cues() {}
    static void load(String movie) {
        data = new byte[0]; if (movie.isEmpty()) return; try (var in = Minecraft.getInstance().getResourceManager().open(CineClient.id("cues/" + movie + ".bin"))) { data = in.readAllBytes(); } catch (java.io.IOException e) { LegendCinema.LOG.warn("[LegendCinema] no cues for {}", movie); }
    }
    static void at(double seconds) { now = seconds; }
    /** 0..1 at this moment. */
    static double get(int lane) { double f = Math.max(0, now * 100 - .5); int i = (int) f; return one(i, lane) + (one(i + 1, lane) - one(i, lane)) * (f - i); }
    private static double one(int i, int lane) { int k = i * 4 + lane; return k < data.length ? (data[k] & 255) / 255.0 : 0; }
    /** The mouth somebody makes who says this right now; his own expression while he is silent. */
    static String mouth(int lane, String quiet) { double v = get(lane); return v > .42 ? "scream".equals(quiet) ? quiet : "shout" : v > .14 ? "gasp" : quiet; }
}
