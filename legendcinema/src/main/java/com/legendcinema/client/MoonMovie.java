package com.legendcinema.client;

import com.legendcinema.Score;
import net.minecraft.client.gui.GuiGraphics;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import static com.legendcinema.client.K.*;

/** TO THE MOON, the second nuke, beats 0-40: a man, a rocket he built himself, a hug, and the glass dome over the world. After that {@link MoonShots}. */
final class MoonMovie {
    private MoonMovie() {}
    static final double POLE = .335, SEAT = 6.45;
    private static final Rig.Track ACT = new Rig.Track().at(0, 1, "rs -20, ro 44, re 96, ls 12, lo 10, le 30, lls 6, rls -4, hy 24, hp -14, lean -4")
            .at(2.8, .5, ">rs -20, ro 44, re 96, ls 60, lo 12, le 105, hy -14, hp 4, lean 2, brow -.3").at(3.7, .3, ">rs 96, ro 18, re 84, ls 60, lo 12, le 105, hy -20, hp 2, lean -6, brow .6").at(4.5, .3, ">rs 104, ro 10, re 60, ls 50, lo 14, le 118, hy -16, hp -6, lean -10, twist 8, brow .4").at(5.2, .35, ">rs 20, ro 24, re 40, ls 168, lo 34, le 20, twist -34, hy -12, lean -6, brow -.6, mouth 1").at(5.7, .3, "rs 30, ro 20, re 70, ls 60, lo 40, le 40, lean 10, brow -.8");
    private static final Rig.Track RIDE = new Rig.Track().at(8, .1, "hy 0, hp 0, brow .9, mouth 1").at(8.5, .3, ">hy 74, hp 4, hr 0, brow .8, mouth 5").at(9.4, .3, "hy 66, hp 10, hr -8, brow -.6, mouth 5").at(10.2, .2, ">hy 78, hp -4, brow .9, mouth 2").at(11, .25, ">hy 70, hp 16, hr -10, brow -1, mouth 5").at(11.7, .2, ">hy 84, hp -2, hr 8, brow 1, mouth 2")
            .at(12.2, .15, ">hy 60, hp -14, brow 1, mouth 4").at(14, .4, "hy 66, hp -12, hr 6, brow 1, mouth 4").at(16, .3, ">hy 80, hp -20, hr -8, brow .6, mouth 1").at(17, .3, ">hy 62, hp -12, hr 6, brow 1, mouth 4").at(21, .2, "hy 58, hp -22, brow .6, mouth 0").at(23.4, .3, ">hy 72, hp -10, hr 4, brow .7, mouth 0").at(24.5, .2, ">hy 20, hp -34, brow .2, mouth 5").at(25.1, .2, ">hy 34, hp -38, brow 1, mouth 4")
            .at(30.4, .1, "hy 60, hp 6, brow .6, mouth 5").at(30.9, .2, ">hy 78, hp 14, hr 0, brow .9, mouth 2").at(31.6, .3, "hy 84, hp 24, hr -6, brow 1, mouth 2").at(32.1, .15, ">hy 64, hp -14, brow 1, mouth 4").at(40, .1, "hy 64, hp -14, brow 1, mouth 4");

    static void ship(Stage s, Matrix4f m) { s.draw("moonrocket", m); }
    static Matrix4f seat(Matrix4f m) { return new Matrix4f(m).translate((float) (POLE + .15), (float) SEAT, 0).rotateY((float) (-Math.PI / 2)); }
    /** Him on it. black: how burnt he is. */
    static Rig rider(Stage s, Matrix4f m, double b, double squeeze, double loose, double wind, String eyes, double black) {
        Rig r = new Rig(RIDE.get(b)); double t = s.time; r.add("hp", 5 * wind * Math.sin(t * 43)).add("hr", 6 * wind * Math.sin(t * 37 + 1)).add("side", 3 * wind * Math.sin(t * 29)); r.at(seat(m), 1).hug(POLE, squeeze, loose, t); r.eyes = eyes; r.wind = wind; r.r = r.g = r.b = (float) (1 - .72 * black); return r.boss(s);
    }
    static void engine(Stage s, Matrix4f m, double len, double power, double t) { NukeMovie.engine(s, m, -.55, 1.05, len, power, t); }
    static Vector3f at(Matrix4f m, double x, double y, double z) { return m.transformPosition(new Vector3f((float) x, (float) y, (float) z)); }

    static void shoot(Stage s, double b) {
        if (b < 14) pad(s, b); else if (b < 18) ride(s, b); else if (b < 21) gone(s, b); else if (b < 32) heaven(s, b); else if (b < 36) fall(s, b); else if (b < 38) gone(s, b); else dive(s, b);
    }

