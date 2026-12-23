package com.legendcinema.client;

import com.legendcinema.Score;
import net.minecraft.client.gui.GuiGraphics;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import static com.legendcinema.client.K.*;

/** THE NUKE, beats 0-28: Speedy's bunker, the button, the stadium that opens, the rocket, and an overhead kick in space. After that {@link WorldShots}. */
final class NukeMovie {
    private NukeMovie() {}
    private static final Rig.Track DESK = new Rig.Track().at(0, 1, "lean 24, hp -6, rs 52, ro 14, re 12, ls 52, lo 14, le 12, brow -.6, mouth 3")
            .at(1.0, .3, "lean 14, hp -14, hy 16, rs 40, ro 24, re 30, ls 40, lo 24, le 30, brow .4").at(2.0, .3, ">lean 6, hp -4, rs 86, ro 4, re 4, twist 12, ls 20, lo 40, le 110, brow -.4").at(3.0, .3, ">lean 8, rs 78, ro 2, re 50, twist -8, ls 24, lo 44, le 100, hr 10")
            .at(4.0, .3, ">rs 160, ro 20, re 30, ls 30, lo 60, le 100, side 12, rlo 12, llo 12, rlk 18, rls 12, lls 12, llk 18, mouth 1").at(4.5, .3, ">rs 30, ro 60, re 100, ls 160, lo 20, le 30, side -12, rlo 12, llo 12, mouth 1").at(5.0, .3, ">rs 160, ro 20, re 30, ls 30, lo 60, le 100, side 12, rlo 12, llo 12, rlk 18, rls 12, lls 12, llk 18").at(5.5, .3, ">rs 30, ro 60, re 100, ls 160, lo 20, le 30, side -12, rlo 12, llo 12")
            .at(6.2, .4, "lean 34, rls 60, rlk 100, lls 60, llk 100, rs -50, ro 20, ls -50, lo 20, hp -20, brow -1, mouth 3").at(6.9, .5, "=up .62, lean -14, rs 184, ro 26, re 6, ls 60, lo 62, le 20, rls 20, rlk 80, lls -12, llk 60, brow -1, mouth 1").at(7.55, .4, "up .60, lean -20, rs 196, ro 26, re 14, ls 50, lo 66, le 20, rls 30, rlk 96, lls -8, llk 70, brow -1, mouth 1")
            .at(8.0, .25, "=lean 46, hp -34, rs 62, ro 0, re 4, ls -30, lo 40, le 20, rls 22, rlk 34, lls -14, llk 20, brow -1, mouth 1").at(9.0, .6, "lean 40, hp -40, rs 62, ro 0, re 4, ls -30, lo 40, le 20, rls 22, rlk 34, lls -14, llk 20, brow .8");

    static void shoot(Stage s, double b) {
        if (b < 9) room(s, b); else if (b < 14) stadium(s, b); else if (b < 17) climb(s, b); else if (b < 24) space(s, b); else reentry(s, b);
    }

