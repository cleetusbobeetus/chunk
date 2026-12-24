package com.legendcinema.client;

import com.legendcinema.Score;
import net.minecraft.client.gui.GuiGraphics;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import static com.legendcinema.client.K.*;

/** THE GOD KIT, 18 beats: a forge wakes up, the armour flies onto the streamer one hot piece per beat, the host volleys the sword over, and the kit is theirs on the white flash. */
final class KitMovie {
    private KitMovie() {}
    private static final double[] ON = {7, 6, 5, 4};      // helmet, chestplate, leggings, boots
    private static final Rig.Track HERO = new Rig.Track().at(0, 1, "hp 22, rs 4, ro 7, re 8, ls 4, lo 7, le 8, rlo 5, llo 5").at(3.6, .8, "hp 4, rs 6, ro 16, re 14, ls 6, lo 16, le 14, rlo 9, llo 9")
            .at(4.1, .15, ">hp 30, lean 8, rs 10, ro 30, re 24, ls 10, lo 30, le 24, rlo 12, llo 12, rlk 16, rls 10, lls 10, llk 16").at(5.1, .15, ">hp 16, lean -4, rs 14, ro 40, re 40, ls 14, lo 40, le 40, rlo 13, llo 13").at(6.1, .15, ">hp -14, lean -14, rs -20, ro 62, re 24, ls -20, lo 62, le 24, rlo 13, llo 13, rlk 10, llk 10").at(7.1, .15, ">hp 26, lean 6, rs 20, ro 26, re 70, ls 20, lo 26, le 70, rlo 11, llo 11").at(8.0, .3, ">hp -4, rs 6, ro 22, re 20, ls 6, lo 22, le 20, rlo 11, llo 11")
            .at(9.5, .5, "hy -30, hp -8, rs 60, ro 20, re 40, ls 10, lo 20, le 20, rlo 11, llo 11").at(10.0, .22, ">hy -10, hp -20, rs 172, ro 12, re 4, ls -10, lo 34, le 20, rlo 13, llo 13, side -5").at(10.9, .3, "=rs 150, ro 50, re 50, ls 40, lo 40, le 40, spin 180, rlo 14, llo 14, twist 30").at(11.6, .6, "=rs 176, ro 20, re 40, ls 60, lo 30, le 50, spin 360, rlo 16, llo 16, lean -12, up .30, rlk 50, rls 20, llk 30").at(12, .2, "=rs 62, ro 6, re 6, ls -20, lo 50, le 20, spin 360, rlo 18, llo 14, lean 34, hp -22, rls 40, rlk 60, lls -20, llk 40")
            .at(13.4, .8, "rs 118, ro 26, re 10, ls 6, lo 26, le 26, spin 360, rlo 13, llo 13, hp -6, twist -10").at(15, .8, "rs 176, ro 14, re 0, ls 8, lo 30, le 30, spin 360, rlo 13, llo 13, hp -14, lean -5");
    private static final Rig.Track PAL = new Rig.Track().at(8, .1, "rs 20, ro 20, re 40, ls 20, lo 20, le 40, mouth 0").at(9.0, .3, "=tip -8, rs -30, ro 60, ls 40, lo 50, rls -56, rlk 80, lls 6, llk 14, brow -1, mouth 1").at(9.3, .2, "=tip -16, rs 50, ro 60, ls -40, lo 60, rls 98, rlk 4, lls -10, llk 8, up .12, brow -1, mouth 1").at(9.9, .4, "rs 30, ro 40, re 60, ls 30, lo 40, le 60, brow 1, mouth 1").at(10.4, .3, ">rs 165, ro 30, re 20, ls 165, lo 30, le 20, mouth 1, brow 1, up .25").at(11, .4, ">rs 150, ro 40, re 60, ls 150, lo 40, le 60, mouth 1, brow 1").at(12.1, .15, ">rs 60, ro 30, re 130, ls 60, lo 30, le 130, lean -14, mouth 2, brow 1").at(13, .4, ">rs 160, ro 30, re 30, ls 160, lo 30, le 30, up .3, mouth 1, brow 1").at(14, .4, ">rs 160, ro 30, re 90, ls 160, lo 30, le 90, mouth 1, brow 1");