    // ------------------------------------------------------------------ the desert
    private static void desert(Stage s) { s.skyMode = Stage.DAY; s.sun(.62, .50, .62); s.sunCol.set(2.0f, 1.62f, 1.15f); s.sky.set(.36f, .45f, .62f); s.ground.set(.25f, .18f, .12f); s.fog.set(.80f, .70f, .60f); s.fogD = .0016f; s.shadowAt.set(0, 4.5f, 0); s.shadowR = 9; s.far = 900; s.saturation = 1.16f; }
    private static double height(double b) { return b < 12 ? 1.62 : 1.62 + 3.4 * Math.pow(b - 12, 2.5); }
    private static void pad(Stage s, double b) {
        double t = b * Score.BEAT, fire = ramp(11.92, 12.25, b), y = height(b); desert(s); s.draw("pad", new Matrix4f());
        Matrix4f m = new Matrix4f().translate((float) (.05 * fire * Math.sin(t * 90)), (float) (y + (b > 8 && b < 12 ? .05 * hit(8, 1.2, b) * Math.sin((b - 8) * 20) : 0)), 0).rotateY(.10f); if (b > 11 && b < 12) m.rotateZ((float) (.012 * ramp(11, 12, b) * Math.sin(t * 70))); ship(s, m);
        // vapour off the tanks
        for (int i = 0; i < 26; i++) { double u = (Fx.r(i, 1) + t * .45) % 1, a = Fx.r(i, 2) * TAU; s.puff(Stage.SMOKE, Math.cos(a) * (1.3 + u * 2), 1.4 + Fx.r(i, 4) * .8 - u * .5, Math.sin(a) * (1.3 + u * 2), .4 + u * .9, .96, .97, 1, .30 * (1 - u) * (1 - fire), Fx.r(i, 3), u, i); }
        if (b < 8) {
            Matrix4f p; String eyes = b > 4.2 && b < 4.5 ? "shut" : "open"; double[] v = ACT.get(b); Rig r = new Rig(v);
            if (b < 5.7) { r.add("hp", b < 2.8 ? 4 * beat(b) : 0).at(1.95, .5, 2.35, 8).boss(s); }
            else if (b < 7) {       // the run on the spot, then off like a shot
                double f = (b - 5.7) * 17, go = in(6.45, 7, b); r = new Rig(Rig.pose("lean 26, hp -16, rs 0, ro 20, re 90, ls 0, lo 20, le 90, brow -1, mouth 1")); r.add("rs", 70 * Math.sin(f)).add("ls", -70 * Math.sin(f)).add("rls", -55 * Math.sin(f) + 20).add("lls", 55 * Math.sin(f) + 20).add("rlk", 50 + 40 * Math.cos(f)).add("llk", 50 - 40 * Math.cos(f)).add("up", .05 * Math.abs(Math.sin(f)));
                double x = lerp(2.5, 2.2, go), z = lerp(4.4, 1.6, go); r.at(x, .5, z, 190); r.boss(s); for (int i = 0; i < 14; i++) { double u = (Fx.r(i, 1) + t * 3) % 1; s.puff(Stage.SMOKE, x + Fx.rr(i, 2) * .3, .55 + u * .3, z + .2 + u * 1.3, .10 + .3 * u, .80, .66, .48, .5 * (1 - u), Fx.r(i, 3), u, i); }
            } else {                // the leap: far too high for a man in boots
                double q = b - 7, u = Math.sin(q * Math.PI / 2 * .98), x = lerp(2.2, POLE + .5, ramp(0, 1, q)), z = lerp(1.6, 0, ease(0, 1, q)), h = .5 + (y + SEAT - .1) * u; r = new Rig(Rig.pose("lean 6, hp -26, rs 150, ro 38, re 10, ls 150, lo 38, le 10, rls 40, rlo 30, rlk 70, lls 20, llo 30, llk 60, brow -1, mouth 1")); r.add("rs", 14 * Math.sin(b * 22)).add("ls", -14 * Math.sin(b * 22)).add("lls", 22 * Math.sin(b * 25)).add("rls", -22 * Math.sin(b * 25)); r.wind = .8; r.at(new Matrix4f().translate((float) x, (float) h, (float) z).rotateY((float) lerp(-3.0, -1.47, q)), 1).boss(s); Fx.dust(s, 2.2, .5, 1.6, (b - 7) * Score.BEAT, 26, 2.4, 1.1, .5, .82, .68, .5, .7, 4);
            }
            // the coffee: he drinks, and throws it over his shoulder
            if (b > 2.4 && b < 7) { Vector3f c; double turn = 0; if (b < 5.15) c = Rig.pos(b < 5 ? r.handR : r.handL); else { double q = (b - 5.15) * Score.BEAT; c = new Vector3f((float) (2.35 + 1.5 * q), (float) (2.7 + 5.4 * q - 7 * q * q), (float) (2.2 - 3 * q)); turn = q * 16; } if (b >= 4.9 && b < 5.15) c = Rig.pos(r.handL); s.draw("cup", new Matrix4f().translate(c.x, c.y - .02f, c.z + .05f).rotateX((float) (turn + (b > 4.2 && b < 4.7 ? -.9 : 0))).rotateZ((float) (turn * .7)).scale(1.25f)); if (turn > 0) for (int i = 0; i < 18; i++) { double q = (b - 5.15) * Score.BEAT - Fx.r(i, 1) * .25; if (q > 0) s.puff(Stage.SMOKE, 2.35 + 1.5 * q + Fx.rr(i, 2) * q, 2.8 + 5 * q - 8 * q * q + Fx.rr(i, 3) * q * .6, 2.2 - 3 * q, .05, .30, .17, .08, .9, 0, 0, i); } }
            r.eyes = eyes;
        } else {
            double sq = ease(8.6, 9.4, b) * .6 + .4 * ramp(10.6, 11.6, b); String eyes = b < 8.7 ? "wide" : b < 9.9 ? "shut" : b < 10.8 ? "wide" : b < 11.5 ? "shut" : "wide"; rider(s, m, b, sq + .25 * Math.sin(b * 12) * ramp(10.6, 11.6, b), b < 8.4 ? .8 * (1 - ramp(8.05, 8.4, b)) : .35 * ramp(12, 13, b), .25 * ramp(11, 12, b) + .75 * fire, eyes, 0);
            if (b < 9.4) { Vector3f c = at(m, POLE, SEAT + 1.5, 0); double a = (b - 8) * Score.BEAT; Fx.pop(s, c.x, c.y, c.z + .5, a, .5, 1, .85, .5); Fx.sparks(s, c.x, c.y, c.z + .3, a, 40, 5, .6, .06, 1, .8, .4, 6); s.shake(2.4 * hit(8, .8, b)); }
            if (b > 9.6 && b < 12) for (int i = 0; i < 8; i++) { double u = ((b - 9.6) * .8 + i / 8.0) % 1; Vector3f h = at(m, POLE + .3 + .2 * Fx.rr(i, 1), SEAT + 1.7 - u * .5, .34 + .1 * Fx.r(i, 2)); s.puff(Stage.GLOW, h.x, h.y, h.z, .035, .6, .85, 1, .9 * (1 - u), 0, 0, 0); }     // sweat
        }
        if (fire > 0) {
            engine(s, m, 5 + 8 * fire, fire, t); s.light0(0, Math.max(1.5, y - 1.5), 0, 24, 26 * fire, 14 * fire, 5.5f * fire); double a = (b - 12) * Score.BEAT;
            for (int i = 0; i < 260; i++) { double born = Fx.r(i, 1) * 1.0, g = a - born; if (g < 0) continue; double w = Fx.r(i, 2) * TAU, d = 2.4 + 17 * (1 - Math.exp(-g * 1.9)) * (.5 + .5 * Fx.r(i, 3)), z = 1.3 + g * 3.4; s.puff(Stage.SMOKE, Math.cos(w) * d, .3 + z * .5 + g * 1.5 * Fx.r(i, 4), Math.sin(w) * d, z * 1.1, .98, .90, .80, Math.min(1, g * 5) * .8 * Math.exp(-g * .5), Fx.r(i, 5), Math.min(1, g / 2), w); } s.shake(1.4 * fire + 2 * hit(12, .8, b));
        }
        if (b < 3) { double[] c = path(b, new double[]{0, 1.0, 12.8, 5.2, 0, 11.6, 0, 50}, new double[]{1.1, 1.8, 8.0, 7.4, .1, 6.9, 0, 50}, new double[]{2.2, 1.7, 4.4, 7.6, .25, 4.2, 0, 50}, new double[]{3, 1.5, 2.5, 7.7, .95, 2.9, 0, 50}); s.view(c[0], c[1], c[2], c[3], c[4], c[5], c[6]); s.roll = (float) (.05 * (1 - ramp(0, 3, b))); }
        else if (b < 5.7) { double q = (b - 3) / 2.7; s.view(1.25 + .25 * q, 1.75, 5.15 - .25 * q, 1.75, 2.2, 2.2, 42); s.roll = -.03f; }
        else if (b < 6.75) { double q = b - 5.7; s.view(.5 - .1 * q, .95, 8.4 - .3 * q, 1.7, 2.1, 2.8, 48); s.roll = .04f; }
        else if (b < 8) { double q = ease(6.75, 8, b); s.view(3.6 - .6 * q, 1.0 + 6.9 * q, 7.2 - 2.6 * q, .75, 1.9 + 6.7 * q, .4, 58 - 8 * q); s.roll = (float) (-.10 * q); }
        else if (b < 11.95) { double q = (b - 8) / 4; s.view(1.75 - .4 * q, y + 8.25 - .1 * q, 3.3 - .75 * q, .34, y + 7.93, .05, 46 - 6 * q); s.roll = (float) (-.06 + .10 * q); s.shake(.5 * ramp(11, 12, b)); }
        else { double q = b - 12; s.view(6.6 + q * .8, 1.5 + q * .5, 12.5 + q * 1.6, 0, Math.min(y + 5.2, 5.6 + q * 13), 0, 62 + q * 3); s.roll = .05f; }
        s.fade = (float) (1 - ramp(0, .5, b)); s.flash = (float) (.75 * hit(12, .5, b) + .35 * hit(8, .25, b)); s.flashCol.set(1, .92f, .78f);
    }

