package com.legendcinema.client;

import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.Vec3;

import static com.legendcinema.client.K.*;

/** The nuke going off in the world: flash, fireball, the wave along the ground, and a mushroom cloud that climbs and drifts apart; burning ground thrown over the land, then a minute of ash and smoke over the ruins. */
final class Blast {
    private Blast() {}
    private static final double LIFE = 15, AFTER = 75; private static net.minecraft.client.multiplayer.ClientLevel in; private static final double[][] FIRES = new double[16][]; private static Vec3 at; private static double t = -1, R;
    /** What else comes down after the bang: 1 the leprechaun's gold, 2 the elf's presents. */
    static int rain;
    static void start(Vec3 p, int radius) { rain = 0; at = p; R = Math.max(8, Math.min(60, radius)); t = 0; in = Minecraft.getInstance().level; java.util.Arrays.fill(FIRES, null); }
    static void end() { t = -1; }
    static void tick(double dt) { if (t >= 0) { t += dt; Minecraft mc = Minecraft.getInstance(); if (t > AFTER || mc.level != in || t > LIFE && mc.player != null && mc.player.position().distanceTo(at) > R * 6 + 60) t = -1; } }
    static boolean on() { return t >= 0; }
    static double age() { return Math.max(0, t); }
    /** For the film test. */
    static void seek(double s) { t = s; }
    static double flash() { return t < 0 ? 0 : 1.15 * Math.exp(-t * 3.6); }
    static double[] quake() { if (t < 0 || t > 4) return null; Vec3 p = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition(); double k = 5 * Math.exp(-t * 1.5) / (1 + p.distanceTo(at) / (R * 5)); return new double[]{k * (Math.sin(t * 47) + .5 * Math.sin(t * 81)), k * (Math.sin(t * 53 + 1) + .5 * Math.sin(t * 91))}; }

