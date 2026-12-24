package com.legendcinema.client;

import com.legendcinema.Score;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import static com.legendcinema.client.K.*;

/** The angry little ones' last act, beats 32-40, on the player's own land: the elf on his bomb, or the leprechaun down a rainbow that ends right here. */
final class LittleShots {
    private LittleShots() {}
    private static Vec3 T = Vec3.ZERO, S = Vec3.ZERO, low, out = new Vec3(0, 0, 1);
    static void begin(Vec3 target, Vec3 away) { T = target; out = away; low = null; S = T.add(out.scale(130)).add(0, 150, 0); }
    private static double way(double b) { return Math.pow(ramp(32, 40, b), 1.18); }
    /** The road down. The rainbow hangs in an arc; the bomb comes straight. */
    private static Vec3 road(double u, boolean gold) { Vec3 p = S.lerp(T, u); return gold ? p.add(0, 34 * Math.sin(u * Math.PI), 0) : p; }
    private static Vec3 at(double b, boolean gold) { return road(way(b), gold); }
    private static Vec3 heading(double b, boolean gold) { double u = Math.min(.985, way(b)); return road(u + .01, gold).subtract(road(u, gold)).normalize(); }

    static double[] camera(double b, float partial, boolean gold) {
        Minecraft mc = Minecraft.getInstance(); Entity e = mc.player; Level l = mc.level; Vec3 p = e.getPosition(partial), pos, look; double t = b * Score.BEAT, k;
        if (b < 34.5) { double q = (b - 32) / 2.5; Vec3 back = WorldShots.rot(out.scale(-1), .8 - 1.2 * ease(0, 1, q)); pos = WorldShots.clear(l, e, p.add(0, 1.5, 0), p.add(back.scale(5.0 - q)).add(0, .6 + .3 * q, 0)); look = pos.add(p.add(0, 1.6, 0).subtract(pos).normalize().add(at(b, gold).subtract(pos).normalize().scale(1.15)).normalize().scale(10)); WorldShots.fov = 84 - 8 * q; k = .5; }
        else if (b < 37) { double q = (b - 34.5) / 2.5; Matrix4f m = ship(b, new Vector3f(), gold); Vector3f a = m.transformPosition(gold ? new Vector3f((float) (1.6 - .5 * q), (float) (2.2 + .2 * q), (float) (3.0 - .5 * q)) : new Vector3f((float) (1.9 - .5 * q), (float) (5.7 - .3 * q), (float) (3.3 - .3 * q))), o = m.transformPosition(gold ? new Vector3f(0, 1.75f, .2f) : new Vector3f(0, 2.9f, 1.75f)); pos = at(b, gold).add(a.x, a.y, a.z); look = at(b, gold).add(o.x, o.y, o.z); WorldShots.fov = 56 + 4 * q; k = 1.1; }
        else {
            if (low == null) { low = T.add(0, 3, 0); double best = Double.NEGATIVE_INFINITY; for (int i = 0; i < 12; i++) { Vec3 o = WorldShots.rot(out, i / 12.0 * TAU).scale(18), f = T.add(0, 2.4, 0), c = WorldShots.clear(l, e, f, T.add(o).add(0, 1.3, 0)); double s = c.distanceTo(f) - .25 * Math.abs(i - 2.8) - (WorldShots.clear(l, e, c, at(38, gold)).distanceTo(at(38, gold)) > 1 ? 12 : 0) - (WorldShots.clear(l, e, c, at(39.3, gold)).distanceTo(at(39.3, gold)) > 1 ? 8 : 0); if (s > best) { best = s; low = c; } } }
            double q = (b - 37) / 3; pos = low.add(0, .3 * q, 0); look = T.add(0, 3, 0).lerp(at(b, gold), .42 + .12 * (1 - q)); WorldShots.fov = lerp(46, 86, ease(0, .85, q)); k = .8 + 3 * q;
        }
        Vec3 d = look.subtract(pos).normalize(); return new double[]{pos.x, pos.y, pos.z, Mth.wrapDegrees(Math.atan2(-d.x, d.z) / D + k * .6 * Math.sin(t * 61)), Mth.clamp(-Math.asin(Mth.clamp(d.y, -1, 1)) / D + k * .6 * Math.sin(t * 73), -89.9, 89.9)};
    }
    private static double big(double b) { return b < 34.5 ? 2.6 : b < 37 ? 1 : 1.7; }
    /** Who comes, at h (where he is seen from). The bomb nose first; the pot like a sled, its rider leaning into it. */
    private static Matrix4f ship(double b, Vector3f h, boolean gold) {
        double t = b * Score.BEAT; boolean near = b >= 34.5 && b < 37; Vec3 w = heading(b, gold); Vector3f d = new Vector3f((float) w.x, (float) w.y, (float) w.z), f = new Vector3f(d.x, 0, d.z); if (f.lengthSquared() < 1e-4f) f.set(0, 0, 1); f.normalize(); float yaw = (float) Math.atan2(f.x, f.z); Matrix4f m = new Matrix4f().translate(h).rotateY(yaw);
        double dive = Math.acos(Mth.clamp(d.dot(f), -1, 1)); if (gold) return m.rotateX((float) (dive * .55 + .22)).rotateZ((float) (.16 * Math.sin(t * 5))).scale((float) (big(b) * 1.15));
        return m.rotateX((float) (Math.PI / 2 + dive)).rotateY((float) (Math.PI + (near ? .25 * Math.sin(t * 4) : .5 * Math.sin(t * 3)))).scale((float) big(b)).translate(0, near ? -2.7f : -4.4f, 0);
    }
    static void effects(Stage s, double b, Vec3 c, boolean gold) {
        double t = b * Score.BEAT, z = big(b); WorldShots.daylight(s); Vec3 w = at(b, gold).subtract(c), g = T.subtract(c), hd = heading(b, gold); Vector3f h = new Vector3f((float) w.x, (float) w.y, (float) w.z), dir = new Vector3f((float) hd.x, (float) hd.y, (float) hd.z), back = new Vector3f(dir).negate(); boolean near = b >= 34.5 && b < 37; Matrix4f m = ship(b, h, gold);
        if (gold) {
            GoldMovie.pot(s, m, 1, 0); GoldMovie.rider(s, m, 1, .95, near ? -.12 : .05, 1, true).steam(s, 1); GoldMovie.spill(s, m, back, t, near ? 40 : 70, 14 * z, 1.35 * z); MoonMovie.engine(s, new Matrix4f(m).translate(0, -.6f, 0), 4, .7, t);
            Vector3f across = new Vector3f(dir).cross(0, 1, 0).normalize(); double grown = Math.max(ramp(32, 33.4, b), way(b) + .02); GoldMovie.Way r = u -> { Vec3 q = road(u, true).subtract(c); return new Vector3f((float) q.x, (float) (q.y - 1.4), (float) q.z); }; GoldMovie.rainbow(s, r, across, 0, Math.min(1, grown), 54, near ? 4.2 : 6.5, .8);
            if (grown >= 1) for (int k = 0; k < 7; k++) { double[] q = GoldMovie.BANDS[k]; double a = k / 7.0 * TAU + t * 1.6; s.puff(Stage.GLOW, g.x + Math.cos(a) * 2.6, g.y + .4, g.z + Math.sin(a) * 2.6, 2.4, q[0], q[1], q[2], .5, 0, 0, 0); }
        } else {
            s.draw("candybomb", m); ElfNuke.rider(s, m, b, .8, 1, .95); Vector3f tail = m.transformPosition(new Vector3f(0, -.6f, 0)); MoonMovie.engine(s, new Matrix4f(m).translate(0, .1f, 0), 7, 1, t);
            for (int i = 0; i < 110; i++) { double u = (Fx.r(i, 31) + t * 1.2) % 1; double[] q = i % 2 == 0 ? new double[]{1, .20, .22} : new double[]{1, 1, 1}; s.puff(Stage.SMOKE, tail.x + back.x * u * 26 * z + Fx.rr(i, 2) * z * (.3 + 1.3 * u), tail.y + back.y * u * 26 * z + Fx.rr(i, 3) * z * (.3 + 1.3 * u), tail.z + back.z * u * 26 * z + Fx.rr(i, 4) * z * (.3 + 1.3 * u), z * (.6 + 1.5 * u), q[0], q[1], q[2], .75 * (1 - u) * (near && u < .06 ? 0 : 1), Fx.r(i, 5), u, i); }
        }
        s.light0(h.x + (near ? 1.5 : 0), h.y + (near ? 2.2 : 0), h.z + (near ? 1.5 : 0), near ? 6 : 34, near ? 1.6 : 12, near ? 1.4 : 7, near ? 1.1 : 2.5); if (!near) s.puff(Stage.GLOW, h.x, h.y, h.z, z * 6, 1, gold ? .80 : .35, gold ? .30 : .25, .45, 0, 0, 0);
        double q = ramp(35, 40, b); for (int i = 0; i < 22; i++) { double a = i / 22.0 * TAU, r = lerp(13, 1.6, q); s.puff(Stage.SMOKE, g.x + Math.cos(a) * r * .6, g.y + .25, g.z + Math.sin(a) * r * .6, r * .55, .02, .02, .02, (gold ? .22 : .34) * q, Fx.r(i, 6), .5, i); }
        if (b > 38) { double v = b - 38; for (int i = 0; i < 50; i++) { double a = Fx.r(i, 7) * TAU, u = (Fx.r(i, 8) + t * 1.4) % 1, r = 2 + 15 * u; s.puff(Stage.SMOKE, g.x + Math.cos(a) * r, g.y + .4 + u, g.z + Math.sin(a) * r, .6 + 1.6 * u, .72, .63, .52, .4 * Math.min(1, v) * (1 - u), Fx.r(i, 9), u, i); } }
    }
    static void look(Stage s, double b) { s.bloom = .8f; s.vignette = .25f; s.grain = .03f; s.saturation = 1.12f; s.flashCol.set(1, .96f, .88f); s.flash = (float) (hit(32, 1.4, b) + .4 * hit(34.5, .3, b) + .4 * hit(37, .3, b) + .9 * in(39.3, 40, b)); s.split = b < 37 ? .003f : .008f; }
    /** The last words, and three, two, one. */
    static void words(GuiGraphics g, double f, double b, String cry, int rgb) {
        if (f < 32) return; CineClient.text(g, "INCOMING!", .2, .105, 0xFF4030, CineClient.show(f, 32.6, 34.4), b); CineClient.text(g, cry, .84, .10, rgb, CineClient.show(f, 34.7, 36.9), b); for (int k = 3; k > 0; k--) CineClient.text(g, String.valueOf(k), .80, .2, k == 1 ? 0xFF4030 : 0xFFFFFF, CineClient.show(f, 40 - k, 41 - k), b);
    }
}