    // ------------------------------------------------------------------ up
    private static void ride(Stage s, double b) {
        double t = b * Score.BEAT, q = (b - 14) / 4; s.skyMode = Stage.CLIMB; s.skyMix = (float) ease(.35, 1, q); s.sun(.55, .45, .70); s.sunCol.set(2.1f, 1.8f, 1.4f); s.sky.set(.36f, .45f, .64f).mul((float) (1 - .6 * s.skyMix)); s.ground.set(.30f, .24f, .18f); s.shadowAt.set(0, 7, 0); s.shadowR = 7; s.far = 1500;
        Matrix4f m = new Matrix4f().translate((float) (.05 * Math.sin(t * 80)), 0, (float) (.05 * Math.cos(t * 97))).rotateZ((float) (.05 * Math.sin(t * 3))).rotateY((float) (.12 + .1 * Math.sin(t * 2.2))); ship(s, m); if (b >= 16) s.draw("pad", new Matrix4f().translate(-20, (float) (-150 - 260 * (b - 16)), 10)).noShadow(); engine(s, m, 13, 1, t); s.light0(0, -2, 0, 12, 15, 8, 3.2);
        rider(s, m, b, .3, .55 + .45 * Math.sin(b * 3.1), 1, b < 14.8 ? "wide" : b < 16 ? "shut" : "wide", 0);
        for (int i = 0; i < 60; i++) { double u = (Fx.r(i, 1) + t * 1.5 * (1 + .4 * Fx.r(i, 6))) % 1, a = Fx.r(i, 2) * TAU, d = 7 + 24 * Fx.r(i, 3); if (i < 40) s.puff(Stage.SMOKE, Math.cos(a) * d, 60 - u * 120, Math.sin(a) * d, 4 + 6 * Fx.r(i, 4), 1, 1, 1, .6 * (1 - s.skyMix) * Math.sin(u * Math.PI) * ease(6, 12, d), Fx.r(i, 5), .3, i, 2.2); double e = 1.6 + 4 * Fx.r(i, 7); s.beam(Math.cos(a) * e, 14 - u * 26, Math.sin(a) * e, Math.cos(a) * e, 16.5 - u * 26, Math.sin(a) * e, .018, .85, .93, 1, .55); }
        for (int i = 0; i < 30; i++) { double u = (i / 30.0 + t * 1.2) % 1; s.puff(Stage.SMOKE, Fx.rr(i, 1) * (1 + u * 4), -9 - u * 40, Fx.rr(i, 2) * (1 + u * 4), 2.4 + u * 6, .95, .92, .9, .8 * (1 - u) * Math.min(1, u * 7), Fx.r(i, 3), u, i); }
        if (b < 16) { double k = (b - 14) / 2; s.view(1.75 - .5 * k, 7.0 + .5 * k, 2.6 - .25 * k, .38, 7.9, 0, 48 + 6 * k); s.roll = (float) (-.14 + .20 * k); }
        else { double k = (b - 16) / 2; s.view(2.7 - 1.0 * k, 11.6 + .6 * k, 3.4 + .4 * k, .25, 6.6, 0, 58 + 6 * k); s.roll = (float) (.16 - .26 * k); }
        double v = b - 17; if (v > 0) { double g = v * Score.BEAT, o = 1 - Math.exp(-g * 3.2); for (int i = 0; i < 64; i++) { double a = i / 64.0 * TAU, d = 1 + 6 * o; s.puff(Stage.SMOKE, Math.cos(a) * d, 9.5 - g * 13, Math.sin(a) * d, .8 + g * 1.7, 1, 1, 1, .7 * Math.exp(-g * 2.6), Fx.r(i, 1), g, a); } }
        s.shake(1.1 + 2.4 * hit(17, .8, b)); s.flash = (float) (.6 * hit(14, .3, b) + .35 * hit(17, .3, b)); s.split = .004f;
    }

