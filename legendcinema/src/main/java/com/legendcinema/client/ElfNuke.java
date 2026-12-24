package com.legendcinema.client;

import com.legendcinema.Score;
import net.minecraft.client.gui.GuiGraphics;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import static com.legendcinema.client.K.*;

/**
 * THE ELF'S NUKE, beats 0-32: he puts the last present on the tallest tower in the village (2), the streamer walks into it (4), silence (5), a head comes out of the
 * heap (7), goes red (8) and boils over: "You're on the naughty list!" (10). The biggest present holds a candy bomb (14.5), and he rides it: up (16), past Santa (21),
 * over the clouds with his list (24) and down (28). After that {@link LittleShots}.
 */
final class ElfNuke {
    private ElfNuke() {}
    private static final double[][] COL = {{.78, .07, .10}, {.07, .42, .19}, {.12, .28, .80}, {.50, .15, .70}, {.92, .92, .95}, {.95, .55, .10}};
    private static final int TOWER = 9; private static final double BUMP = 4;
    private static double size(int i) { return i == TOWER - 1 ? .42 : .86 - i * .052; }
    private static double level(int i) { double y = 0; for (int k = 0; k < i; k++) y += size(k); return y + size(i) / 2; }
    private static void gift(Stage s, Matrix4f m, double size, double[] c) { Matrix4f g = new Matrix4f(m).scale((float) (size * 2)); s.draw("gift", g).tint(c[0], c[1], c[2]).gloss(.15); s.draw("gift_ribbon", g); }
    /** Present i of the tower: it stands, it leans over with the others, it flies, it lies on the heap. */
    private static Matrix4f box(int i, double b) {
        double y = level(i), sway = .012 * Math.sin(b * 2.2) * y; if (i == TOWER - 1 && b < 2.15) return null; if (b < BUMP) return new Matrix4f().translate((float) sway, (float) y, 0).rotateY((float) (.35 * Fx.rr(i, 1)));
        double free = BUMP + .75 - .07 * i, q = Math.min(b, free) - BUMP, lean = -1.15 * q * q * 1.6 - .10 * hit(BUMP, .3, b); Matrix4f fall = new Matrix4f().rotateZ((float) -lean).translate(0, (float) y, 0).rotateY((float) (.35 * Fx.rr(i, 1))); if (b <= free) return fall;
        Vector3f a = Rig.pos(fall), e = rest(i); double land = free + .55 + .06 * i, u = ramp(free, land, b), hop = b > land ? .16 * Math.abs(Math.sin((b - land) * 6)) * Math.exp(-(b - land) * 4) : 0; Vector3f p = new Vector3f(a).lerp(e, (float) u); p.y = (float) (lerp(a.y, e.y, u * u) + .5 * Math.sin(u * Math.PI) + hop); double spin = (1 - u) * 5; double burst = i > 2 ? ease(6.9, 7.15, b) : 0; p.add((float) (Fx.rr(i, 6) * burst * .9), (float) (.7 * Math.sin(burst * Math.PI)), (float) (.5 * burst * Fx.r(i, 7))); if (burst > 0) p.y = (float) Math.max(size(i) / 2, p.y - .35 * burst);
        return new Matrix4f().translate(p).rotateXYZ((float) (spin + .5 * Fx.rr(i, 2)), (float) (spin * .6 + 2 * Fx.r(i, 3)), (float) (spin * .8 + .4 * Fx.rr(i, 4)));
    }
    private static final Vector3f HEAP = new Vector3f(-1.25f, 0, 1.0f);
    private static Vector3f rest(int i) { double a = i * 2.4, d = i < 5 ? .62 : .30; return new Vector3f(HEAP).add((float) (Math.cos(a) * d), (float) (i < 5 ? size(i) / 2 : .72 + .18 * (i - 5)), (float) (Math.sin(a) * d * .8)); }

