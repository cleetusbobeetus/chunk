package com.legendcinema.client;

import net.minecraft.resources.ResourceLocation;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;

/** Everything one picture needs: where the camera is, the light, the models, the particles. A movie fills it anew for every frame. */
final class Stage {
    static final class Draw {
        final String mesh; final Matrix4f m; ResourceLocation skin; float r = 1, g = 1, b = 1, hot, glow, glint, gloss, hop; boolean shadow = true, glass, earth, firm;
        Draw(String mesh, Matrix4fc m) { this.mesh = mesh; this.m = new Matrix4f(m); }
        Draw tint(double r, double g, double b) { this.r = (float) r; this.g = (float) g; this.b = (float) b; return this; }
        /** glowing hot in the tint colour, 0..1 */
        Draw hot(double h) { hot = (float) h; return this; }
        Draw glow(double g) { glow = (float) g; return this; }
        Draw gloss(double g) { gloss = (float) g; return this; }
        Draw glint(double g) { glint = (float) g; return this; }
        Draw hop(double h) { hop = (float) h; return this; }
        Draw skin(ResourceLocation s) { skin = s; return this; }
        Draw noShadow() { shadow = false; return this; }
        Draw glass() { glass = true; shadow = false; return this; }
        /** The dome over the world: seconds since it was hit, how far it is cracked and how far it shows (m), how much it glimmers. */
        Draw firm(double age, double cracks, double shows, double glimmer) { firm = true; shadow = false; return tint(cracks, shows, glimmer).hot(age); }
        Draw earth() { earth = true; shadow = false; return this; }
    }
    static final int SMOKE = 0, GLOW = 1, SPARK = 2, RING = 3, FLAME = 4, SNOW = 5, BEAM = 6, SOLID = 7, FIREBALL = 8;
    static final int ROOM = 0, DAY = 1, SPACE = 2, NIGHT = 3, END = 4, CLIMB = 5;
    static final int MAX = 9000;

    final List<Draw> draws = new ArrayList<>();
    // camera
    final Vector3f cam = new Vector3f(), look = new Vector3f(); float fov = 50, roll, near = .05f, far = 600;
    final Vector3f right = new Vector3f(), up = new Vector3f(), fwd = new Vector3f();
    Matrix4f givenView, givenProj;               // the real world's camera
    // light
    final Vector3f sun = new Vector3f(.4f, .8f, .5f), sunCol = new Vector3f(), sky = new Vector3f(), ground = new Vector3f(), fog = new Vector3f(); float fogD, shadowDark = .85f, shadowR = 6; final Vector3f shadowAt = new Vector3f();
    final float[] l0 = new float[7], l1 = new float[7];     // x y z reach r g b
    int skyMode; float skyMix, moon = .16f, exposure = 1;
    // picture
    float bloom, vignette, grain, scan, glitch, flash, fade, night, split, saturation; final Vector3f flashCol = new Vector3f(1, 1, 1);
    double time; boolean world;
    // particles: x y z size | r g b a | seed age turn stretch
    final float[] p = new float[MAX * 16]; final int[] kind = new int[MAX]; int n;
    float shakeX, shakeY;

    void reset(double time) {
        draws.clear(); n = 0; this.time = time; world = false; givenView = givenProj = null; fov = 50; roll = 0; near = .05f; far = 600; sun.set(.4f, .8f, .5f).normalize(); sunCol.set(2.2f, 2.1f, 1.9f); sky.set(.42f, .5f, .62f); ground.set(.16f, .15f, .14f); fog.set(.5f, .6f, .75f); fogD = 0; shadowDark = .85f; shadowR = 6; shadowAt.set(0, 1, 0);
        l0[3] = l1[3] = 0; skyMode = ROOM; skyMix = 0; moon = .16f; exposure = 1; bloom = .8f; vignette = .5f; grain = .035f; scan = glitch = flash = fade = night = 0; split = .002f; saturation = 1.08f; flashCol.set(1, 1, 1); shakeX = shakeY = 0;
    }
    Draw draw(String mesh, Matrix4fc m) { Draw d = new Draw(mesh, m); draws.add(d); return d; }
    Draw draw(String mesh, double x, double y, double z, double ry, double s) { return draw(mesh, new Matrix4f().translate((float) x, (float) y, (float) z).rotateY((float) ry).scale((float) s)); }
    void light0(double x, double y, double z, double reach, double r, double g, double b) { set(l0, x, y, z, reach, r, g, b); }
    void light1(double x, double y, double z, double reach, double r, double g, double b) { set(l1, x, y, z, reach, r, g, b); }
    private static void set(float[] l, double... v) { for (int i = 0; i < 7; i++) l[i] = (float) v[i]; }
    void sun(double x, double y, double z) { sun.set((float) x, (float) y, (float) z).normalize(); }

