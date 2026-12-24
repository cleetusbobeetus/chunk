package com.legendcinema.client;

import com.legendcinema.Score;
import net.minecraft.client.gui.GuiGraphics;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import static com.legendcinema.client.K.*;

/**
 * JAIL, 18 beats: the streamer sneaks off with a sack (0), blue and red light (1.5), an elf in dark glasses: "You're busted!" (2.5). The photographs: front (5.5),
 * side (6.5), and one with the elf in it (7.5). The cell comes down on them (9.5), they shake the bars, "Bye, loser!" and the key flies away (13.5). LOCKED UP: on 15 the real
 * jail stands round them.
 */
final class JailMovie {
    private JailMovie() {}
    private static final double[] SNAP = {5.5, 6.5, 7.5}, RATTLE = {10.5, 11, 11.5, 14.25, 14.5}; private static final double CLANG = 9.5, KEY = 13.5;
    private static final double[] BUSTED = {2.65, 2.95, 3.4, 4.2}, CHEESE = {4.62}, BYE = {12.2, 12.6, 12.95};

    static void shoot(Stage s, double b) { if (b < 4.5) street(s, b); else if (b < 8.5) photo(s, b); else cell(s, b); s.fade = (float) (1 - ramp(0, .5, b)); }

    private static Rig dressed(Stage s, Rig r) { r.metal = ElfMovie.metal; return r.player(s, SantaMovie.worn(), new float[4], .4); }
    /** The policeman: dark glasses, a gold star, and a light on his hat that turns. */
    private static Elf cop(Stage s, Elf e, double t) {
        e.pose().draw(s); s.draw("shades", e.headAt().translate(0, .665f, .222f).scale(.40f)).noShadow(); s.draw("badge", e.chestAt().translate(.075f, .40f, .125f).scale(.085f)).gloss(.4).noShadow(); return e;
    }
    /** Police light over everything: red from one side, blue from the other, in turns. */
    private static void blues(Stage s, double t, double x, double y, double z, double k) { double r = Math.pow(Math.max(0, Math.sin(t * 11)), .6), u = Math.pow(Math.max(0, -Math.sin(t * 11)), .6); s.light0(x - 2.4, y, z, 7, 7 * r * k, .5 * r * k, .4 * r * k); s.light1(x + 2.4, y, z, 7, .4 * u * k, .9 * u * k, 8 * u * k); }

