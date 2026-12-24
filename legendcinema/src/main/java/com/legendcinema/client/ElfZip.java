package com.legendcinema.client;

import com.legendcinema.Score;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import static com.legendcinema.client.K.*;

/**
 * CLEAR INVENTORY, the quick one, 8 beats, in the player's own game: a little elf pops up in front of their face (.4), "Your stuff is trash! I'll take that!",
 * the armour (1, 1.5, 2, 2.5) and the bag (3-4.6) fly out of the player into his sack, "Bye, loser!" (4.7), and he is gone (6). That is when it is gone.
 */
final class ElfZip {
    private ElfZip() {}
    static final double[] OFF = {1, 1.5, 2, 2.5}; private static final double POP = .4, GONE = 6;
    static final double[] TALK = {.8, 1.25, 1.7, 2.2, 3.15, 3.5, 3.95, 4.75, 5.15, 5.45};
    private static double room = 1, big = 1;
    /** where he, his feet, his hat and his sack are, from the middle of the view */
    private static final double[][] ROOM = {{0, 0}, {-.45, .30}, {-.42, -.50}, {-.10, -.52}, {.35, -.45}, {.64, -.40}, {.64, .10}, {.20, .35}};

    /** x right, y up, z towards the viewer; all of it closer (and smaller) when there is a wall in front of them. */
    private static Matrix4f frame(Stage s, Vec3 c, double b) {
        Minecraft mc = Minecraft.getInstance();
        // the same size on every screen, however wide the player has set their field of view: he grows around the point he floats at
        double zoom = s.givenProj == null ? 1 : Math.max(.7, Math.min(2.4, 1.05 * 1.428 / s.givenProj.m11())), want = 1;
        // the ground and the walls: closer (and smaller, so it looks the same) until nothing cuts into him or his sack
        for (double[] q : ROOM) { double x = q[0] * zoom, y = q[1] * zoom, z = 1.6 + .35 * zoom, far = Math.sqrt(x * x + y * y + z * z); Vec3 to = c.add(s.right.x * x + s.up.x * y + s.fwd.x * z, s.right.y * x + s.up.y * y + s.fwd.y * z, s.right.z * x + s.up.z * y + s.fwd.z * z); want = Math.min(want, (WorldShots.clear(mc.level, mc.player, c, to).distanceTo(c) - .03) / far); }
        want = Math.max(.10, want); room = b < .1 ? want : Math.min(want, room + .02); big = room * zoom;
        Vector3f r = s.right, u = s.up, d = s.fwd; return new Matrix4f(r.x, r.y, r.z, 0, u.x, u.y, u.z, 0, -d.x, -d.y, -d.z, 0, 0, 0, 0, 1).scale((float) room).translate(0, 0, -1.6f).scale((float) zoom).translate(0, 0, 1.6f);
    }
    private static Vector3f sack(double b) { return new Vector3f(.35f, (float) (-.16 + .03 * Math.sin(b * 3)), -1.50f); }
    static void effects(Stage s, double b, Vec3 c) {
        double t = b * Score.BEAT; WorldShots.daylight(s); s.sky.mul(1.25f); if (b < POP - .1 || b > GONE + 1.4) return; Matrix4f F = frame(s, c, b);
        double in = pop(POP, POP + .35, b), go = in(5.6, GONE, b), say = ElfMovie.said(b, TALK), x = -.17 + .07 * Math.sin(t * 2.3), y = -.10 + .05 * Math.sin(t * 5) + 3.2 * go, z = -1.62; Vector3f bag = sack(b).add(0, (float) (3.2 * go), 0);
        // where the pop, the sparks and the last star are
        Vector3f p0 = F.transformPosition(new Vector3f(-.1f, -.1f, -1.6f)), p1 = F.transformPosition(new Vector3f(.1f, .72f, -1.62f)); Fx.pop(s, p0.x, p0.y, p0.z, (b - POP) * Score.BEAT, .20 * big, .6, 1, .6); puffs(s, p0, (b - POP) * Score.BEAT, .8, 21); puffs(s, p1, (b - 5.95) * Score.BEAT, 1.1, 25); double star = hit(GONE, 1.1, b); if (star > .03) s.puff(Stage.SPARK, p1.x, p1.y, p1.z, 1.1 * big * star, 1, 1, .8, 1, 0, 0, t * 3);
        if (b >= GONE || in <= .02) return;
        Elf e = new Elf(0, 0, 0, 0); e.scale = .92 * big * in; double talk = Math.sin(t * 13); e.on(new Matrix4f(F).translate((float) x, (float) y, (float) z).rotateZ((float) (.10 * Math.sin(t * 3) - 5.5 * go)).normalize3x3()); e.pitch = 6; e.yaw = 14; e.brow = .75; e.mouth = Math.max(say * 1.15, b > 5.3 ? .8 : 0); e.head(8 * Math.sin(t * 6), 4 + 7 * say, 9 * Math.sin(t * 7)); e.legL += 16 * talk; e.legR -= 16 * talk;
        double grab = 0; for (double k : OFF) grab = Math.max(grab, hit(k, .5, b)); if (b > 2.9 && b < 4.7) grab = .5 + .5 * Math.sin(b * TAU * 2); double wave = b > 4.6 ? 1 : 0; e.hands(lerp(-.26, -.12, grab), wave > 0 ? .72 : lerp(.34, .52, grab), wave > 0 ? .08 + .10 * Math.sin(t * 26) : lerp(.16, .32, grab), .24, .40, .14); e.hold(false, F.transformPosition(new Vector3f(bag).add(0, .22f, 0)), 1); e.pose().draw(s);
        double full = .40 + .60 * ramp(1, 4.6, b), gulp = 0; for (double k : OFF) gulp = Math.max(gulp, hit(k + .42, .4, b)); if (b > 3.4 && b < 5) gulp = Math.max(gulp, .6 * beat(b * 3)); double w = .25 * full * (1 + .22 * gulp) * in; Matrix4f S = new Matrix4f(F).translate(bag);
        s.draw("sack", new Matrix4f(S).rotateZ((float) (-.10 + .06 * Math.sin(t * 9))).rotateY((float) (t * .4)).scale((float) w, (float) (w * (1.05 - .2 * gulp)), (float) w)).noShadow();
        // everything they own, from their pockets into the sack
        for (int i = 0; i < 4; i++) { double q = ramp(OFF[i], OFF[i] + .45, b); if (q <= 0 || q >= 1) continue; Vector3f a = way(i % 2 == 0 ? -.30 : .28, bag, q); double sz = lerp(.42, .10, q * q); Rig g = new Rig(Rig.pose("rs 5, ro 8, ls 5, lo 8, rlo 4, llo 4")); g.metal = ElfMovie.metal; g.at(new Matrix4f(F).translate(a).rotateY((float) (q * 7 + i)).rotateZ((float) (q * 3)).scale((float) sz).translate(0, (float) -ElfMovie.LOW[i], 0), 1); KitMovie.piece(s, g, i, 0, 1); tail(s, F, bag, i % 2 == 0 ? -.30 : .28, q, i); }
        for (int i = 0; i < 16 && ElfMovie.things > 0; i++) { double born = 2.95 + i * .105, q = ramp(born, born + .42, b); if (q <= 0 || q >= 1) continue; double side = Fx.rr(i, 31) * .55; Vector3f a = way(side, bag, q); s.draw("elf_thing" + i % ElfMovie.things, new Matrix4f(F).translate(a).rotateY((float) (q * 8 + i)).rotateZ((float) (q * 5 + i)).scale((float) lerp(.24, .07, q)).translate(0, -.5f, 0)).noShadow(); tail(s, F, bag, side, q, i); }
        for (int i = 0; i < 26; i++) { double u = (Fx.r(i, 1) + t * 1.1) % 1; Vector3f a = F.transformPosition(new Vector3f((float) (x + Fx.rr(i, 2) * .22), (float) (y - .30 - u * .45), (float) (z + Fx.rr(i, 3) * .18))); s.puff(Stage.SPARK, a.x, a.y, a.z, .035 * big * (1 - u * .5), i % 3 == 0 ? .5 : 1, i % 3 == 0 ? 1 : .85, .5, (1 - u) * .9, 0, 0, i); }
    }
    private static Vector3f way(double side, Vector3f bag, double q) { double k = q * q * (1.6 - .6 * q); Vector3f a = new Vector3f((float) side, -.62f, -.62f).lerp(new Vector3f(bag).add(0, .25f, 0), (float) k); a.y += (float) (.42 * Math.sin(k * Math.PI)); return a; }
    private static void tail(Stage s, Matrix4f F, Vector3f bag, double side, double q, int seed) { for (int k = 1; k < 9; k++) { double v = q - k * .035; if (v < 0) break; Vector3f a = F.transformPosition(way(side, bag, v)); s.puff(Stage.SPARK, a.x, a.y, a.z, .075 * big * (1 - k / 9.0), 1, .85, .4, .8 * (1 - k / 9.0), 0, 0, seed + k); } }
    private static void puffs(Stage s, Vector3f p, double age, double size, int seed) { if (age < 0 || age > .8) return; double q = age / .8, o = 1 - Math.pow(1 - q, 3); for (int i = 0; i < 22; i++) { double a = i / 22.0 * TAU + Fx.r(i, seed), e = Fx.rr(i, seed + 1), d = size * .45 * o * big; s.puff(Stage.SMOKE, p.x + Math.cos(a) * d, p.y + e * d * .8, p.z + Math.sin(a) * d, size * .34 * big * (.6 + q), .95, 1, .95, .75 * Math.pow(1 - q, 1.4), Fx.r(i, seed + 2), q, i); } }

