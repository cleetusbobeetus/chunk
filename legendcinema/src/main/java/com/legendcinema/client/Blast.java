package com.legendcinema.client;

import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.Vec3;

import static com.legendcinema.client.K.*;

/** The nuke going off in the world: flash, fireball, the wave along the ground, and a mushroom cloud that climbs and drifts apart. */
final class Blast {
    private Blast() {}
    private static final double LIFE = 15; private static Vec3 at; private static double t = -1, R;
    static void start(Vec3 p, int radius) { at = p; R = Math.max(8, Math.min(60, radius)); t = 0; }
    static void end() { t = -1; }
    static void tick(double dt) { if (t >= 0) { t += dt; if (t > LIFE) t = -1; } }
    static boolean on() { return t >= 0; }
    static double age() { return Math.max(0, t); }
    /** For the film test. */
    static void seek(double s) { t = s; }
    static double flash() { return t < 0 ? 0 : 1.15 * Math.exp(-t * 3.6); }
    static double[] quake() { if (t < 0 || t > 4) return null; Vec3 p = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition(); double k = 5 * Math.exp(-t * 1.5) / (1 + p.distanceTo(at) / (R * 5)); return new double[]{k * (Math.sin(t * 47) + .5 * Math.sin(t * 81)), k * (Math.sin(t * 53 + 1) + .5 * Math.sin(t * 91))}; }

    static void effects(Stage s, Vec3 c) {
        WorldShots.daylight(s); double x = at.x - c.x, y = at.y - c.y, z = at.z - c.z, k = R, g = 1 - ease(LIFE - 5, LIFE, t), rise = k * 2.9 * (1 - Math.exp(-t * .55)), grow = 1 - Math.exp(-t * 2.2), cool = Math.min(1, t / 6.5), day = s.sky.y / .5;
        double[] sm = {.46 * (.5 + .5 * day), .39 * (.5 + .5 * day), .34 * (.5 + .5 * day)};
        if (t < 1.4) { double q = t / 1.4; s.puff(Stage.GLOW, x, y + k * .4, z, k * (1.6 + q * 2.4), 1, .72, .38, Math.pow(1 - q, 2) * 1.5, 0, 0, 0); s.puff(Stage.GLOW, x, y + k * .4, z, k * .9, 1, .95, .85, Math.pow(1 - q, 1.5) * 1.5, 0, 0, 0); s.puff(Stage.RING, x, y + k * .3, z, k * 7 * (1 - Math.pow(1 - q, 2)), 1, .9, .75, Math.pow(1 - q, 2), .3, q, 0); }
        // the cap: a ring of cloud that rolls over itself
        double cap = k * (.45 + .62 * (1 - Math.exp(-t * .7))), tube = k * (.42 + .16 * Math.min(1, t / 4)), cy = y + k * .35 + rise;
        for (int i = 0; i < 120; i++) { double a = Fx.r(i, 1) * TAU + t * .06, w = Fx.r(i, 2) * TAU - t * (1.5 - cool * .9), d = (cap + Math.cos(w) * tube) * grow, h = Math.sin(w) * tube * .72 * grow, q = Math.max(0, Math.min(1, cool * 1.1 + .28 * (Math.sin(w) * .5 + .5) - .12 * Math.cos(w))); puff(s, x + Math.cos(a) * d, cy + h, z + Math.sin(a) * d, tube * (.72 + .5 * Fx.r(i, 3)) * (1 + .3 * cool), sm, .92 * g, i, q); }
        for (int i = 0; i < 34; i++) { double a = Fx.r(i, 4) * TAU, d = cap * .75 * Math.sqrt(Fx.r(i, 5)) * grow; puff(s, x + Math.cos(a) * d, cy + tube * (.35 + .35 * Fx.r(i, 6)) * grow, z + Math.sin(a) * d, tube * (.85 + .4 * Fx.r(i, 7)), sm, .92 * g, i + 200, Math.min(1, cool * 1.25 + .15)); }
        // the stem, drawn up into it
        double st = Math.min(1, t / .8); for (int i = 0; i < 74; i++) { double u = (Fx.r(i, 8) + t * .11) % 1, h = u * (rise + k * .2), w = k * (.20 + .34 * Math.pow(1 - u, 4) + .10 * u * u), a = Fx.r(i, 9) * TAU + t * .8 * (1 - cool); puff(s, x + Math.cos(a) * w * .7, y + h, z + Math.sin(a) * w * .7, w * (.95 + .5 * Fx.r(i, 10)), sm, .92 * g * st, i + 400, Math.min(1, cool * 1.05 + .22 * (1 - u) + .05)); }
        // the wave over the ground
        if (t < 5) { double q = t / 5, r = k * 4.2 * (1 - Math.exp(-t * 1.5)); for (int i = 0; i < 90; i++) { double a = (i + Fx.r(i, 11)) / 90 * TAU, d = r * (.86 + .14 * Fx.r(i, 12)); puff(s, x + Math.cos(a) * d, y + k * .10 + q * k * .12, z + Math.sin(a) * d, k * (.20 + .34 * q), new double[]{sm[0] * 1.35, sm[1] * 1.35, sm[2] * 1.35}, .75 * Math.pow(1 - q, 1.3), i + 600, 1); } }
        if (t > .7 && t < 4) { double q = (t - .7) / 3.3; for (int i = 0; i < 44; i++) { double a = i / 44.0 * TAU, d = k * (.7 + 1.5 * q); puff(s, x + Math.cos(a) * d, y + rise * .62, z + Math.sin(a) * d, k * (.10 + .12 * q), new double[]{.95 * day, .95 * day, .97 * day}, .7 * Math.sin(q * Math.PI), i + 800, 1); } }
        Fx.sparks(s, x, y + k * .3, z, t, 170, k * 5.5, 3.2, k * .035, 1, .6, .22, 9); for (int i = 0; i < 90; i++) { double u = (Fx.r(i, 13) + t * .22) % 1, a = Fx.r(i, 14) * TAU + u * 2, d = k * (.4 + 1.6 * Fx.r(i, 15)); s.puff(Stage.SPARK, x + Math.cos(a) * d, y + u * k * 2.4, z + Math.sin(a) * d, k * .014, 1, .5, .15, g * Math.sin(u * Math.PI) * (1 - cool * .5), 0, 0, i); }
        s.light0(x, y + rise * .6, z, k * 3, 10 * (1 - cool), 5 * (1 - cool), 2 * (1 - cool));
    }
    /** A cloud right in front of the eyes would fill the whole screen (and slow it down), so it thins out there. */
    private static void puff(Stage s, double x, double y, double z, double size, double[] c, double a, int i, double age) { double d = Math.sqrt(x * x + y * y + z * z), near = ease(size * .75, size * 1.7, d); if (near <= .01) return; double v = .82 + .36 * Fx.r(i, 20); s.puff(Stage.FIREBALL, x, y, z, size, c[0] * v, c[1] * v, c[2] * v, a * near, Fx.r(i, 21), age, i); }
}
