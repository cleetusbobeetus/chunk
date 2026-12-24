package com.legendcinema.client;

import com.legendcinema.Score;
import net.minecraft.client.gui.GuiGraphics;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import static com.legendcinema.client.K.*;

/**
 * THE LEPRECHAUN'S NUKE, beats 0-32: the streamer tiptoes to the end of the rainbow (0) and takes one coin (4), somebody rises out of the pot behind them (5.4):
 * "Gimme yer gold!" (7). A tug of war (9.6), the coin flies (12), the streamer swallows it (13). He goes red (13.4), jumps into his pot, and the pot has
 * engines (16): up the rainbow (17.5), a look down from the top (22), and down the other side (28). After that {@link LittleShots}.
 */
final class GoldMovie {
    private GoldMovie() {}
    static final double[][] BANDS = {{1, .10, .08}, {1, .45, .05}, {1, .88, .10}, {.15, .90, .20}, {.10, .75, 1}, {.18, .28, 1}, {.62, .16, .95}};
    private static final float POT = .82f; private static final Vector3f AT = new Vector3f(0, .74f, 0);

    /** A rainbow along a line: seven ribbons side by side. n: across. */
    interface Way { Vector3f at(double u); }
    static void rainbow(Stage s, Way w, Vector3f n, double from, double to, int steps, double width, double a) {
        Vector3f p = w.at(from); for (int i = 1; i <= steps; i++) { Vector3f q = w.at(lerp(from, to, i / (double) steps)); for (int k = 0; k < 7; k++) { float o = (float) ((k - 3) * width / 7); double[] c = BANDS[k]; s.ribbon(p.x + n.x * o, p.y + n.y * o, p.z + n.z * o, q.x + n.x * o, q.y + n.y * o, q.z + n.z * o, width / 7 * .53, c[0], c[1], c[2], a); } p = q; }
    }
    static void pot(Stage s, Matrix4f m, double jets, double rumble) {
        s.draw("pot", m); double t = s.time; s.draw("pot_gold", new Matrix4f(m).translate((float) (.02 * rumble * Math.sin(t * 60)), (float) (.05 * rumble * Math.abs(Math.sin(t * 34))), 0).rotateY((float) (.05 * rumble * Math.sin(t * 47)))); if (jets > 0) s.draw("pot_jets", new Matrix4f(m).translate(0, (float) (.5 * (1 - jets)), 0));
        Vector3f g = m.transformPosition(new Vector3f(0, 1.0f, 0)); s.puff(Stage.GLOW, g.x, g.y, g.z, 1.9, 1, .75, .25, .30, 0, 0, 0); for (int i = 0; i < 12; i++) { double u = (Fx.r(i, 61) + t * .8) % 1; Vector3f p = m.transformPosition(new Vector3f((float) (Fx.rr(i, 62) * .7), (float) (.95 + .2 * Fx.r(i, 63)), (float) (Fx.rr(i, 64) * .7))); s.puff(Stage.SPARK, p.x, p.y, p.z, .22 * Math.sin(u * Math.PI), 1, .92, .55, Math.sin(u * Math.PI), 0, 0, i); }
    }
    /** Coins flying off behind a pot in a hurry. */
    static void spill(Stage s, Matrix4f m, Vector3f back, double t, int n, double len, double size) {
        for (int i = 0; i < n; i++) { double u = (Fx.r(i, 71) + t * 1.1) % 1; Vector3f p = m.transformPosition(new Vector3f((float) (Fx.rr(i, 72) * .6), 1.1f, (float) (Fx.rr(i, 73) * .6))); p.add((float) (back.x * u * len + Fx.rr(i, 74) * u * 1.6), (float) (back.y * u * len + .8 * Math.sin(u * 3) - u * u * 1.5), (float) (back.z * u * len + Fx.rr(i, 75) * u * 1.6)); s.draw("coin", new Matrix4f().translate(p).rotateXYZ((float) (t * 9 + i), (float) (t * 7 + i * 2), (float) i).scale((float) (size * (1 - .4 * u)))).glow(.18).noShadow(); if (i % 4 == 0) s.puff(Stage.SPARK, p.x, p.y, p.z, .35 * size, 1, .9, .5, .8 * Math.abs(Math.sin(t * 13 + i)), 0, 0, i); }
    }
    /** The leprechaun standing in his pot. */
    static Elf rider(Stage s, Matrix4f m, double rage, double mouth, double lean, double wind, boolean fist) {
        double t = s.time; Elf e = new Elf(Elf.LEP, 0, 0, 0, 0); e.scale = 1.36; e.on(new Matrix4f(m).translate(0, 1.42f, .12f).rotateX((float) lean)); e.brow = .9; e.rage = rage; e.mouth = mouth; double f = Math.sin(t * 15); if (fist) e.hands(-.20 + .03 * f, .66 + .07 * f, .20, .26, .32, .26); else e.hands(-.26, .32, .26, .26, .32, .26); e.head(6 * Math.sin(t * 5), -10 - lean * 30 + 5 * wind * Math.sin(t * 39), 6 * Math.sin(t * 7)); return e.pose().draw(s);
    }
    private static void jets(Stage s, Matrix4f m, double len, double power, double t) { MoonMovie.engine(s, new Matrix4f(m).translate(0, -.60f, 0), len, power, t); }