    static void look(Stage s, double b) { s.bloom = .7f; s.vignette = .12f; s.grain = 0; s.split = .001f; s.saturation = 1.05f; s.flashCol.set(1, 1, .92f); s.flash = (float) (.22 * hit(POP, .3, b) + .45 * hit(GONE, .5, b)); for (double k : OFF) { s.flash += (float) (.07 * hit(k, .2, b)); s.shake(.5 * hit(k, .3, b)); } }
    static void words(GuiGraphics g, double b, String viewer) {
        CineClient.tag(g, viewer, b, .3, 7.8); CineClient.text(g, "YOUR STUFF IS", .745, .075, 0x7CFF6B, CineClient.show(b, .75, 3.05), b); CineClient.text(g, "TRASH!", .85, .12, 0x7CFF6B, CineClient.show(b, 2.1, 3.05), b); CineClient.text(g, "I'LL TAKE THAT!", .80, .10, 0xFFD23C, CineClient.show(b, 3.1, 4.6), b); CineClient.text(g, "BYE, LOSER!", .80, .105, 0xFF5A4A, CineClient.show(b, 4.65, 6.0), b); CineClient.text(g, "ROBBED!", .30, .15, 0xFF5A4A, CineClient.show(b, 6.0, 7.9), b);
    }
}
