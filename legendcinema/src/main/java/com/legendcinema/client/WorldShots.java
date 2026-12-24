package com.legendcinema.client;

import com.legendcinema.Score;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import static com.legendcinema.client.K.*;

/** The nuke's last act, beats 28-40, filmed in the real world: round the player, from the warhead's own camera, and from the grass at the target. */
final class WorldShots {
    private WorldShots() {}
    static double fov = 60; private static Vec3 T = Vec3.ZERO, S = Vec3.ZERO, low, out = new Vec3(0, 0, 1);

    static void begin(Vec3 target) {
        T = target; low = null; Entity p = Minecraft.getInstance().player; Vec3 d = target.subtract(p.position()).multiply(1, 0, 1); if (d.length() < 3) d = p.getLookAngle().multiply(1, 0, 1); if (d.length() < .01) d = new Vec3(0, 0, 1); out = d.normalize(); MoonShots.begin(T, out); LittleShots.begin(T, out); S = T.add(out.scale(150)).add(0, 150, 0);
    }
    private static Vec3 ball(double b) { double u = Math.pow(ramp(28, 40, b), 1.12); return S.lerp(T, u); }
    static Vec3 clear(Level l, Entity e, Vec3 from, Vec3 to) { HitResult h = l.clip(new ClipContext(from, to, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, e)); if (h.getType() == HitResult.Type.MISS) return to; Vec3 d = to.subtract(from); double k = Math.max(.15, h.getLocation().distanceTo(from) - .35) / d.length(); return from.add(d.scale(k)); }

    static double[] camera(double b, float partial) {
        Minecraft mc = Minecraft.getInstance(); Entity e = mc.player; Level l = mc.level; Vec3 p = e.getPosition(partial), pos, look; double t = b * Score.BEAT;
        if (b < 32) {
            double q = (b - 28) / 4, a = (-1.05 + 1.5 * ease(0, 1, q)); Vec3 back = rot(out.scale(-1), a); pos = p.add(back.scale(5.2 - 1.2 * q)).add(0, .9 + .5 * q, 0); pos = clear(l, e, p.add(0, 1.5, 0), pos);
            look = pos.add(p.add(0, 1.6, 0).subtract(pos).normalize().add(ball(b).subtract(pos).normalize()).normalize().scale(10)); fov = 82 - 8 * q;
        } else if (b < 36) { Vec3 d = T.subtract(S).normalize(); pos = ball(Math.min(b, 35.95)).add(d.scale(2.2)); look = T; fov = lerp(64, 46, (b - 32) / 4) - 4 * beat(b); }
        else {
            if (low == null) { low = T.add(0, 3, 0); double best = Double.NEGATIVE_INFINITY; for (int i = 0; i < 12; i++) { Vec3 o = rot(out, i / 12.0 * TAU).scale(17), f = T.add(0, 2.4, 0), c = clear(l, e, f, T.add(o).add(0, 1.4, 0)); double s = c.distanceTo(f) - .25 * Math.abs(i - 3.3); if (s > best) { best = s; low = c; } } }
            double q = (b - 36) / 4; pos = low.add(0, .3 * q, 0); look = T.add(0, 3, 0).lerp(ball(b), .16 + .2 * q); fov = 84 - 8 * q;
        }
        double k = b < 32 ? .5 : b < 36 ? .9 : .8 + 2.4 * (b - 36) / 4; Vec3 d = look.subtract(pos).normalize();
        return new double[]{pos.x, pos.y, pos.z, Mth.wrapDegrees(Math.atan2(-d.x, d.z) / D + k * .6 * Math.sin(t * 61)), Mth.clamp(-Math.asin(Mth.clamp(d.y, -1, 1)) / D + k * .6 * Math.sin(t * 73), -89.9, 89.9)};
    }
    static Vec3 rot(Vec3 v, double a) { double c = Math.cos(a), s = Math.sin(a); return new Vec3(v.x * c - v.z * s, v.y, v.x * s + v.z * c); }

