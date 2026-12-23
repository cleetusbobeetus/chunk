package com.legendcinema.client;

import org.joml.Matrix4f;
import org.joml.Vector3f;

/** Effects worked out from their age alone, so any moment of a movie can be drawn on its own. Ages are in seconds. */
final class Fx {
    private Fx() {}
    static double r(int i, int k) { return K.hash(i * 7.31 + k * 13.7); }
    static double rr(int i, int k) { return r(i, k) * 2 - 1; }

    /** Sparks flying out of a point and falling. */
    static void sparks(Stage s, double x, double y, double z, double age, int n, double speed, double life, double size, double cr, double cg, double cb, int seed) {
        if (age < 0 || age > life) return; for (int i = 0; i < n; i++) { double l = life * (.4 + .6 * r(i, seed)), q = age / l; if (q > 1) continue; double a = r(i, seed + 1) * K.TAU, e = rr(i, seed + 2), c = Math.sqrt(1 - e * e), v = speed * (.3 + .7 * r(i, seed + 3)) * (1 - Math.exp(-age * 2.4)) / 2.4; double px = x + Math.cos(a) * c * v, py = y + (e * .8 + .35) * v - 3.5 * age * age * .5, pz = z + Math.sin(a) * c * v; s.puff(Stage.SPARK, px, py, pz, size * (1 - q * .7), cr, cg, cb, 1 - q * q, r(i, 5), q, i); }
    }
    /** A flash with a ring running out of it. */
    static void pop(Stage s, double x, double y, double z, double age, double size, double cr, double cg, double cb) { if (age < 0 || age > .9) return; double q = age / .9; s.puff(Stage.GLOW, x, y, z, size * (.6 + q), cr, cg, cb, Math.pow(1 - q, 3) * 1.3, 0, q, 0); s.puff(Stage.RING, x, y, z, size * 2.6 * (1 - Math.pow(1 - q, 3)), cr, cg, cb, Math.pow(1 - q, 1.6), 0, q, 0); }
    /** Dust or snow rolling out over the ground. */
    static void dust(Stage s, double x, double y, double z, double age, int n, double reach, double life, double size, double cr, double cg, double cb, double a, int seed) {
        if (age < 0 || age > life) return; double q = age / life, o = 1 - Math.pow(1 - q, 3); for (int i = 0; i < n; i++) { double w = (i + r(i, seed)) / n * K.TAU, d = reach * o * (.55 + .45 * r(i, seed + 1)); s.puff(Stage.SMOKE, x + Math.cos(w) * d, y + size * .35 * (.5 + r(i, seed + 2)) + q * size * .7, z + Math.sin(w) * d, size * (.5 + q) * (.7 + .6 * r(i, seed + 3)), cr, cg, cb, a * Math.min(1, age * 9) * Math.pow(1 - q, 1.4), r(i, seed + 4), q, w + q * rr(i, 9)); }
    }
    /** Something burning that has flown from a to b: fire at the head, smoke behind. */
    static void trail(Stage s, Vector3f head, Vector3f dir, double len, double size, int n, double t, double smoke) { trail(s, head, dir, len, size, n, t, smoke, 1); }
    static void trail(Stage s, Vector3f head, Vector3f dir, double len, double size, int n, double t, double smoke, double gain) {
        double glow = gain * Math.min(.8, 1.5 * len / (n * size)); for (int i = 0; i < n; i++) { double q = ((i + .5) / n + t * 1.7) % 1, o = size * (.25 + q * .7); double x = head.x - dir.x * q * len + rr(i, 1) * o, y = head.y - dir.y * q * len + rr(i, 2) * o, z = head.z - dir.z * q * len + rr(i, 3) * o; if (q < .72) s.puff(Stage.FLAME, x, y, z, size * (1.25 - q * .7), 1, .8, .55, (1 - q / .72) * glow, r(i, 4), q, i + t); if (smoke > 0 && q > .3) s.puff(Stage.SMOKE, x, y, z, size * (.7 + q * 1.4), .2, .17, .16, smoke * (1 - q) * Math.min(1, (q - .3) * 5), r(i, 5), q, i); }
    }
    /** Snow in the air round the camera. */
    static void snow(Stage s, int n, double box, double t, double fall, double wx, double wz, double size, double a) {
        for (int i = 0; i < n; i++) { double x = wrap(r(i, 1) * box + t * wx + Math.sin(t * .9 + i) * .3 - s.cam.x, box), y = wrap(r(i, 2) * box - t * fall * (.7 + .6 * r(i, 4)) - s.cam.y, box), z = wrap(r(i, 3) * box + t * wz - s.cam.z, box); double d = Math.sqrt(x * x + y * y + z * z); if (d < .5) continue; s.puff(Stage.SNOW, s.cam.x + x, s.cam.y + y, s.cam.z + z, size * (.6 + .8 * r(i, 5)), .95, .97, 1, a * Math.min(1, (box / 2 - d) / 2), 0, 0, 0); }
    }
    private static double wrap(double v, double box) { v %= box; if (v < 0) v += box; return v - box / 2; }
    static void confetti(Stage s, double x, double y, double z, double age, int n, double spread, double life, int seed) {
        if (age < 0 || age > life) return; double[][] C = {{.88, .7, .2}, {.85, .12, .14}, {.1, .5, .3}, {.95, .95, .95}, {.2, .5, .95}}; for (int i = 0; i < n; i++) { double a = r(i, seed) * K.TAU, d = spread * Math.sqrt(r(i, seed + 1)) * (1 - Math.exp(-age * 3)), up = spread * (.5 + r(i, seed + 2)) * (1 - Math.exp(-age * 2.5)) - age * 1.5; double[] c = C[i % 5]; s.paper(x + Math.cos(a) * d, y + up, z + Math.sin(a) * d, .07 + .05 * r(i, 4), c[0], c[1], c[2], Math.min(1, (life - age) * 2), r(i, 5), age * (4 + 5 * r(i, 6)) + i); }
    }
    /** A thin straight thing between two points: a rein, a rope, a chain. */
    static void stick(Stage s, Vector3f a, Vector3f b, double w, double cr, double cg, double cb, double glow) {
        Vector3f d = new Vector3f(b).sub(a); float l = d.length(); if (l < 1e-4) return; Matrix4f m = new Matrix4f().translate((a.x + b.x) / 2, (a.y + b.y) / 2, (a.z + b.z) / 2).rotate(new org.joml.Quaternionf().rotationTo(0, 1, 0, d.x / l, d.y / l, d.z / l)).scale((float) w * 2, l * 2, (float) w * 2); s.draw("gift", m).tint(cr, cg, cb).glow(glow).noShadow();
    }
    static void rope(Stage s, Vector3f a, Vector3f b, double sag, int n, double w, double cr, double cg, double cb) { Vector3f p = new Vector3f(a); for (int i = 1; i <= n; i++) { float q = i / (float) n; Vector3f c = new Vector3f(a).lerp(b, q); c.y -= (float) (sag * 4 * q * (1 - q)); stick(s, p, c, w, cr, cg, cb, 0); p = c; } }
}
