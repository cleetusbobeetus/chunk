package com.legendcinema.client;

import org.lwjgl.system.MemoryUtil;

import java.nio.ByteBuffer;

/** The player's body and armour as boxes with a skin on them, arms and legs in two halves so they bend. Faces +z, right hand at -x; 1 pixel = 1/16 m. */
final class SkinParts {
    private SkinParts() {}
    static final float PX = 1 / 16f;
    private static ByteBuffer v, ib; private static int q;

    static void build() {
        Meshes.item("sword", "textures/item/netherite_sword.png", 100);
        begin(); box(-4, 0, -4, 8, 8, 8, 0, 0, 64, 0, false, 0, 1); box(-4, 0, -4, 8, 8, 8, 32, 0, 64, .5f, false, 0, 1); end("skin_head");
        begin(); box(-4, 0, -2, 8, 12, 4, 16, 16, 64, 0, false, 0, 1); box(-4, 0, -2, 8, 12, 4, 16, 32, 64, .25f, false, 0, 1); end("skin_body");
        for (int slim = 0; slim < 2; slim++) for (int h = 0; h < 2; h++) {
            int w = slim == 1 ? 3 : 4; float a = h * .5f, b = a + .5f; String n = (h == 0 ? "skin_uarm" : "skin_farm") + (slim == 1 ? "_slim" : "");
            begin(); box(-w / 2f, 0, -2, w, 12, 4, 40, 16, 64, 0, false, a, b); box(-w / 2f, 0, -2, w, 12, 4, 40, 32, 64, .25f, false, a, b); end(n + "_r");
            begin(); box(-w / 2f, 0, -2, w, 12, 4, 32, 48, 64, 0, false, a, b); box(-w / 2f, 0, -2, w, 12, 4, 48, 48, 64, .25f, false, a, b); end(n + "_l");
        }
        for (int h = 0; h < 2; h++) {
            float a = h * .5f, b = a + .5f; String n = h == 0 ? "skin_uleg" : "skin_lleg";
            begin(); box(-2, 0, -2, 4, 12, 4, 0, 16, 64, 0, false, a, b); box(-2, 0, -2, 4, 12, 4, 0, 32, 64, .25f, false, a, b); end(n + "_r");
            begin(); box(-2, 0, -2, 4, 12, 4, 16, 48, 64, 0, false, a, b); box(-2, 0, -2, 4, 12, 4, 0, 48, 64, .25f, false, a, b); end(n + "_l");
            for (int s = 0; s < 2; s++) { String e = s == 0 ? "_r" : "_l";
                begin(); box(-2, 0, -2, 4, 12, 4, 40, 16, 32, 1f, s == 1, a, b); end((h == 0 ? "arm_uarm" : "arm_farm") + e);
                begin(); box(-2, 0, -2, 4, 12, 4, 0, 16, 32, .55f, s == 1, a, b); end((h == 0 ? "arm_uleg" : "arm_lleg") + e);
                begin(); box(-2, 0, -2, 4, 12, 4, 0, 16, 32, 1f, s == 1, a, b); end((h == 0 ? "boot_u" : "boot_l") + e); }
        }
        begin(); box(-4, 0, -4, 8, 8, 8, 0, 0, 32, 1f, false, 0, 1); box(-4, 0, -4, 8, 8, 8, 32, 0, 32, 1.45f, false, 0, 1); end("arm_head");
        begin(); box(-4, 0, -2, 8, 12, 4, 16, 16, 32, 1.02f, false, 0, 1); end("arm_body");
        begin(); box(-4, 0, -2, 8, 12, 4, 16, 16, 32, .52f, false, 0, 1); end("arm_waist");
    }
    private static void begin() { v = MemoryUtil.memAlloc(28 * 24 * 4); ib = MemoryUtil.memAlloc(36 * 4 * 4); q = 0; }
    private static void end(String name) { v.flip(); ib.flip(); Meshes.put(name, v, ib, true, q * 6); MemoryUtil.memFree(v); MemoryUtil.memFree(ib); }

    /** h0..h1: which part of the height, from the top. A half limb hangs down from its own origin. */
    private static void box(float x, float y, float z, int w, int h, int d, int u, int t, int th, float grow, boolean mirror, float h0, float h1) {
        boolean part = h1 - h0 < 1; float top = part ? 0 : h, bot = part ? -h * (h1 - h0) : 0; float x0 = x - grow, x1 = x + w + grow, y1 = top + (h0 == 0 ? grow : 0), y0 = bot - (h1 == 1 ? grow : 0), z0 = z - grow, z1 = z + d + grow, a = h * h0, b = h * h1;
        if (part) { y1 += h0 == 0 ? 0 : .02f; }
        float s0 = t + d + a, s1 = t + d + b;
        face(x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1, 0, 0, 1, u + d, s0, u + d + w, s1, th, mirror);
        face(x1, y0, z0, x0, y0, z0, x0, y1, z0, x1, y1, z0, 0, 0, -1, u + 2 * d + w, s0, u + 2 * d + 2 * w, s1, th, mirror);
        int rr = mirror ? u + d + w : u, ll = mirror ? u : u + d + w;
        face(x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0, -1, 0, 0, rr, s0, rr + d, s1, th, mirror);
        face(x1, y0, z1, x1, y0, z0, x1, y1, z0, x1, y1, z1, 1, 0, 0, ll, s0, ll + d, s1, th, mirror);
        face(x0, y1, z1, x1, y1, z1, x1, y1, z0, x0, y1, z0, 0, 1, 0, u + d, t, u + d + w, t + d, th, mirror);
        face(x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1, 0, -1, 0, u + d + w, t, u + d + 2 * w, t + d, th, mirror);
    }
    private static void face(float ax, float ay, float az, float bx, float by, float bz, float cx, float cy, float cz, float dx, float dy, float dz, int nx, int ny, int nz, float u0, float v0, float u1, float v1, int th, boolean mirror) {
        if (mirror) { float s = u0; u0 = u1; u1 = s; }
        float[][] P = {{ax, ay, az, u0, v1}, {bx, by, bz, u1, v1}, {cx, cy, cz, u1, v0}, {dx, dy, dz, u0, v0}};
        for (float[] p : P) { v.putFloat(p[0] * PX).putFloat(p[1] * PX).putFloat(p[2] * PX).putInt(0x2EFFFFFF).putFloat(p[3] / 64f).putFloat(p[4] / th).put((byte) (nx * 127)).put((byte) (ny * 127)).put((byte) (nz * 127)).put((byte) 0); }
        for (int k : new int[]{0, 1, 2, 0, 2, 3}) ib.putInt(q * 4 + k); q++;
    }
}
