package com.legendcinema.client;

import com.legendcinema.Score;
import net.minecraft.client.gui.GuiGraphics;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import static com.legendcinema.client.K.*;

/**
 * TELEPORT TO NETHER, 18 beats: the streamer hops on Santa's stage, sure of a present (0). Santa looks up from his list: "You're on the naughty list!" (2.4). He pulls the lever
 * (5.5), the floor opens, they hang in the air for a moment (as one does), look at us, and drop (6.75). The long way down (7.5), a hard landing (11.5), "Welcome to the Nether!" (12.4),
 * and a trident in the behind (14.75): on 15 they are really there.
 */
final class NetherMovie {
    private NetherMovie() {}
    private static final double LEVER = 5.5, DROP = 6.75, SHAFT = 7.5, LAND = 11.5, POKE = 14.75; private static final float TOP = .9f;
    private static final double[] LIST = {2.45, 2.75, 3.05, 3.4, 3.75, 4.1}, WELCOME = {12.45, 12.85, 13.2, 13.5, 13.75, 14.0};

    static void shoot(Stage s, double b) { if (b < SHAFT) stage(s, b); else if (b < 11.25) shaft(s, b); else hell(s, b); s.fade = (float) (1 - ramp(0, .5, b)); }
    private static Rig dressed(Stage s, Rig r) { r.metal = ElfMovie.metal; return r.player(s, SantaMovie.worn(), new float[4], .4); }

