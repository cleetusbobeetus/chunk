package com.legendcinema.client;

import com.legendcinema.Score;
import net.minecraft.client.gui.GuiGraphics;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import static com.legendcinema.client.K.*;

/**
 * THE NUKE, beats 0-28: the MR. BEAST knock-off hosts his show (0), shows the nuke he bought (4), hits the button far too big for its job (8) and the thing leaves (9).
 * High up it coughs and dies (17-20), he knows it (20), it turns over (22) and comes down miles away (24): in the player's own world, {@link WorldShots}.
 */
final class NukeMovie {
    private NukeMovie() {}
    private static final double FLOOR = .62, X = 3.4, Z = -3.2;
    private static final Rig.Track HOST = new Rig.Track().at(0, .1, "rs 40, ro 60, re 30, ls 40, lo 60, le 30, mouth 1").at(.7, .3, ">rs 60, ro 78, re 14, ls 60, lo 78, le 14, lean -8, hp -8, mouth 1, brow .6").at(2, .3, ">rs 96, ro 10, re 20, ls 20, lo 44, le 90, lean 8, hp -4, twist 10, mouth 1, brow .3").at(3, .3, ">rs 60, ro 60, re 60, ls 60, lo 60, le 60, hp 4, mouth 0, brow .5").at(3.8, .3, "rs 70, ro 40, re 80, ls 70, lo 40, le 80, mouth 0, brow -.6")
            .at(4.3, .3, ">rs 30, ro 50, re 60, ls 172, lo 26, le 4, lean -6, hy 14, hp -14, mouth 1, brow .8").at(5.3, .3, ">rs 100, ro 30, re 70, ls 168, lo 34, le 10, lean -4, hy 6, hp -4, mouth 1, brow .4").at(6.2, .3, ">rs 60, ro 50, re 100, ls 150, lo 30, le 40, mouth 0, brow -.6")
            .at(7.0, .4, "=ls 190, lo 14, le 16, rs -20, ro 40, re 30, lean -16, twist -14, hp 6, up .10, rls 20, rlk 30, llk 10, mouth 1, brow -1").at(7.6, .3, "ls 200, lo 14, le 30, rs -20, ro 50, re 30, lean -20, twist -16, hp 8, up .16, rls 30, rlk 50, llk 14, mouth 1, brow -1").at(8, .16, "=ls 62, lo 4, le 4, rs -40, ro 40, re 20, lean 26, twist 10, hp -10, rls 14, rlk 24, lls -10, llk 14, mouth 1, brow -1").at(8.9, .4, "ls 60, lo 4, le 8, rs -30, ro 40, re 20, lean 22, hp -26, rls 14, rlk 24, lls -10, llk 14, mouth 0, brow .8")
            .at(9.6, .3, ">rs 150, ro 50, re 30, ls 40, lo 60, le 90, lean -10, hp -22, mouth 2, brow 1").at(11.2, .3, ">rs 168, ro 34, re 20, ls 168, lo 34, le 20, lean -8, hp -20, mouth 1, brow 1").at(13, .2, ">rs 172, ro 26, re 6, ls 172, lo 26, le 6, lean -6, hp -4, mouth 1, brow .8")
            .at(19.9, .1, "=rs 172, ro 26, re 30, ls 172, lo 26, le 30, hp -24, mouth 0, brow .6").at(20.35, .2, ">rs 150, ro 30, re 90, ls 150, lo 30, le 90, hp -26, mouth 2, brow 1").at(20.9, .3, ">rs 20, ro 22, re 130, ls 20, lo 22, le 130, hp -2, mouth 2, brow 1, lean -4").at(21.5, .2, "rs 20, ro 26, re 128, ls 20, lo 26, le 128, hp 4, hy -16, mouth 5, brow 1").at(21.9, .2, "rs 20, ro 26, re 128, ls 20, lo 26, le 128, hp 2, hy 12, mouth 3, brow 1");