    static void daylight(Stage s) { Level l = Minecraft.getInstance().level; double k = l.dimensionType().hasSkyLight() ? clamp(Math.cos(l.getSunAngle(1)) * 2 + .35) : .5; s.sun(.4, .8, .35); s.sunCol.set(2.2f, 2.0f, 1.7f).mul((float) (.25 + .75 * k)); s.sky.set(.42f, .5f, .62f).mul((float) (.3 + .7 * k)); }
    static void effects(Stage s, double b, Vec3 c) {
        double t = b * Score.BEAT; daylight(s); Vec3 w = ball(b).subtract(c), g = T.subtract(c); Vector3f h = new Vector3f((float) w.x, (float) w.y, (float) w.z), dir = new Vector3f((float) (T.x - S.x), (float) (T.y - S.y), (float) (T.z - S.z)).normalize(); boolean own = b >= 32 && b < 36;
        if (!own) { double z = b < 32 ? 2.6 : 1.9; NukeMovie.nose(s, new Vector3f(h).add(new Vector3f(dir).mul((float) (z * 1.6))), dir, z * .30, t, .25); Fx.trail(s, h, dir, 34, z * 1.35, 80, t, .4); s.puff(Stage.GLOW, h.x, h.y, h.z, z * 6, 1, .55, .2, .8, 0, 0, 0); s.puff(Stage.GLOW, h.x, h.y, h.z, z * 2, 1, .9, .7, .9, 0, 0, 0); s.light0(h.x, h.y, h.z, 30, 14, 7, 2.5); }
        // the cannon in orbit marks the spot
        double on = ease(28.5, 29, b), z = (.16 + .34 * ease(29, 39, b)) * (1 + .3 * beat(b * 2)); if (!own) { s.beam(g.x, g.y - .5, g.z, g.x + 8, g.y + 420, g.z + 8, z * 3.2, 1, .10, .06, .8 * on); }
        for (int k = 0; k < 3; k++) { double q = (b * .5 + k / 3.0) % 1; for (int i = 0; i < 40; i++) { double a = i / 40.0 * TAU + b, r = 9 * (1 - q) + .4; s.puff(Stage.SPARK, g.x + Math.cos(a) * r, g.y + .25, g.z + Math.sin(a) * r, .20, 1, .2, .12, on * q, 0, 0, 0); } }
        s.puff(Stage.GLOW, g.x, g.y + .3, g.z, 2.6 + beat(b), 1, .2, .1, .9 * on, 0, 0, 0); Fx.sparks(s, g.x, g.y + .2, g.z, (b * Score.BEAT * 2) % 1, 30, 7, 1, .10, 1, .5, .2, (int) (b * Score.BEAT * 2));
    }
    static void look(Stage s, double b) {
        s.bloom = .75f; s.vignette = .22f; s.grain = .03f; s.saturation = 1.08f; s.flashCol.set(1, .96f, .88f);
        if (b < 32) s.flash = (float) (hit(28, 1.4, b)); else if (b < 36) { s.night = 1; s.scan = .22f; s.glitch = (float) (.8 * hit(32, .8, b) + .5 * hit(35.4, 2, b) * (b > 35.4 ? 1 : 0)); s.grain = .06f; }
        else { s.flash = (float) (.5 * hit(36, .3, b) + .9 * in(39.3, 40, b)); s.split = .008f; }
    }
    static void words(GuiGraphics g, double f, double b) {
        int w = g.guiWidth(), h = g.guiHeight(), col = (int) (h * 9 / 16.0), x0 = (w - col) / 2, cx = w / 2, cy = h / 2;
        CineClient.text(g, "INCOMING!", .2, .105, 0xFF4030, CineClient.show(f, 28.8, 31.9), b);
        if (f >= 32 && f < 36) {
            int c = 0xE0B8FFD8, r = (int) (h * (.13 - .05 * (f - 32) / 4)), o = Math.max(1, h / 360); g.fill(cx - r, cy - o, cx - r / 3, cy + o, c); g.fill(cx + r / 3, cy - o, cx + r, cy + o, c); g.fill(cx - o, cy - r, cx + o, cy - r / 3, c); g.fill(cx - o, cy + r / 3, cx + o, cy + r, c);
            int m = (int) (h * .10), l = h / 26; int[][] q = {{x0 + m / 3, m, 1, 1}, {x0 + col - m / 3, m, -1, 1}, {x0 + m / 3, h - m, 1, -1}, {x0 + col - m / 3, h - m, -1, -1}}; for (int[] p : q) { g.fill(Math.min(p[0], p[0] + p[2] * l), p[1] - o, Math.max(p[0], p[0] + p[2] * l), p[1] + o, c); g.fill(p[0] - o, Math.min(p[1], p[1] + p[3] * l), p[0] + o, Math.max(p[1], p[1] + p[3] * l), c); }
            CineClient.text(g, "NUKE CAM", .17, .04, 0xB8FFD8, 1, 0.5); CineClient.text(g, String.format("ALT %04d M", Math.max(0, (int) (ball(f).y - T.y))), .80, .045, 0xB8FFD8, 1, .5); CineClient.text(g, "TARGET LOCKED", .86, .04, ((int) (f * 4) & 1) == 0 ? 0xFF6A50 : 0xB8FFD8, CineClient.show(f, 33, 36), .5);
        }
        for (int k = 3; k > 0; k--) CineClient.text(g, String.valueOf(k), .24, .22, k == 1 ? 0xFF4030 : 0xFFFFFF, CineClient.show(f, 40 - k, 41 - k), b);
    }
}