    // ------------------------------------------------------------------ caught
    private static final Rig.Track THIEF = new Rig.Track().at(0, .1, "rs 40, ro -8, re 110, ls 30, lo -4, le 100, lean 22, hp -14, hy -20").at(.9, .4, "rs 40, ro -8, re 110, ls 30, lo -4, le 100, lean 22, hp -14, hy 40").at(1.5, .2, ">rs 30, ro 50, re 40, ls 30, lo 50, le 40, lean -6, hp -10, hy 40, up .06").at(2.5, .3, "rs 165, ro 24, re 14, ls 165, lo 24, le 14, lean -8, hp -8, hy 0, rlo 9, llo 9");
    private static void street(Stage s, double b) {
        double t = b * Score.BEAT, walk = Math.min(b, 1.5); SantaMovie.night(s); s.moon = .16f; s.draw("village", new Matrix4f()); s.shadowAt.set(0, 0, 1); s.shadowR = 6; blues(s, t, 0, 2.0, 3.0, ease(1.4, 1.7, b));
        Rig r = new Rig(THIEF.get(b)); double x = -1.7 + 1.1 * walk; if (b < 1.5) { double w = b * TAU; r.add("rls", 34 * Math.sin(w)).add("lls", -34 * Math.sin(w)).add("rlk", 24 * Math.max(0, -Math.sin(w))).add("llk", 24 * Math.max(0, Math.sin(w))).add("up", .05 * Math.abs(Math.sin(w))); } else r.add("side", 1.4 * Math.sin(t * 60));
        r.at(x, .03, .6, b < 1.5 ? 78 : lerp(78, 18, out(1.5, 2.1, b))); dressed(s, r);
        double fall = b < 1.6 ? 0 : Math.min(1, (b - 1.6) / .5); Vector3f sk = b < 1.6 ? r.body.transformPosition(new Vector3f(.12f, .55f, -.52f)) : new Vector3f((float) (x - .75), (float) lerp(1.4, .36, fall * fall), .1f); s.draw("sack", new Matrix4f().translate(sk).rotateZ((float) (b < 1.6 ? .5 + .1 * Math.sin(b * TAU * 2) : .15)).scale(.36f)); Fx.dust(s, sk.x, .04, sk.z, (b - 2.1) * Score.BEAT, 22, 1.6, .9, .4, .9, .93, 1, .7, 14);
        if (b > 2.3) {
            double in = pop(2.3, 2.75, b), say = ElfMovie.said(b, BUSTED); Elf e = new Elf(.95, 1.38 + .05 * Math.sin(t * 5) + 1.8 * (1 - in), 1.75, 6); e.scale = 1.5; e.brow = .9; e.mouth = say * 1.15; e.lean = 6 + 6 * say; e.head(6 * Math.sin(t * 5), 2 + 7 * say, 5 * Math.sin(t * 6)); e.hands(-.20, .40, .34, .20, .20, .10); e.hold(true, new Vector3f(x > 0 ? .45f : .35f, 1.62f, 2.55f), .85 * ease(2.6, 2.9, b)); cop(s, e, t);
        }
        Fx.snow(s, 260, 14, t, .8, .3, .1, .032, .8);
        if (b < 2.5) { double q = b / 2.5; s.view(lerp(-1.1, .1, q), 1.25, 5.0 - .4 * q, lerp(-1.5, -.1, ease(0, .8, q)), 1.62, .6, 50); s.roll = .03f; } else { double q = (b - 2.5) / 2; s.view(.55 + .05 * q, 1.62, 4.35 - .35 * q, .50, 1.50, 1.4, 44); s.roll = (float) (-.05 + .02 * q); }
        s.flashCol.set(.7f, .8f, 1); s.flash = (float) (.35 * hit(1.5, .3, b) + .25 * hit(2.5, .25, b)); s.shake(1.0 * hit(2.5, .5, b));
    }

    // ------------------------------------------------------------------ the photographs
    private static final Rig.Track POSER = new Rig.Track().at(4.5, .1, "rs 46, ro -14, re 78, ls 46, lo -14, le 78, hp 10").at(5.3, .3, "rs 46, ro -14, re 78, ls 46, lo -14, le 78, hp -4").at(6.2, .25, ">rs 46, ro -14, re 78, ls 46, lo -14, le 78, hp 0, spin 88").at(7.1, .3, ">rs 46, ro -14, re 78, ls 46, lo -14, le 78, hp -10, hr 12, lean -6, spin 0");
    private static void photo(Stage s, double b) {
        double t = b * Score.BEAT; s.skyMode = Stage.ROOM; s.sun(.25, .7, .75); s.sunCol.set(1.0f, .95f, .85f); s.sky.set(.27f, .28f, .31f); s.ground.set(.16f, .15f, .15f); s.shadowAt.set(0, 1, 0); s.shadowR = 4; s.bloom = .6f; s.light0(0, 2.6, 3.4, 6, .75, .70, .60); s.draw("mugwall", new Matrix4f().translate(0, 0, -.75f));
        Rig r = new Rig(POSER.get(b)); if (b > 7.6) r.add("side", 1.6 * Math.sin(t * 60)); r.at(0, 0, 0, 0); Matrix4f sl = new Matrix4f(r.body).translate(0, .30f, .46f).rotateX(-.10f); r.reach(true, sl.transformPosition(new Vector3f(-.40f, -.06f, .02f)), 1).reach(false, sl.transformPosition(new Vector3f(.40f, -.06f, .02f)), 1); dressed(s, r); s.draw("slate", new Matrix4f(sl).scale(1.05f));
        if (b > 4.5 && b < 5.6) { double say = ElfMovie.said(b, CHEESE), go = in(5.45, 5.75, b); Elf e = new Elf(.98 + 2 * go, 1.25 + .05 * Math.sin(t * 5), .75, -38); e.scale = 1.35; e.brow = .3; e.mouth = Math.max(.35, say * 1.15); e.head(0, 5 * say, 6 * Math.sin(t * 8)); e.hands(-.24, .55, .20, .16, .60, .24); cop(s, e, t); }
        if (b > 7.05) { double in = pop(7.05, 7.4, b); Elf e = new Elf(.62, 1.05 + .75 * in, .34, 0); e.scale = 1.35; e.brow = -.3; e.mouth = 1; e.head(-6, 0, -16); e.hands(-.22, .60, .22, .24, .72, .16); cop(s, e, t); }
        double snap = 0; for (double k : SNAP) snap = Math.max(snap, hit(k, .26, b)); s.flash = (float) (.95 * snap); s.flashCol.set(1, 1, 1); for (double k : SNAP) s.shake(.8 * hit(k, .3, b)); double z = 0; for (double k : SNAP) z += .16 * out(k, k + .3, b);
        s.view(.02, 1.52, 3.55 - z, .06, 1.40 + .10 * ramp(7, 7.4, b), 0, 40 - 2 * z); s.saturation = (float) lerp(1.08, .55, Math.min(1, snap * 1.6)); s.vignette = .7f;
    }

