package com.chunkchange.effects.nuke;

import com.chunkchange.effects.fx.Fx;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;

import java.util.concurrent.ThreadLocalRandom;

/** NukeStrike's particle mushroom cloud: rising stem, rolling toroidal cap, condensation ring, base surge. */
final class MushroomCloud {
    private static final int HOT = Fx.rgb(255, 120, 25), WARM = Fx.rgb(230, 70, 20),
            ASH = Fx.rgb(78, 72, 68), DUST = Fx.rgb(125, 112, 98), WHITE = Fx.rgb(245, 245, 250);

    private final ServerLevel w;
    private final Vec3 c;
    private final int r, duration;
    private final double height;
    private int t;

    MushroomCloud(ServerLevel w, Vec3 center, int radius, int duration) {
        this.w = w;
        this.c = center;
        this.r = radius;
        this.duration = duration;
        this.height = Math.max(60, radius * 1.8);
    }

    boolean done() { return t >= duration; }

    void tick() {
        if (t++ >= duration) return;
        ThreadLocalRandom rnd = ThreadLocalRandom.current();
        double p = Math.min(1.0, t / 90.0);
        double e = 1 - Math.pow(1 - p, 3);          // ease-out rise
        double cool = Math.min(1.0, t / 140.0);     // hot orange -> ash grey
        double groundY = c.y;
        double capY = groundY + 8 + height * e;
        double ringR = r * 0.42 * (0.3 + 0.7 * e) + 4;
        double tubeR = r * 0.20 * (0.3 + 0.7 * e) + 3;

        double stemR = r * 0.10 + 2;   // stem
        for (double y = groundY; y < capY - tubeR * 0.5; y += 2.5) {
            if (rnd.nextDouble() > 0.75) continue;
            double h = (y - groundY) / height;
            double spread = stemR * (0.6 + 0.6 * h);
            int col = Fx.lerpRgb(Fx.lerpRgb(HOT, WARM, h), ASH, Math.min(1, cool + h * 0.4));
            dust(c.x, y, c.z, col, 3, spread * 0.5, 1.2, spread * 0.5);
        }
        for (int i = 0; i < 80; i++) {   // cap: rolling torus, hot underside
            double th = rnd.nextDouble(Math.PI * 2), ph = rnd.nextDouble(Math.PI * 2);
            double ring = ringR + tubeR * Math.cos(ph);
            boolean underside = Math.sin(ph) < -0.2 || Math.cos(ph) < -0.3;
            int col = underside ? Fx.lerpRgb(HOT, ASH, cool * 0.8) : Fx.lerpRgb(WARM, ASH, Math.min(1, cool + 0.35));
            dust(c.x + ring * Math.cos(th), capY + tubeR * Math.sin(ph) * 0.75, c.z + ring * Math.sin(th), col, 1, 0.6, 0.6, 0.6);
        }
        for (int i = 0; i < 25; i++) {   // dome on top of the cap
            double th = rnd.nextDouble(Math.PI * 2), rr = Math.sqrt(rnd.nextDouble()) * ringR;
            dust(c.x + rr * Math.cos(th), capY + tubeR * 0.8, c.z + rr * Math.sin(th), Fx.lerpRgb(WARM, ASH, Math.min(1, cool + 0.5)), 1, 0.8, 0.5, 0.8);
        }
        if (rnd.nextDouble() < 0.5) {
            Fx.particles(w, ParticleTypes.CAMPFIRE_SIGNAL_SMOKE, c.x, capY + tubeR, c.z, 4, ringR * 0.5, 1, ringR * 0.5, 0.02);
        }
        if (t < 60) {   // fireball churning inside the cap
            Fx.particles(w, ParticleTypes.FLAME, c.x, capY, c.z, 30, tubeR, tubeR * 0.6, tubeR, 0.06);
            Fx.particles(w, ParticleTypes.LAVA, c.x, capY, c.z, 4, tubeR, tubeR * 0.5, tubeR, 0);
        }
        if (t > 25 && t < 75) {   // condensation (Wilson) ring
            double k = (t - 25) / 50.0, wr = r * 0.3 + ringR * 1.5 * k, wy = groundY + height * 0.45 * e;
            for (int i = 0; i < 40; i++) {
                double a = rnd.nextDouble(Math.PI * 2);
                dust(c.x + Math.cos(a) * wr, wy, c.z + Math.sin(a) * wr, WHITE, 1, 0.8, 0.3, 0.8);
            }
        }
        if (t < 90) {   // base surge rolling outward
            double sr = r * 0.4 + r * 1.8 * (t / 90.0);
            for (int i = 0; i < 50; i++) {
                double a = rnd.nextDouble(Math.PI * 2);
                dust(c.x + Math.cos(a) * sr, groundY + 1.5, c.z + Math.sin(a) * sr, DUST, 1, 1.2, 0.8, 1.2);
            }
        }
        if (rnd.nextDouble() < 0.6) Fx.particles(w, ParticleTypes.LAVA, c, 6, r * 0.3, 2, r * 0.3, 0);   // embers
    }

    private void dust(double x, double y, double z, int rgb, int count, double ox, double oy, double oz) {
        Fx.particles(w, Fx.dust(rgb, 4f), x, y, z, count, ox, oy, oz, 0);
    }
}