    // ------------------------------------------------------------------ the stage
    private static final Rig.Track SANTA = new Rig.Track().at(0, .1, "rs 58, ro 6, re 74, ls 58, lo 6, le 74, hp 20, brow .6").at(2.4, .2, ">rs 50, ro 20, re 70, ls 50, lo 20, le 70, hp -6, lean 6, brow -1, hy -26").at(4.7, .3, "rs 30, ro 10, re 40, ls 74, lo 16, le 30, hp 0, brow -1, hy -14, lean 4").at(LEVER, .35, ">rs 20, ro 16, re 50, ls 34, lo 34, le 12, hp 4, brow -1, hy -30, lean 18").at(6.5, .3, "rs 20, ro 30, re 90, ls 20, lo 30, le 90, hp -8, brow 1, hy -34, lean -4");
    private static final Rig.Track HERO = new Rig.Track().at(0, .1, "rs 150, ro 24, re 20, ls 150, lo 24, le 20, hp -12, hy 28").at(2.35, .3, "rs 60, ro 10, re 100, ls 60, lo 10, le 100, hp -8, hy 44").at(3.0, .3, "rs 14, ro 20, re 20, ls 14, lo 20, le 20, hp -4, hy 46, lean -8").at(5.0, .3, "rs 40, ro 40, re 40, ls 40, lo 40, le 40, hp 0, hy 40, lean -4").at(5.75, .15, ">rs 20, ro 70, re 10, ls 20, lo 70, le 10, hp 46, hy 0").at(6.3, .2, ">rs 10, ro 26, re 30, ls 10, lo 26, le 30, hp -6, hy 0").at(DROP, .12, ">rs 172, ro 12, ls 172, lo 12, hp -20");
    private static void stage(Stage s, double b) {
        double t = b * Score.BEAT, open = pop(LEVER, LEVER + .3, b), glow = ramp(LEVER, LEVER + .3, b); SantaMovie.night(s); s.moon = .2f; s.draw("village", new Matrix4f()); s.light0(-1.8, 3.2, 3.6, 7, 2.9, 2.2, 1.5); s.light1(0, 1.1, .1, 3.2, 9 * glow, 3.0 * glow, .8 * glow); s.shadowAt.set(0, 1, 0); s.shadowR = 5;
        s.draw("trapstage", new Matrix4f()); for (int k = -1; k < 2; k += 2) s.draw("trapleaf", new Matrix4f().translate(k * .66f, TOP, 0).rotateY(k < 0 ? 0 : (float) Math.PI).rotateZ((float) (-1.5 * open)));
        Vector3f lv = new Vector3f(.98f, TOP, .80f); double pull = b < 4.8 ? -.5 : lerp(-.5, .75, out(LEVER - .3, LEVER, b)); s.draw("leverbase", new Matrix4f().translate(lv)); Matrix4f arm = new Matrix4f().translate(lv.x, lv.y + .26f, lv.z).rotateZ((float) -pull); s.draw("leverarm", arm);
        Rig sa = new Rig(SANTA.get(b)); sa.shoulder = 7.1f; double say = ElfMovie.said(b, LIST); sa.add("jaw", say * .9 + (b > 6 ? .35 + .3 * Math.abs(Math.sin(t * 15)) : 0)).add("hp", 5 * say); if (b > 6) sa.add("up", .05 * Math.abs(Math.sin(t * 15))); sa.at(1.36, TOP, .05, b < 4.7 ? -22 : -34); double hold = ease(4.6, 5.0, b) * (1 - ease(5.9, 6.2, b)); sa.reach(true, arm.transformPosition(new Vector3f(0, .92f, 0)), hold); sa.santa(s);
        if (b < 4.8) { Vector3f h = Rig.pos(sa.handL).lerp(Rig.pos(sa.handR), .5f); s.draw("gift", new Matrix4f().translate(h.x, h.y - .16f, h.z + .06f).rotateY(-.38f).rotateX(-.35f).scale(.84f, 1.35f, .02f)).tint(1, .95f, .80f); }
        double hop = b < 2.3 ? Math.abs(Math.sin(b * Math.PI * 1)) : 0, air = b < DROP ? 0 : (b - DROP) * Score.BEAT; Rig r = new Rig(HERO.get(b)); r.add("up", .16 * hop); if (b > 3 && b < LEVER) r.add("side", 1.2 * Math.sin(t * 58));
        if (b > LEVER && b < DROP) { double w = b * TAU * 3.2, k = ease(LEVER, LEVER + .15, b) * (1 - ease(6.2, 6.4, b)); r.add("rls", 60 * k * Math.sin(w)).add("lls", -60 * k * Math.sin(w)).add("rlk", 50 * k).add("llk", 50 * k); } double y = TOP + (b > LEVER ? .05 * Math.sin((b - LEVER) * 5) : 0) - 10 * air * air; if (y > -1.9) dressed(s, r.at(0, y, 0, 0));
        if (glow > 0) for (int i = 0; i < 46; i++) { double u = (Fx.r(i, 1) + t * .9) % 1; s.puff(i % 3 == 0 ? Stage.SPARK : Stage.FLAME, Fx.rr(i, 2) * .55, .3 + 1.7 * u, Fx.rr(i, 3) * .55, i % 3 == 0 ? .05 : .26 * (1 - u), 1, .55, .22, .30 * glow * (1 - u), Fx.r(i, 4), u, i); }
        Fx.sparks(s, lv.x, lv.y + .3, lv.z, (b - LEVER) * Score.BEAT, 26, 3.5, .6, .04, 1, .85, .5, 9); Fx.confetti(s, 0, 2.6, .2, (b - .3) * Score.BEAT, 70, 2.2, .85, 77); Fx.snow(s, 300, 15, t, .8, .3, .1, .032, .8);
        if (b < 2.35) { double q = b / 2.35; s.view(.2 + .4 * q, 2.0, 6.6 - .7 * q, .66, 2.25, 0, 44); } else if (b < 4.8) { double q = (b - 2.35) / 2.45; s.view(.62 + .05 * q, 2.42, 2.55 - .35 * q, 1.32, 2.44, .1, 46 - 4 * q); s.roll = -.05f; }
        else if (b < 5.95) { double q = (b - 4.8) / 1.15; s.view(.1, 2.35 + .1 * q, 5.3 - .3 * q, .62, 1.72, 0, 46); } else { double q = (b - 5.95) / 1.55; s.view(0, 2.25, 3.4 - .3 * q, 0, 2.10 - .9 * ease(.62, .95, q), 0, 44); }
        s.shake(1.6 * hit(LEVER, .5, b)); s.flashCol.set(1, .8f, .5f); s.flash = (float) (.3 * hit(LEVER, .3, b) + .12 * hit(2.4, .2, b));
    }