    // ------------------------------------------------------------------ the end of the rainbow
    private static final Way BOW = u -> new Vector3f((float) (-46 * u * u - 10 * u), (float) (1.2 + 118 * u * (1 - .62 * u)), (float) (-74 * u * u - 6 * u));
    private static final Vector3f ACROSS = new Vector3f(.86f, 0, -.50f);
    private static void day(Stage s) { s.skyMode = Stage.DAY; s.sun(.50, .58, .62); s.sunCol.set(2.05f, 1.80f, 1.40f); s.sky.set(.40f, .52f, .68f); s.ground.set(.17f, .24f, .11f); s.fog.set(.62f, .76f, .90f); s.fogD = .0030f; s.far = 700; s.saturation = 1.16f; s.shadowAt.set(0, 1, .8f); s.shadowR = 5.5f; }
    private static final Rig.Track HERO = new Rig.Track().at(0, .1, "rs 62, ro 20, re 96, ls 62, lo 20, le 96, lean 16, hp -8").at(3.4, .3, "rs 40, ro 10, re 30, ls 50, lo 30, le 90, lean 26, hp 10").at(3.8, .3, ">rs 74, ro -4, re 8, ls 40, lo 40, le 90, lean 34, hp 6").at(4.05, .14, "=rs 74, ro -4, re 8, ls 40, lo 40, le 90, lean 34, hp 6").at(4.55, .4, "rs 112, ro -8, re 66, ls 20, lo 20, le 40, hp -14, lean -6").at(6.0, .3, "rs 112, ro -8, re 66, ls 20, lo 20, le 40, hp -10, hr 8, lean -4").at(6.7, .3, "rs 84, ro 0, re 110, ls 84, lo 4, le 110, hp -4, hy 40, rlo 0")
            .at(9.6, .1, "rs 88, ro -14, re 20, ls 88, lo -14, le 20, lean -18, rls 26, rlk 10, lls -14, llk 20, brow 1").at(12.1, .15, ">rs 140, ro 50, re 20, ls 140, lo 50, le 20, lean -26, hp -36").at(12.9, .3, "rs 30, ro 50, ls 30, lo 50, hp -62, lean -14").at(13.12, .1, ">rs 50, ro 20, re 120, ls 50, lo 20, le 120, hp 14, lean 8").at(13.6, .3, "rs 40, ro -12, re 100, ls 40, lo -12, le 100, hp 0").at(15.6, .2, ">rs 150, ro 50, re 20, ls 150, lo 50, le 20, hp -24, lean -20");
    private static final double SWALLOW = 13;
    private static Vector3f hands(double b) { double pull = Math.sin((b - 9.6) * TAU * .62); return new Vector3f((float) (.05 + .16 * pull), 1.12f, 1.75f); }
    private static Rig hero(Stage s, double b) {
        double t = b * Score.BEAT; Rig r = new Rig(HERO.get(b)); double x = 0, z = 1.55, yaw = 180;
        if (b < 3.4) { double q = b / 3.4, g = b * Math.PI, st = Math.abs(Math.sin(g)); z = lerp(5.6, 1.55, q); r.add("rls", 46 * Math.max(0, Math.sin(g))).add("rlk", 74 * Math.max(0, Math.sin(g))).add("lls", 46 * Math.max(0, -Math.sin(g))).add("llk", 74 * Math.max(0, -Math.sin(g))).add("up", .06 * st).add("hy", 34 * Math.sin(b * 1.9)).add("side", 4 * Math.sin(g)); }
        else if (b < 9.6) { yaw = 180 - 180 * ease(4.15, 4.5, b); z = 1.55 + .35 * ease(4.15, 4.6, b); if (b > 6.7) r.add("side", 2 * Math.sin(t * 66)); }
        else if (b < 15.9) { x = 1.05 + .16 * Math.sin((b - 9.6) * TAU * .62) * (b < 12 ? 1 : 0) + .3 * ease(12, 12.4, b); z = 1.75; yaw = b < 12.05 ? -90 : lerp(-90, -30, ease(13.05, 13.4, b)); if (b > 13.05 && b < 13.5) r.add("up", .05 * Math.abs(Math.sin((b - 13.05) * 14))); }
        else { double f = b - 16; x = 1.35 + 2.7 * f; z = 1.75 + 2.4 * f; yaw = -30 + 300 * f; r.add("up", 2.6 * f - 1.35 * f * f).add("tip", -260 * f).add("rls", 40 * Math.sin(t * 20)).add("lls", -40 * Math.sin(t * 20)); }
        r.at(x, .03, z, yaw); if (b >= 9.6 && b < 12) { Vector3f c = hands(b); r.reach(true, new Vector3f(c).add(.06f, 0, -.05f), 1).reach(false, new Vector3f(c).add(.06f, 0, .05f), 1); } return r;
    }
    private static final double[] GIMME = {7.05, 7.3, 7.65, 8.05}, MINE = {14.35, 14.8};
    private static void lep(Stage s, double b, Rig r) {
        double t = b * Score.BEAT; Elf e;
        if (b < 7) { if (b < 5.3) return; double up = ease(5.35, 6.4, b), tap = b > 6.4 ? Math.abs(Math.sin((b - 6.4) * TAU * 1.6)) : 0; e = new Elf(Elf.LEP, 0, lerp(.55, 2.02, up), .02, 0); e.scale = 1.36; e.brow = ease(6.1, 6.5, b); e.head(0, 14, 0); e.hands(-.06, .38, .21, .07, .36, .21); if (b > 6.3) e.hands(-.10, .46 + .04 * tap, .27, .16, .34, .16); e.rage = .25 * ease(6.2, 7, b); e.pose().draw(s); return; }
        if (b < 9.6) { double in = pop(7, 7.3, b), say = ElfMovie.said(b, GIMME), jab = hit(7.05, .3, b) + hit(8.05, .5, b); e = new Elf(Elf.LEP, 0, 1.42 + .03 * Math.sin(t * 4), lerp(5.6, 3.14, in), 180); ElfNuke.rage(e, .75, t); e.pitch = 8 + 9 * jab; e.head(4 * Math.sin(t * 9), 5 * say - 4, 8 * Math.sin(t * 5)); e.mouth = b < 8.7 ? Math.max(.3, say * 1.1) : .3; e.hands(-.18, .42 + .05 * jab, .22 + .08 * jab, .18, .42 + .05 * jab, .22 + .08 * jab); e.pose().draw(s).steam(s, .6); return; }
        if (b < 13.3) { double pull = b < 12 ? Math.sin((b - 9.6) * TAU * .62) : 1; e = new Elf(Elf.LEP, -.80 + .16 * pull - .3 * ease(12, 12.3, b), .74, 1.75, 90); ElfNuke.rage(e, .6, t); if (b < 12) { Vector3f c = hands(b); e.pitch = -16 - 8 * pull; e.hold(true, new Vector3f(c).add(-.05f, 0, .05f), 1).hold(false, new Vector3f(c).add(-.05f, 0, -.05f), 1); e.legL = 26; e.legR = -14; e.mouth = .4 + .3 * Math.abs(pull); } else { e.head(0, -34 * (1 - ease(12.95, 13.1, b)), 0); e.hands(-.2, .60, .2, .2, .60, .2); e.mouth = .7; } e.pose().draw(s); return; }
        if (b < 15.3) { double k = ease(13.4, 14.3, b), say = ElfMovie.said(b, MINE), stamp = Math.abs(Math.sin((b - 13.4) * TAU)); e = new Elf(Elf.LEP, -1.1, .74 + .10 * stamp * k, 1.75, 40); ElfNuke.rage(e, .55 + .45 * k, t); e.hands(-.23, .34 + .30 * k * stamp, .10, .23, .34 + .30 * k * (1 - stamp), .10); e.head(3 * Math.sin(t * 31) * k, -8 * say, 5 * Math.sin(t * 9)); e.mouth = Math.max(.35 * k, say * 1.1); e.legL = 30 * stamp; e.kneeL = 50 * stamp; e.pose().draw(s).steam(s, k); return; }
        if (b < 15.85) { double q = ramp(15.3, 15.85, b); e = new Elf(Elf.LEP, lerp(-1.1, 0, q), lerp(.74, 2.0, q) + 1.4 * Math.sin(q * Math.PI), lerp(1.75, .1, q), 40 - 40 * q); ElfNuke.rage(e, 1, t); e.roll = -360 * ease(0, 1, q); e.hands(-.2, .7, .1, .2, .7, .1); e.mouth = .8; e.pose().draw(s); return; }
        rider(s, potAt(b), .9, .7 + .25 * Math.sin(t * 15), .10, .4, true).steam(s, .6);
    }
    private static Matrix4f potAt(double b) { double t = b * Score.BEAT, f = Math.max(0, b - 16), j = .02 * ramp(15.8, 16, b), y = 2.0 * Math.pow(f, 2.2); Vector3f w = f <= 0 ? new Vector3f(0, 1.2f, 0) : BOW.at(Math.min(.4, y / 118)); return new Matrix4f().translate((float) (AT.x + w.x * ramp(0, 2, f) + j * Math.sin(t * 90)), (float) (AT.y + y), (float) (AT.z + w.z * ramp(0, 2, f) + j * Math.sin(t * 101))).rotateZ((float) (.16 * ramp(.6, 2, f))).scale(POT); }