    private static void room(Stage s, double b) {
        double t = b * Score.BEAT, alarm = ease(8, 8.1, b), pulse = beat(b), on = (b < .5 ? hit(0, .4, b) * .5 + .2 : 1); boolean red = b >= 8;
        s.skyMode = Stage.ROOM; s.fog.set(.004f, .006f, .010f); s.fogD = .02f; s.sun(.35, .9, .55); s.sunCol.set(1.5f, 1.45f, 1.4f).mul((float) on); s.sky.set(.24f, .30f, .40f).mul((float) on); s.ground.set(.10f, .09f, .10f); s.shadowAt.set(0, .8f, -1); s.shadowR = 4.6f; s.exposure = 1.05f;
        s.light0(0, 2.5, -3.6, 5, .15, 1.5, 1.1); s.light1(-1.5, 2.2, 1.6, 5.5, 1.9, 1.35, .75);
        if (red) { float k = (float) (.35 + .9 * pulse); s.sunCol.set(1.4f * k, .16f * k, .12f * k); s.sky.set(.42f * k, .05f, .05f); s.light1(0, 3.2, .5, 7, 6 * k, .5, .3); s.light0(0, 1.4, -.8, 2.5, 9 * hit(8, 1.4, b) * .4 + 1.5, .6, .3); }
        s.draw("warroom", new Matrix4f()); s.draw("console", 0, 0, -1, 0, 1);
        double press = red ? 1 - .25 * ease(8.4, 9, b) : 0, blink = .25 + .75 * Math.pow(pulse, .6); s.draw("button", new Matrix4f().translate(0, (float) (1.045 - .10 * press), -.9f).scale(1, (float) (1 - .3 * press), 1)).glow(red ? 1.2 : blink * .5);
        for (int k = -1; k < 2; k += 2) { s.draw("beacon", new Matrix4f().translate(k * 2.3f, .96f, -1.35f)).glow(red ? pulse : 0); s.draw("beacon", new Matrix4f().translate(k * 5.2f, 3.9f, -2).rotateZ(k * 1.57f)).glow(red ? 1 : 0); if (red) { double a = t * 9 + k; Vector3f o = new Vector3f(k * 2.3f, 1.15f, -1.35f); for (int q = 0; q < 2; q++) { double w = a + q * Math.PI; s.beam(o.x, o.y, o.z, o.x + Math.cos(w) * 5, o.y + .7, o.z + Math.sin(w) * 5, .42, 1, .12, .08, .13); } } }
        Rig r = new Rig(DESK.get(b)); r.add("up", b < 6 ? .03 * Math.abs(Math.sin(b * Math.PI)) : 0).add("hp", b < 6 ? 7 * pulse : 0).add("hy", b < 6 ? 5 * wob(t * 2, 1) : 0); double z = -1.92 + .22 * ease(6.6, 8, b);
        r.at(.37, 0, z, 0).speedy(s);
        if (b >= 8) { double a = (b - 8) * Score.BEAT; Fx.sparks(s, 0, 1.12, -.9, a, 90, 5, .8, .07, 1, .55, .2, 3); Fx.pop(s, 0, 1.1, -.9, a, .45, 1, .3, .15); s.shake(3.4 * hit(8, 1.2, b)); s.glitch = (float) (.55 * hit(8, 1.0, b)); s.flashCol.set(1, .35f, .25f); s.flash = (float) (.75 * hit(8, .4, b)); }
        // dust in the lamp light
        for (int i = 0; i < 60; i++) { double x = Fx.rr(i, 1) * 4, y = (Fx.r(i, 2) * 4 + t * .05 * (i % 3)) % 4, zz = Fx.rr(i, 3) * 3; s.puff(Stage.GLOW, x + .2 * wob(t, i), y, zz, .018, red ? 1 : .7, red ? .4 : .85, red ? .3 : 1, .5, 0, 0, 0); }
        if (b < 4) { double[] c = path(b, new double[]{0, 1.9, 3.1, 3.7, 0, 1.9, -1.6, 58}, new double[]{2, .75, 2.1, 1.7, .05, 1.78, -1.7, 47}, new double[]{4, -.35, 1.75, .85, .22, 1.84, -1.8, 46}); s.view(c[0], c[1], c[2], c[3], c[4], c[5], c[6]); }
        else if (b < 6.2) { double q = b - 4; s.view(-.9 + q * .75, 1.25 + .05 * q, .9, .3, 1.5, -1.8, 52 - 2.5 * pulse); s.roll = (float) (.05 * Math.sin(b * Math.PI)); }
        else if (b < 7.7) { double q = ease(6.2, 7.7, b); s.view(.95, .75 + .1 * q, .85 - .15 * q, .33, 1.55 + .45 * q, -1.75, 60); s.roll = .06f; }
        else { double q = ramp(7.7, 9, b); s.view(-.95 + .1 * q, 1.42, .28 - .08 * q, .02, 1.22 + .05 * q, -1.15, 48 - 6 * hit(8, .8, b)); s.roll = -.05f; }
        s.scan = .10f; s.fade = (float) (1 - ramp(0, .5, b)); s.vignette = .7f;
    }

