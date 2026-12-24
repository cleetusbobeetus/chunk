package com.legendcinema.client;

import com.legendcinema.Score;
import net.minecraft.client.gui.GuiGraphics;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import static com.legendcinema.client.K.*;

/**
 * SANTA TO THE END, the shortest way, 18 beats: "Merry Christmas!" (0); the streamer and Jenny run up and hop into the sleigh, one on 7 and one
 * on 7.5; the whip on 8 and through the ring of eyes; out of it on 12, down on the End on 13.5. The place, the sleigh and the ring are SantaMovie's.
 */
final class SantaHop {
    private SantaHop() {}
    static final double IN = 7, JENNY = 7.5, GO = 8, THROUGH = 12, DOWN = 13.5;

    static void shoot(Stage s, double b) {
        if (b < GO) yard(s, b); else if (b < THROUGH) SantaMovie.ring(s, b - GO + 24, true); else end(s, b);
        s.fade = (float) Math.max(s.fade, 1 - ramp(0, .5, b));
    }

    // ------------------------------------------------------------------ the yard
    private static final Rig.Track SANTA = new Rig.Track().at(0, .1, "rs 30, ro 40, re 60, ls 30, lo 40, le 60, hp 4").at(.55, .4, "rs 20, ro 46, re 80, ls 20, lo 46, le 80, lean -6, hp -10, brow 1").at(2.6, .5, ">rs 60, ro 80, re 10, ls 60, lo 80, le 10, lean -10, hp -14, brow 1").at(5.2, .4, "rs 10, ro 10, re 20, ls 96, lo 50, le 10, hy 24, twist 14, brow 1").at(7.3, .4, "rs 160, ro 24, re 20, ls 10, lo 14, le 20, hy 30, brow 1");
    /** Runs from a to beside the sleigh, takes off half a beat before `land` and comes down on the seat. */
    private static Rig hop(double b, Vector3f a, Vector3f edge, Vector3f seat, double land, double yaw, double turned) {
        double run = ramp(land - 2, land - .7, b), up = ramp(land - .7, land, b); boolean legs = b > land - 2 && up <= 0; Vector3f p = new Vector3f(a).lerp(edge, (float) run).lerp(seat, (float) up); p.y += (float) (5.0 * up * (1 - up));
        Rig r = new Rig(Rig.pose(up > 0 ? "rs 165, ro 16, ls 150, lo 16, rls 70, rlk 80, lls -20, llk 50, lean 6, hp -20" : legs ? "lean 20, hp -18, rs 20, re 70, ls -20, le 70" : "hp -8, rs 150, ro 30, re 30, ls 10, lo 14, le 10"));
        if (legs) r.add("rls", 55 * Math.sin(b * 24)).add("lls", -55 * Math.sin(b * 24)).add("rs", -40 * Math.sin(b * 24)).add("ls", 40 * Math.sin(b * 24)); return r.at(p.x, p.y, p.z, lerp(yaw, turned, up));
    }
    /** Jenny on the sack behind the driver, both arms up. */
    static Rig jenny(Stage s, Matrix4f sl, double t) {
        Rig j = new Rig(Rig.pose("rls 84, rlk 80, lls 84, llk 80, rlo 6, llo 6, rs 166, ro 24, re 10, ls 166, lo 24, le 10, hp -8")); return j.add("rs", 12 * Math.sin(t * 13)).add("ls", 12 * Math.sin(t * 12 + 1)).add("hr", 7 * Math.sin(t * 8)).at(new Matrix4f(sl).translate(0, 1.55f, -1.25f), 1).jenny(s);
    }
    private static void yard(Stage s, double b) {
        double t = b * Score.BEAT, up = in(7.55, 8, b); SantaMovie.night(s); s.moon = .22f; s.draw("village", new Matrix4f()); s.light0(-4.6, 5, -7.6, 9, 1.8, 1.25, .75); s.light1(-1.2, 3.0, 3.8, 6.5, 2.9, 2.2, 1.6); s.shadowAt.set(-1, 0, 0); s.shadowR = 8;
        Matrix4f sl = new Matrix4f().translate((float) (-2.2 + 2.2 * up), (float) (.05 + .9 * up - .10 * hit(IN, .6, b) - .07 * hit(JENNY, .6, b)), -.9f).rotateY((float) (82 * D)).rotateX((float) (-.10 * up)).rotateZ((float) (.05 * Math.sin((b - IN) * 9) * hit(IN, 1.5, b)));
        SantaMovie.sleigh(s, sl, t, 0, 0, .05 + .95 * ramp(7.5, 8, b));
        Rig sa = new Rig(SANTA.get(b)); sa.shoulder = 7.1f; double ho = b < 2.6 ? Math.abs(Math.sin(b * Math.PI)) : 0; if (b > .4 && b < 4.9) sa.add("jaw", .15 + .6 * Math.abs(Math.sin(t * 17))); sa.add("up", .05 * ho).add("hp", -5 * ho); if (b > 7) sa.add("ro", 16 * Math.sin(b * TAU * 1.5)); sa.at(-.35, .03, 1.05, 8 + 18 * ease(5, 5.4, b)).santa(s);
        if (b < IN) { if (b > 4.6) hop(b, new Vector3f(-7.2f, .03f, 3.4f), new Vector3f(-3.3f, .03f, .7f), Rig.pos(SantaMovie.seat(sl)), IN, 120, 82).player(s, SantaMovie.worn(), new float[4], .6); } else SantaMovie.driver(s, sl, b < 7.45 ? 18.7 : 18.7 + (b - 7.45) * 2.36);
        if (b < JENNY) { if (b > 4.6) hop(b, new Vector3f(-9.4f, .03f, 2.6f), new Vector3f(-4.5f, .03f, .6f), sl.transformPosition(new Vector3f(0, 1.55f, -1.25f)), JENNY, 120, 82).jenny(s); } else jenny(s, sl, t);
        Vector3f a = Rig.pos(SantaMovie.seat(sl)), j = sl.transformPosition(new Vector3f(0, 1.6f, -1.25f)); Fx.pop(s, a.x, a.y + .5, a.z, (b - IN) * Score.BEAT, .45, 1, .8, .4); Fx.pop(s, j.x, j.y + .4, j.z, (b - JENNY) * Score.BEAT, .45, 1, .5, .8);
        Fx.dust(s, -3.3, 0, .7, (b - 6.3) * Score.BEAT, 24, 2.4, .9, .45, .9, .93, 1, .8, 60); Fx.dust(s, -4.5, 0, .6, (b - 6.8) * Score.BEAT, 24, 2.4, .9, .45, .9, .93, 1, .8, 61); Fx.confetti(s, -.35, 2.2, 1.0, (b - 2.6) * Score.BEAT, 120, 3.4, 1.7, 41); Fx.snow(s, 420, 16, t, .9, .35, .1, .035, .85);
        if (b < 4.9) { double q = b / 4.9; s.view(.35 - .15 * q, 1.5 + .05 * q, 5.6 - 1.1 * q, -.55, 1.45, .6, 50 - 3 * hit(2.6, .8, b)); s.roll = (float) (.03 * Math.sin(b)); }
        else { double q = b - 4.9; s.view(-2.3 + .1 * q, 1.45 + .12 * q, 4.5 - .1 * q, lerp(-3.6, -2.3, ease(0, 1.8, q)), 1.35 + .10 * q, -.4, 70 - 4 * hit(IN, .5, b)); }
        s.shake(1.6 * hit(IN, .5, b) + 1.3 * hit(JENNY, .5, b)); s.flashCol.set(1, .97f, .9f); s.flash = (float) (.25 * hit(4.9, .3, b));
    }