    static void shoot(Stage s, double b) { if (b < 17.5) hills(s, b); else if (b < 22) climb(s, b); else if (b < 28) top(s, b); else slide(s, b); }

    private static void hills(Stage s, double b) {
        double t = b * Score.BEAT, fire = ramp(15.95, 16.2, b); day(s); s.draw("hills", new Matrix4f()); boolean eye = b >= 7 && b < 9.6; rainbow(s, BOW, ACROSS, 0, .92, 46, 3.4, eye ? .5 : .72); Matrix4f p = potAt(b); pot(s, p, ease(15.75, 15.95, b), eye ? 0 : ease(5.0, 5.4, b) * (1 - ease(6.4, 6.7, b)) + (b > 13.4 ? .4 * ease(13.4, 14.4, b) : 0));
        Rig r = hero(s, b); if (!eye) r.player(s, SantaMovie.worn(), new float[4], .5); lep(s, b, r);
        // the coin everybody wants
        Vector3f c = null; double size = 1.25, turn = 0; if (b >= 3.9 && b < 7) { c = Rig.pos(r.handR).add(0, .10f, 0); turn = b < 4.6 ? 0 : t * 1.5; } else if (b >= 9.6 && b < 12) { c = hands(b); turn = .3; } else if (b >= 12 && b < SWALLOW) { double q = b - 12; Vector3f m = r.head.transformPosition(new Vector3f(0, .16f, .22f)); c = hands(12).lerp(m, (float) q); c.y += (float) (2.3 * 4 * q * (1 - q)); turn = q * 26; }
        if (c != null) { s.draw("coin", new Matrix4f().translate(c).rotateY((float) turn).rotateX((float) (Math.PI / 2 + (b >= 12 ? turn : 0))).scale((float) size)).glow(.35); double g = .5 + .5 * Math.sin(t * 6) + 1.6 * hit(4.0, 1.2, b); s.puff(Stage.GLOW, c.x, c.y, c.z, .55, 1, .85, .35, .5, 0, 0, 0); s.beam(c.x - .5 * g, c.y, c.z + .05, c.x + .5 * g, c.y, c.z + .05, .035, 1, .95, .7, .8); s.beam(c.x, c.y - .5 * g, c.z + .05, c.x, c.y + .5 * g, c.z + .05, .035, 1, .95, .7, .8); }
        if (b >= 12 && b < 13) { double a = (b - 12) * Score.BEAT; Vector3f h = hands(12); Fx.sparks(s, h.x, h.y, h.z, a, 40, 4, .6, .06, 1, .85, .4, 14); }
        if (b >= 5 && b < 7) for (int i = 0; i < 9; i++) { double q = (b - 5 - i * .16) * Score.BEAT; if (q < 0 || q > 1) continue; double a = i * 2.4; s.draw("coin", new Matrix4f().translate((float) (Math.cos(a) * (.4 + .9 * q)), (float) (1.6 + 2.2 * q - 4 * q * q), (float) (Math.sin(a) * (.4 + .9 * q))).rotateXYZ((float) (q * 14), (float) (q * 9), i).scale(1)).glow(.15); }
        for (int i = 0; i < 34; i++) { double u = (Fx.r(i, 1) + t * .06) % 1; s.puff(Stage.GLOW, Fx.rr(i, 2) * 7, .3 + 2.6 * u, Fx.rr(i, 3) * 7, .05, 1, 1, .7, .7 * Math.sin(u * Math.PI), 0, 0, 0); }
        if (eye) { s.light0(1.5, 2.5, 1.4, 3.4, 1.5, 1.3, 1.0); s.light1(-1.0, 1.3, 2.1, 2.2, .9, .8, .3); s.shake(1.6 * (hit(7.02, .5, b) + .7 * hit(8.05, .6, b))); } else if (b > 13.3 && b < 15.3) { s.light1(-1.0, 1.4, 3.0, 2.4, 2.6 * ease(13.4, 14.4, b) + .5, .8, .5); s.shake(.9 * ease(13.6, 14.4, b)); for (int k = 0; k < 5; k++) Fx.dust(s, -1.1, .02, 1.75, (b - 13.5 - k * .5) * Score.BEAT, 12, 1.2, .5, .28, .45, .62, .30, .5, 80 + k); }
        s.shake(.7 * ease(5, 5.3, b) * (1 - ease(6.3, 6.6, b)) * (b < 7 ? 1 : 0));
        if (fire > 0) { double y = p.m31(); jets(s, p, 2.6 + 2.6 * fire, .75 * fire, t); s.light0(0, Math.max(1.2, y - 1), 0, 20, 24 * fire, 14 * fire, 5 * fire); spill(s, p, new Vector3f(0, -1, 0), t, 34, 5, 1.3); double a = (b - 16) * Score.BEAT; for (int i = 0; i < 170; i++) { double g = a - Fx.r(i, 1) * .9; if (g < 0) continue; double w = Fx.r(i, 2) * TAU, d = 1.4 + 11 * (1 - Math.exp(-g * 1.9)) * (.5 + .5 * Fx.r(i, 3)), z = .9 + g * 2.5; s.puff(Stage.SMOKE, Math.cos(w) * d, .2 + z * .5 + g * 1.2 * Fx.r(i, 4), Math.sin(w) * d, z, .96, .95, .86, Math.min(1, g * 5) * .75 * Math.exp(-g * .5), Fx.r(i, 5), Math.min(1, g / 2), w); } s.shake(1.4 * fire + 2.2 * hit(16, .8, b)); }

        if (b < 3.4) { double q = ease(0, 3.2, b); s.view(lerp(5.4, 2.3, q), lerp(1.0, 1.25, q), lerp(9.6, 4.6, q), lerp(-1.6, -.1, q), lerp(4.4, 1.15, q), lerp(-2, .9, q), 60 - 10 * q); }
        else if (b < 4.2) { double q = b - 3.4; s.view(-1.15 + .1 * q, 1.75, 1.55 - .2 * q, .12, 1.25, .75, 48 - 8 * hit(4, .5, b)); s.roll = .05f; }
        else if (b < 7) { double q = (b - 4.2) / 2.8; s.view(.20 - .12 * q, 1.62 + .1 * q, 5.0 - .5 * q, .02, 1.42 + .25 * ease(.4, .8, q), 1.0, 40 - 2 * q); }
        else if (eye) { double q = b - 7; s.view(0, 1.62, 1.95, .02 * Math.sin(t * 3), 1.56, 3.15, 60 - 4 * q); s.roll = (float) (.06 * Math.sin(t * 4)); }
        else if (b < 12) { double q = (b - 9.6) / 2.4; s.view(3.5 - .3 * q, 1.25, 4.9 - .4 * q, .10, 1.08, 1.75, 42); s.roll = (float) (.06 * Math.sin((b - 9.6) * TAU * .62)); }
        else if (b < 13.4) { double q = b - 12; s.view(1.3 + .1 * q, 1.15 + .3 * q, 5.0 - .5 * q, 1.0, 1.55 + .9 * Math.sin(Math.min(1, q) * Math.PI) * .6, 1.75, 50 - 6 * ease(.6, 1.1, q)); }
        else if (b < 15.3) { double q = (b - 13.4) / 1.9; s.view(lerp(-.15, -.45, q), 1.22, lerp(3.75, 3.10, q), -1.08, 1.08, 1.75, 42 - 5 * q); s.roll = (float) (-.06 + .12 * q); }
        else { double q = b - 15.3, y = p.m31(); s.view(3.0 + .7 * q, .9 + .2 * q, 5.6 + 1.2 * q, .2, 1.7 + (y - .74) * .92, 0, 58 + 4 * q); s.roll = -.05f; }
        s.fade = (float) (1 - ramp(0, .5, b)); s.flash = (float) (.40 * hit(7, .25, b) + .75 * hit(16, .5, b) + .25 * hit(4, .25, b)); s.flashCol.set(1, .95f, .78f);
    }