    // ------------------------------------------------------------------ the way down
    private static void red(Stage s) { s.skyMode = Stage.ROOM; s.sun(.1, .9, .2); s.sunCol.set(.55f, .32f, .25f); s.sky.set(.34f, .16f, .13f); s.ground.set(1.05f, .42f, .16f); s.fog.set(.30f, .07f, .03f); s.fogD = .022f; s.bloom = 1; s.exposure = 1.1f; s.vignette = .6f; }
    private static void shaft(Stage s, double b) {
        double t = b * Score.BEAT, f = b - SHAFT, y = (6 * f + 2.6 * f * f) % 24, near = ramp(9.6, 11.25, b); red(s); for (int k = -2; k < 3; k++) s.draw("hellshaft", new Matrix4f().translate(0, (float) (y + k * 24 - 12), 0)).tint(.50, .42, .42).noShadow(); s.shadowDark = 0;
        Rig r = new Rig(Rig.pose("rs 150, ro 50, re 24, ls 140, lo 56, le 30, rls 30, rlo 22, rlk 40, lls -6, llo 24, llk 50, hp -26")); r.add("rs", 34 * Math.sin(t * 17)).add("ls", 34 * Math.sin(t * 19 + 1)).add("ro", 18 * Math.sin(t * 14)).add("lo", 18 * Math.sin(t * 15 + 2)).add("rls", 34 * Math.sin(t * 16)).add("lls", -34 * Math.sin(t * 16)).add("hr", 9 * Math.sin(t * 21));
        boolean up = b < 9.25; Matrix4f m = up ? new Matrix4f().translate((float) (.35 * Math.sin(t * 2.1)), 0, (float) (.3 * Math.cos(t * 1.7))).rotateX(1.05f).rotateZ((float) (.35 * Math.sin(t * 2.3))) : new Matrix4f().translate((float) (.5 * Math.sin(t * 2.1)), 0, 0).rotateY((float) (t * 2.2)).rotateX((float) (.5 + .4 * Math.sin(t * 1.9))); dressed(s, r.at(m.translate(0, -1, 0), 1));
        for (int i = 0; i < 90; i++) { double u = (Fx.r(i, 11) + t * 1.5) % 1, a = Fx.r(i, 12) * TAU, d = 1.3 + 3 * Fx.r(i, 13), yy = -11 + 24 * u; s.beam(Math.cos(a) * d, yy, Math.sin(a) * d, Math.cos(a) * d, yy + 1.5, Math.sin(a) * d, .018, 1, .62, .30, .55 * Math.sin(u * Math.PI)); if (i % 2 == 0) s.puff(Stage.SPARK, Math.cos(a + 1) * d, yy, Math.sin(a + 1) * d, .07, 1, .55, .2, .9, 0, 0, i); }
        s.light0(up ? .4 : 0, up ? -2.2 : 2.2, up ? 1.6 : 1.5, 6, 3.2, 1.9, 1.2); s.light1(0, -4, 0, 9, 5, 1.8, .5);
        if (!up) { s.puff(Stage.GLOW, 0, -26 + 14 * near, 0, 16 + 14 * near, 1, .45, .12, .75, 0, 0, 0); for (int i = 0; i < 14; i++) { double a = i / 14.0 * TAU + t; s.puff(Stage.FLAME, Math.cos(a) * 3.4, -14 + 7 * near + Math.sin(t * 9 + i), Math.sin(a) * 3.4, 2.4, 1, .6, .3, .22, Fx.r(i, 3), .4, i); } }
        if (up) { double q = f / 2; s.view(.45 - .3 * q, -2.6 + .3 * q, .8, 0, .35, .15, 62); s.roll = (float) (.5 * Math.sin(t * 1.4)); } else { double q = (b - 9.25) / 2; s.view(.9 * Math.cos(t), 2.8 + .7 * q, .9 * Math.sin(t) + .8, 0, -1.2, 0, 66); s.roll = (float) (.3 - .5 * q); }
        s.shake(.9 + 1.4 * near); s.flashCol.set(1, .75f, .4f); s.flash = (float) (.8 * hit(SHAFT, .5, b) + .15 * hit(9.25, .2, b) + .9 * in(10.7, 11.25, b));
    }