    // ------------------------------------------------------------------ the streamer
    private static final Rig.Track HERO = new Rig.Track().at(0, .1, "rs 0").at(3.9, .1, "hp 34, rs 62, ro -6, re 70, ls 40, lo -4, le 90").at(4.15, .15, ">hp -20, rs 100, ro 40, re 20, ls 100, lo 40, le 20, lean -14, brow 1").at(5, .5, "rs 150, ro 34, re 120, ls 150, lo 34, le 120, hp -4, hy -20").at(6, .3, ">rs 150, ro 34, re 124, ls 150, lo 34, le 124, hp 16, hy -34, lean 4").at(7.1, .2, ">rs 60, ro 40, re 90, ls 60, lo 40, le 90, hp -4, hy -40, lean -12")
            .at(13.2, .3, "rs 70, ro -14, re 110, ls 70, lo -14, le 110, hy -30, rls 8, rlo 4, lls 8, llo 4, lean 8").at(14.4, .2, ">rs 150, ro 50, re 20, ls 150, lo 50, le 20, hp -30, lean -16");
    private static Rig hero(Stage s, double b) {
        double walk = 1 - ease(3.85, 4, b), g = b * Math.PI, x = lerp(1.05, 5.4, 1 - ramp(.6, 3.95, b)) + .5 * out(4, 4.4, b), z = .15; Rig r = new Rig(HERO.get(b)); if (walk > 0) r.add("rls", 34 * Math.sin(g) * walk).add("lls", -34 * Math.sin(g) * walk).add("rlk", 24 * Math.max(0, Math.cos(g)) * walk).add("llk", 24 * Math.max(0, -Math.cos(g)) * walk).add("up", .035 * Math.abs(Math.cos(g)) * walk);
        if (b > 7 && b < 14.4) r.add("side", 1.8 * Math.sin(s.time * 66)); r.at(x, .02, z, b < 4.6 ? -90 : lerp(-90, -50, ease(4.6, 5.2, b))); r.player(s, SantaMovie.worn(), new float[4], .5); return r;
    }

