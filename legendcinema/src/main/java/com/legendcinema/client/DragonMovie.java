package com.legendcinema.client;

import com.legendcinema.Score;
import net.minecraft.client.gui.GuiGraphics;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import static com.legendcinema.client.K.*;

/**
 * CLEAR INVENTORY, the big one, 24 beats: the streamer shows off (0), something passes over (1), and THE DRAGON lands on the field (4). It looks them in the eye,
 * sniffs (5), ROARS in their face (6.5), and breathes in (8.5): helmet (10), chestplate (10.5), leggings (11), boots (11.5), the whole bag, the sword (13). Chomp (14),
 * gulp (15), a long look (16), and a BURP of fire (17): that is when it is all gone. It flies off (19), and one boot comes back down (21).
 */
final class DragonMovie {
    private DragonMovie() {}
    private static final double[] OFF = {10, 10.5, 11, 11.5}; private static final double SWORD = 13, CHOMP = 14, GULP = 15, BURP = 17, BONK = 21; private static final float SIZE = .95f;
    private static final Stage SCRATCH = new Stage();

    private static final Rig.Track HERO = new Rig.Track().at(0, .1, "rs 168, ro 16, re 0, ls 20, lo 46, le 100, rlo 11, llo 11, lean -8, hp -14").at(1.6, .3, "rs 120, ro 20, re 30, ls 10, lo 30, le 40, rlo 9, llo 9, hp -46, lean -8").at(3.9, .3, "rs 40, ro 20, re 40, ls 30, lo 30, le 60, rlo 9, llo 9, hp -34, lean -12").at(4.12, .12, ">rs 70, ro 60, re 30, ls 70, lo 60, le 30, rlo 16, llo 16, rlk 30, llk 30, rls 16, lls 16, hp -14, lean -10, up .10").at(4.7, .3, "rs 30, ro 12, re 70, ls 30, lo 12, le 90, rlo 4, llo 4, hp -12, lean -6")
            .at(6.6, .12, ">rs 104, ro 40, re 60, ls 104, lo 40, le 60, rlo 14, llo 14, rls 30, lls -20, lean -34, hp -8").at(8.7, .3, "rs 30, ro 60, re 10, ls 30, lo 60, le 10, rlo 13, llo 13, rls -26, lls 24, rlk 20, llk 10, lean 24, hp -10").at(9.8, .8, "rs 100, ro 30, re 0, ls 100, lo 30, le 0, rlo 12, llo 12, rls -36, lls 20, rlk 10, llk 40, lean 40, hp -18").at(12.6, .6, "rs 98, ro 4, re 0, ls 98, lo -8, le 0, rlo 12, llo 12, rls -40, lls 26, rlk 6, llk 50, lean 46, hp -24").at(13.3, .3, ">rs 10, ro 50, ls 10, lo 50, rlo 16, llo 16, lean -16, hp -16, up .06").at(14.6, .5, "rs 12, ro 10, re 60, ls 12, lo 10, le 60, rlo 4, llo 4, lean 0, hp -12")
            .at(17.15, .15, ">rs 100, ro 50, re 90, ls 100, lo 50, le 90, rlo 12, llo 12, lean -26, hp -10").at(18.6, .4, "rs 10, ro 26, re 14, ls 10, lo 26, le 14, rlo 7, llo 7, hp 0").at(20.4, .3, "rs 10, ro 26, re 14, ls 10, lo 26, le 14, rlo 7, llo 7, hp -8").at(21.12, .12, ">rs 20, ro 40, re 14, ls 20, lo 40, le 14, rlo 12, llo 12, rlk 40, llk 40, rls 20, lls 20, hp 34, lean 8, squash -.06").at(22.2, .5, "rs 60, ro 6, re 110, ls 4, lo 10, le 8, rlo 6, llo 6, hp 12, hr 8");
    private static Rig hero(double b) {
        double t = b * Score.BEAT; Rig r = new Rig(HERO.get(b)); r.metal = ElfMovie.metal; double tremble = ease(4.2, 4.6, b) * (1 - ease(6.4, 6.6, b)) + ease(15, 15.4, b) * (1 - ease(16.8, 17, b)); r.add("side", 1.6 * tremble * Math.sin(t * 66)); if (b < 1.4) r.add("up", .03 * Math.abs(Math.sin(b * Math.PI * 2)));
        double wind = ease(6.5, 6.7, b) * (1 - ease(8.3, 8.6, b)) + ease(8.6, 9.4, b) * (1 - ease(13, 13.3, b)); r.add("ro", 7 * wind * Math.sin(t * 41)).add("lo", 7 * wind * Math.sin(t * 37 + 1)).add("hr", 5 * wind * Math.sin(t * 33)); double slip = b < 6.5 ? 0 : b < 8.6 ? -.9 * ease(6.5, 8.2, b) : lerp(-.9, .55, ease(8.8, 13, b)) - .55 * ease(13, 13.3, b); return r.at(0, .03, slip, 0);
    }
    /** The dragon with its mouth right here, looking at -z and down its nose. */
    private static Vector3f dragon(Stage s, Vector3f mouth, double yaw, double pitch, double t, double jaw, double flinch) {
        Matrix4f turn = new Matrix4f().rotateY((float) (yaw * D)).rotateX((float) (pitch * D)); SCRATCH.reset(t); Vector3f o = SantaMovie.dragon(SCRATCH, turn, t, jaw, flinch, SIZE); Matrix4f base = new Matrix4f().translate(mouth.x - o.x, mouth.y - o.y, mouth.z - o.z).mul(turn); return SantaMovie.dragon(s, base, t, jaw, flinch, SIZE);
    }
    private static final double[][] HEAD = {{2, 0, 46, 70, 30}, {3.4, 0, 14, 22, 26}, {4, 0, 2.7, 5.2, 14}, {4.5, 0, 2.3, 4.4, 12}, {5.2, 0, 1.62, 2.7, 16}, {6.1, .05, 1.70, 2.35, 16}, {6.45, 0, 2.5, 3.3, 6}, {6.7, 0, 1.75, 2.15, 14}, {8.4, 0, 1.75, 2.2, 14}, {8.8, 0, 1.75, 3.3, 2}, {11.7, 0, 1.75, 3.1, 2}, {12.1, 0, 1.55, 3.2, 14}, {13.6, 0, 1.55, 3.2, 14}, {13.9, 0, 1.9, 3.3, 10}, {14.6, 0, 1.9, 3.4, 10}, {15, 0, 2.7, 3.8, -6}, {15.7, 0, 1.9, 3.3, 12}, {16.8, 0, 1.85, 3.1, 12}, {16.95, 0, 2.2, 3.6, 4}, {17.1, 0, 1.75, 2.9, 14}, {18.2, 0, 1.8, 3.2, 12}, {18.8, 0, 3.4, 4.2, -8}, {19.7, 1, 9, -9, -14}, {21, 6, 26, -52, -10}, {23, 16, 44, -130, -6}};
    private static double jaw(double b) { double j = 0; if (b < 4.3) j = .3 * ease(2, 2.6, b) * (1 - ease(3.9, 4.2, b)); else if (b < 8.5) j = 1.15 * out(6.5, 6.66, b) * (1 - ease(8.2, 8.5, b)); else if (b < CHOMP) j = .85 * ease(8.25, 8.6, b) * (1 - ramp(CHOMP - .12, CHOMP, b)); else if (b < 16.6) j = .30 * hit(14.25, .2, b) + .25 * hit(14.6, .2, b); else j = 1.2 * out(BURP - .04, BURP + .06, b) * (1 - ease(18, 18.3, b)); return j; }