    static void shoot(Stage s, double b) {
        double t = b * Score.BEAT, lamps = b < 4 ? Math.min(1, Math.floor(b + .001) * .22 + .12 + .22 * (1 - Math.pow(1 - (b - Math.floor(b)), 3))) : 1, k = beat(b); int seed = 0;
        s.skyMode = Stage.ROOM; s.fog.set(.010f, .006f, .014f); s.fogD = .035f; s.sun(.25, .92, .42); s.sunCol.set(1.15f, .95f, 1.45f).mul((float) lamps); s.sky.set(.17f, .13f, .27f).mul((float) lamps); s.ground.set(.40f, .15f, .05f).mul((float) (.25 + .75 * lamps)); s.shadowAt.set(0, 1, 0); s.shadowR = 4.2f; s.bloom = .95f; s.vignette = .75f;
        s.light0(0, .1, 3.4, 5, 1.5 * lamps * (.8 + .3 * k), .95 * lamps, .62 * lamps); s.light1(-2.6, 3.2, -2.6, 5, 1.5 * lamps, .8 * lamps, 3.4 * lamps);
        s.draw("forge", new Matrix4f()); for (int i = 0; i < 8; i++) { double a = (i + .5) / 8 * TAU, on = b < 4 ? (i / 2 <= Math.floor(b + .001) ? 1 : 0) : 1; if (on > 0) for (int q = 0; q < 5; q++) { double u = (q / 5.0 + t * 1.6 + i * .37) % 1; s.puff(Stage.FLAME, Math.cos(a) * 8.37 + .08 * Fx.rr(q, i), 2.15 + u * .75, Math.sin(a) * 8.37, .34 * (1.1 - u * .6), 1, .85, .6, 1 - u, Fx.r(q, i), u, q); } }
        for (int i = 0; i < 110; i++) { double u = (Fx.r(i, 1) + t * .13 * (1 + Fx.r(i, 2))) % 1, a = Fx.r(i, 3) * TAU, d = 2.8 + 6.5 * Fx.r(i, 4); s.puff(Stage.SPARK, Math.cos(a + u) * d, u * 7, Math.sin(a + u) * d, .035, 1, .5, .16, Math.sin(u * Math.PI) * lamps, 0, 0, i); }

        float[] worn = new float[4], heat = new float[4]; Rig r = new Rig(HERO.get(b)); double y = .32; r.add("up", 0).at(0, y, 0, 0);
        for (int i = 0; i < 4; i++) { double f = b - ON[i]; if (f >= 0) { worn[i] = 1; heat[i] = (float) Math.exp(-f * 1.5); Matrix4f m = i == 0 ? r.head : i == 1 ? r.body : i == 2 ? r.ulegR : r.llegR; Vector3f c = i == 0 ? m.transformPosition(new Vector3f(0, .25f, 0)) : i == 1 ? m.transformPosition(new Vector3f(0, .45f, 0)) : new Vector3f(0, (float) (y + (i == 2 ? .62 : .2)), 0); double a = f * Score.BEAT; Fx.sparks(s, c.x, c.y, c.z + .25, a, 80, 4.4, .8, .05, 1, .62, .25, 20 + i); Fx.pop(s, c.x, c.y, c.z + .2, a, .42, 1, .55, .3); s.shake(1.6 * hit(ON[i], .6, b)); s.flash += (float) (.12 * hit(ON[i], .35, b)); } }
        double god = ease(8, 8.6, b), glint = b < 7.4 ? .0 : .25 + .45 * god + .5 * hit(12, 2, b); r.player(s, worn, heat, glint);
        // the next pieces hang in the air round the dais, glowing, then shoot in
        for (int i = 0; i < 4; i++) { double f = b - ON[i]; if (f < 0 && b > 1.2) { double in = in(-.55, 0, f), a = i * 1.57 + .8 + t * .55, d = 2.35 * (1 - in), up = lerp(1.5 + .16 * Math.sin(t * 2 + i), 0, in); Rig g = new Rig(Rig.pose("rs 5, ro 8, ls 5, lo 8, rlo 4, llo 4")); double face = lerp(t * 70 + i * 90, 0, in), low = i == 0 ? 1.55 : i == 1 ? 1.05 : i == 2 ? .55 : .1; g.at(new Matrix4f().translate((float) (Math.cos(a) * d), (float) (y + lerp(up - low, 0, in)), (float) (Math.sin(a) * d)).rotateY((float) (face * D)), 1); double h = ease(1.2, 2, b), hot = .72 + .2 * k; piece(s, g, i, hot * h, h); double[] o = {Math.cos(a) * d, y + (d > .2 ? up : low), Math.sin(a) * d}; s.puff(Stage.GLOW, o[0], o[1] + .1, o[2], 1.1, 1, .42, .12, .22 * h, 0, 0, 0); if (in > 0) for (int q = 0; q < 14; q++) s.puff(Stage.SPARK, o[0] + Math.cos(a) * q * .13 * in, o[1] + up * q * .05, o[2] + Math.sin(a) * q * .13 * in, .12, 1, .6, .25, (1 - q / 14.0), 0, 0, q); } }

        if (god > 0) {      // the eyes, and the power coming off them
            for (int q = -1; q < 2; q += 2) { Vector3f e = r.head.transformPosition(new Vector3f(q * .118f, .235f, .33f)); double g = god * (.75 + .4 * k); s.puff(Stage.GLOW, e.x, e.y, e.z, .13, .72, .35, 1, g, 0, 0, 0); s.puff(Stage.SPARK, e.x, e.y, e.z, .12, .85, .6, 1, g, 0, 0, 0); }
            for (int i = 0; i < 60; i++) { double u = (Fx.r(i, 11) + t * .8) % 1, a = Fx.r(i, 12) * TAU + u * 3, d = .55 + .25 * Fx.r(i, 13); s.puff(Stage.SPARK, Math.cos(a) * d, y + u * 2.6, Math.sin(a) * d, .06, .66, .3, 1, god * Math.sin(u * Math.PI), 0, 0, i); } s.light1(0, 2.6, 1.2, 3.4, 1.1 * god, .5 * god, 2.4 * god);
        }
        // the host at the anvil: a volley, and the sword is on its way
        if (b > 7.6) { double jump = b > 10 && b < 15 ? .22 * Math.abs(Math.sin(b * Math.PI)) : 0; Rig p = new Rig(PAL.get(b)); p.add("up", jump).add("hy", 4 * wob(t * 2, 3)); boolean near = b < 10.6; double px = near ? -.15 : -3.1, pz = near ? 6.4 : -2.4, yaw = near ? 180 : 52; p.at(px, 0, pz, yaw).beast(s); }
        if (b > 8.4) { Matrix4f m; double sz = 1.35;
            if (b < 9.3) m = new Matrix4f().translate(.15f, (float) (.55 + .5 * Math.sin((b - 8.4) / .9 * Math.PI)), 5.55f).rotateZ((float) (b * 4)).translate(0, -.6f, 0);
            else if (b < 10) { double q = (b - 9.3) / .7; Vector3f h = Rig.pos(new Rig(HERO.get(10)).at(0, y, 0, 0).handR); m = new Matrix4f().translate((float) lerp(.15, h.x, q), (float) (lerp(.7, h.y, q) + 1.5 * Math.sin(q * Math.PI)), (float) lerp(5.5, h.z, q)).rotateX((float) (-q * TAU * 2 - .5)).translate(0, (float) (-.6 * (1 - q)), 0); Vector3f c = m.transformPosition(new Vector3f(0, .5f, 0)); for (int i = 0; i < 16; i++) s.puff(Stage.SPARK, c.x + Fx.rr(i, 1) * .2, c.y + Fx.rr(i, 2) * .2, c.z + i * .16, .13, .8, .45, 1, 1 - i / 16.0, 0, 0, i); }
            else m = new Matrix4f(r.handR).rotateX(1.25f).translate(0, -.12f, 0);
            s.draw("sword", m.scale((float) sz)).tint(.42, .40, .48).glow(.04 + .4 * hit(10, 1, b) + .08 * god).gloss(.2);
            if (b >= 10) { Vector3f a = m.transformPosition(new Vector3f(0, .3f, 0)), c = m.transformPosition(new Vector3f(0, .98f, 0)); s.beam(a.x, a.y, a.z, c.x, c.y, c.z, .16, .62, .3, 1, .55); s.puff(Stage.SPARK, c.x, c.y, c.z, .22 + .5 * hit(10, .7, b) + .4 * hit(15, .4, b), 1, .9, 1, .8, 0, 0, t * 4); for (int q = 1; q < 12; q++) { double bb = b - q * .035; if (bb < 10 || b > 12.1 || b < 10.2) continue; Rig e = new Rig(HERO.get(bb)); e.at(0, y, 0, 0); Vector3f h = new Matrix4f(e.handR).rotateX(1.25f).scale(1.35f).transformPosition(new Vector3f(0, .82f, 0)); s.puff(Stage.GLOW, h.x, h.y, h.z, .30 - q * .015, .6, .3, 1, .75 * (1 - q / 12.0), 0, 0, 0); } } }
        double kick = (b - 9.3) * Score.BEAT; Fx.pop(s, .1, .7, 5.6, kick, .8, 1, .8, .5); Fx.pop(s, -.5, 2.35, .2, (b - 10) * Score.BEAT, .9, .8, .5, 1); Fx.sparks(s, -.45, 2.35, .3, (b - 10) * Score.BEAT, 70, 5, .8, .05, .9, .7, 1, 40);
        if (b >= 12) { double a = (b - 12) * Score.BEAT; Fx.pop(s, 0, .5, .7, a, 2.4, .7, .35, 1); Fx.dust(s, 0, .3, .5, a, 46, 7, 1.7, .8, .30, .24, .36, .55, 50); Fx.sparks(s, 0, .5, .9, a, 150, 8, 1.2, .06, .85, .55, 1, 44); s.shake(3.6 * hit(12, 1.1, b)); s.flash += (float) (.6 * hit(12, .4, b)); s.glitch = (float) (.25 * hit(12, .5, b));
            for (int q = 0; q < 5; q++) { double born = 12 + q * .55; double g = hit(born, .5, b); if (g < .05) continue; double a0 = Fx.r(q, 60) * TAU; Vector3f p = new Vector3f((float) Math.cos(a0) * 8, 9.5f, (float) Math.sin(a0) * 8), e = new Vector3f(0, 2.9f, 0); for (int j = 1; j <= 9; j++) { float u = j / 9f; Vector3f n = new Vector3f((float) Math.cos(a0) * 8, 9.5f, (float) Math.sin(a0) * 8).lerp(e, u).add((float) Fx.rr(j, q) * .7f * (1 - u), (float) Fx.rr(j, q + 9) * .7f * (1 - u), (float) Fx.rr(j, q + 19) * .7f * (1 - u)); s.beam(p.x, p.y, p.z, n.x, n.y, n.z, .10, .72, .45, 1, g); p = n; } } }

        double q = b - Math.floor(b);
        if (b < 4) { double[] c = path(b, new double[]{0, 5.6, 6.4, 5.6, 0, 1.5, 0, 60}, new double[]{2, 4.4, 2.6, 5.0, 0, 1.75, 0, 48}, new double[]{4, .9, 1.45, 4.6, 0, 1.72, 0, 45}); s.view(c[0], c[1], c[2], c[3], c[4], c[5], c[6]); }
        else if (b < 5) { s.view(1.15 - .12 * q, .62, 1.75 - .2 * q, 0, .55, 0, 50); s.roll = .05f; }
        else if (b < 6) { s.view(-1.35 + .2 * q, .95, 1.9 - .2 * q, 0, .98, 0, 48); s.roll = -.05f; }
        else if (b < 7) { s.view(.95 - .3 * q, 1.15, 2.1 - .2 * q, 0, 1.42, 0, 46); s.roll = .04f; }
        else if (b < 8) { s.view(-.5 + .2 * q, 2.0, 2.1 - .2 * q, 0, 2.08, 0, 42); }
        else if (b < 8.9) { s.view(.10, 1.90, 1.75 - .30 * (b - 8), 0, 2.10, 0, 38); }
        else if (b < 10.05) { double u = ease(8.9, 10.05, b); s.view(lerp(-3.7, -3.0, u), lerp(1.2, 1.7, u), lerp(7.3, 3.9, u), lerp(.1, -.1, u), lerp(1.0, 1.75, u), lerp(5.4, .3, u), 56); }
        else if (b < 12) { double u = (b - 10.05) / 1.95; s.view(lerp(-2.3, 1.5, u), lerp(1.0, .9, u), lerp(2.7, 3.2, u), 0, 1.65, 0, 52); s.roll = (float) (.08 - .14 * u); }
        else { double u = (b - 12) / 6, a = -.65 + 1.25 * ease(0, 1, u); s.view(Math.sin(a) * (3.2 + u), .62 + .5 * u, Math.cos(a) * (3.4 + u), 0, 1.72, 0, 54 + 6 * hit(12, .8, b)); s.roll = (float) (.05 * Math.sin(u * 4)); }
        s.fade = (float) (1 - ramp(0, .5, b)); s.flash = (float) Math.max(Math.min(1, s.flash), b < 15 ? in(14.4, 15, b) : hit(15, 2.2, b)); s.flashCol.set(1, .96f, 1);
    }
    static void piece(Stage s, Rig g, int i, double heat, double on) {
        if (on <= .02) return; var A = CineClient.armour(g.metal[i], false); var B = CineClient.armour(g.metal[i], true);
        switch (i) { case 0 -> Rig.q(s, "arm_head", g.head, A, heat, 0); case 1 -> { Rig.q(s, "arm_body", g.body, A, heat, 0); Rig.q(s, "arm_uarm_r", g.uarmR, A, heat, 0); Rig.q(s, "arm_uarm_l", g.uarmL, A, heat, 0); }
            case 2 -> { Rig.q(s, "arm_waist", g.body, B, heat, 0); Rig.q(s, "arm_uleg_r", g.ulegR, B, heat, 0); Rig.q(s, "arm_uleg_l", g.ulegL, B, heat, 0); Rig.q(s, "arm_lleg_r", g.llegR, B, heat, 0); Rig.q(s, "arm_lleg_l", g.llegL, B, heat, 0); } default -> { Rig.q(s, "boot_l_r", g.llegR, A, heat, 0); Rig.q(s, "boot_l_l", g.llegL, A, heat, 0); } }
    }
    static void words(GuiGraphics g, double b, String viewer) {
        CineClient.text(g, "@" + viewer.toUpperCase(), .16, .075, 0xFFC93C, CineClient.show(b, .6, 4.0), b); CineClient.text(g, "SENT THE GOD KIT", .245, .055, 0xFFFFFF, CineClient.show(b, 1, 4.0), b); CineClient.tag(g, viewer, b, 4.1, 11.8); CineClient.text(g, "GOD MODE", .18, .125, 0xC98BFF, CineClient.show(b, 12, 16.6), b);
    }
}