    private static double rocketY(double b) { return b < 11.9 ? lerp(-23, .5, ease(9.4, 11.3, b)) : .5 + 2.1 * Math.pow(b - 11.9, 2.6); }
    static void rocket(Stage s, Matrix4f m, boolean first, double open, boolean ball) {
        if (first) s.draw("rocket1", m); Matrix4f u = new Matrix4f(m).translate(0, 10, 0); s.draw("rocket2", u);
        for (int k = -1; k < 2; k += 2) if (open < 1) s.draw(k < 0 ? "fairing_l" : "fairing_r", new Matrix4f(u).translate(0, 3.2f, (float) (-k * open * 3.0)).rotateX((float) (-k * open * 1.2)));
        if (ball) s.draw("warball", new Matrix4f(u).translate(0, 4.42f, 0).rotateY((float) (s.time * .8)).scale(.82f));
    }
    /** the fire under an engine; at the nozzle's mouth, pointing down */
    static void engine(Stage s, Matrix4f m, double y, double w, double len, double power, double t) {
        for (int i = 0; i < 26; i++) { double q = (i / 26.0 + t * 3.1) % 1; Vector3f p = m.transformPosition(new Vector3f((float) (Fx.rr(i, 1) * w * .45 * (1 + q)), (float) (y - q * len), (float) (Fx.rr(i, 2) * w * .45 * (1 + q)))); s.puff(Stage.FLAME, p.x, p.y, p.z, w * (1.3 + q * 1.1) * power, 1, .85, .6, power * (1 - q), Fx.r(i, 3), q * .8, i + t * 5); }
        Vector3f p = m.transformPosition(new Vector3f(0, (float) y, 0)); s.puff(Stage.GLOW, p.x, p.y, p.z, w * 5.5 * power, 1, .55, .2, .55 * power, 0, 0, 0); s.puff(Stage.GLOW, p.x, p.y, p.z, w * 2.6 * power, 1, .95, .85, power, 0, 0, 0);
    }
    private static void stadium(Stage s, double b) {
        double t = b * Score.BEAT, open = ease(9, 10.6, b), y = rocketY(b), fire = ramp(11, 11.35, b), up = Math.max(0, y - .5);
        s.skyMode = Stage.DAY; s.sun(-.55, .42, .60); s.sunCol.set(3.1f, 2.45f, 1.7f); s.sky.set(.42f, .56f, .82f); s.ground.set(.17f, .16f, .14f); s.fog.set(.50f, .62f, .80f); s.fogD = .0022f; s.shadowAt.set(0, 0, 0); s.shadowR = 46; s.far = 900;
        s.draw("stadium", new Matrix4f()); s.draw("crowd", new Matrix4f()).hop(.55); s.draw("shaft", new Matrix4f()); s.draw("pitch_l", new Matrix4f().translate((float) (-open * 9.6), 0, 0)); s.draw("pitch_r", new Matrix4f().translate((float) (open * 9.6), 0, 0));
        Matrix4f m = new Matrix4f().translate((float) (.03 * fire * Math.sin(t * 90)), (float) y, 0).rotateY((float) (.35 + .1 * up / 10)); if (b > 9.3) rocket(s, m, true, 0, false);
        if (fire > 0) { engine(s, m, -.9, .75, 5 + 7 * fire, fire, t); s.light0(0, Math.max(1.5, y - 2), 0, 26, 24 * fire, 13 * fire, 5 * fire);
            double a = (b - 11) * Score.BEAT; for (int i = 0; i < 230; i++) { double born = Fx.r(i, 1) * 1.3, g = a - born; if (g < 0) continue; double w = Fx.r(i, 2) * TAU, d = 3 + 15 * (1 - Math.exp(-g * 1.7)) * (.5 + .5 * Fx.r(i, 3)), z = 1.5 + g * 3.2; s.puff(Stage.SMOKE, Math.cos(w) * d, -.6 + z * .55 + g * 1.3 * Fx.r(i, 4), Math.sin(w) * d, z * 1.15, .94, .90, .85, Math.min(1, g * 5) * .8 * Math.exp(-g * .5), Fx.r(i, 5), Math.min(1, g / 2), w); }
            s.shake(1.3 * fire + 1.4 * hit(11, .8, b)); }
        if (open > 0 && open < 1) for (int k = -1; k < 2; k += 2) for (int i = 0; i < 26; i++) s.puff(Stage.SMOKE, k * open * 9.6 + Fx.rr(i, 1), .3 + Fx.r(i, 3), (i - 13) * .75, 1.2 + Fx.r(i, 2), .72, .66, .58, .38 * Math.sin(open * Math.PI), Fx.r(i, 4), (t + i * .1) % 1, i);
        Fx.confetti(s, 0, 6, 0, (b - 11.9) * Score.BEAT + .001, 260, 26, 4, 5);
        if (b < 11) { double[] c = path(b, new double[]{9, 2, 58, 47, 0, 0, 0, 52}, new double[]{10, 16, 33, 33, 0, -1, 0, 52}, new double[]{11, 22, 11, 21, 0, 6, 0, 56}); s.view(c[0], c[1], c[2], c[3], c[4], c[5], c[6]); }
        else if (b < 12.4) { double q = b - 11; s.view(5.6 - q * .5, 2.2 + q * .5, 7.4 - q * .5, 0, y + 1.6 + q * 1.0, 0, 62); s.roll = -.04f; }
        else { double q = b - 12.4; s.view(13 + q, 2.4 + q * .6, 19 + q, 0, Math.min(y * .82 + 5, 40), 0, 64); }
        s.flash = (float) (.8 * hit(9, .35, b) * (b < 9.6 ? 1 : 0) + .55 * hit(11, .5, b)); s.flashCol.set(1, .9f, .75f); s.saturation = 1.18f;
    }
    private static void climb(Stage s, double b) {
        double t = b * Score.BEAT, q = (b - 14) / 3; s.skyMode = Stage.CLIMB; s.skyMix = (float) ease(.15, 1, q); s.sun(-.55, .42, .60); s.sunCol.set(3.2f, 2.6f, 1.9f); s.sky.set(.40f, .52f, .75f).mul((float) (1 - .7 * s.skyMix)); s.ground.set(.22f, .24f, .28f).mul((float) (1 - .5 * s.skyMix)); s.fogD = 0; s.shadowAt.set(0, 8, 0); s.shadowR = 11; s.far = 1500;
        Matrix4f m = new Matrix4f().translate((float) (.03 * Math.sin(t * 80)), 0, (float) (.03 * Math.cos(t * 97))).rotateZ(-.04f).rotateY((float) (.4 + q * .8)); rocket(s, m, true, 0, false); engine(s, m, -.9, .8, 13, 1, t); s.light0(0, -3, 0, 13, 17, 9, 3.6);
        for (int i = 0; i < 46; i++) { double u = (i / 46.0 + t * .9) % 1; s.puff(Stage.SMOKE, Fx.rr(i, 1) * (1 + u * 4), -9 - u * 46, Fx.rr(i, 2) * (1 + u * 4), 2.6 + u * 7, .95, .92, .9, .8 * (1 - u) * Math.min(1, u * 7), Fx.r(i, 3), u, i); }
        for (int i = 0; i < 54; i++) { double u = (Fx.r(i, 1) + t * 1.15 * (1 + .4 * Fx.r(i, 6))) % 1, a = Fx.r(i, 2) * TAU, d = 9 + 26 * Fx.r(i, 3); s.puff(Stage.SMOKE, Math.cos(a) * d, 70 - u * 140, Math.sin(a) * d, 5 + 6 * Fx.r(i, 4), 1, 1, 1, .62 * (1 - s.skyMix) * Math.sin(u * Math.PI), Fx.r(i, 5), .3, i, 2.1); s.beam(Math.cos(a) * d * .6, 60 - u * 120, Math.sin(a) * d * .6, Math.cos(a) * d * .6, 66 - u * 120, Math.sin(a) * d * .6, .03, .8, .9, 1, .5); }
        double v = b - 15.9; if (v > 0) { double g = v * Score.BEAT, o = 1 - Math.exp(-g * 3.2); for (int i = 0; i < 64; i++) { double a = i / 64.0 * TAU, d = 1.3 + 7.5 * o; s.puff(Stage.SMOKE, Math.cos(a) * d, 11 - g * 13, Math.sin(a) * d, 1.0 + g * 1.7, 1, 1, 1, .85 * Math.exp(-g * 2.6), Fx.r(i, 1), g, a); } s.puff(Stage.GLOW, 0, 12, 0, 5, .9, .95, 1, hit(15.9, .6, b), 0, 0, 0); s.shake(2.6 * hit(15.9, .9, b)); }
        double[] c = path(b, new double[]{14, 9, -7, 13, 0, 4, 0, 62}, new double[]{15.4, 10, 13, 12, 0, 8, 0, 54}, new double[]{17, -5, 26, 15, 0, 6, 0, 52}); s.view(c[0], c[1], c[2], c[3], c[4], c[5], c[6]); s.roll = (float) (-.12 + .22 * q); s.shake(.7);
        s.flash = (float) (.8 * hit(14, .3, b)); s.fade = (float) (.0);
    }