    // ------------------------------------------------------------------ up it, over it, down it
    private static final Vector3f X = new Vector3f(1, 0, 0);
    private static void air(Stage s) { day(s); s.fogD = .0012f; s.sky.set(.44f, .56f, .74f); s.ground.set(.42f, .48f, .58f); s.shadowR = 5; }
    private static void rush(Stage s, double t, Vector3f back, int n) { for (int i = 0; i < n; i++) { double u = (Fx.r(i, 11) + t * 1.9) % 1, a = Fx.r(i, 12) * TAU, d = 2.4 + 8 * Fx.r(i, 13); Vector3f o = new Vector3f((float) (Math.cos(a) * d), (float) (Math.sin(a) * d), (float) (Fx.rr(i, 14) * 4)), p = new Vector3f(o).add(new Vector3f(back).mul((float) (-16 + 32 * u))), q = new Vector3f(p).add(new Vector3f(back).mul(1.6f)); s.beam(p.x, p.y, p.z, q.x, q.y, q.z, .02, 1, 1, 1, .5); if (i < 26) s.puff(Stage.SMOKE, p.x * 1.8, p.y * 1.8, p.z * 1.8, 2.5 + 2 * Fx.r(i, 15), 1, 1, 1, .55 * Math.sin(u * Math.PI), Fx.r(i, 16), .3, i); } }
    private static void climb(Stage s, double b) {
        double t = b * Score.BEAT, q = (b - 18.5) / 3.5; air(s); Vector3f dir = new Vector3f(0, .80f, -.60f).normalize(), back = new Vector3f(dir).negate(); rainbow(s, u -> new Vector3f(dir).mul((float) (u * 160 - 60)).add((float) (1.4 * Math.sin(u * 9 + t * 2)), -.95f, -.5f), X, 0, 1, 34, 3.6, .62);
        Matrix4f m = new Matrix4f().translate((float) (.35 * Math.sin(t * 3)), (float) (.12 * Math.sin(t * 7)), 0).rotateX(-.42f).rotateZ((float) (.22 * Math.sin(t * 3 + 1))).rotateY((float) (.5 * Math.sin(t * 1.4))).scale(POT); pot(s, m, 1, 0); jets(s, m, 4, .45, t); double say = ElfMovie.said(b, 19.05, 19.45, 19.8, 20.2, 20.6, 21.0); Elf e = rider(s, m, .85, Math.max(.35, say * 1.1), .05, 1, true).steam(s, .7); spill(s, m, back, t, 46, 16, 1.3); rush(s, t, back, 70); Vector3f h = e.onHead(0, .62, .2); s.light0(h.x + 1.2, h.y + .6, h.z + 2, 3.6, 1.8, 1.5, 1.1); s.shadowAt.set(0, 1, 0);
        s.view(1.9 - 1.1 * q, h.y - .1 + .5 * q, h.z + 3.3 - .5 * q, h.x, h.y - .35, h.z, 56 - 4 * q); s.roll = (float) (.14 - .24 * q); s.shake(.9); s.flash = (float) (.35 * hit(17.5, .3, b)); s.split = .004f;
    }
    /** The top: everything is weightless for a moment. He finds who he is looking for. */
    private static void top(Stage s, double b) {
        double t = b * Score.BEAT, q = (b - 22) / 6, tip = in(27, 28, b); air(s); s.sun(-.45, .30, -.75); s.sunCol.set(2.3f, 1.75f, 1.05f); Way w = u -> new Vector3f(0, (float) (-1.0 - 44 * (u - .5) * (u - .5) * 4 * .5), (float) ((u - .5) * 120)); rainbow(s, w, X, 0, 1, 44, 3.8, .62);
        Matrix4f m = new Matrix4f().translate(0, (float) (.12 * Math.sin(t * 2.2)), 0).rotateX((float) (.10 + .85 * tip)).rotateZ((float) (.05 * Math.sin(t * 1.9))).scale(POT); pot(s, m, 1, 0); if (b < 22.6) jets(s, m, 2.5, 1 - ramp(22, 22.6, b), t); for (int k = 0; k < 4; k++) { Vector3f p = m.transformPosition(new Vector3f((float) (.42 * Math.cos(k * 1.57 + .78)), -.8f, (float) (.42 * Math.sin(k * 1.57 + .78)))); double u = (t * 1.2 + k * .25) % 1; s.puff(Stage.SMOKE, p.x, p.y - u, p.z, .15 + .5 * u, .9, .9, .92, .5 * (1 - u), Fx.r(k, 2), u, k); }
        double seen = ease(24.6, 24.9, b), grin = ease(25.6, 25.9, b); Elf e = new Elf(Elf.LEP, 0, 0, 0, 0); e.scale = 1.36; e.on(new Matrix4f(m).translate(0, 1.42f, .16f).rotateX((float) (.22 + .1 * seen))); e.brow = lerp(.2, 1, seen); e.rage = .15 + .55 * seen; if (b < 24.6) { e.hands(-.10, .74, .26, .26, .30, .28); e.head(26 * Math.sin((b - 22) * 1.9), 20, 0); } else { e.hands(-.16, .44, .26, .16, .44, .26); if (b > 26.3) e.hands(-.16, .44, .26, .30, lerp(.66, .32, ease(26.8, 27.0, b)), .16); e.head(3 * Math.sin(t * 20) * grin, 18 - 6 * grin, 8 * grin); } e.mouth = b < 25.6 ? 0 : b < 26.9 ? .45 + .35 * Math.abs(Math.sin((b - 25.6) * TAU * 1.5)) : 1; e.pose().draw(s);
        for (int i = 0; i < 42; i++) { double a = Fx.r(i, 21) * TAU + t * .15, d = 1.3 + 2.8 * Fx.r(i, 22); if (b >= 24.6 && Math.sin(a) * d > .1) continue; double y = -.8 + 3.8 * Fx.r(i, 23) + .25 * Math.sin(t * 1.4 + i); s.draw("coin", new Matrix4f().translate((float) (Math.cos(a) * d), (float) y, (float) (Math.sin(a) * d)).rotateXYZ((float) (t * 1.2 + i), (float) (t * .9 + i * 2), i).scale(1.2f)).glow(.2); if (i % 3 == 0) s.puff(Stage.SPARK, Math.cos(a) * d, y, Math.sin(a) * d, .35, 1, .9, .5, Math.pow(Math.abs(Math.sin(t * 2.2 + i)), 6), 0, 0, i); }
        SantaMovie.clouds(s, t * .25, 70, 1.0); Vector3f h = e.onHead(0, .62, .2); s.light0(h.x + .8, h.y + .5, h.z + 1.9, 3.2, 2.0, 1.6, 1.15); s.shadowAt.set(0, 1, 0);
        if (b < 24.6) { double k = (b - 22) / 2.6; s.view(4.8 - .9 * k, 1.9 + .3 * k, 6.4 - 1.2 * k, 0, 1.4, 0, 50); s.roll = (float) (-.06 + .08 * k); } else if (b < 25.6) { double k = b - 24.6; s.view(h.x + .12, h.y + .02, h.z + 1.75 - .3 * k, h.x, h.y - .03, h.z, 46); } else { double k = (b - 25.6) / 2.4; s.view(h.x - .55 + .3 * k, h.y - .10, h.z + 1.9 - .35 * k, h.x, h.y - .05, h.z, 46 + 8 * tip); s.roll = (float) (.10 - .14 * k); }
        s.flash = (float) (.3 * hit(22, .3, b)); s.shake(1.4 * tip);
    }
    private static void slide(Stage s, double b) {
        double t = b * Score.BEAT, q = (b - 28) / 4; air(s); Vector3f dir = new Vector3f(0, -.72f, .69f).normalize(), back = new Vector3f(dir).negate(); double twist = 2.2 * q * q; rainbow(s, u -> new Vector3f(dir).mul((float) (u * 170 - 50)).add((float) (2.0 * Math.sin(u * 8 - t * 5) * u), -1.0f, -.4f), X, 0, 1, 36, 3.8, .62);
        Matrix4f m = new Matrix4f().translate((float) (.5 * Math.sin(t * 5)), 0, 0).rotateX((float) (.80 + .06 * Math.sin(t * 11))).rotateZ((float) (.25 * Math.sin(t * 5 + 1))).scale(POT); pot(s, m, 1, 0); jets(s, m, 4.5, .5, t); Elf e = rider(s, m, 1, .95, -.30, 1, true).steam(s, 1); spill(s, m, back, t, 56, 18, 1.35); rush(s, t, back, 100); Vector3f h = e.onHead(0, .62, .2); s.light0(h.x + 1, h.y - .3, h.z + 2.2, 3.8, 2.0, 1.6, 1.1); s.shadowAt.set(0, 1, 0);
        if (b < 30) { double k = (b - 28) / 2; s.view(h.x - .9 + .5 * k, h.y - .75, h.z + 2.5 - .5 * k, h.x, h.y - .05, h.z, 56); s.roll = (float) (-.2 + .35 * k); } else { double k = (b - 30) / 2; s.view(2.6 - .8 * k, 4.6 - .6 * k, -4.4 + k, 0, -.6, 4.5, 66 + 6 * k); s.roll = (float) (.25 - .5 * k); }
        s.shake(1.4 + 1.4 * q); s.flash = (float) Math.max(.4 * hit(28, .3, b) + .3 * hit(30, .25, b), in(31.1, 32, b)); s.flashCol.set(1, .97f, .88f); s.split = .006f;
    }