    static void shoot(Stage s, double b) {
        if (b < 14 || b >= 20 && b < 22) show(s, b); else if (b < 17) climb(s, b); else if (b < 24) high(s, b); else reentry(s, b);
    }
    /** How high it stands over its pad. */
    private static double lift(double b) { return b < 10 ? 0 : 1.7 * Math.pow(b - 10, 2.4); }
    /** His nuke with its nose on this point, flying that way. */
    static void nose(Stage s, Vector3f at, Vector3f dir, double size, double t, double glow) {
        s.draw("bnuke", new Matrix4f().translate(at).rotate(new org.joml.Quaternionf().rotationTo(0, 1, 0, dir.x, dir.y, dir.z)).rotateZ((float) (.07 * Math.sin(t * 13))).rotateY((float) (t * 2.4)).scale((float) size).translate(0, -11.4f, 0)).glow(glow);
    }

    private static void show(Stage s, double b) {
        double t = b * Score.BEAT, pulse = beat(b), fire = b < 14 ? ramp(9, 9.3, b) : 0, y = 1.0 + lift(b); boolean gone = b >= 14; float up = (float) (1 - ramp(2, 26, lift(b)));
        s.skyMode = Stage.NIGHT; s.moon = 0; s.sun(.25, .75, .62); s.sunCol.set(1.75f, 1.65f, 1.75f); s.sky.set(.24f, .27f, .46f); s.ground.set(.20f, .14f, .26f); s.fog.set(.03f, .04f, .10f); s.fogD = .003f; s.far = 900; s.bloom = .75f; s.vignette = .55f; s.saturation = 1.15f; s.shadowAt.set(1, 1, 0); s.shadowR = b < 9 || gone || b >= 13 ? 6 : 22;
        s.light0(0, 5, 7.5, 9, 2.1, 1.9, 2.0); s.light1(-5, 5, -2, 12, .5, 1.3 + .8 * pulse, 2.6 + 1.4 * pulse);
        s.draw("stadium", new Matrix4f()); s.draw("crowd", new Matrix4f()).hop(gone ? .04 : .5); s.draw("pitch_l", new Matrix4f()); s.draw("pitch_r", new Matrix4f()); s.draw("showstage", new Matrix4f());
        double dead = gone ? .10 + .10 * (Fx.r((int) (b * 9), 3) > .6 ? 1 : 0) : 0; s.draw("showscreen", 0, 16.6, -15, 0, 1).tint(.62 * (1 - dead), .62 * (1 - dead * 2), .62 * (1 - dead * 2));
        for (int k = -1; k < 2; k += 2) { s.draw("cash", k * 2.6, FLOOR, 1.2, .5 * k, 1.5); s.draw("cash", k * 4.6 - .3, FLOOR, 2.2, -.4 * k, 1.8); s.draw("cash", k * 1.5, FLOOR, -.6, .2, 1.3); }
        // the lamps of the show swing over everything
        for (int i = 0; i < 6; i++) { double a = (i - 2.5) * .34 + .22 * Math.sin(t * 1.7 + i), x = (i - 2.5) * 5.4; s.beam(x, .5, -13, x + Math.sin(a) * 46, 44, -13 + 10 * Math.cos(t + i), 1.1, i % 2 == 0 ? .2 : 1, i % 2 == 0 ? .7 : .25, i % 2 == 0 ? 1 : .6, gone ? .05 : .11 + .07 * pulse); }
        // the button
        double press = b >= 8 && b < 9.4 ? 1 : 0; s.draw("showbutton", .92, FLOOR, 3.95, 0, .92); s.draw("showbutton_top", new Matrix4f().translate(.92f, (float) (FLOOR + .92 * (.95 - .10 * press)), 3.95f).scale(.92f)).glow(b < 8 ? .25 + .5 * pulse : 1.1 * hit(8, 2, b));
        if (b >= 8 && b < 9) { double a = (b - 8) * Score.BEAT; Fx.sparks(s, .92, 1.78, 3.95, a, 90, 5, .8, .06, 1, .5, .25, 3); Fx.pop(s, .92, 1.75, 3.95, a, .5, 1, .35, .2); s.shake(3.0 * hit(8, 1, b)); }
        // the host
        Rig r = new Rig(HOST.get(b)); double jump = b >= 9.5 && b < 14 ? .20 * Math.abs(Math.sin(b * Math.PI)) : b < 4 ? .04 * Math.abs(Math.sin(b * Math.PI)) : 0; double turn = b < 6.4 || b > 9.3 ? b >= 9.3 && b < 11 ? 150 : 0 : 38 * ease(6.4, 6.9, b); r.add("up", jump).add("hy", 3 * wob(t * 2, 1)).add("hr", 3 * wob(t * 1.6, 5)); r.at(0, FLOOR, 3.2, turn).beast(s);
        // the nuke, and its fire
        if (!gone) { Matrix4f m = new Matrix4f().translate((float) (X + .03 * fire * Math.sin(t * 90)), (float) y, (float) Z); s.draw("bnuke", m);
            if (b < 9) for (int i = 0; i < 16; i++) { double u = (i / 16.0 + t * .5) % 1; s.puff(Stage.SMOKE, X + Fx.rr(i, 1) * (1.4 + u * 2), FLOOR + .4 + u * .8, Z + 1 + Fx.rr(i, 2) * (1.2 + u), .6 + u, .8, .85, 1, .28 * Math.sin(u * Math.PI), Fx.r(i, 3), u, i); }
            if (fire > 0) { engine(s, m, -.6, .8, 4 + 8 * ramp(9.5, 11, b), fire, t); s.light0(X, Math.max(1.6, y - 1.5), Z + 1, 24, 20 * fire * (.4 + .6 * up), 11 * fire * (.4 + .6 * up), 4.5 * fire * (.4 + .6 * up));
                double a = (b - 9) * Score.BEAT; for (int i = 0; i < 210; i++) { double born = Fx.r(i, 1) * 1.6, g = a - born; if (g < 0) continue; double w = Fx.r(i, 2) * TAU, d = 2 + 13 * (1 - Math.exp(-g * 1.5)) * (.5 + .5 * Fx.r(i, 3)), z = 1.0 + g * 2.6; if (b >= 13 && Math.sin(w) > -.2) continue; s.puff(Stage.SMOKE, X + Math.cos(w) * d, .5 + z * .45 + g * 1.2 * Fx.r(i, 4), Z + Math.sin(w) * d * .8, z, .95, .88, .84, Math.min(1, g * 5) * .75 * Math.exp(-g * .55), Fx.r(i, 5), Math.min(1, g / 2), w); }
                s.shake(1.5 * fire * up + 2 * hit(9, 1, b)); } }
        Fx.confetti(s, 0, 7, 0, (b < 9 ? b - .4 : b - 11.5) * Score.BEAT + .001, b < 9 ? 90 : 260, b < 9 ? 9 : 22, 4, b < 9 ? 6 : 5);

        if (b < 4) { double q = ease(.8, 2.1, b), u = ramp(2.1, 4, b); s.view(-.2 * q - .15 * u, lerp(7.5, 2.1, q), lerp(25 - 1.5 * b, 7.0, q) - .4 * u, 0, lerp(15.0, 2.16, q), lerp(-15, 3.2, q), lerp(50, 45, q)); }
        else if (b < 6.5) { double q = (b - 4) / 2.5; s.view(-1.9 + .3 * q, 1.05 + .1 * q, 7.3 - .4 * q, 1.15, 4.9 + .5 * q, -1.2, 66 - 3 * pulse); s.roll = .05f; }
        else if (b < 9) { double q = ramp(6.5, 9, b); s.view(2.1 - .3 * q, 2.35 - .1 * q, 6.9 - .4 * q, .42, 2.10 - .04 * q, 3.5, 48 - 5 * hit(8, .8, b)); s.roll = -.05f; }
        else if (b < 11) { double q = (b - 9) / 2; s.view(.2 + .4 * q, 1.5, 7.2 - .3 * q, 2.6, 4.4 + .9 * Math.max(0, y - 1), Z, 66); s.roll = .04f; }
        else if (b < 13) { double q = (b - 11) / 2; s.view(-1 + q, 5.5 + q, 27, 1.6, Math.min(8 + y * .55, 24), -8, 62); }
        else if (b < 14) { double q = b - 13; s.view(.3, 1.2 + .1 * q, 6.7 - .3 * q, 0, 2.05, 3.2, 52); s.roll = -.04f; }
        else { double q = b - 20; s.view(.1, 2.3, 5.75 - .42 * ease(0, 2, q), .02, 2.22, 3.2, 47 - 6 * ease(.7, 1, q)); }
        s.flash = (float) (.7 * hit(8, .35, b) * (b < 9 ? 1 : 0) + .6 * hit(9, .45, b) * (b < 11 ? 1 : 0) + .4 * hit(20, .25, b) * (gone ? 1 : 0)); s.flashCol.set(1, .92f, .8f); s.fade = (float) (1 - ramp(0, .4, b)); if (gone) { s.sunCol.mul(.72f); s.saturation = .92f; s.glitch = (float) (.30 * hit(20, .5, b)); }
    }
    /** the fire under an engine; at the nozzle's mouth, pointing down */
    static void engine(Stage s, Matrix4f m, double y, double w, double len, double power, double t) {
        for (int i = 0; i < 26; i++) { double q = (i / 26.0 + t * 3.1) % 1; Vector3f p = m.transformPosition(new Vector3f((float) (Fx.rr(i, 1) * w * .45 * (1 + q)), (float) (y - q * len), (float) (Fx.rr(i, 2) * w * .45 * (1 + q)))); s.puff(Stage.FLAME, p.x, p.y, p.z, w * (1.3 + q * 1.1) * power, 1, .85, .6, power * (1 - q), Fx.r(i, 3), q * .8, i + t * 5); }
        Vector3f p = m.transformPosition(new Vector3f(0, (float) y, 0)); s.puff(Stage.GLOW, p.x, p.y, p.z, w * 5.5 * power, 1, .55, .2, .55 * power, 0, 0, 0); s.puff(Stage.GLOW, p.x, p.y, p.z, w * 2.6 * power, 1, .95, .85, power, 0, 0, 0);
    }
    static void planet(Stage s, double x, double y, double z, double r, double turn) { s.draw("globe", new Matrix4f().translate((float) x, (float) y, (float) z).rotateX(.5f).rotateY((float) turn).scale((float) r)).earth(); }
    private static void climb(Stage s, double b) {
        double t = b * Score.BEAT, q = (b - 14) / 3; s.skyMode = Stage.CLIMB; s.skyMix = (float) ease(.15, 1, q); s.sun(-.55, .42, .60); s.sunCol.set(1.6f, 1.35f, 1.05f); s.sky.set(.40f, .52f, .75f).mul((float) (1 - .7 * s.skyMix)); s.ground.set(.22f, .24f, .28f).mul((float) (1 - .5 * s.skyMix)); s.fogD = 0; s.shadowAt.set(0, 8, 0); s.shadowR = 11; s.far = 1500;
        Matrix4f m = new Matrix4f().translate((float) (.03 * Math.sin(t * 80)), 0, (float) (.03 * Math.cos(t * 97))).rotateZ(-.04f).rotateY((float) (.4 + q * .8)); s.draw("bnuke", m); engine(s, m, -.6, .8, 13, 1, t); s.light0(0, -3, 0, 13, 17, 9, 3.6);
        for (int i = 0; i < 46; i++) { double u = (i / 46.0 + t * .9) % 1; s.puff(Stage.SMOKE, Fx.rr(i, 1) * (1 + u * 4), -9 - u * 46, Fx.rr(i, 2) * (1 + u * 4), 2.6 + u * 7, .95, .92, .9, .8 * (1 - u) * Math.min(1, u * 7), Fx.r(i, 3), u, i); }
        for (int i = 0; i < 54; i++) { double u = (Fx.r(i, 1) + t * 1.15 * (1 + .4 * Fx.r(i, 6))) % 1, a = Fx.r(i, 2) * TAU, d = 9 + 26 * Fx.r(i, 3); s.puff(Stage.SMOKE, Math.cos(a) * d, 70 - u * 140, Math.sin(a) * d, 5 + 6 * Fx.r(i, 4), 1, 1, 1, .62 * (1 - s.skyMix) * Math.sin(u * Math.PI), Fx.r(i, 5), .3, i, 2.1); s.beam(Math.cos(a) * d * .6, 60 - u * 120, Math.sin(a) * d * .6, Math.cos(a) * d * .6, 66 - u * 120, Math.sin(a) * d * .6, .03, .8, .9, 1, .5); }
        double v = b - 15.9; if (v > 0) { double g = v * Score.BEAT, o = 1 - Math.exp(-g * 3.2); for (int i = 0; i < 64; i++) { double a = i / 64.0 * TAU, d = 1.3 + 7.5 * o; s.puff(Stage.SMOKE, Math.cos(a) * d, 11 - g * 13, Math.sin(a) * d, 1.0 + g * 1.7, 1, 1, 1, .85 * Math.exp(-g * 2.6), Fx.r(i, 1), g, a); } s.puff(Stage.GLOW, 0, 12, 0, 5, .9, .95, 1, hit(15.9, .6, b), 0, 0, 0); s.shake(2.6 * hit(15.9, .9, b)); }
        double[] c = path(b, new double[]{14, 9, -7, 13, 0, 4, 0, 62}, new double[]{15.4, 10, 13, 12, 0, 8, 0, 54}, new double[]{17, -5, 26, 15, 0, 6, 0, 52}); s.view(c[0], c[1], c[2], c[3], c[4], c[5], c[6]); s.roll = (float) (-.12 + .22 * q); s.shake(.7);
        s.flash = (float) (.8 * hit(14, .3, b)); s.fade = (float) (.0);
    }