    /** From the desert floor: 18-21 he gets smaller and smaller until he is a star that goes "ting"; 36-38 the star comes back. */
    private static void gone(Stage s, double b) {
        boolean back = b > 30; double t = b * Score.BEAT; desert(s); s.draw("pad", new Matrix4f()); s.shadowAt.set(0, 2, 0); s.shadowR = 14; Vector3f d = new Vector3f(-.10f, .93f, -.36f).normalize(); double q = back ? 1 - ramp(36, 38.1, b) : ramp(18, 20.5, b), far = back ? 40 + 620 * Math.pow(q, 1.4) : 46 + 640 * Math.pow(q, 1.5); Vector3f p = new Vector3f(d).mul((float) far).add(0, 2, 0);
        if (back || b < 20.5) {
            Matrix4f m = new Matrix4f().translate(p.x, p.y, p.z).rotate(new org.joml.Quaternionf().rotationTo(0, 1, 0, back ? -d.x : d.x, back ? -d.y : d.y, back ? -d.z : d.z)).translate(0, -5, 0); ship(s, m); rider(s, m, b, .3, .8, 1, "wide", back ? .4 : 0);
            if (!back) { engine(s, m, 16, 1, t); s.puff(Stage.GLOW, p.x, p.y, p.z, 9 + 16 * q, 1, .7, .35, .7, 0, 0, 0); for (int i = 0; i < 90; i++) { double u = i / 90.0, e = 2 + (far - 6) * u; s.puff(Stage.SMOKE, d.x * e + Math.sin(u * 9 + t * .3) * (1 - u) * 2.2, d.y * e + 2, d.z * e + Math.cos(u * 7) * (1 - u) * 2, 2.6 + 3 * (1 - u) + e * .012, 1, .96, .90, .75, Fx.r(i, 1), .5, i); } }
            else { Vector3f n = new Vector3f(p), f = new Vector3f(d).negate(); Fx.trail(s, n, f, 60 + 70 * q, 5 + 8 * q, 70, t, .55); s.puff(Stage.GLOW, p.x, p.y, p.z, 26 - 6 * q, 1, .55, .2, .8, 0, 0, 0); s.puff(Stage.GLOW, p.x, p.y, p.z, 9, 1, .9, .7, .95, 0, 0, 0); s.light0(0, 14, 0, 30, 14 * (1 - q), 6 * (1 - q), 2 * (1 - q)); }
        } else { double a = hit(20.55, .5, b); if (b > 20.5) { s.puff(Stage.GLOW, p.x, p.y, p.z, 60 * a, 1, .95, .8, a, 0, 0, 0); double w = 70 * a + 4; s.beam(p.x - w, p.y, p.z, p.x + w, p.y, p.z, 1.6, 1, .97, .85, a); s.beam(p.x, p.y - w * .8f, p.z + w * .4, p.x, p.y + w * .8, p.z - w * .4, 1.6, 1, .97, .85, a); s.puff(Stage.RING, p.x, p.y, p.z, 90 * (1 - a), 1, .95, .8, a * .7, 0, 0, 0); } }
        if (!back) { double a = (b - 14.4) * Score.BEAT; for (int i = 0; i < 120; i++) { double w = Fx.r(i, 2) * TAU, e = 2 + 7 * Fx.r(i, 3), z = 2 + a * .5 + 1.5 * Fx.r(i, 4); s.puff(Stage.SMOKE, Math.cos(w) * e, z * .5 + a * .5 * Fx.r(i, 5), Math.sin(w) * e, z, .96, .88, .78, .42 * Math.exp(-(a - 1.5) * .3), Fx.r(i, 6), .8, w); } }
        double u = back ? (b - 36) / 2 : (b - 18) / 3; s.view(1.2 + .3 * u, 1.35, 15.5 + .5 * u, back ? -.2 : lerp(-.4, -1.0, u), back ? lerp(26, 21, u) : lerp(15, 27, ease(0, .8, u)), 0, back ? 62 - 6 * u : 60 - 8 * u); s.shake(back ? .3 + 1.5 * (1 - q) : .9 * (1 - u)); s.flash = (float) ((back ? .4 : .6) * hit(back ? 36 : 18, .3, b)); if (back) s.sunCol.mul((float) (.75 + .25 * q));
    }