    // ------------------------------------------------------------------ the cell
    private static final Rig.Track INMATE = new Rig.Track().at(8.5, .1, "rs 8, ro 8, re 14, ls 8, lo 8, le 14, hp -4, hy -24").at(9.1, .4, "rs 8, ro 8, re 14, ls 8, lo 8, le 14, hp -50, hy 0").at(9.62, .12, ">rs 70, ro 60, re 70, ls 70, lo 60, le 70, rlo 14, llo 14, rlk 34, llk 34, rls 18, lls 18, hp 22, squash -.05").at(10.4, .4, "rs 80, ro 10, re 50, ls 80, lo 10, le 50, hp -4, lean 10, rlo 6, llo 6");
    private static Matrix4f cage(double b) { double f = b < CLANG ? 11 * (1 - Math.pow(ramp(8.7, CLANG, b), 2)) : .12 * Math.abs(Math.sin((b - CLANG) * 9)) * hit(CLANG, .8, b), j = 0; for (double k : RATTLE) j += hit(k, .4, b) * Math.sin((b - k) * 40); return new Matrix4f().translate((float) (.012 * j), (float) (.06 + f), 0).rotateZ((float) (.012 * j)).rotateX((float) (.010 * j)); }
    private static Vector3f key(double b, Elf e) { if (b < KEY) { Vector3f p = e.palm(false); return p; } double q = (b - KEY) * Score.BEAT; return new Vector3f((float) (.9 + 3.4 * q), (float) (1.5 + 3.4 * q - 6 * q * q), (float) (2.2 + 1.6 * q)); }
    private static void cell(Stage s, double b) {
        double t = b * Score.BEAT; s.skyMode = Stage.NIGHT; s.moon = .10f; s.sun(-.35, .7, .6); s.sunCol.set(.85f, .95f, 1.35f); s.sky.set(.17f, .20f, .32f); s.ground.set(.12f, .12f, .16f); s.fog.set(.05f, .06f, .11f); s.fogD = .02f; s.shadowAt.set(0, 1, .4f); s.shadowR = 4.5f; s.draw("village", new Matrix4f().translate(0, 0, -1)); blues(s, t, 0, 2.6, 3.4, b < 10.5 ? .8 : .28); s.sunCol.mul(1.35f); s.sky.mul(1.35f);
        Matrix4f c = cage(b); s.draw("cell", c); Rig r = new Rig(INMATE.get(b)); double shake = 0; for (double k : RATTLE) shake += hit(k, .4, b) * Math.sin((b - k) * 40); r.add("lean", 7 * shake); double w = ease(10.0, 10.4, b); r.at(0, .10, b < 10 ? 0 : .62 * w, 0); for (int k = 0; k < 2; k++) r.reach(k == 0, c.transformPosition(new Vector3f(k == 0 ? -.342f : .342f, 1.36f, 1.17f)), w); dressed(s, r);
        double g = (b - CLANG) * Score.BEAT; Fx.dust(s, 0, .05, 0, g, 60, 4.4, 1.4, .8, .85, .88, .95, .8, 31); for (int k = 0; k < 4; k++) Fx.sparks(s, k % 2 == 0 ? -1.2 : 1.2, .1, k < 2 ? -1.2 : 1.2, g, 26, 5, .7, .05, 1, .85, .5, 32 + k);
        if (b > 11.4) {
            double in = pop(11.4, 11.85, b), say = ElfMovie.said(b, BYE), toss = out(KEY - .15, KEY + .2, b), go = in(14.1, 14.8, b); Elf e = new Elf(1.02, 1.42 + .05 * Math.sin(t * 5) - 1.6 * (1 - in) + 3 * go, 2.05, 22); e.scale = 1.42; e.brow = .2; e.mouth = Math.max(say * 1.15, b > 13.2 ? .8 : .2); e.head(-10 + 6 * Math.sin(t * 5), 5 * say, 8 * Math.sin(t * 7)); double spin = b * 9; e.hands(-.24, .30, .12, lerp(.30, .34, toss), lerp(.62, .84, toss), lerp(.24, -.10, toss)); cop(s, e, t);
            Vector3f p = key(b, e); if (b < KEY + 1.4) s.draw("key", new Matrix4f().translate(p).rotateY(.3f).rotateZ((float) (b < KEY ? spin : spin * 2)).scale(.62f)).glow(.15).gloss(.4); Fx.pop(s, 1.02, 1.42, 2.1, (b - 11.5) * Score.BEAT, .4, .7, .8, 1); Fx.pop(s, p.x, p.y, p.z, (b - KEY) * Score.BEAT, .25, 1, .85, .4);
        }
        Fx.snow(s, 260, 14, t, .8, .3, .1, .032, .8);
        if (b < 11.35) { double q = (b - 8.5) / 2.85; s.view(-.5 + .5 * q, 1.25 + .1 * q, 5.4 - .7 * ease(.35, .6, q), 0, 1.35 + .5 * (1 - ease(.1, .38, q)), 0, 52); s.roll = (float) (-.03 + .04 * q); }
        else if (b < 14.1) { double q = (b - 11.35) / 2.75; s.view(.62 + .06 * q, 1.58, 4.45 - .3 * q, .55, 1.48, 1.2, 44); s.roll = .03f; }
        else { double q = Math.min(1, (b - 14.1) / 3.9); s.view(.10 - .1 * q, 1.62, 2.75 - .3 * q, 0, 1.50, .6, 42); }
        s.shake(4.2 * hit(CLANG, .9, b)); for (double k : RATTLE) s.shake(.7 * hit(k, .3, b)); s.flashCol.set(1, .97f, .9f); s.flash = (float) (.5 * hit(CLANG, .3, b) + .4 * hit(15, .5, b));
    }