    /** The engine, 17-20: it coughs three times, then nothing. */
    static double power(double b) { return b < 17.6 ? 1 : b < 17.8 ? .08 : b < 18.2 ? .85 : b < 18.5 ? .04 : b < 18.7 ? .9 : b < 19 ? .03 : b < 19.14 ? 1 : 0; }
    private static final double[] COUGH = {17.6, 18.2, 18.7, 19.0};
    private static void high(Stage s, double b) {
        double t = b * Score.BEAT; s.skyMode = Stage.SPACE; s.sun(-.62, .38, .50); s.sunCol.set(1.15f, 1.08f, 1.0f); s.sky.set(.10f, .14f, .24f); s.ground.set(.14f, .26f, .46f); s.fogD = 0; s.shadowR = 9; s.shadowAt.set(0, 0, 0); s.far = 4000; s.near = .1f; s.vignette = .55f; s.bloom = .9f; planet(s, 40, -520, -240, 470, 1.9 + t * .012);
        double jerk = 0; for (double c : COUGH) jerk += hit(c, .5, b) * (c == 19 ? 1.6 : 1); double tip = b < 22 ? .10 * ease(19.2, 20, b) : lerp(.10, 2.75, Math.pow(ramp(22.2, 24, b), 1.7)), hang = b < 20 ? 0 : -9 * Math.pow(ramp(22.9, 24, b), 2.2);
        Matrix4f m = new Matrix4f().translate((float) (.10 * jerk * Math.sin(t * 70)), (float) (hang + .25 * jerk), 0).rotateZ((float) (-.12 - tip + .05 * jerk * Math.sin(t * 40))).rotateY((float) (.22 - .05 * (b - 17))).translate(0, -5.2f, 0); s.draw("bnuke", m);
        double p = power(b); if (p > 0) engine(s, m, -.6, .75, 3 + 8 * p, p, t); Vector3f n = m.transformPosition(new Vector3f(0, -.7f, 0)), d = m.transformDirection(new Vector3f(0, -1, 0));
        // black smoke, a cloud for every cough, a last thin thread
        for (int c = 0; c < 4; c++) { double a = (b - COUGH[c]) * Score.BEAT; if (a < 0 || a > 2.2 || b >= 22) continue; int k = c == 3 ? 44 : 24; for (int i = 0; i < k; i++) { double g = a * (1.4 + 2.6 * Fx.r(i, 20 + c)), w = Fx.r(i, 24 + c) * TAU, e = .25 + a * 1.3 * Fx.r(i, 28 + c); s.puff(Stage.SMOKE, n.x + d.x * g + Math.cos(w) * e, n.y + d.y * g + Math.sin(w) * e * .5, n.z + Math.sin(w) * e, (.7 + a * 1.5) * (c == 3 ? 1.5 : 1), .13, .12, .14, .9 * Math.exp(-a * 1.3) * Math.min(1, a * 14), Fx.r(i, 32), a * .4, i); } Fx.sparks(s, n.x, n.y, n.z, a, 40, 7, .7, .09, 1, .7, .3, 60 + c); Fx.pop(s, n.x, n.y, n.z, a, 1.1, 1, .7, .4); }
        if (b >= 19.2) for (int i = 0; i < 22; i++) { double u = (i / 22.0 + t * .5) % 1; s.puff(Stage.SMOKE, n.x + d.x * u * 4 + .2 * Fx.rr(i, 5), n.y + d.y * u * 1.2 + u * 2.2, n.z + .2 * Fx.rr(i, 6), .3 + u * 1.1, .2, .19, .21, .55 * (1 - u) * Math.min(1, u * 8), Fx.r(i, 7), u, i); }
        if (b < 20) { double q = (b - 17) / 3; s.view(5.2 - 1.5 * q, -4.6 + 1.6 * q, 14.5 - 1.5 * q, .1, -.9 + .3 * q, 0, 58); s.roll = (float) (.10 - .12 * q); s.shake(.5 * p + 1.8 * jerk); }
        else { double q = (b - 22) / 2; s.view(-1.5 + 2 * q, 1.6 - 1.2 * q, 17.5, .2, -.4 - 3.2 * q * q, 0, 52); s.roll = (float) (-.04 + .10 * q); }
        s.flash = (float) (.6 * hit(17, .3, b) + .35 * hit(19, .3, b) + .3 * hit(22, .25, b) * (b > 21 ? 1 : 0)); s.flashCol.set(1, .95f, .85f);
    }
    private static void reentry(Stage s, double b) {
        double q = (b - 24) / 4, t = b * Score.BEAT, heat = ease(.12, .5, q); s.skyMode = Stage.CLIMB; s.skyMix = (float) (1 - ease(.35, .8, q)); s.sun(-.62, .55, .50); s.sunCol.set(1.4f, 1.25f, 1.05f); s.sky.set(.16f, .22f, .34f); s.ground.set(.4f, .2f, .1f).mul((float) heat).add(.08f, .12f, .2f); s.fogD = 0; s.far = 4000; s.near = .1f; s.shadowR = 3; s.moon = 0; s.shadowAt.set(0, 0, 0); s.bloom = 1.1f;
        Vector3f dir = new Vector3f(.36f, -.86f, -.36f).normalize(); planet(s, dir.x * lerp(900, 560, q), dir.y * lerp(900, 560, q), dir.z * lerp(900, 560, q), 470, 2.2 + t * .02);
        nose(s, new Vector3f(dir).mul(1.7f), dir, .30, t, .02 + .06 * heat); if (q < .6) for (int i = 0; i < 26; i++) { double u = (i / 26.0 + t * 1.3) % 1; s.puff(Stage.SMOKE, -dir.x * (1.9 + u * 9) + .3 * Fx.rr(i, 1), -dir.y * (1.9 + u * 9), -dir.z * (1.9 + u * 9) + .3 * Fx.rr(i, 2), .5 + u * 1.6, .16, .15, .17, .7 * (1 - u) * (1 - q), Fx.r(i, 3), u, i); } s.light0(dir.x * 1.6, dir.y * 1.6, dir.z * 1.6, 3, 3.5 * heat, 1.3 * heat, .4 * heat); Vector3f nose = new Vector3f(dir).mul(1.75f);
        Fx.trail(s, nose, dir, 9 + 9 * heat, 1.05 + .5 * heat, (int) (44 + 36 * heat), t, .12 * heat, .8 * (1 - .75 * heat)); s.puff(Stage.GLOW, nose.x, nose.y, nose.z, 2.0 + 1.2 * heat, 1, .45, .15, .16 * heat, 0, 0, 0);
        Vector3f a = new Vector3f(dir).cross(0, 1, 0).normalize(), c2 = new Vector3f(dir).cross(a); for (int i = 0; i < 70; i++) { double u = (Fx.r(i, 1) + t * 2.6) % 1, w = Fx.r(i, 2) * TAU, d = 1.3 + 4.5 * Fx.r(i, 3), k = lerp(12, -26, u); Vector3f p = new Vector3f(dir).mul((float) k).add(new Vector3f(a).mul((float) (Math.cos(w) * d))).add(new Vector3f(c2).mul((float) (Math.sin(w) * d))); s.beam(p.x, p.y, p.z, p.x - dir.x * 4, p.y - dir.y * 4, p.z - dir.z * 4, .035, 1, lerp(.9, .55, heat), lerp(1, .25, heat), .75); }
        if (q > .5) for (int i = 0; i < 40; i++) { double u = (Fx.r(i, 4) + t * 1.5) % 1, w = Fx.r(i, 5) * TAU, d = 5 + 12 * Fx.r(i, 6), k = lerp(60, -50, u); Vector3f p = new Vector3f(dir).mul((float) k).add(new Vector3f(a).mul((float) (Math.cos(w) * d))).add(new Vector3f(c2).mul((float) (Math.sin(w) * d))); s.puff(Stage.SMOKE, p.x, p.y, p.z, 4 + 4 * Fx.r(i, 7), 1, 1, 1, .5 * ease(.5, .8, q) * Math.sin(u * Math.PI), Fx.r(i, 8), .3, i); }
        double w = .5 + q * 1.3; Vector3f p = new Vector3f(dir).mul((float) lerp(1.5, 4.6, ease(.4, 1, q))).add(new Vector3f(a).mul((float) (Math.cos(w) * lerp(5.2, 2.6, q)))).add(new Vector3f(c2).mul((float) (Math.sin(w) * lerp(5.2, 2.6, q)))); s.view(p.x, p.y, p.z, -dir.x * 1.2, -dir.y * 1.2, -dir.z * 1.2, 54); s.roll = (float) (-.3 + q * .7); s.shake(.5 + 2.2 * heat);
        s.flash = (float) Math.max(.7 * hit(24, .3, b), in(27.1, 28, b)); s.flashCol.set(1, .96f, .88f); s.split = (float) (.003 + .008 * heat);
    }