    // ------------------------------------------------------------------ the elf
    private static final double[] LIST = {10.05, 10.4, 10.75, 11.15, 11.6};
    static Elf rage(Elf e, double k, double t) { e.rage = k; e.brow = Math.max(e.brow, k); e.at.x += (float) (.018 * k * k * Math.sin(t * 77)); e.at.y += (float) (.010 * k * k * Math.sin(t * 91)); return e; }
    private static void elf(Stage s, double b) {
        double t = b * Score.BEAT, bob = .03 * Math.sin(t * 4); Elf e;
        if (b < BUMP + .8) {
            double[] p = path(b, new double[]{0, -1.35, 2.2, 1.1, 60}, new double[]{1.5, -.62, 4.55, .55, 40}, new double[]{2.15, -.55, 4.75, .5, 40}, new double[]{2.5, -.8, 4.6, .8, 30}, new double[]{3.1, -1.2, .72, 1.25, 10}, new double[]{4, -1.2, .70, 1.25, 10}); e = new Elf(p[0], p[1] + (b < 3 ? bob : 0), p[2], p[3]); double carry = 1 - ease(2.15, 2.3, b);
            if (carry > 0) { Vector3f c = b < 1.9 ? new Vector3f(e.at).add(.34f, .30f, .28f) : new Vector3f(e.at).add(.34f, .30f, .28f).lerp(new Vector3f(0, (float) level(TOWER - 1), 0), (float) ease(1.9, 2.15, b)); e.hold(true, new Vector3f(c).add(-.18f, -.05f, .1f), carry).hold(false, new Vector3f(c).add(.18f, -.05f, -.1f), carry); if (b < 2.15) gift(s, new Matrix4f().translate(c).rotateY(.4f), size(TOWER - 1), COL[(TOWER - 1) % 6]); }
            if (b > 3) { double nod = Math.sin(b * TAU); e.hands(-.17, .36, .10, .17, .36, .10); e.head(b > 4 ? 70 : 6 * nod, b > 4 ? -26 : -10 + 5 * nod, 6); e.legL = e.legR = 4; e.kneeL = e.kneeR = 4; e.mouth = b > 4 ? .8 : 0; } e.pose().draw(s); return;
        }
        if (b < 6.95) return;
        if (b < 10) {       // out of the heap, only his head at first
            double up = pop(6.95, 7.25, b), k = ease(7.9, 9.7, b); e = new Elf(HEAP.x, lerp(.55, 1.42, up), HEAP.z + .05, 24); rage(e, k, t); e.brow = lerp(-.1, 1, ease(7.55, 7.9, b)); e.hands(-.20, .30, .12, .20, .30, .12); e.head(b > 7.3 && b < 7.75 ? 22 : 8 * (1 - k), 6 - 8 * k, 10 * (1 - k)); e.mouth = b > 9.3 ? .35 : 0; e.pose().draw(s).steam(s, ease(8.5, 9.4, b)); return;
        }
        if (b < 13) {       // nose to nose
            double in = pop(10, 10.35, b), say = ElfMovie.said(b, LIST), jab = hit(10.4, .3, b) + hit(11.15, .3, b) + hit(11.6, .3, b); e = new Elf(0, 1.46 + bob, lerp(3.6, 1.26, in) + .5 * ease(12.6, 13, b), 180); rage(e, 1, t); e.pitch = 8 + 8 * jab; e.head(4 * Math.sin(t * 9), 6 * say - 3, 7 * Math.sin(t * 5)); e.mouth = b < 12.1 ? Math.max(.45, say) : .4; e.hands(-.13 + .02 * jab, .42 + .04 * jab, .18 + .10 * jab, .24, .30, .02); e.pose().draw(s).steam(s, 1); return;
        }
        double go = ease(13, 13.8, b); Vector3f at = new Vector3f(HEAP.x, 1.5f, HEAP.z).lerp(new Vector3f(-1.0f, 3.3f, -4.0f), (float) go); at.y += (float) (1.4 * Math.sin(go * Math.PI)); if (b > 14.55) at.lerp(rideAt(14.99), (float) ease(14.6, 15, b));
        if (b < 15) { e = new Elf(at.x, at.y, at.z, lerp(20, 0, go) - 20); rage(e, .7, t); double pull = ease(13.9, 14.2, b); e.hands(-.2, lerp(.5, .72, pull) - .5 * ease(14.3, 14.5, b), .2, .2, lerp(.5, .72, pull) - .5 * ease(14.3, 14.5, b), .2); e.mouth = .5; e.pose().draw(s).steam(s, .6); }
        else rider(s, bomb(b), b, .55, 0, .35 + .3 * hit(15, .4, b));
    }
    /** Him on the bomb, in the saddle behind its nose, one arm up like a rodeo rider. */
    static Elf rider(Stage s, Matrix4f m, double b, double rage, double wind, double mouth) {
        double t = s.time; Elf e = new Elf(0, 0, 0, 0); e.scale = 1.3; Matrix4f q = new Matrix4f(m).translate(0, 2.72f, 1.30f).rotateX((float) (Math.PI / 2)).rotateY((float) Math.PI).rotateX((float) (.10 + .10 * Math.sin(t * 9)));
        e.on(q); e.brow = .8; e.rage = rage; e.mouth = mouth; e.wide = 38; e.legL = 62 + 5 * Math.sin(t * 21); e.legR = 62 - 5 * Math.sin(t * 21); e.kneeL = e.kneeR = 62; e.hands(-.24 + .05 * Math.sin(t * 13), .66 + .04 * Math.sin(t * 17), .02, .06, .27, .22); e.head(8 * Math.sin(t * 6), -8 + 6 * wind * Math.sin(t * 41), 8 * Math.sin(t * 4.3)); return e.pose().draw(s);
    }
    private static Vector3f rideAt(double b) { return bomb(b).transformPosition(new Vector3f(0, 2.72f, 1.30f)); }

