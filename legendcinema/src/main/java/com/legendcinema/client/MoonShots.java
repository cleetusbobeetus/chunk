package com.legendcinema.client;

import com.legendcinema.Score;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import static com.legendcinema.client.K.*;

/** TO THE MOON's last act, beats 40-48, in the real world: he comes down on the player's own land, screaming all the way. */
final class MoonShots {
    private MoonShots() {}
    private static Vec3 T = Vec3.ZERO, S = Vec3.ZERO, low, out = new Vec3(0, 0, 1);
    static void begin(Vec3 target, Vec3 away) { T = target; out = away; low = null; S = T.add(out.scale(80)).add(0, 215, 0); }
    private static Vec3 at(double b) { return S.lerp(T, Math.pow(ramp(40, 48, b), 1.15)); }

    static double[] camera(double b, float partial) {
        Minecraft mc = Minecraft.getInstance(); Entity e = mc.player; Level l = mc.level; Vec3 p = e.getPosition(partial), pos, look; double t = b * Score.BEAT, k;
        if (b < 43) { double q = (b - 40) / 3; Vec3 back = WorldShots.rot(out.scale(-1), .9 - 1.4 * ease(0, 1, q)); pos = WorldShots.clear(l, e, p.add(0, 1.5, 0), p.add(back.scale(5.0 - q)).add(0, .7 + .3 * q, 0)); look = pos.add(p.add(0, 1.6, 0).subtract(pos).normalize().add(at(b).subtract(pos).normalize().scale(1.15)).normalize().scale(10)); WorldShots.fov = 84 - 8 * q; k = .5; }
        else if (b < 45) { double q = (b - 43) / 2; Matrix4f m = ship(b, new Vector3f()); Vector3f a = MoonMovie.at(m, 1.5 - .3 * q, 6.1 + .5 * q, 3.3 - .4 * q), o = MoonMovie.at(m, .35, 8.5 + .3 * q, 0); pos = at(b).add(a.x, a.y, a.z); look = at(b).add(o.x, o.y, o.z); WorldShots.fov = 62 + 4 * q; k = 1.2; }
        else {
            if (low == null) { low = T.add(0, 3, 0); double best = Double.NEGATIVE_INFINITY; for (int i = 0; i < 12; i++) { Vec3 o = WorldShots.rot(out, i / 12.0 * TAU).scale(19), f = T.add(0, 2.4, 0), c = WorldShots.clear(l, e, f, T.add(o).add(0, 1.3, 0)); double s = c.distanceTo(f) - .25 * Math.abs(i - 2.6); if (s > best) { best = s; low = c; } } }
            double q = (b - 45) / 3; pos = low.add(0, .3 * q, 0); look = T.add(0, 3, 0).lerp(at(b), .46 + .12 * (1 - q)); WorldShots.fov = 88 - 6 * q; k = .8 + 3 * q;
        }
        Vec3 d = look.subtract(pos).normalize(); return new double[]{pos.x, pos.y, pos.z, Mth.wrapDegrees(Math.atan2(-d.x, d.z) / D + k * .6 * Math.sin(t * 61)), Mth.clamp(-Math.asin(Mth.clamp(d.y, -1, 1)) / D + k * .6 * Math.sin(t * 73), -89.9, 89.9)};
    }
    /** Nose first at h, which is where he is seen from. */
    private static Matrix4f ship(double b, Vector3f h) { double t = b * Score.BEAT; boolean near = b >= 43 && b < 45; Vector3f d = new Vector3f((float) (T.x - S.x), (float) (T.y - S.y), (float) (T.z - S.z)).normalize(); return new Matrix4f().translate(h).rotate(new org.joml.Quaternionf().rotationTo(0, 1, 0, d.x, d.y, d.z)).rotateY((float) (near ? 2.2 + .15 * Math.sin(t * 5) : t * 2.2)).scale(near ? 1 : b < 43 ? 2.6f : 1.7f).translate(0, -10.6f, 0); }
    static void effects(Stage s, double b, Vec3 c) {
        double t = b * Score.BEAT; WorldShots.daylight(s); Vec3 w = at(b).subtract(c), g = T.subtract(c); Vector3f h = new Vector3f((float) w.x, (float) w.y, (float) w.z), dir = new Vector3f((float) (T.x - S.x), (float) (T.y - S.y), (float) (T.z - S.z)).normalize(); boolean near = b >= 43 && b < 45; double z = near ? 1 : b < 43 ? 2.6 : 1.7;
        Matrix4f m = ship(b, h); MoonMovie.ship(s, m); MoonMovie.rider(s, m, b, .6, .9, 1, "wide", .65);
        Vector3f tail = new Vector3f(h).sub(new Vector3f(dir).mul((float) (z * 3))); if (near) for (int i = 0; i < 90; i++) { double u = (Fx.r(i, 11) + t * 2.3) % 1, a = Fx.r(i, 12) * TAU, e = .5 + 1.5 * u; Vector3f q = m.transformPosition(new Vector3f((float) (Math.cos(a) * e), (float) (10.9 - u * 9), (float) (Math.sin(a) * e))); s.puff(Stage.FLAME, q.x, q.y, q.z, .5 + .8 * u, 1, .75, .45, (Math.sin(a) > .2 ? .10 : .5) * (1 - u), Fx.r(i, 13), u, i + t * 4); } else Fx.trail(s, tail, dir, 46, z * 2.3, 90, t, .5); s.puff(Stage.GLOW, h.x, h.y, h.z, z * (near ? 2.5 : 7), 1, .55, .2, near ? .22 : .75, 0, 0, 0); s.puff(Stage.GLOW, h.x, h.y, h.z, z * 2, 1, .9, .7, near ? .15 : .9, 0, 0, 0); s.light0(h.x, h.y, h.z, near ? 7 : 34, near ? 5 : 14, near ? 2.5 : 7, near ? .9 : 2.5);
        for (int i = 0; i < 12; i++) { Vector3f q = new Vector3f(h).sub(new Vector3f(dir).mul((float) (8 + 60 * Fx.r(i, 1)))); s.draw("shard" + i % 3, new Matrix4f().translate(q.x + (float) Fx.rr(i, 2) * 14, q.y, q.z + (float) Fx.rr(i, 3) * 14).rotateX((float) (t * 6 + i)).rotateY((float) (t * 4 + i)).scale((float) (.5 + 1.1 * Fx.r(i, 4)))).glass(); }     // pieces of the sky come with him
        // his shadow on the ground, getting smaller and darker, and the dust that is already running away
        double q = ramp(43, 48, b); for (int i = 0; i < 22; i++) { double a = i / 22.0 * TAU, r = lerp(13, 1.6, q); s.puff(Stage.SMOKE, g.x + Math.cos(a) * r * .6, g.y + .25, g.z + Math.sin(a) * r * .6, r * .55, .02, .02, .02, .34 * q, Fx.r(i, 6), .5, i); }
        if (b > 46) { double v = b - 46; for (int i = 0; i < 50; i++) { double a = Fx.r(i, 7) * TAU, u = (Fx.r(i, 8) + t * 1.4) % 1, r = 2 + 15 * u; s.puff(Stage.SMOKE, g.x + Math.cos(a) * r, g.y + .4 + u, g.z + Math.sin(a) * r, .6 + 1.6 * u, .72, .63, .52, .4 * Math.min(1, v) * (1 - u), Fx.r(i, 9), u, i); } }
    }
    static void look(Stage s, double b) { s.bloom = .8f; s.vignette = .25f; s.grain = .03f; s.saturation = 1.1f; s.flashCol.set(1, .96f, .88f); s.flash = (float) (hit(40, 1.4, b) + .5 * hit(43, .3, b) + .5 * hit(45, .3, b) + .9 * in(47.3, 48, b)); s.split = b < 43 ? .003f : .008f; if (b >= 43 && b < 45) s.glitch = (float) (.3 * hit(43, .6, b)); }
}