    // ------------------------------------------------------------------ the top of the sky. The place he hits is 0 0 0; the glass curves away from it on every side
    private static double reveal(double b) { return b < 26 ? 0 : 3 + 330 * Math.pow(ramp(26, 30.5, b), 1.9) + 12 * ramp(26, 26.6, b); }
    private static double cracks(double b) { return b < 26 ? 0 : 3.2 * out(26, 26.4, b) + 1.6 * out(26.5, 26.9, b) + 5 * ease(29.6, 31.9, b); }
    private static void moon(Stage s, double b) {     // on its chain; it takes the blow too
        double a = b < 26 ? .02 * Math.sin(b * .8) : .02 + .30 * Math.exp(-(b - 26) * .12) * Math.sin((b - 26) * 1.25), len = 9, r = 7.2; Matrix4f m = new Matrix4f().translate(-13, .05f, -13).rotateZ((float) a).rotateX((float) (a * .6)); Vector3f top = m.transformPosition(new Vector3f(0, -.2f, 0)), hook = m.transformPosition(new Vector3f(0, (float) -len, 0));
        for (int i = 0; i < 9; i++) { double u = i / 9.0, v = (i + 1.05) / 9.0; Vector3f p = new Vector3f(top).lerp(hook, (float) u), n = new Vector3f(top).lerp(hook, (float) v); Fx.stick(s, p, n, i % 2 == 0 ? .20 : .11, .55, .58, .64, 0); } Fx.stick(s, new Vector3f(top).add(-1.4f, 0, 0), new Vector3f(top).add(1.4f, 0, 0), .22, .45, .48, .54, 0);
        s.draw("moonprop", new Matrix4f(m).translate(0, (float) (-len - 1.3 * r), 0).rotateY(.5f).scale((float) r)); s.puff(Stage.GLOW, hook.x, hook.y - 1.3 * r, hook.z, r * 2.6, .9, .9, .75, .16, 0, 0, 0);
    }
    /** The rocket under the dome: up to 26, off the glass, slowly over, and at 32 it hangs nose down. */
    private static Matrix4f ship(double b) {
        if (b < 26) return new Matrix4f().translate(0, (float) (-10.8 - 26 * (26 - b)), 0).rotateY(.12f);
        double g = b - 26, back = 2.4 * (1 - Math.exp(-g * 1.8)) + .5 * g, over = Math.PI * .97 * ease(28.9, 32, b) + .10 * Math.sin(g * 5) * Math.exp(-g * .8), sq = 1 - .42 * hit(26, .5, b) * Math.cos(g * 13); return new Matrix4f().translate(0, (float) (-5.4 - back - .6), 0).rotateZ((float) -over).rotateY(.12f).translate(0, (float) (-5.4 * sq), 0).scale((float) (1 / Math.sqrt(sq)), (float) sq, (float) (1 / Math.sqrt(sq)));
    }
    static void shards(Stage s, double x, double y, double z, double age, int n, double spread, double fall, int seed) { for (int i = 0; i < n; i++) { double a = Fx.r(i, seed) * TAU, d = spread * Math.sqrt(Fx.r(i, seed + 1)) * (1 - Math.exp(-age * 2.4)), q = y - fall * age * (.4 + .8 * Fx.r(i, seed + 2)) - fall * age * age * .5; s.draw("shard" + i % 3, new Matrix4f().translate((float) (x + Math.cos(a) * d), (float) q, (float) (z + Math.sin(a) * d)).rotateX((float) (age * 5 * Fx.rr(i, 3) + i)).rotateY((float) (age * 4 * Fx.rr(i, 4))).scale((float) (.12 + .30 * Fx.r(i, 5)))).glass(); } }
    private static void heaven(Stage s, double b) {
        double t = b * Score.BEAT, age = (b - 26) * Score.BEAT; s.skyMode = Stage.SPACE; s.sun(.5, .55, .62); s.sunCol.set(1.6f, 1.5f, 1.35f); s.sky.set(.12f, .19f, .30f); s.ground.set(.14f, .22f, .36f); s.far = 2600; s.near = .08f; s.vignette = .5f; s.bloom = 1; s.exposure = 1.05f;
        NukeMovie.planet(s, 0, -640, 0, 478, 1.9 + t * .012); moon(s, b); s.draw("dome", new Matrix4f()).firm(Math.max(0, age), cracks(b), reveal(b), b < 26 ? .25 + .75 * ease(23.6, 26, b) : 1 - .7 * ease(26, 28, b));
        Matrix4f m = ship(b); ship(s, m); double thrust = b < 26 ? 1 : b < 27.5 ? .25 + .2 * Math.sin(b * 40) : 0; if (thrust > 0) engine(s, m, 11 * thrust, thrust, t); Vector3f body = at(m, 0, 5, 0); s.shadowAt.set(body); s.shadowR = 8;
        if (thrust <= 0) for (int i = 0; i < 16; i++) { double u = (i / 16.0 + t * .5) % 1; Vector3f p = at(m, 0, -.6, 0); s.puff(Stage.SMOKE, p.x + Fx.rr(i, 1) * u, p.y + u * 1.4, p.z + Fx.rr(i, 2) * u, .3 + u, .35, .33, .33, .5 * (1 - u), Fx.r(i, 3), u, i); }
        if (b < 26.25 || b >= 30.45) rider(s, m, b, b > 30 ? .8 : .3, b < 26 ? .35 + .3 * Math.sin(b * 3) : 0, b < 26 ? .35 : 0, b < 24.5 ? "open" : "wide", b < 26 ? 0 : .12);
        else {      // he went on when the rocket stopped
            double fly = ramp(26.25, 26.5, b), off = ease(29.85, 30.45, b), flat = b < 26.5 ? 1 : 1 - .66 * out(26.5, 26.6, b) * (1 - ease(29.75, 29.95, b)) + .10 * hit(26.5, .5, b) * Math.sin((b - 26.5) * 26); double slide = 1.15 * ease(27.3, 29.6, b) + .03 * Math.sin(b * 34) * ramp(27.3, 27.6, b) * (1 - ramp(29.4, 29.7, b)); Vector3f from = at(m, POLE + .15, SEAT, 0), to = at(m, POLE + .15, SEAT, 0);
            Rig r = new Rig(Rig.pose(b < 26.5 ? "rs 170, ro 20, ls 170, lo 20, rls 10, rlo 20, lls -10, llo 20, brow 1, mouth 4, hp -20" : "rs 24, ro 118, re 34, ls 10, lo 124, le 20, rls 8, rlo 44, rlk 20, lls 16, llo 38, llk 34, brow .9, mouth 2, hr 12")); r.add("hr", b > 27.3 && b < 29.6 ? -20 * ease(27.3, 29.6, b) : 0); if (b > 29.85) { r.add("rs", 40 * Math.sin(b * 20)).add("ls", -40 * Math.sin(b * 20)); r.v[25] = 2; }
            Vector3f glass = new Vector3f(.35f, (float) (-.10 - .22 * flat), (float) (1.35 + slide)); double tip = -Math.PI / 2 * fly * (1 - off); Vector3f p = b < 26.5 ? from.lerp(glass, (float) fly) : off > 0 ? new Vector3f(glass).lerp(to, (float) off) : glass;
            r.eyes = b < 28.7 || b > 29.7 ? "wide" : "shut"; r.at(new Matrix4f().translate(p.x, p.y, p.z).rotateY((float) (-Math.PI / 2 * (1 - fly) - Math.PI / 2 * off)).rotateX((float) tip).scale((float) (1 + .16 * (1 - flat)), (float) (1 + .16 * (1 - flat)), (float) flat), 1).boss(s);
            if (b > 27.3 && b < 29.7) for (int i = 0; i < 26; i++) { double u = i / 26.0 * slide; for (int k = -1; k < 2; k += 2) s.puff(Stage.GLOW, .35 + k * .62 + .02 * Fx.rr(i, 1), -.03, -.15 + u, .05, .75, .9, 1, .35, 0, 0, 0); }      // the marks his hands leave
        }
        if (b > 26) {
            Fx.sparks(s, 0, -.3, 0, age, 220, 17, 1.7, .16, 1, .85, .5, 5); Fx.pop(s, 0, -.3, 0, age, 4.5, .75, .92, 1); shards(s, 0, -.4, 0, age, 34, 7, 1.7, 31); s.shake(5 * hit(26, .8, b) + 2.6 * hit(26.5, .5, b) + .5 * ramp(30.5, 32, b)); s.light1(0, -1.2, 0, 14, 5 * hit(26, 2.5, b) + .9, 9 * hit(26, 2.5, b) + 1.5, 12 * hit(26, 2.5, b) + 2);
            Fx.sparks(s, .35, -.15, .2, (b - 26.5) * Score.BEAT, 40, 4, .8, .05, .8, .95, 1, 9);
            // the waters above find the cracks
            double leak = ease(27.4, 30, b); for (int k = 0; k < 7; k++) { double a = k * .9 + .4, d = 1.1 + 2.6 * Fx.r(k, 51), x = Math.cos(a) * d, z = Math.sin(a) * d; for (int i = 0; i < 16; i++) { double u = (i / 16.0 + t * .8 + Fx.r(k, 52)) % 1; s.beam(x, -u * u * 16 - .05, z, x, -Math.pow(u + .05, 2) * 16 - .1, z, .035 + .02 * Fx.r(i, 53), .55, .85, 1, .55 * leak * (1 - u)); } }
            if (b > 31) shards(s, 0, -.4, 0, (b - 31) * Score.BEAT, 26, 6, 2.6, 61);
        }
        // specks in the light, so that fast looks fast
        if (b < 26) for (int i = 0; i < 90; i++) { double u = (Fx.r(i, 1) + t * 1.1) % 1, a = Fx.r(i, 2) * TAU, d = 2.4 + 9 * Fx.r(i, 3), y = body.y + 26 - u * 52; if (y < -.2) s.beam(Math.cos(a) * d, y, Math.sin(a) * d, Math.cos(a) * d, y - 1.6, Math.sin(a) * d, .022, .7, .85, 1, .5); }
        Vector3f h = at(m, POLE + .2, SEAT + 1.45, 0);
        if (b < 23.2) { double q = (b - 21) / 2.2; s.view(3.6 - .6 * q, body.y - 9.5 + 1.2 * q, 11 - .8 * q, lerp(-3.4, -3.0, q), body.y + 17, -6.5, 66); s.roll = (float) (.10 - .12 * q); s.shake(.5); }
        else if (b < 24.35) { double q = b - 23.2; s.view(1.8 - .2 * q, h.y + .55, 2.7 - .2 * q, h.x - .05, h.y - .02, h.z, 42); s.roll = -.07f; s.shake(.45); }
        else if (b < 25.3) { double q = b - 24.35; s.view(15.5 - 2 * q, -1.6 - .3 * q, 15.5 - 2 * q, lerp(-1.5, -1, q), lerp(-20, -14, q), lerp(-1.5, -1, q), 64); s.roll = .10f; }
        else if (b < 26) { double q = b - 25.3; s.view(1.5, h.y + .9 + .2 * q, 2.1, h.x, h.y, h.z, 54 + 8 * q); s.roll = -.12f; s.shake(1.0 + q); }
        else if (b < 27.35) { double q = b - 26; s.view(4.6 + .7 * q, -6.6 - 1.4 * q, 11.4 + 1.6 * q, -.2, -2.7 - .5 * q, .2, 66); s.roll = (float) (.05 * q); }
        else if (b < 29.7) { double q = (b - 27.35) / 2.35, sl = 1.15 * ease(27.3, 29.6, b); s.view(.55 - .3 * q, 2.35 - .5 * q, .45 + sl * .8, .33, -.1, .02 + sl * .85, 50 - 5 * q); s.roll = (float) (.10 - .16 * q); }
        else if (b < 30.55) { double q = (b - 29.7) / .85; s.view(3.6, -5.4 - q, 9.8, .3, -4.1 - 1.2 * q, .3, 60); }
        else { double q = (b - 30.55) / 1.45; Vector3f c = new Vector3f(h).add((float) (-.9 + .2 * q), (float) (-.35 + .2 * q), (float) (2.75 - .4 * q)); s.view(c.x, c.y, c.z, h.x, h.y - .05, h.z, 46 - 6 * q); s.roll = (float) (.05 + .12 * q); }
        s.flash = (float) (.95 * hit(26, .5, b) + .30 * hit(26.5, .3, b) + .4 * hit(21, .3, b) * (b < 23 ? 1 : 0)); s.flashCol.set(.85f, .95f, 1); s.split = (float) (.002 + .012 * hit(26, .8, b)); s.glitch = (float) (.35 * hit(26, .4, b));
    }