    // ------------------------------------------------------------------ the biggest present
    private static final Vector3f BIG = new Vector3f(-1.0f, 0, -5.4f);
    private static Matrix4f bomb(double b) {
        double t = b * Score.BEAT, y = b < 16 ? .72 : .72 + 2.6 * Math.pow(b - 16, 2.3), j = ramp(15.4, 16, b) * .03; return new Matrix4f().translate((float) (BIG.x + j * Math.sin(t * 90)), (float) y, (float) (BIG.z + j * Math.sin(t * 101))).rotateX((float) (.10 * ramp(16, 18, b))).rotateY((float) (.25 * ramp(16, 18, b)));
    }
    private static void present(Stage s, double b) {
        double w = 4.7, h = 5.6; Vector3f c = new Vector3f(BIG); double open = ease(14.45, 15.05, b), wob = b > 13 && b < 14.5 ? .02 * Math.sin(b * 50) : 0;
        for (int k = 0; k < 4; k++) { double a = k * Math.PI / 2; Matrix4f m = new Matrix4f().translate(c).rotateY((float) a).translate(0, .04f, (float) (w / 2)).rotateX((float) (open * 1.52 + wob)); if (b > 15.05) m.translate(0, (float) (.05 * Math.sin(b * 9) * hit(15.05, .8, b)), 0); Matrix4f p = new Matrix4f(m).translate(0, (float) (h / 2), 0).scale((float) (w * 2), (float) (h * 2), .16f); s.draw("gift", p).tint(.07, .40, .17).gloss(.2); s.draw("gift", new Matrix4f(m).translate(0, (float) (h / 2), .05f).scale(1.3f, (float) (h * 2) * 1.004f, .16f)).tint(.90, .66, .16).gloss(.5); }
        double fly = in(14.4, 15.4, b); Matrix4f lid = new Matrix4f().translate(c.x, (float) (h + .1 + 16 * fly), (float) (c.z - 9 * fly)).rotateX((float) (-3 * fly)); s.draw("gift", new Matrix4f(lid).scale((float) (w * 2.1), .5f, (float) (w * 2.1))).tint(.07, .40, .17).gloss(.2);
        for (int k = -1; k < 2; k += 2) { s.draw("gift", new Matrix4f(lid).scale(k < 0 ? 1.3f : (float) (w * 2.12), .54f, k < 0 ? (float) (w * 2.12) : 1.3f)).tint(.90, .66, .16).gloss(.5); s.draw("globe", new Matrix4f(lid).translate(k * .62f, .62f, 0).rotateZ(k * .5f).scale(.72f, .42f, .36f)).tint(.90, .62, .14).gloss(.5); }
        if (b > 14.45) { double a = (b - 14.45) * Score.BEAT; Fx.pop(s, c.x, 3, c.z + 1, a, 2.6, 1, .85, .5); Fx.confetti(s, c.x, 2.6, c.z, a, 160, 7, 2.6, 41); Fx.sparks(s, c.x, 3, c.z, a, 90, 11, 1.2, .10, 1, .8, .4, 8); }
    }

    static void shoot(Stage s, double b) { if (b < 18.6) village(s, b); else if (b < 24) sky(s, b); else if (b < 28) list(s, b); else dive(s, b); }