    static void words(GuiGraphics g, Score.Movie m, double b, double f, String viewer) {
        boolean quick = m == Score.Movie.NUKE_QUICK; String who = "@" + viewer.toUpperCase();
        if (!quick) { CineClient.text(g, who, .13, .075, 0xFFC93C, CineClient.show(b, 1.5, 4.1), b); CineClient.text(g, "SENT A NUKE", .215, .062, 0xFFFFFF, CineClient.show(b, 1.8, 4.1), b); CineClient.text(g, "I BOUGHT A NUKE!", .82, .062, 0x35D0FF, CineClient.show(b, 4.2, 6.5), b); CineClient.tag(g, viewer, b, 6.6, 27.6); CineClient.text(g, "MILES AWAY...", .2, .085, 0xFFFFFF, CineClient.show(b, 24.4, 27.2), b); }
        else { CineClient.text(g, who, .13, .075, 0xFFC93C, CineClient.show(b, .05, 3.0), b); CineClient.text(g, "SENT ANOTHER NUKE", .215, .055, 0xFFFFFF, CineClient.show(b, .3, 3.0), b); }
        CineClient.text(g, "LAUNCH!", .2, .13, 0xFF4030, CineClient.show(f, 8, 9), b); CineClient.text(g, "UH OH...", .76, .11, 0xFFC93C, CineClient.show(f, 20.7, 22), b);
        // the show goes out live, the whole time he is on
        if (f < 14 || f >= 20 && f < 22) { int h = g.guiHeight(), w = g.guiWidth(), col = (int) (h * 9 / 16.0), x = (w - col) / 2 + h / 40, y = (int) (h * .895), bw = (int) (h * .118), bh = (int) (h * .042); g.fill(x, y, x + bw, y + bh, 0xFFE01428); if (((int) f & 1) == 0) g.fill(x + bh / 3, y + bh / 3, x + bh * 2 / 3, y + bh * 2 / 3, 0xFFFFFFFF); label(g, "LIVE", x + bh * .92, y + bh * .22, bh * .58); }
        if (f >= 28) WorldShots.words(g, f, b);
    }
    private static void label(GuiGraphics g, String s, double x, double y, double size) { var p = g.pose(); p.pushMatrix(); p.translate((float) x, (float) y); p.scale((float) (size / 7)); g.drawString(net.minecraft.client.Minecraft.getInstance().font, s, 0, 0, 0xFFFFFFFF, false); p.popMatrix(); }
}