    static void effects(Stage s, Vec3 c) {
        WorldShots.daylight(s); double x = at.x - c.x, y = at.y - c.y, z = at.z - c.z, k = R, g = 1 - ease(LIFE - 5, LIFE, t), rise = k * 2.9 * (1 - Math.exp(-t * .55)), grow = 1 - Math.exp(-t * 2.2), cool = Math.min(1, t / 6.5), day = s.sky.y / .5;
        double[] sm = {.46 * (.5 + .5 * day), .39 * (.5 + .5 * day), .34 * (.5 + .5 * day)};
        thrown(s, x, y, z, k, day); if (rain > 0) rain(s, x, y, z, k); after(s, c, day); if (t > LIFE) return;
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
    private static void rain(Stage s, double x, double y, double z, double k) {
        if (t > 9) return; double[][] C = {{.8, .08, .10}, {.08, .45, .2}, {.15, .3, .85}, {.95, .95, .97}}; for (int i = 0; i < 110; i++) { double a = Fx.r(i, 91) * TAU, out = k * (.35 + 1.25 * Fx.r(i, 92)), up = k * (.9 + 1.1 * Fx.r(i, 93)), g = k * .55, life = 2 * up / g, q = Math.min(t - .05, life); if (q < 0) continue; boolean down = t - .05 > life; double d = out * q * (1 - .05 * q), px = x + Math.cos(a) * d, py = y + up * q - g * q * q / 2 + (down ? .15 : 0), pz = z + Math.sin(a) * d, sz = rain == 1 ? 2.6 + 2.2 * Fx.r(i, 94) : 1.3 + 1.2 * Fx.r(i, 94), sp = down ? life : q;
            var m = new org.joml.Matrix4f().translate((float) px, (float) py, (float) pz).rotateXYZ((float) (sp * 6 + i), (float) (sp * 4 + i), (float) (sp * 5)).scale((float) (sz * (1 - ease(8, 9, t)))); if (rain == 1) { s.draw("coin", m).glow(.25); if (i % 3 == 0) s.puff(Stage.SPARK, px, py, pz, 1.1 * Math.abs(Math.sin(t * 7 + i)), 1, .85, .35, .9, 0, 0, i); } else { double[] c = C[i % 4]; s.draw("gift", m).tint(c[0], c[1], c[2]); s.draw("gift_ribbon", m); } }
    }
    /** Pieces of the ground on fire, each with its own trail of smoke, thrown out of the fireball and down on the land around it. */
    private static void thrown(Stage s, double x, double y, double z, double k, double day) {
        if (t > 6.5) return; for (int i = 0; i < 30; i++) { double a = Fx.r(i, 61) * TAU, out = k * (.55 + .75 * Fx.r(i, 62)), up = k * (.75 + .8 * Fx.r(i, 63)), g = k * .62, life = 2 * up / g;
            for (int n = 0; n < 12; n++) { double q = t - .05 - n * .085; if (q < 0 || t - .05 > life + 1.2) continue; boolean down = q > life; if (down) q = life; double d = out * q * (1 - .06 * q), px = x + Math.cos(a) * d, py = y + up * q - g * q * q / 2, pz = z + Math.sin(a) * d, w = n / 12.0, size = k * (.045 + .10 * w); if (n < 4 && !down) s.puff(Stage.FLAME, px, py, pz, k * (.10 - .015 * n), 1, .62, .26, 1 - n * .2, Fx.r(i, 64), w, i + n); s.puff(Stage.SMOKE, px, py, pz, size, .30 * day, .25 * day, .23 * day, .5 * (1 - w) * (1 - ramp(life, life + 1.2, t)), Fx.r(i + n, 65), w, i + n); }
            if (t > life && t < life + .8) Fx.pop(s, x + Math.cos(a) * out * life * (1 - .06 * life), y + 1, z + Math.sin(a) * out * life * (1 - .06 * life), t - life, k * .10, 1, .55, .2); }
    }
    /** The ruins: smoke standing over the fires, embers in the air, ash coming down round whoever is there. */
    private static void after(Stage s, Vec3 c, double day) {
        double in1 = ease(4, 9, t), g = in1 * (1 - ease(AFTER - 14, AFTER, t)); if (g <= 0) return; var l = Minecraft.getInstance().level; if (l == null) return;
        for (int i = 0; i < FIRES.length; i++) { double a = (i + .7 * Fx.r(i, 71)) / FIRES.length * TAU, d = R * (.75 + 1.25 * Fx.r(i, 72)); if (FIRES[i] == null) { double wx = at.x + Math.cos(a) * d, wz = at.z + Math.sin(a) * d; int h = l.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, (int) Math.floor(wx), (int) Math.floor(wz)); FIRES[i] = new double[]{wx, h <= l.getMinY() ? Double.NaN : h, wz}; }
            double[] f = FIRES[i]; if (Double.isNaN(f[1])) continue; double tall = R * (.5 + .5 * Fx.r(i, 73)); s.puff(Stage.GLOW, f[0] - c.x, f[1] + .8 - c.y, f[2] - c.z, R * .10 * (.85 + .15 * Math.sin(t * 9 + i)), 1, .42, .12, .55 * g, 0, 0, 0);
            for (int n = 0; n < 13; n++) { double u = (n / 13.0 + t * .055 + Fx.r(i, 74)) % 1, px = f[0] - c.x + Math.sin(u * 3 + i) * .8 + u * u * tall * .35, py = f[1] - c.y + .5 + u * tall, pz = f[2] - c.z + Math.cos(u * 4 + i) * .8, size = R * (.035 + .13 * u), near = ease(1.5, 6, Math.sqrt(px * px + py * py + pz * pz)); s.puff(Stage.SMOKE, px, py, pz, size, .17 * day + .02, .15 * day + .02, .15 * day + .02, .55 * g * near * Math.min(1, u * 8) * (1 - u), Fx.r(i * 13 + n, 75), u, i + n); } }
        double close = 1 - ease(R * 2.6, R * 4, Minecraft.getInstance().player == null ? 999 : Minecraft.getInstance().player.position().distanceTo(at)); if (close <= 0) return; double box = 22;
        for (int i = 0; i < 260; i++) { double sway = Math.sin(t * .8 + i) * .5, px = wrap(Fx.r(i, 81) * box + t * .5 + sway - c.x, box), py = wrap(Fx.r(i, 82) * box - t * (.7 + .7 * Fx.r(i, 83)) - c.y, box), pz = wrap(Fx.r(i, 84) * box + t * .2 - c.z, box), d = Math.sqrt(px * px + py * py + pz * pz); if (d < .7) continue; double al = g * close * Math.min(1, (box / 2 - d) / 3); if (al <= 0) continue; if (i % 7 == 0) s.puff(Stage.SPARK, px, -py, pz, .05, 1, .5, .15, al * (.6 + .4 * Math.sin(t * 11 + i)), 0, 0, i); else { double v = (.30 + .25 * Fx.r(i, 85)) * (.3 + .7 * day); s.puff(Stage.SNOW, px, py, pz, .035 + .04 * Fx.r(i, 86), v, v * .97, v * .95, .8 * al, 0, 0, 0); } }
    }
    private static double wrap(double v, double b) { v %= b; if (v < 0) v += b; return v - b / 2; }
    /** A cloud right in front of the eyes would fill the whole screen (and slow it down), so it thins out there. */
    private static void puff(Stage s, double x, double y, double z, double size, double[] c, double a, int i, double age) { double d = Math.sqrt(x * x + y * y + z * z), near = ease(size * .75, size * 1.7, d); if (near <= .01) return; double v = .82 + .36 * Fx.r(i, 20); s.puff(Stage.FIREBALL, x, y, z, size, c[0] * v, c[1] * v, c[2] * v, a * near, Fx.r(i, 21), age, i); }
}