    private static void village(Stage s, double b) {
        double t = b * Score.BEAT, fire = ramp(15.9, 16.2, b), y = bomb(b).m31(); SantaMovie.night(s); s.moon = .20f; s.draw("village", new Matrix4f()); boolean eye = b >= 10 && b < 13, late = b >= 13; s.shadowAt.set(late ? BIG.x : 0, late ? 3 : 1.6f, late ? BIG.z : .4f); s.shadowR = late ? 10 : 6; s.light0(2.2, 3.6, 3.6, 7.5, 3.2, 2.5, 1.9); s.light1(-2.6, 2.2, -1.4, 5, .9, 1.5, 2.6);
        if (!eye && b < 16.4) for (int i = 0; i < TOWER; i++) { Matrix4f m = box(i, b); if (m != null) gift(s, m, size(i), COL[i % 6]); }
        present(s, b); if (b > 14.4) s.draw("candybomb", bomb(b)); if (!eye) hero(s, b); elf(s, b);
        if (b < 4) for (int i = 0; i < 20; i++) { double u = (Fx.r(i, 1) + t * .5) % 1; s.puff(Stage.SPARK, .55 * Fx.rr(i, 2), 4.7 + .8 * Fx.rr(i, 3), .55 * Fx.rr(i, 4), .13 * Math.sin(u * Math.PI), 1, .85, .4, .9 * Math.sin(u * Math.PI) * ramp(2.1, 2.3, b), 0, 0, i); }
        for (int i = 0; i < TOWER; i++) { double k = BUMP + 1.3 - .01 * i; Vector3f e = rest(i); Fx.dust(s, e.x, 0, e.z, (b - k) * Score.BEAT, 9, 1.5, .8, .45, .9, .93, 1, .55, 60 + i); s.shake(.8 * hit(k, .4, b)); } s.shake(1.3 * hit(BUMP, .4, b) + 1.2 * hit(7, .4, b));
        if (b >= 6.95 && b < 10) { double a = (b - 6.95) * Score.BEAT; Fx.pop(s, HEAP.x, 1.3, HEAP.z, a, .5, 1, .9, .6); double k = ease(8.6, 9.8, b); s.light1(HEAP.x, 1.5, HEAP.z + 1.3, 2.4, 3.6 * k + .4, .5 * k + .4, .3 * k + .4); s.shake(.8 * k); }
        if (eye) { s.light0(1.6, 2.6, -.8, 3.4, 1.6, 1.2, .95); s.light1(-1.2, 1.4, .1, 2.4, 1.8, .35, .2); s.shake(1.1 * (hit(10.05, .5, b) + hit(10.75, .3, b) + hit(11.6, .6, b))); }
        if (fire > 0) { MoonMovie.engine(s, new Matrix4f(bomb(b)).translate(0, .1f, 0), 5 + 7 * fire, fire, t); s.light0(BIG.x, Math.max(1.5, y), BIG.z, 24, 26 * fire, 13 * fire, 5 * fire); double a = (b - 16) * Score.BEAT; for (int i = 0; i < 210; i++) { double g = a - Fx.r(i, 1) * .9; if (g < 0) continue; double w = Fx.r(i, 2) * TAU, d = 1.8 + 13 * (1 - Math.exp(-g * 1.9)) * (.5 + .5 * Fx.r(i, 3)), z = 1.1 + g * 2.8; s.puff(Stage.SMOKE, BIG.x + Math.cos(w) * d, .2 + z * .5 + g * 1.4 * Fx.r(i, 4), BIG.z + Math.sin(w) * d, z, i % 3 == 0 ? 1 : .95, i % 3 == 0 ? .62 : .95, i % 3 == 0 ? .66 : 1, Math.min(1, g * 5) * .75 * Math.exp(-g * .5), Fx.r(i, 5), Math.min(1, g / 2), w); } s.shake(1.3 * fire + 2.4 * hit(16, .8, b)); }
        Fx.snow(s, 380, 15, t, .9, .3, .1, .035, .8);

        if (b < 3) { double q = ease(0, 2.6, b); s.view(lerp(-2.6, -1.9, q), lerp(1.0, 3.9, q), lerp(5.6, 3.4, q), lerp(-.3, -.25, q), lerp(1.8, 4.45, q), 0, 54); s.roll = (float) (.06 * (1 - q)); }
        else if (b < 5.6) { double q = b - 3; s.view(-.4, 1.35 + .1 * q, 7.4 - .25 * q, .15, 1.95 - .35 * ease(4, 5, b), 0, 50); s.roll = (float) (.05 * hit(4.2, 1, b)); }
        else if (b < 6.9) { double q = b - 5.6; s.view(-.5 + .1 * q, 1.5, 4.7 - .35 * q, -.25, 1.05, .4, 46); }
        else if (b < 10) { double q = (b - 6.9) / 3.1; s.view(lerp(-.62, -1.0, q), 1.62, lerp(3.25, 2.42, q), HEAP.x + .02, lerp(1.45, 1.66, ease(0, .3, q)), HEAP.z, 48 - 6 * q); s.roll = (float) (-.05 + .08 * q); }
        else if (eye) { double q = b - 10; s.view(0, 1.66, .10, .02 * Math.sin(t * 3), 1.60, 1.3, 58 - 4 * q); s.roll = (float) (.05 * Math.sin(t * 4)); }
        else if (b < 14.4) { double q = b - 13; s.view(2.6 - .4 * q, 1.3, 5.2 - .8 * q, -1.0, 3.0 + .3 * q, -4.4, 56); }
        else if (b < 16) { double q = (b - 14.4) / 1.6; s.view(2.7 - .8 * q, 1.0 + .9 * q, 2.8 - .5 * q, -1.0, 3.0 + .4 * q, -5.0, 60 - 8 * q); s.roll = (float) (.08 - .06 * q); }
        else { double q = b - 16; s.view(1.6 + .6 * q, .9 + .5 * q, 6.4 + 1.6 * q, BIG.x, Math.min(y + 2.8, 4.4 + q * 14), BIG.z, 62 + 3 * q); s.roll = -.05f; }
        s.fade = (float) (1 - ramp(0, .5, b)); s.flash = (float) (.75 * hit(16, .5, b) + .35 * hit(10, .25, b) + .3 * hit(14.45, .3, b)); s.flashCol.set(1, .93f, .82f);
    }
    private static void sky(Stage s, double b) {
        double t = b * Score.BEAT, q = (b - 18.6) / 5.4; SantaMovie.night(s); s.moon = .24f; s.fogD = .0010f; s.far = 900; boolean pass = b >= 21;
        Matrix4f m = new Matrix4f().translate(0, (float) (.25 * Math.sin(t * 3)), 0).rotateY((float) (Math.PI * (pass ? 1.10 : .80))).rotateX((float) (1.18 - .25 * Math.sin(t * 1.7))).rotateY((float) (.35 * Math.sin(t * 2.3) + Math.PI + (pass ? 0 : TAU * ease(19.6, 20.6, b)))).translate(0, -2.2f, 0); s.draw("candybomb", m); MoonMovie.engine(s, new Matrix4f(m).translate(0, .1f, 0), 8, 1, t); rider(s, m, b, .25, 1, b < 21 ? .5 + .45 * Math.abs(Math.sin(t * 7)) : .85);
        s.shadowAt.set(0, 1, 0); s.shadowR = 6; s.light0(1.5, 2.6, 3.0, 6, 2.6, 2.0, 1.5); Vector3f tail = m.transformPosition(new Vector3f(0, -1, 0)), back = m.transformDirection(new Vector3f(0, -1, 0)).normalize();
        for (int i = 0; i < 150; i++) { double u = (Fx.r(i, 1) + t * 1.2) % 1; double[] c = i % 2 == 0 ? new double[]{1, .22, .25} : new double[]{1, 1, 1}; s.puff(i % 3 == 0 ? Stage.SPARK : Stage.SMOKE, tail.x + back.x * u * 22 + Fx.rr(i, 2) * (.3 + u * 1.6), tail.y + back.y * u * 22 + Fx.rr(i, 3) * (.3 + u * 1.6), tail.z + back.z * u * 22 + Fx.rr(i, 4) * (.3 + u * 1.6), i % 3 == 0 ? .25 : .5 + u * 1.7, c[0], c[1], c[2], .7 * (1 - u), Fx.r(i, 5), u, i); }
        if (pass) {     // Santa was not told
            double p = b - 21, spin = in(21.9, 24, b); Matrix4f sl = new Matrix4f().translate((float) (6.6 - 3.0 * p), (float) (.4 + .7 * p + 5 * spin), (float) (-6.5 - 3 * spin)).rotateY((float) (-1.15 + .2 * p + spin * 9)).rotateZ((float) (.45 * hit(21.9, 2.4, b) * Math.sin(p * 9))); SantaMovie.sleigh(s, sl, t, hit(21.9, 2, b), 0); SantaMovie.santa(s, sl, 11, b > 21.8 ? .6 + .4 * Math.sin(t * 20) : 0, false); SantaMovie.presents(s, sl, t, b > 21.9 ? 12 : 0, 0);
        }
        SantaMovie.clouds(s, t * 1.6, 40, .8); for (int i = 0; i < 60; i++) { double u = (Fx.r(i, 11) + t * 1.7) % 1, a = Fx.r(i, 12) * TAU, d = 2.5 + 8 * Fx.r(i, 13); s.beam(Math.cos(a) * d - back.x * (14 - u * 28), Math.sin(a) * d - back.y * (14 - u * 28), -back.z * (14 - u * 28), Math.cos(a) * d - back.x * (12.6 - u * 28), Math.sin(a) * d - back.y * (12.6 - u * 28), -back.z * (12.6 - u * 28), .02, .8, .9, 1, .5); }
        if (!pass) { double k = (b - 18.6) / 2.4; s.view(4.6 - 1.6 * k, 2.2 + .8 * k, 5.6 - 1.5 * k, .3, 1.0, .2, 54); s.roll = (float) (-.18 + .30 * k); }
        else { double k = (b - 21) / 3; s.view(-3.0 + .9 * k, 1.5 + .3 * k, 7.8 - .5 * k, .9, 1.5 + .3 * k, -1.4, 56); s.roll = (float) (.10 - .16 * k); s.shake(1.6 * hit(21.9, .7, b)); }
        s.shake(.7); s.flash = (float) (.35 * hit(18.6, .3, b) + .3 * hit(21, .25, b)); s.split = .004f;
    }
    /** At the top it is quiet. He looks something up. */
    private static void list(Stage s, double b) {
        double t = b * Score.BEAT, q = (b - 24) / 4, look = ease(26.6, 27, b); SantaMovie.night(s); s.moon = .30f; s.fogD = .0008f; s.far = 900; Matrix4f m = new Matrix4f().translate(0, (float) (.10 * Math.sin(t * 2)), 0).rotateY(-.55f).rotateX((float) (1.50 + .85 * in(27.2, 28, b))).rotateY((float) Math.PI).translate(0, -2.7f, 0); s.draw("candybomb", m);
        Elf e = rider(s, m, b, .25, 0, 0); Vector3f h = e.onHead(0, .64, .3); Matrix4f roll = new Matrix4f(e.base).translate(0, .92f, .46f).rotateX(.20f); double len = .3 + .75 * ease(24.3, 25.3, b); if (b < 27.1) { Matrix4f p = new Matrix4f(roll).translate(.30f, (float) (.10 - len / 2), .02f); s.draw("gift", new Matrix4f(p).scale(.70f, (float) (len * 2), .012f)).tint(.92, .84, .62).noShadow(); for (int i = 0; i < 12; i++) { double y = -.10 - i * .13; if (-y > len - .05) break; s.draw("gift", new Matrix4f(roll).translate((float) (.30 + .02 * Fx.rr(i, 3)), (float) (.10 + y), .028f).scale((float) (.36 + .16 * Fx.r(i, 1)), .045f, .012f)).tint(i == 4 ? .85 : .16, i == 4 ? .04 : .12, i == 4 ? .04 : .08).noShadow(); } s.draw("bulb", new Matrix4f(roll).translate(.30f, .12f, .02f).scale(4.2f, .7f, .7f)).tint(.85, .62, .18); }
        s.shadowAt.set(0, .8f, 0); s.shadowR = 5; s.light0(h.x + 1.4, h.y + 1.0, h.z + 1.8, 3.4, 2.7, 2.1, 1.6); SantaMovie.clouds(s, t * .3, 60, .85); for (int i = 0; i < 40; i++) { double u = (Fx.r(i, 1) + t * .12) % 1; s.puff(Stage.SNOW, Fx.rr(i, 2) * 6, 4 - 8 * u, Fx.rr(i, 3) * 6, .04, 1, 1, 1, .7, 0, 0, 0); }
        if (b < 26.6) s.view(h.x + 1.75 - .3 * q, h.y + .35, h.z + 2.5 - .4 * q, h.x + .22, h.y - .28, h.z, 46); else { double k = (b - 26.6) / 1.4; s.view(h.x + .15, h.y + .10, h.z + 1.75 - .45 * k, h.x, h.y - .02, h.z, 48 - 6 * k); s.roll = (float) (.05 + .1 * k); } s.flash = (float) (.25 * hit(24, .3, b)); s.shake(1.2 * ramp(27.2, 28, b));
    }
    private static void dive(Stage s, double b) {
        double t = b * Score.BEAT, q = (b - 28) / 4; SantaMovie.night(s); s.moon = .2f; s.fogD = .0010f; s.far = 900; Matrix4f m = new Matrix4f().rotateY((float) (.5 + .4 * Math.sin(t * 2.2))).rotateX((float) (2.75 + .08 * Math.sin(t * 9))).rotateY((float) Math.PI).translate(0, -2.6f, 0); s.draw("candybomb", m); MoonMovie.engine(s, new Matrix4f(m).translate(0, .1f, 0), 9, 1, t); Elf e = rider(s, m, b, .5 + .4 * q, 1, .9); Vector3f h = e.onHead(0, .62, .2);
        s.shadowAt.set(0, 0, 0); s.shadowR = 6; s.light0(h.x + 1, h.y - .8, h.z + 2.2, 4, 2.8, 2.0, 1.4); for (int i = 0; i < 90; i++) { double u = (Fx.r(i, 1) + t * 2.0) % 1, a = Fx.r(i, 2) * TAU, d = 1.7 + 9 * Fx.r(i, 3), y = -18 + 40 * u; s.beam(Math.cos(a) * d, y, Math.sin(a) * d, Math.cos(a) * d, y + 2.4, Math.sin(a) * d, .022, .85, .93, 1, .55); if (i < 40) s.puff(Stage.SMOKE, Math.cos(a) * (d + 3), y * 1.5, Math.sin(a) * (d + 3), 2.4 + 2 * Fx.r(i, 4), .75, .82, 1, .5 * Math.sin(u * Math.PI), Fx.r(i, 5), .4, i); }
        Vector3f nose = m.transformPosition(new Vector3f(0, 4.6f, 0)); s.puff(Stage.GLOW, nose.x, nose.y, nose.z, 2.6, 1, .5, .2, .6 * q, 0, 0, 0);
        if (b < 30) { double k = (b - 28) / 2; s.view(h.x + .9 - .2 * k, h.y - 1.25, h.z + 2.3 - .5 * k, h.x, h.y, h.z, 54); s.roll = (float) (-.15 + .3 * k); } else { double k = (b - 30) / 2; s.view(-3.2 + k, 5.6 - 1.2 * k, 4.6 - k, 0, -2.5, 0, 64 + 6 * k); s.roll = (float) (.3 - .5 * k); }
        s.shake(1.4 + 1.4 * q); s.flash = (float) Math.max(.4 * hit(28, .3, b) + .3 * hit(30, .25, b), in(31.1, 32, b)); s.flashCol.set(1, .97f, .92f); s.split = .006f;
    }