    static void words(GuiGraphics g, Score.Movie m, double b, double f, String viewer) {
        boolean quick = m == Score.Movie.GOLD_QUICK; String who = "@" + viewer.toUpperCase();
        if (!quick) { CineClient.text(g, who, .16, .075, 0xFFC93C, CineClient.show(b, .3, 3.9), b); CineClient.text(g, "FOUND SOME GOLD...", .245, .058, 0xFFFFFF, CineClient.show(b, .7, 3.9), b); CineClient.tag(g, viewer, b, 4.4, 39.6); } else CineClient.text(g, who, .12, .065, 0xFFC93C, CineClient.show(b, .05, 7.8), b);
        CineClient.text(g, "GIMME YER", .745, .085, 0xFFFFFF, CineClient.show(f, 7.05, 9.6), b); CineClient.text(g, "GOLD!", .885, .14, 0xFFD23C, CineClient.show(f, 8.0, 9.6), b); CineClient.text(g, "GULP!", .84, .12, 0xFFFFFF, CineClient.show(f, 13.02, 13.9), .5); CineClient.text(g, "THAT'S MINE!", .84, .10, 0xFF4030, CineClient.show(f, 14.3, 15.4), b);
        CineClient.text(g, "COME BACK HERE,", .80, .072, 0xFFFFFF, CineClient.show(f, 19, 21.9), b); CineClient.text(g, "YE WEE THIEF!", .885, .095, 0x7CFF6B, CineClient.show(f, 20.1, 21.9), b);
        LittleShots.words(g, f, b, "ME GOLD!", 0xFFD23C);
    }
}