    static void shoot(Stage s, double b) {
        double t = b * Score.BEAT; night(s, b, t); s.draw("hills", new Matrix4f()); Rig r = hero(b); boolean eye = b >= 4.5 && b < 7.5 || b >= 16.95 && b < 17.75; float sooty = b < BURP ? 1 : .06f; r.r = r.g = r.b = sooty; float[] on = new float[4]; for (int i = 0; i < 4; i++) on[i] = b < OFF[i] ? 1 : 0; if (!eye) r.player(s, on, new float[4], .2);
        double[] h = path(b, HEAD); double sniff = b > 4.9 && b < 6.3 ? Math.max(0, Math.sin((b - 4.9) * TAU * 1.4)) : 0; Vector3f want = new Vector3f((float) (h[0] + .04 * Math.sin(t * 3)), (float) (h[1] + .05 * sniff), (float) (h[2] - .10 * sniff)), m = want;
        if (b < 2) { double q = ramp(.5, 2, b); if (q > 0) dragon(s, new Vector3f((float) lerp(-46, 34, q), (float) (24 + 3 * Math.sin(q * 3)), -46), 90, 0, t * 1.3, .3, 0); }
        else if ((b < 7.5 || b >= 8.5) && !(b >= 17.75 && b < 18.3)) m = dragon(s, want, 180, h[3], t * (b > 4.2 && b < 18.4 ? .55 : 1.5), jaw(b), b > 14 && b < 16.6 ? 0 : 0);
        fight(s, b, t, r, m);
        cameras(s, b, t, r, m); s.flashCol.set(1, .93f, .80f); s.fade = (float) (1 - ramp(0, .5, b));
    }
    private static void night(Stage s, double b, double t) {
        s.skyMode = Stage.NIGHT; s.sun(-.35, .55, .60); s.sunCol.set(1.0f, 1.05f, 1.45f); s.sky.set(.20f, .22f, .40f); s.ground.set(.13f, .14f, .20f); s.fog.set(.05f, .055f, .12f); s.fogD = .006f; s.shadowDark = .75f; s.bloom = 1; s.exposure = 1.2f; s.moon = .07f; s.shadowAt.set(0, 1, 1); s.shadowR = 7;
        for (double k : new double[]{.9, 2.7, 4, 6.5, 12.2, 19.4}) { double z = Math.max(hit(k, .5, b), .8 * hit(k + .22, .5, b)); s.sky.add((float) (.7 * z), (float) (.7 * z), (float) (.95 * z)); s.flash += (float) (.10 * z); if (z > .25) { double a = -1.2 + k * .5, x = Math.sin(a) * 120, zz = -Math.cos(a) * 120; Vector3f p = new Vector3f((float) x, 95, (float) zz); for (int j = 1; j <= 12; j++) { Vector3f n = new Vector3f((float) (x + Fx.rr(j, (int) (k * 10)) * 14), 95 - j * 8, (float) (zz + Fx.rr(j, (int) (k * 10) + 5) * 14)); s.beam(p.x, p.y, p.z, n.x, n.y, n.z, .8, .75, .75, 1, z); p = n; } } }
        for (int i = 0; i < 26; i++) { double a = Fx.r(i, 41) * TAU + t * .02, d = 70 + 60 * Fx.r(i, 42); s.puff(Stage.SMOKE, Math.cos(a) * d, 34 + 24 * Fx.r(i, 43), Math.sin(a) * d, 30 + 18 * Fx.r(i, 44), .16, .16, .26, .5, Fx.r(i, 45), .3, i, .5); }
        s.light0(1.9, 2.8, 3.0, 6, 1.7, 1.45, 1.25); s.light1(-2.2, 2.4, -2.0, 5, .9, .8, 2.4);
    }
    private static final Vector3f DOWN = new Vector3f(0, -.28f, 1.7f);
    private static Vector3f gone(Vector3f from, Vector3f m, double q) { Vector3f a = new Vector3f(from).lerp(new Vector3f(m).add(DOWN), (float) (q * q * (1.7 - .7 * q))); a.y += (float) (.8 * Math.sin(q * Math.PI)); return a; }
    private static void fight(Stage s, double b, double t, Rig r, Vector3f m) {
        // the landing
        double land = (b - 4) * Score.BEAT; Fx.dust(s, 0, .05, 6.5, land, 90, 13, 1.6, 1.8, .42, .44, .40, .7, 11); Fx.sparks(s, 0, .3, 6, land, 90, 11, 1.1, .10, .8, .5, 1, 14); s.shake(4.2 * hit(4, 1, b)); s.flash += (float) (.35 * hit(4, .35, b));
        if (b > 4.2 && b < 6.45 || b > 15.6 && b < 16.8) for (int k = -1; k < 2; k += 2) for (int i = 0; i < 9; i++) { double u = (i / 9.0 + t * .9) % 1; s.puff(Stage.SMOKE, m.x + k * (.22 + .5 * u), m.y + .22 - .3 * u, m.z - .05 - .9 * u, .10 + .45 * u, .75, .72, .85, .34 * (1 - u), Fx.r(i, 8), u, i); }
        // the roar: spit, wind, rings
        double roar = ease(6.5, 6.62, b) * (1 - ease(8.2, 8.5, b)) * (b < 7.5 ? 1 : .35); if (roar > 0) { for (int i = 0; i < 90; i++) { double u = (Fx.r(i, 21) + t * 2.6) % 1, a = Fx.r(i, 22) * TAU, d = .15 + u * (.6 + 2.2 * Fx.r(i, 23)), z = m.z + .4 - u * 6; s.beam(m.x + Math.cos(a) * d, m.y + Math.sin(a) * d, z, m.x + Math.cos(a) * d * 1.2, m.y + Math.sin(a) * d * 1.2, z - .7, .014, .9, .9, 1, .55 * roar); if (i < 26) s.puff(Stage.SPARK, m.x + Math.cos(a) * d * .7, m.y - .1 + Math.sin(a) * d * .7, z, .08, .75, 1, .55, .9 * roar, 0, 0, i); }
            for (int i = 0; i < 4 && b < 7.5; i++) { double u = (i / 4.0 + t * 1.8) % 1; s.puff(Stage.RING, m.x, m.y - .1, m.z + .5 - 3 * u, .5 + 3 * u, .8, .7, 1, .5 * roar * (1 - u), 0, u, 0); } s.shake(3.0 * roar); }
        // the breath in: everything they own goes with it
        double suck = ease(8.6, 9.2, b) * (1 - ramp(13.8, 14, b)); if (suck > 0) { Vector3f to = new Vector3f(m).add(DOWN); for (int i = 0; i < 120; i++) { double u = (Fx.r(i, 31) + t * 1.5) % 1, k = u * u, a = Fx.r(i, 32) * TAU, d = 3.4 * (1 - k) * (.3 + .7 * Fx.r(i, 33)) + .1, z = lerp(-4.5, to.z, k), z2 = lerp(-4.5, to.z, Math.min(1, k + .07)); s.beam(m.x + Math.cos(a + u * 2) * d, m.y + .7 * Math.sin(a + u * 2) * d, z, m.x + Math.cos(a + u * 2) * d * .9, m.y + .7 * Math.sin(a + u * 2) * d * .9, z2, .016, .8, .75, 1, .55 * suck * Math.sin(u * Math.PI)); if (i < 30) s.puff(Stage.SMOKE, m.x + Math.cos(a) * d, .2 + .5 * d * (1 - k), z, .3 + .3 * (1 - k), .55, .6, .5, .30 * suck * Math.sin(u * Math.PI), Fx.r(i, 34), u, i); } s.puff(Stage.GLOW, to.x, to.y, to.z, 1.3, .7, .2, 1, .6 * suck, 0, 0, 0); s.shake(.8 * suck); }
        for (int i = 0; i < 4; i++) { double q = ramp(OFF[i], OFF[i] + .85, b); if (q <= 0 || q >= 1) continue; Vector3f c = gone(ElfMovie.middle(i, OFF[i], hero(OFF[i] - .001)), m, q); Rig g = new Rig(Rig.pose("rs 5, ro 8, ls 5, lo 8, rlo 4, llo 4")); g.metal = ElfMovie.metal; g.at(new Matrix4f().translate(c).rotateX((float) (q * 7)).rotateY((float) (q * 4)).scale((float) (1 - .82 * q)).translate(0, (float) -ElfMovie.LOW[i], 0), 1); KitMovie.piece(s, g, i, 0, 1); }
        for (int i = 0; i < 4; i++) { double a = (b - OFF[i]) * Score.BEAT; if (a < 0 || a > 1) continue; Vector3f c = ElfMovie.middle(i, OFF[i], hero(OFF[i] - .001)); Fx.pop(s, c.x, c.y, c.z + .3, a, .3, .7, .5, 1); Fx.sparks(s, c.x, c.y, c.z + .2, a, 50, 5, .7, .055, 1, .85, .5, 20 + i); s.shake(1.5 * hit(OFF[i], .4, b)); }
        for (int i = 0; i < 26 && ElfMovie.things > 0; i++) { double born = 10.1 + i * .115, q = ramp(born, born + .9, b); if (q <= 0 || q >= 1) continue; Vector3f p = r.body.transformPosition(new Vector3f((float) (Fx.rr(i, 51) * .4), .1f, .15f)), c = gone(p, m, q); c.x += (float) (Fx.rr(i, 52) * .7 * Math.sin(q * Math.PI)); c.y += (float) (Fx.rr(i, 53) * .5 * Math.sin(q * Math.PI)); s.draw("elf_thing" + i % ElfMovie.things, new Matrix4f().translate(c).rotateXYZ((float) (q * 9 + i), (float) (q * 7), i).scale((float) (.52 - .34 * q)).translate(0, -.5f, 0)); }
        if (b < 8.6 && !(b >= 4.5 && b < 7.5) || b >= 8.6 && b < SWORD) s.draw("sword", new Matrix4f(r.handR).rotateX(b < 3.5 ? .35f : 1.25f).translate(0, -.12f, 0).scale(1.3f)).tint(.35, .9, .95).glow(.12).gloss(.3);
        if (b >= SWORD && b < SWORD + .8) { double q = b - SWORD; Vector3f c = gone(Rig.pos(hero(SWORD - .001).handR), m, q / .8); s.draw("sword", new Matrix4f().translate(c).rotateX((float) (q * 20)).scale(1.3f).translate(0, -.5f, 0)).tint(.35, .9, .95).glow(.2); }
        // chomp, chew, gulp
        s.shake(2.2 * hit(CHOMP, .4, b)); Fx.pop(s, m.x, m.y, m.z - .1, (b - CHOMP) * Score.BEAT, .7, 1, .9, .6); Fx.sparks(s, m.x, m.y, m.z - .1, (b - CHOMP) * Score.BEAT, 50, 5, .7, .06, 1, .8, .4, 61); if (b >= 14.8 && b < 15.8) { double q = ramp(14.85, 15.75, b); Matrix4f lump = new Matrix4f().translate(m.x, (float) (m.y + .05 + 1.0 * q), (float) (m.z + 2.7 + 3.4 * q)).scale((float) (.72 * Math.sin(Math.min(1, q * 3 + .3) * Math.PI / 2))); s.draw("globe", lump).tint(.055, .05, .07).gloss(.1); }
        // the burp
        double a = (b - BURP) * Score.BEAT; if (a >= 0 && a < 1.3) { double f = 1 - ramp(.25, .75, a); if (b > 17.75) f *= .3; for (int i = 0; i < 230; i++) { double u = (Fx.r(i, 71) + a * 1.9) % 1; if (u > a * 6) continue; double w = Fx.r(i, 72) * TAU, d = u * (.3 + 1.3 * Fx.r(i, 73)); s.puff(Stage.FLAME, m.x + Math.cos(w) * d, m.y - .15 + Math.sin(w) * d * .8 + u * u * .6, m.z + .5 - u * 5.2, .35 + 1.0 * u, .85, .55 + .3 * Fx.r(i, 74), .75, f * (1 - u) * .10, Fx.r(i, 75), u, i); } s.light0(0, 1.8, 1.8, 9, 7 * f, 3.2 * f, 1.6 * f); s.shake(3.4 * f); s.flash += (float) (.85 * hit(BURP, .45, b)); }
        if (b > BURP + .6) for (int i = 0; i < 34; i++) { double u = (Fx.r(i, 81) + t * .5) % 1, k = 1 - .5 * ramp(20, 24, b); s.puff(Stage.SMOKE, Fx.rr(i, 82) * .30 + .3 * u * Math.sin(t + i), .9 + 1.0 * Fx.r(i, 83) + u * 1.5, Fx.rr(i, 84) * .22, .10 + .38 * u, .20, .19, .20, .5 * k * (1 - u) * Math.min(1, u * 6), Fx.r(i, 85), u, i); }
        if (b > 18.4 && b < 20) { Fx.dust(s, 0, .05, 3, (b - 18.9) * Score.BEAT, 40, 8, 1.1, .8, .42, .44, .40, .22, 91); s.shake(1.3 * hit(18.9, 1, b)); }
        // one boot is not to its taste
        if (b > 20.1) { double y, x = 0, z = .02, turn; if (b < BONK) { double q = ramp(20.1, BONK, b); y = lerp(9, 2.03, q * q); turn = q * 12; } else { double q = (b - BONK) * Score.BEAT; x = .75 * Math.min(1, q / .62); z = .35 * Math.min(1, q / .62); y = Math.max(.10, 2.03 + 1.7 * q - 6.8 * q * q); turn = 12 + 9 * Math.min(.62, q); if (y <= .11) turn = 12.57; } Rig g = new Rig(Rig.pose("rs 0")); g.metal = ElfMovie.metal; g.at(new Matrix4f().translate((float) x, (float) y, (float) z).rotateX((float) turn).translate(.13f, -.12f, 0), 1); var A = CineClient.armour(g.metal[3], false); Rig.q(s, "boot_l_r", g.llegR, A, 0, 0); Vector3f c = r.head.transformPosition(new Vector3f(0, .55f, 0)); double k = (b - BONK) * Score.BEAT; Fx.pop(s, c.x, c.y, c.z, k, .3, 1, .95, .6); s.shake(1.4 * hit(BONK, .3, b)); if (k > 0 && k < 1.2) for (int i = 0; i < 5; i++) { double w = i / 5.0 * TAU + t * 5; s.puff(Stage.SPARK, c.x + Math.cos(w) * .42, c.y + .12, c.z + Math.sin(w) * .42, .20, 1, .9, .35, 1 - ramp(.9, 1.2, k), 0, 0, t * 4); } }
    }
    private static void cameras(Stage s, double b, double t, Rig r, Vector3f m) {
        if (b < 2) { double q = b / 2; s.view(.9 - .3 * q, .75, 4.0 - .5 * q, 0, lerp(1.45, 2.1, ease(.3, .9, q)), 0, 52 + 6 * q); }
        else if (b < 4.5) { double q = (b - 2) / 2.5; Vector3f o = new Vector3f(m).lerp(new Vector3f(0, 2.2f, 4), (float) ease(3.2, 4, b)); s.view(-.85 + .15 * q, 1.35 + .2 * q, -3.1 + .3 * q, lerp(0, o.x, .8), lerp(1.8, Math.min(o.y, 24), .75), lerp(2, o.z, .8), 62); s.roll = (float) (.05 - .08 * q); }
        else if (b < 7.5) { double q = (b - 4.5) / 3; s.view(0, 1.64, .05, .02 * Math.sin(t * 3), lerp(1.95, 1.75, ease(4.5, 5.2, b)), 2.4, 62 + 14 * ease(6.45, 6.6, b)); s.roll = (float) (.04 * Math.sin(t * 2.4)); }
        else if (b < 8.5) { double q = b - 7.5; s.view(.45 - .2 * q, 1.25, 2.35 + .15 * q, 0, 1.38, -.8, 50); s.roll = -.07f; s.light0(.3, 1.5, 2.2, 4, 1.7, 1.2, 2.2); }
        else if (b < 11.85) { double q = (b - 8.5) / 3.35; Vector3f c = SantaMovie.SKULL.transformPosition(new Vector3f((float) (.05 * Math.sin(t * 2)), -.62f, 1.62f)); s.view(c.x, c.y, c.z, 0, lerp(1.25, 1.15, q), -.5, 60 - 6 * q); s.roll = (float) (.05 * Math.sin(t * 1.7)); s.light0(0, 1.7, 2.4, 4.6, 2.0, 1.2, 2.4); }      // from inside its mouth
        else if (b < 13.4) { double q = (b - 11.85) / 1.55; s.view(-1.9 + .2 * q, 1.45 + .2 * q, -2.5 + .3 * q, .15, 1.45, 1.9, 54); s.roll = -.05f; }
        else if (b < 16.95) { double q = (b - 13.4) / 3.55; s.view(lerp(-.95, -.7, q), lerp(1.55, 1.75, q), lerp(-1.7, -1.3, q), .12, lerp(1.75, 1.8, q) + .5 * hit(15, 1.1, b) * ramp(14.8, 15, b), 3.0, 56 - 8 * q); }
        else if (b < 17.75) { s.view(0, 1.64, .05, 0, 1.72, 2.6, 66); s.roll = .04f; }
        else if (b < 18.3) { double q = b - 17.75; s.view(.4, 1.1, 3.0 - .2 * q, 0, 1.25, 0, 54); s.roll = -.05f; }
        else { double q = (b - 18.3) / 5.7; s.view(.35 - .35 * q, 1.05 + .1 * q, 3.9 - .5 * q, 0, 1.42 + .25 * ease(18.5, 19.4, b) - .30 * ease(20.6, 21, b), 0, 52); }
        for (double k : new double[]{2, 8.5, 13.4}) s.flash += (float) (.08 * hit(k, .15, b));
    }
    static void words(GuiGraphics g, double b, String viewer) {
        CineClient.text(g, "@" + viewer.toUpperCase(), .16, .075, 0xFFC93C, CineClient.show(b, .3, 3.0), b); CineClient.text(g, "WOKE THE DRAGON", .245, .06, 0xFFFFFF, CineClient.show(b, 1.0, 3.0), b); CineClient.tag(g, viewer, b, 3.4, 18.6);
        CineClient.text(g, "SNIFF...", .84, .07, 0xFFFFFF, CineClient.show(b, 5, 6.3), .5); CineClient.text(g, "BURP!", .82, .17, 0xFFB03C, CineClient.show(b, 17, 18.3), b);
        CineClient.text(g, "INVENTORY", .16, .06, 0xFFFFFF, CineClient.show(b, 19, 23.2), b); CineClient.text(g, "DIGESTED!", .245, .12, 0xFF5A4A, CineClient.show(b, 19.2, 23.2), b);
    }
}