    static void words(GuiGraphics g, Score.Movie m, double b, double f, String viewer) {
        boolean quick = m == Score.Movie.ELF_NUKE_QUICK; String who = "@" + viewer.toUpperCase();
        if (!quick) { CineClient.text(g, who, .16, .075, 0xFFC93C, CineClient.show(b, .3, 3.9), b); CineClient.text(g, "SENT A PRESENT...", .245, .060, 0xFFFFFF, CineClient.show(b, .7, 3.9), b); CineClient.tag(g, viewer, b, 4.4, 39.6); } else { CineClient.text(g, who, .12, .065, 0xFFC93C, CineClient.show(b, .05, 7.8), b); }
        CineClient.text(g, "OOPS...", .84, .09, 0xFFFFFF, CineClient.show(f, 5.6, 6.9), .5); CineClient.text(g, "YOU'RE ON THE", .80, .075, 0xFFFFFF, CineClient.show(f, 10.05, 12.9), b); CineClient.text(g, "NAUGHTY LIST!", .885, .10, 0xFF4030, CineClient.show(f, 10.9, 12.9), b); CineClient.text(g, "IT'S A NUKE!", .2, .11, 0xFF4030, CineClient.show(f, 14.7, 16), b); CineClient.text(g, "WHOA WHOA WHOA!", .84, .08, 0xFFE27A, CineClient.show(f, 21.9, 23.9), b);
        if (f >= 24.6 && f < 26.6) { CineClient.text(g, "NAUGHTY LIST:", .80, .06, 0xFFFFFF, CineClient.show(f, 24.7, 26.5), .5); CineClient.text(g, net.minecraft.client.Minecraft.getInstance().getUser().getName().toUpperCase(), .875, .085, 0xFF4030, CineClient.show(f, 25.2, 26.5), .5); }
        LittleShots.words(g, f, b, "MERRY CHRISTMAS!", 0xFF4030);
    }
}