    private static final Rig.Track FLIP = new Rig.Track().at(20.6, .1, "rs 20, ro 40, re 30, ls 20, lo 40, le 30, rls 20, rlk 40, lls -10, llk 40, tip 10, mouth 3").at(21.4, .7, "rs -30, ro 70, re 20, ls -30, lo 70, le 20, rls 30, rlk 90, lls 50, llk 70, tip -40, brow -1, mouth 1").at(21.8, .5, "=rs -30, ro 80, ls -30, lo 80, rls -30, rlk 70, lls 95, llk 20, tip -105, brow -1, mouth 1").at(22, .2, "=rs -40, ro 80, ls -40, lo 80, rls 118, rlk 0, lls 20, llk 60, tip -140, brow -1, mouth 1").at(22.6, .6, "=rs -20, ro 90, ls -20, lo 90, rls 70, rlk 20, lls 10, llk 40, tip -330, brow .4, mouth 1").at(23.2, .5, "rs 160, ro 58, re 40, ls 20, lo 70, le 90, rls 10, rlk 20, lls -6, llk 30, tip -360, brow .5");
    static void planet(Stage s, double x, double y, double z, double r, double turn) { s.draw("globe", new Matrix4f().translate((float) x, (float) y, (float) z).rotateX(.5f).rotateY((float) turn).scale((float) r)).earth(); }
    private static void space(Stage s, double b) {
        double t = b * Score.BEAT; s.skyMode = Stage.SPACE; s.sun(-.62, .38, .50); s.sunCol.set(2.1f, 1.95f, 1.8f); s.sky.set(.05f, .08f, .14f); s.ground.set(.10f, .20f, .38f); s.fogD = 0; s.shadowR = 12; s.far = 4000; s.near = .1f; s.vignette = .55f; s.bloom = 1;
        planet(s, 40, -520, -240, 470, 1.9 + t * .012);
        if (b < 20) {       // the first stage falls away, the cannon in orbit wakes up
            double q = b - 18; Matrix4f m = new Matrix4f().rotateZ(-.5f).rotateX(.12f); rocket(s, m, false, 0, false); Matrix4f f = new Matrix4f(m); if (q > 0) f.translate(0, (float) (-q * 6.5 - q * q * 3), 0).rotateZ((float) (q * .5)).rotateX((float) (q * .35)); s.draw("rocket1", f); s.shadowAt.set(0, 5, 0);
            if (q < 0) engine(s, m, -.9, .7, 12, 1, t); else { engine(s, m, 8.9, .6, 7, ramp(.12, .5, q), t); Vector3f c = m.transformPosition(new Vector3f(0, 10, 0)); double a = q * Score.BEAT; Fx.sparks(s, c.x, c.y, c.z, a, 120, 14, 1.4, .16, 1, .8, .5, 5); Fx.pop(s, c.x, c.y, c.z, a, 4, .8, .9, 1); s.shake(2 * hit(18, .7, b)); }
            if (b > 18.75) { double a = ease(18.7, 19.6, b); Matrix4f k = new Matrix4f().translate(-5.2f + (float) (1.4 * (1 - a)), 9.4f, 9.5f).rotateY((float) (2.4 - .8 * a)).rotateX((float) (1.35 * a)).scale(.72f); s.draw("satellite", k); Vector3f n = k.transformPosition(new Vector3f(0, 0, -3.7f)); double g = ease(19, 20, b); s.puff(Stage.GLOW, n.x, n.y, n.z, .5 + 1.4 * g, 1, .16, .08, g, 0, 0, 0); s.puff(Stage.SPARK, n.x, n.y, n.z, .3 + .8 * g + .1 * beat(b * 2), 1, .5, .4, g, 0, 0, t * 3); for (int i = 0; i < 26; i++) { double u = (Fx.r(i, 1) + t * 1.6) % 1, w = Fx.r(i, 2) * TAU, e = Fx.rr(i, 3), d = 2.6 * (1 - u); s.puff(Stage.SPARK, n.x + Math.cos(w) * d, n.y + e * d, n.z + Math.sin(w) * d, .10, 1, .3, .2, g * u, 0, 0, i); } }
            double[] c = b < 18.7 ? path(b, new double[]{17, 14, 4, 20, 2, 6, 0, 44}, new double[]{18.7, 9, 8, 22, 2, 6, 0, 46}) : path(b, new double[]{18.7, -2, 13.6, 20, -2.2, 8.6, 5, 48}, new double[]{20, .6, 12.6, 19.5, -2.0, 8.6, 6, 42}); s.view(c[0], c[1], c[2], c[3], c[4], c[5], c[6]); s.roll = (float) (.05 * (b - 17));
        } else {            // the nose opens; Speedy, in a glass helmet, takes the shot
            double open = ease(20, 21.2, b), shot = b - 22; Matrix4f m = new Matrix4f().translate(0, -14.4f, 0); if (b < 23) { rocket(s, m, false, open, false); } s.shadowAt.set(0, 0, 0); s.shadowR = 7;
            Vector3f o = new Vector3f(0, 0, 0), dir = new Vector3f(.80f, -.45f, -.40f).normalize(); if (shot > 0) o.add(new Vector3f(dir).mul((float) (26 * shot * (1 + shot))));
            double hot = Math.max(0, Math.min(1, shot * 2)); s.draw("warball", new Matrix4f().translate(o.x, o.y, o.z).rotateY((float) (t * .7)).rotateX((float) (shot > 0 ? shot * 9 : 0)).scale(.82f)).glow(.12 + hot * .6);
            s.light1(o.x, o.y + .4, o.z + 1.4, 3.2, 1.2 + 3 * hot, .8 + 1.3 * hot, .35); if (shot > 0) { Fx.trail(s, o, dir, 8 + 10 * hot, 1.1, 60, t, .2); double a = shot * Score.BEAT; Fx.sparks(s, 0, .3, 0, a, 170, 16, 1.4, .15, 1, .8, .35, 8); Fx.pop(s, 0, .2, 0, a, 1.9, 1, .8, .4); s.shake(3.4 * hit(22, .9, b)); }
            double in = ease(20.6, 21.9, b); double fx = lerp(4.4, .28, in), fy = lerp(2.6, .55, in) + Math.max(0, shot) * .25, fz = lerp(3.6, .95, in); if (b >= 23) { fx = .2; fy = .2; fz = 1.2; }
            Rig r = new Rig(FLIP.get(b)); r.at(new Matrix4f().translate((float) fx, (float) fy, (float) fz).rotateY((float) (Math.PI + (b < 22.6 ? 0 : ease(22.6, 23.3, b) * 2.75))), 1.0); r.speedy(s).helmet(s);
            if (b < 23) { double[] c = path(b, new double[]{20, -3.4, 2.4, 6.2, 0, -.2, 0, 50}, new double[]{21.2, -3.3, 1.9, 4.9, .4, .5, .2, 52}, new double[]{22, -3.0, 1.1, 4.1, .2, .55, .3, 52}, new double[]{23, -2.5, 2.3, 4.9, 3.6, -1.2, -.9, 60}); s.view(c[0], c[1], c[2], c[3], c[4], c[5], c[6]); s.roll = (float) (.12 - .2 * ramp(20, 23, b)); }
            else { double q = b - 23; s.sunCol.mul(.62f); s.view(-.55 + .3 * q, 1.9, 4.0 - .5 * q, .15, 1.55, 1.2, 40); s.roll = .04f; }
            s.flash = (float) (.6 * hit(22, .28, b)); s.flashCol.set(1, .95f, .8f);
        }
        s.flash += (float) (.5 * hit(17, .3, b) * (b < 18 ? 1 : 0));
    }
    private static void reentry(Stage s, double b) {
        double q = (b - 24) / 4, t = b * Score.BEAT, heat = ease(.12, .5, q); s.skyMode = Stage.CLIMB; s.skyMix = (float) (1 - ease(.35, .8, q)); s.sun(-.62, .55, .50); s.sunCol.set(3.4f, 3.0f, 2.5f); s.sky.set(.16f, .22f, .34f); s.ground.set(.4f, .2f, .1f).mul((float) heat).add(.08f, .12f, .2f); s.fogD = 0; s.far = 4000; s.near = .1f; s.shadowR = 3; s.moon = 0; s.shadowAt.set(0, 0, 0); s.bloom = 1.1f;
        Vector3f dir = new Vector3f(.36f, -.86f, -.36f).normalize(); planet(s, dir.x * lerp(900, 560, q), dir.y * lerp(900, 560, q), dir.z * lerp(900, 560, q), 470, 2.2 + t * .02);
        s.draw("warball", new Matrix4f().rotateY((float) (t * 2)).rotateX((float) (t * 5))).glow(.12 + .2 * heat); s.light0(dir.x * 1.6, dir.y * 1.6, dir.z * 1.6, 3, 3.5 * heat, 1.3 * heat, .4 * heat); Vector3f nose = new Vector3f(dir).mul(.75f);
        Fx.trail(s, nose, dir, 9 + 9 * heat, 1.05 + .5 * heat, (int) (44 + 36 * heat), t, .25 * heat, 1 - .68 * heat); s.puff(Stage.GLOW, nose.x, nose.y, nose.z, 2.0 + 1.2 * heat, 1, .45, .15, .16 * heat, 0, 0, 0);
        Vector3f a = new Vector3f(dir).cross(0, 1, 0).normalize(), c2 = new Vector3f(dir).cross(a); for (int i = 0; i < 70; i++) { double u = (Fx.r(i, 1) + t * 2.6) % 1, w = Fx.r(i, 2) * TAU, d = 1.3 + 4.5 * Fx.r(i, 3), k = lerp(12, -26, u); Vector3f p = new Vector3f(dir).mul((float) k).add(new Vector3f(a).mul((float) (Math.cos(w) * d))).add(new Vector3f(c2).mul((float) (Math.sin(w) * d))); s.beam(p.x, p.y, p.z, p.x - dir.x * 4, p.y - dir.y * 4, p.z - dir.z * 4, .035, 1, lerp(.9, .55, heat), lerp(1, .25, heat), .75); }
        if (q > .5) for (int i = 0; i < 40; i++) { double u = (Fx.r(i, 4) + t * 1.5) % 1, w = Fx.r(i, 5) * TAU, d = 5 + 12 * Fx.r(i, 6), k = lerp(60, -50, u); Vector3f p = new Vector3f(dir).mul((float) k).add(new Vector3f(a).mul((float) (Math.cos(w) * d))).add(new Vector3f(c2).mul((float) (Math.sin(w) * d))); s.puff(Stage.SMOKE, p.x, p.y, p.z, 4 + 4 * Fx.r(i, 7), 1, 1, 1, .5 * ease(.5, .8, q) * Math.sin(u * Math.PI), Fx.r(i, 8), .3, i); }
        double w = .5 + q * 1.3; Vector3f p = new Vector3f(dir).mul((float) lerp(1.5, 4.6, ease(.4, 1, q))).add(new Vector3f(a).mul((float) (Math.cos(w) * lerp(5.2, 2.6, q)))).add(new Vector3f(c2).mul((float) (Math.sin(w) * lerp(5.2, 2.6, q)))); s.view(p.x, p.y, p.z, -dir.x * 1.2, -dir.y * 1.2, -dir.z * 1.2, 54); s.roll = (float) (-.3 + q * .7); s.shake(.5 + 2.2 * heat);
        s.flash = (float) Math.max(.7 * hit(24, .3, b), in(27.1, 28, b)); s.flashCol.set(1, .96f, .88f); s.split = (float) (.003 + .008 * heat);
    }

    static void words(GuiGraphics g, Score.Movie m, double b, double f, String viewer) {
        boolean quick = m == Score.Movie.NUKE_QUICK; String who = "@" + viewer.toUpperCase();
        if (!quick) { CineClient.text(g, who, .16, .075, 0xFFC93C, CineClient.show(b, .6, 6.1), b); CineClient.text(g, "SENT A NUKE", .245, .062, 0xFFFFFF, CineClient.show(b, 1, 6.1), b); CineClient.tag(g, viewer, b, 9.2, 27.6); }
        else { CineClient.text(g, who, .16, .075, 0xFFC93C, CineClient.show(b, .05, 3.8), b); CineClient.text(g, "SENT ANOTHER NUKE", .245, .055, 0xFFFFFF, CineClient.show(b, .3, 3.8), b); }
        CineClient.text(g, "KICK OFF!", .2, .13, 0xFF4030, CineClient.show(f, 8, 9), b);
        if (f >= 28) WorldShots.words(g, f, b);
    }
}