    // ------------------------------------------------------------------ and down
    private static void fall(Stage s, double b) {
        double t = b * Score.BEAT, q = (b - 32) / 4, heat = ease(32.6, 34.4, b); s.skyMode = Stage.SPACE; s.sun(.5, .55, .62); s.sunCol.set(1.5f, 1.4f, 1.3f); s.sky.set(.12f, .18f, .28f); s.ground.set(.5f, .26f, .12f).mul((float) heat).add(.10f, .15f, .24f); s.far = 2600; s.near = .08f; s.vignette = .5f; s.bloom = 1.1f; s.shadowAt.set(0, 5, 0); s.shadowR = 8;
        double drop = 14 + 210 * q * q; s.draw("dome", new Matrix4f().translate(0, (float) drop, 0)).firm(6 + (b - 32) * .4, 11 + 4 * q, 420, .3); NukeMovie.planet(s, 0, -640 + drop * .4, 0, 478, 2.1 + t * .012);
        Matrix4f m = new Matrix4f().translate(0, 5.4f, 0).rotateZ((float) (Math.PI + .06 * Math.sin(t * 9))).rotateY((float) (.12 + .15 * Math.sin(t * 5))); ship(s, m); rider(s, m, b, .7, .45 + .5 * Math.sin(b * 4.4), 1, b > 33.4 && b < 34 ? "shut" : "wide", .15 + .5 * heat);
        Vector3f nose = at(m, 0, 10.7, 0), dn = new Vector3f(0, -1, 0); s.light0(nose.x, nose.y - .4, nose.z, 6, 3.6 * heat, 1.6 * heat, .5 * heat); s.light1(1.5, nose.y + 2, 3, 6, 1.3 * heat, .6 * heat, .2 * heat);
        if (heat > 0) { for (int i = 0; i < 120; i++) { double u = (Fx.r(i, 1) + t * 2.1) % 1, a = Fx.r(i, 2) * TAU, d = .55 + 1.5 * Math.pow(u, .7) + .3 * Fx.r(i, 3), near = b < 34.2 && Math.sin(a) > .3 && u > .08 && u < .5 ? .12 : 1; s.puff(Stage.FLAME, nose.x + Math.cos(a) * d, nose.y - .3 + u * 13, nose.z + Math.sin(a) * d, .9 + u * 1.2, 1, .75, .45, .30 * heat * (1 - u) * near, Fx.r(i, 4), u, i + t * 4); } s.puff(Stage.GLOW, nose.x, nose.y - .3, nose.z, 3.4, 1, .5, .18, .28 * heat, 0, 0, 0); for (int i = 0; i < 40; i++) { double u = (i / 40.0 + t * 1.5) % 1; s.puff(Stage.SMOKE, Fx.rr(i, 5) * (1 + 3 * u), 12 + u * 40, Fx.rr(i, 6) * (1 + 3 * u), 1.6 + 4 * u, .25, .21, .20, .6 * heat * (1 - u), Fx.r(i, 7), u, i); } Fx.sparks(s, nose.x, nose.y, nose.z, (t * 2) % 1, 30, 9, 1, .09, 1, .6, .25, (int) (t * 2)); }
        for (int i = 0; i < 80; i++) { double u = (Fx.r(i, 11) + t * 1.9) % 1, a = Fx.r(i, 12) * TAU, d = 1.8 + 8 * Fx.r(i, 13), y = -16 + u * 40; s.beam(Math.cos(a) * d, y, Math.sin(a) * d, Math.cos(a) * d, y + 2.6, Math.sin(a) * d, .024, lerp(.75, 1, heat), .8, lerp(1, .5, heat), .5); }
        for (int i = 0; i < 14; i++) { double u = (Fx.r(i, 14) + t * .35) % 1, a = Fx.r(i, 15) * TAU, d = 3 + 6 * Fx.r(i, 16); s.draw("shard" + i % 3, new Matrix4f().translate((float) (Math.cos(a) * d), (float) (-10 + u * 26), (float) (Math.sin(a) * d)).rotateX((float) (t * 6 + i)).rotateY((float) (t * 4 + i)).scale(.4f)).glass(); }
        Vector3f h = at(m, POLE + .2, SEAT + 1.45, 0);
        if (b < 34.2) { double k = (b - 32) / 2.2; s.view(h.x - .75 + .2 * k, h.y - .85 - .1 * k, h.z + 2.5 - .5 * k, h.x, h.y + .12, h.z, 52 + 5 * k); s.roll = (float) (-.12 + .30 * k); s.shake(.8 + 1.2 * heat); }
        else { double k = (b - 34.2) / 1.8; s.view(-5.4 + 1.4 * k, 6.5 + 2.5 * k, 6.6 - 1.0 * k, 0, 1.8 - 1.5 * k, 0, 62); s.roll = (float) (.20 - .35 * k); s.shake(1.4); }
        s.flash = (float) (.7 * hit(32, .35, b) + .3 * hit(34.2, .25, b)); s.split = (float) (.003 + .006 * heat);
    }
    /** Behind him, down through the clouds, until the picture is white. */
    private static void dive(Stage s, double b) {
        double t = b * Score.BEAT, q = (b - 38) / 2; s.skyMode = Stage.DAY; s.sun(.5, .6, .4); s.sunCol.set(2.1f, 1.8f, 1.4f); s.sky.set(.42f, .52f, .72f); s.ground.set(.6f, .32f, .16f); s.far = 2600; s.near = .08f; s.shadowAt.set(0, 5, 0); s.shadowR = 8; NukeMovie.planet(s, 0, lerp(-760, -590, q), 0, 548, 2.3);
        Matrix4f m = new Matrix4f().translate(0, 5.4f, 0).rotateZ((float) (Math.PI + .05 * Math.sin(t * 9))).rotateY((float) (t * 2.4)); ship(s, m); rider(s, m, b, .6, .9, 1, "wide", .6); Vector3f nose = at(m, 0, 10.7, 0); Fx.trail(s, nose, new Vector3f(0, -1, 0), 17, 1.7, 80, t, .5); s.light0(nose.x, nose.y, nose.z, 8, 10, 4.5, 1.4);
        for (int i = 0; i < 60; i++) { double u = (Fx.r(i, 1) + t * 1.6) % 1, a = Fx.r(i, 2) * TAU, d = 5 + 16 * Fx.r(i, 3), y = -60 + u * 100; s.puff(Stage.SMOKE, Math.cos(a) * d, y, Math.sin(a) * d, 4 + 5 * Fx.r(i, 4), 1, .97, .94, .6 * Math.sin(u * Math.PI) * ease(3, 9, Math.abs(y - 17) + d * .4), Fx.r(i, 5), .3, i); s.beam(Math.cos(a) * d * .4, y, Math.sin(a) * d * .4, Math.cos(a) * d * .4, y + 3, Math.sin(a) * d * .4, .03, 1, .9, .7, .5); }
        s.view(-2.6 + q, 9.6 - 1.2 * q, 4.4 - 1.2 * q, 0, 1.5, 0, 66 + 8 * q); s.roll = (float) (-.3 + .6 * q); s.shake(1.8 + q); s.flash = (float) Math.max(.6 * hit(38, .3, b), in(39.1, 40, b)); s.flashCol.set(1, .96f, .88f); s.split = .008f;
    }