    // ------------------------------------------------------------------ down there
    private static final Rig.Track FALLEN = new Rig.Track().at(11.3, .1, "rs 120, ro 50, ls 120, lo 50, rls 60, lls 60, rlk 20, llk 20, rlo 18, llo 18, hp 10").at(LAND, .05, "=rs 60, ro 70, ls 60, lo 70, rls 84, lls 84, rlk 6, llk 6, rlo 20, llo 20, hp 24, squash -.10").at(12.2, .5, "rs -20, ro 26, re 20, ls -20, lo 26, le 20, rls 86, lls 86, rlk 8, llk 8, rlo 16, llo 16, lean -14, hp -6").at(12.9, .3, "rs -20, ro 26, re 20, ls -20, lo 26, le 20, rls 86, lls 86, rlk 8, llk 8, rlo 16, llo 16, lean -14, hp -8, hy 44").at(POKE + .12, .1, ">rs 172, ro 26, ls 172, lo 26, rls 40, rlo 26, rlk 60, lls 40, llo 26, llk 60, hp -30, lean -12");
    private static void hell(Stage s, double b) {
        double t = b * Score.BEAT, g = (b - LAND) * Score.BEAT; red(s); s.fogD = .012f; s.shadowDark = .6f; s.sun(.35, .8, .5); s.sunCol.set(1.25f, .72f, .52f); s.shadowAt.set(0, 1, 0); s.shadowR = 5; s.draw("hell", new Matrix4f()); s.light0(-.3, 2.7, 3.4, 6.5, 2.7, 1.8, 1.3); s.light1(0, 1.2, -5, 9, 6, 2.2, .7);
        double fly = b < POKE ? 0 : (b - POKE) * Score.BEAT, y = b < LAND ? 9 * (1 - Math.pow(ramp(11.25, LAND, b), 1)) : .22 * Math.abs(Math.sin((b - LAND) * 5)) * hit(LAND, .7, b); if (fly > 0) y = fly < .82 ? 4.5 * fly - 5.5 * fly * fly : Math.max(0, 2.2 * (fly - .82) - 5.5 * (fly - .82) * (fly - .82)); Rig r = new Rig(FALLEN.get(b)); if (fly > 0) r.add("rs", 20 * Math.sin(t * 40)).add("ls", 20 * Math.sin(t * 43)).add("rls", 40 * Math.sin(t * 30)).add("lls", -40 * Math.sin(t * 30)); if (y < 8) dressed(s, r.at(0, Math.max(0, y) + (b < POKE ? -.05 : .1), 0, 0));
        Fx.dust(s, 0, .05, 0, g, 44, 4.6, .75, .7, .42, .22, .18, .6, 51); Fx.sparks(s, 0, .2, 0, g, 90, 7, 1.0, .07, 1, .6, .2, 52); if (b > LAND + .5 && b < 13) for (int i = 0; i < 5; i++) { double w = i / 5.0 * TAU + t * 5; Vector3f h = r.head.transformPosition(new Vector3f(0, .62f, 0)); s.puff(Stage.SPARK, h.x + Math.cos(w) * .42, h.y, h.z + Math.sin(w) * .42, .19, 1, .9, .35, 1 - ramp(12.6, 13, b), 0, 0, t * 4); }
        if (b > 12) {
            double in = pop(12, 12.45, b), say = ElfMovie.said(b, WELCOME), jab = ease(14.2, 14.5, b) - 1.9 * out(POKE - .15, POKE, b) * (1 - ease(15, 15.6, b)), lol = b > 15 ? Math.abs(Math.sin(t * 14)) : 0; Elf e = new Elf(1.12 + .10 * jab, 1.36 + .05 * Math.sin(t * 5) - 1.6 * (1 - in) + .05 * lol, .62, -16 - 26 * ease(14, 14.4, b)); e.scale = 1.45; e.rage = .85; e.brow = .75; e.mouth = Math.max(say * 1.15, lol); e.head(6 * Math.sin(t * 5), 6 * say, 7 * Math.sin(t * 6));
            Vector3f a = new Vector3f((float) (1.62 + .16 * jab), (float) (1.45 - .35 * ease(14, 14.4, b)), 1.0f); double lie = ease(14, 14.4, b); Matrix4f fork = new Matrix4f().translate(a).rotateZ((float) (1.9 * lie)).rotateX((float) (-.15 * (1 - lie))); if (lie > 0) fork.translate(0, (float) (.42 - .45 * jab), 0); e.hold(false, fork.transformPosition(new Vector3f(0, -.10f, 0)), 1); e.hands(-.30, .66, .20, .30, .40, .20); e.pose().draw(s); s.draw("horns", e.headAt().translate(0, .80f, .10f).scale(1.15f)); s.draw("trident", fork).glow(.08);
            Fx.pop(s, 1.12, 1.2, .7, (b - 12.05) * Score.BEAT, .28, 1, .5, .15); double pf = (b - 12) * Score.BEAT; if (pf < .8) for (int i = 0; i < 40; i++) { double u = pf / .8, w = Fx.r(i, 5) * TAU; s.puff(i % 2 == 0 ? Stage.FLAME : Stage.SMOKE, 1.12 + Math.cos(w) * u * .9, .5 + 1.4 * Fx.r(i, 6) + u, .6 + Math.sin(w) * u * .9, .42 * (1 - .4 * u), 1, .5, .3, .28 * (1 - u), Fx.r(i, 7), u, i); }
            Fx.pop(s, .30, .55, .30, (b - POKE) * Score.BEAT, .22, 1, .9, .4); Fx.sparks(s, .30, .5, .30, (b - POKE) * Score.BEAT, 50, 5, .7, .06, 1, .8, .3, 57);
        }
        for (int i = 0; i < 120; i++) { double u = (Fx.r(i, 61) + t * .16) % 1; s.puff(Stage.SPARK, Fx.rr(i, 62) * 7 + .5 * Math.sin(t + i), 7 * u, Fx.rr(i, 63) * 6, .045, 1, .55, .2, .9 * Math.sin(u * Math.PI), 0, 0, i); }
        if (b < 12.05) { double q = (b - 11.25) / .8; s.view(-.5, 1.0, 3.7 - .3 * q, 0, .95, 0, 54); s.roll = .05f; } else { double q = Math.min(1, (b - 12.05) / 2.7), u = b < POKE ? 0 : ease(POKE, 16.4, b); s.view(.42, 1.35 + .1 * q, 4.0 - .35 * q + .5 * u, .46, 1.18 + .30 * u, .2, 48 + 6 * u); s.roll = (float) (-.03 + .03 * q); }
        s.shake(4.2 * hit(LAND, .9, b) + 2.2 * hit(POKE, .5, b)); s.flashCol.set(1, .7f, .35f); s.flash = (float) (.9 * hit(11.25, .3, b) + .35 * hit(LAND, .3, b) + .5 * hit(POKE, .3, b));
    }

    static void words(GuiGraphics g, double b, String viewer) {
        CineClient.text(g, "@" + viewer.toUpperCase(), .16, .075, 0xFFC93C, CineClient.show(b, .2, 2.35), b); CineClient.text(g, "TOLD SANTA EVERYTHING", .245, .055, 0xFFFFFF, CineClient.show(b, .6, 2.35), b); CineClient.tag(g, viewer, b, 2.5, 17.4);
        CineClient.text(g, "YOU'RE ON THE", .80, .06, 0xFFFFFF, CineClient.show(b, 2.45, 4.75), b); CineClient.text(g, "NAUGHTY LIST!", .885, .10, 0xFF5A4A, CineClient.show(b, 3.0, 4.75), b); CineClient.text(g, "UH OH...", .84, .10, 0xFFFFFF, CineClient.show(b, 6.05, 6.9), .5);
        CineClient.text(g, "WELCOME TO", .80, .065, 0xFFFFFF, CineClient.show(b, 12.4, 17.4), b); CineClient.text(g, "THE NETHER!", .885, .125, 0xFF6A2A, CineClient.show(b, 13.0, 17.4), b);
    }
}