    // ------------------------------------------------------------------ the End
    private static void end(Stage s, double b) {
        double t = b * Score.BEAT, fly = ramp(THROUGH, DOWN, b), slide = out(DOWN, 15.4, b); SantaMovie.end(s); s.draw("endisle", new Matrix4f()).tint(.62, .62, .66);
        double x = lerp(-16, -5, fly) + 7 * slide, y = .82 + 9.5 * Math.pow(1 - fly, 1.35), z = lerp(3, 5.5, fly) + 1.4 * slide, yaw = 78 + 10 * slide; Matrix4f sl = new Matrix4f().translate((float) x, (float) (y - .12 * hit(DOWN, .7, b)), (float) z).rotateY((float) (yaw * D)).rotateX((float) (.42 * (1 - ease(12.9, DOWN, b)))).rotateZ((float) (.16 * Math.sin((b - DOWN) * 7) * hit(DOWN, 2.4, b)));
        SantaMovie.sleigh(s, sl, t, .6 * hit(DOWN, 1, b), 0, b < DOWN ? 1 : 1 - .92 * ramp(DOWN, 15.2, b)); SantaMovie.driver(s, sl, 22.9); jenny(s, sl, t); SantaMovie.presents(s, sl, t, b < DOWN ? 10 : 0, 0);
        s.shadowAt.set((float) x + 3, .8f, (float) z); s.shadowR = 9; s.light0(x + 1, y + 3, z + 3.5, 7, 2.3, 1.8, 2.2); double g = (b - DOWN) * Score.BEAT; Fx.pop(s, x, .95, z, g, 1.0, .8, .5, 1); Fx.sparks(s, -5, .95, 5.5, g, 140, 8, 1.3, .07, .85, .55, 1, 95); Fx.dust(s, -5, .8, 5.5, g, 60, 8, 1.8, 1.0, .80, .75, .70, .6, 94); if (b > DOWN && b < 15.6) for (int i = 0; i < 16; i++) { double u = (Fx.r(i, 7) + t * 2.2) % 1; s.puff(Stage.SMOKE, x - 1.4 - u * 2.6, .9 + u * .9, z + Fx.rr(i, 8) * 1.1, .5 + u, .80, .75, .70, .55 * (1 - u) * (1 - slide), Fx.r(i, 9), u, i); }
        double da = -.75 + (b - 12) * .19; SantaMovie.dragon(s, new Matrix4f().translate((float) (Math.sin(da) * 26), (float) (14 + 2 * Math.sin(t * .7)), (float) (-6 - Math.cos(da) * 22)).rotateY((float) (Math.PI / 2 - da)).rotateZ(-.25f), t, b > 14.6 ? Math.min(1, (b - 14.6) * 6) * (1 - ease(16, 16.6, b)) : 0, 0, 1.25f);
        double[] c = K.path(b, new double[]{12, 1.0, 2.2, 15.5, -13, 8, 3, 62}, new double[]{13.5, 1.6, 2.2, 15.0, -3.4, 2.0, 5.5, 54}, new double[]{15, 3.0, 2.8, 15.0, 2.2, 3.0, 5, 56}, new double[]{18, 3.4, 4.2, 18.5, 2.4, 6.4, -4, 60}); s.view(c[0], c[1], c[2], c[3], c[4], c[5], c[6]);
        s.shake(4 * hit(DOWN, 1.0, b)); s.flash = (float) (.9 * hit(THROUGH, .6, b) + .4 * hit(DOWN, .3, b)); s.flashCol.set(.8f, .7f, 1); Fx.snow(s, 90, 18, t, -.25, .2, .1, .03, .5);
    }

    static void words(GuiGraphics g, double m, String viewer) {
        CineClient.text(g, "@" + viewer.toUpperCase(), .16, .075, 0xFFC93C, CineClient.show(m, .2, 2.5), m); CineClient.text(g, "SENT YOU TO THE END", .245, .055, 0xFFFFFF, CineClient.show(m, .5, 2.5), m);
        CineClient.text(g, "MERRY CHRISTMAS!", .17, .085, 0xFF5A4A, CineClient.show(m, 2.66, 5), m); CineClient.text(g, "HOP IN!", .17, .13, 0xFFFFFF, CineClient.show(m, 5.2, 7.9), m); CineClient.text(g, "NEXT STOP: THE END", .17, .06, 0xC98BFF, CineClient.show(m, 8.3, 11.6), m);
        CineClient.text(g, "WELCOME TO", .17, .06, 0xFFFFFF, CineClient.show(m, 13.6, 17), m); CineClient.text(g, "THE END", .255, .125, 0xC98BFF, CineClient.show(m, 13.9, 17), m);
    }
}