    static void words(GuiGraphics g, Score.Movie m, double b, double f, String viewer) {
        boolean quick = m == Score.Movie.MOON_QUICK; String who = "@" + viewer.toUpperCase();
        if (!quick) { CineClient.text(g, who, .16, .075, 0xFFC93C, CineClient.show(b, .5, 5.6), b); CineClient.text(g, "SENT A NUKE...", .245, .062, 0xFFFFFF, CineClient.show(b, .9, 5.6), b); CineClient.tag(g, viewer, b, 8.2, 39.6); }
        else { CineClient.text(g, who, .16, .075, 0xFFC93C, CineClient.show(b, .05, 3.8), b); CineClient.text(g, "SENT ANOTHER NUKE", .245, .055, 0xFFFFFF, CineClient.show(b, .3, 3.8), b); }
        for (int k = 3; k > 0 && !quick; k--) CineClient.text(g, String.valueOf(k), .80, .2, k == 1 ? 0xFF4030 : 0xFFFFFF, CineClient.show(f, 12 - k, 13 - k), b);
        CineClient.text(g, "TO THE MOON!", .2, .11, 0xFFE27A, CineClient.show(f, 13, 17.6), b); CineClient.text(g, "THE FIRMAMENT", .80, .085, 0xBFEBFF, CineClient.show(f, 26.7, 29.5), b); CineClient.text(g, "OH NO!", .2, .12, 0xFFFFFF, CineClient.show(f, 30.5, 32), .5);
        if (f >= 40) { CineClient.text(g, "HE'S COMING BACK!", .84, .1, 0xFF4030, CineClient.show(f, 40.6, 42.9), b); for (int k = 3; k > 0; k--) CineClient.text(g, String.valueOf(k), .80, .2, k == 1 ? 0xFF4030 : 0xFFFFFF, CineClient.show(f, 48 - k, 49 - k), b); }
    }
}