    void view(double x, double y, double z, double tx, double ty, double tz, double fov) { cam.set((float) x, (float) y, (float) z); look.set((float) tx, (float) ty, (float) tz); this.fov = (float) fov; }
    /** Call once the camera is set: the particles need to know what faces it. */
    void aim() {
        float a = roll + shakeX * .012f; fwd.set(look).sub(cam).normalize(); if (Math.abs(fwd.y) > .9995f) fwd.x += .02f; right.set(fwd).cross(0, 1, 0).normalize(); up.set(right).cross(fwd).normalize();
        fwd.add(new Vector3f(right).mul(shakeX * .02f)).add(new Vector3f(up).mul(shakeY * .02f)).normalize(); right.set(fwd).cross(up).normalize(); up.set(right).cross(fwd);
        if (a != 0) { right.rotateAxis(a, fwd.x, fwd.y, fwd.z); up.rotateAxis(a, fwd.x, fwd.y, fwd.z); }
    }
    void shake(double amount) { shakeX += (float) (amount * (Math.sin(time * 71) + .6 * Math.sin(time * 113 + 1))); shakeY += (float) (amount * (Math.sin(time * 83 + 2) + .6 * Math.sin(time * 127))); }

    void puff(int k, double x, double y, double z, double size, double r, double g, double b, double a, double seed, double age, double turn) { puff(k, x, y, z, size, r, g, b, a, seed, age, turn, 1); }
    void puff(int k, double x, double y, double z, double size, double r, double g, double b, double a, double seed, double age, double turn, double stretch) {
        if (n >= MAX || a <= .003 || size <= 0) return; int o = n * 16; kind[n++] = k; p[o] = (float) x; p[o + 1] = (float) y; p[o + 2] = (float) z; p[o + 3] = (float) size; p[o + 4] = (float) r; p[o + 5] = (float) g; p[o + 6] = (float) b; p[o + 7] = (float) Math.min(1, a); p[o + 8] = (float) seed; p[o + 9] = (float) Math.max(0, Math.min(1, age)); p[o + 10] = (float) turn; p[o + 11] = (float) stretch; p[o + 12] = 0;
    }
    /** A ribbon of light from one point to another. */
    void beam(double x, double y, double z, double x2, double y2, double z2, double width, double r, double g, double b, double a) {
        if (n >= MAX || a <= .003) return; int o = n * 16; kind[n++] = BEAM; p[o] = (float) x; p[o + 1] = (float) y; p[o + 2] = (float) z; p[o + 3] = (float) width; p[o + 4] = (float) r; p[o + 5] = (float) g; p[o + 6] = (float) b; p[o + 7] = (float) Math.min(1, a); p[o + 8] = .5f; p[o + 9] = 0; p[o + 12] = 1; p[o + 13] = (float) x2; p[o + 14] = (float) y2; p[o + 15] = (float) z2;
    }
    /** A painted ribbon from one point to another: it covers what is behind it. */
    void ribbon(double x, double y, double z, double x2, double y2, double z2, double width, double r, double g, double b, double a) { if (n >= MAX || a <= .003) return; beam(x, y, z, x2, y2, z2, width, r, g, b, a); int o = (n - 1) * 16; kind[n - 1] = SOLID; p[o + 8] = .99f; }
    /** A flat piece of paper turning in the air. */
    void paper(double x, double y, double z, double size, double r, double g, double b, double a, double seed, double spin) {
        if (n >= MAX || a <= .003) return; int o = n * 16; kind[n++] = SOLID; p[o] = (float) x; p[o + 1] = (float) y; p[o + 2] = (float) z; p[o + 3] = (float) size; p[o + 4] = (float) r; p[o + 5] = (float) g; p[o + 6] = (float) b; p[o + 7] = (float) a; p[o + 8] = (float) seed; p[o + 9] = 0; p[o + 10] = (float) spin; p[o + 12] = 2;
    }
}