    static void words(GuiGraphics g, double b, String viewer) {
        CineClient.text(g, "@" + viewer.toUpperCase(), .16, .075, 0xFFC93C, CineClient.show(b, .2, 2.4), b); CineClient.text(g, "CALLED THE COPS", .245, .06, 0xFFFFFF, CineClient.show(b, .7, 2.4), b); CineClient.tag(g, viewer, b, 2.6, 17.4);
        CineClient.text(g, "YOU'RE", .80, .07, 0xFFFFFF, CineClient.show(b, 2.55, 4.5), b); CineClient.text(g, "BUSTED!", .885, .14, 0x6FB2FF, CineClient.show(b, 2.9, 4.5), b); CineClient.text(g, "SAY CHEESE!", .84, .10, 0xFFFFFF, CineClient.show(b, 4.6, 5.5), b);
        double plate = CineClient.show(b, 4.5, 6.0) + CineClient.show(b, 7.1, 8.6); CineClient.text(g, "NAUGHTY", .650, .052, 0xFFFFFF, plate, .5); CineClient.text(g, "GUILTY!", .84, .15, 0xFF5A4A, CineClient.show(b, 7.55, 8.45), b); CineClient.text(g, "BYE, LOSER!", .84, .105, 0x7CFF6B, CineClient.show(b, 12.15, 13.9), b); CineClient.text(g, "LOCKED UP!", .82, .15, 0xFF5A4A, CineClient.show(b, 14.25, 17.6), b);
    }
}
