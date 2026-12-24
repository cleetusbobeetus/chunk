package com.legendcinema.client;

import com.legendcinema.LegendCinema;
import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import org.lwjgl.system.MemoryUtil;

import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.zip.GZIPInputStream;

/** The models. They are unpacked on their own thread when the game starts and handed to the graphics card one per frame, so a movie never waits for them. */
final class Meshes {
    private Meshes() {}
    record Mesh(GpuBuffer vb, GpuBuffer ib, VertexFormat.IndexType type, int count) {}
    private record Raw(String name, ByteBuffer v, ByteBuffer i, boolean big, int count) {}
    private static final Map<String, Mesh> MESHES = new HashMap<>();
    private static final ConcurrentLinkedQueue<Raw> READY = new ConcurrentLinkedQueue<>();
    private static volatile boolean loading, loaded;
    private static boolean skins;

    static void start() {
        if (loading) return; loading = true;
        Thread t = new Thread(() -> {
            try (InputStream in = open("index.txt")) {
                for (String n : new String(in.readAllBytes(), StandardCharsets.UTF_8).split("\\s+")) if (!n.isBlank() && !n.equals("index.txt")) READY.add(read(n));
                for (Elf.Body b : new Elf.Body[]{Elf.ELF, Elf.LEP}) try (InputStream e = new GZIPInputStream(open(b.name + ".elf"), 65536)) { b.read(e.readAllBytes()); }
            } catch (Throwable e) { LegendCinema.LOG.error("[LegendCinema] a model could not be read", e); }
            loaded = true;
        }, "LegendCinema models");
        t.setDaemon(true); t.setPriority(Thread.MIN_PRIORITY); t.start();
    }
    private static InputStream open(String f) { InputStream in = Meshes.class.getResourceAsStream("/assets/legendcinema/mesh/" + f); if (in == null) throw new IllegalStateException("missing " + f); return in; }
    /** The packed models (assets-src/lcm.mjs): every number is a step from the one before, one plane per byte. */
    private static Raw read(String name) throws Exception {
        byte[] b; try (InputStream in = new GZIPInputStream(open(name + ".lcm"), 65536)) { b = in.readAllBytes(); }
        ByteBuffer s = ByteBuffer.wrap(b).order(ByteOrder.LITTLE_ENDIAN); if (s.getInt() != 0x324D434C) throw new IllegalStateException(name + " is not a packed model"); int nv = s.getInt(), ni = s.getInt(); float[] lo = new float[3], ex = new float[3];
        for (int k = 0; k < 3; k++) lo[k] = s.getFloat(); for (int k = 0; k < 3; k++) ex[k] = s.getFloat();
        ByteBuffer v = MemoryUtil.memAlloc(nv * 20); int[] p = new int[3]; byte[] c = new byte[7];
        for (int i = 0; i < nv; i++) {
            for (int k = 0; k < 3; k++) { int z = b[36 + k * nv + i] & 255 | (b[36 + (k + 3) * nv + i] & 255) << 8; p[k] = p[k] + (z >> 1 ^ -(z & 1)) & 0xFFFF; v.putFloat(lo[k] + p[k] / 65535f * ex[k]); }
            for (int k = 0; k < 7; k++) c[k] += b[36 + (6 + k) * nv + i]; v.put(c, 3, 4).put(c, 0, 3).put((byte) 0);
        }
        boolean big = nv > 65535; int planes = big ? 4 : 2, q = 36 + nv * 13, top = 0; ByteBuffer ib = MemoryUtil.memAlloc(ni * planes);
        for (int i = 0; i < ni; i++) { int d = 0; for (int k = 0; k < planes; k++) d |= (b[q + k * ni + i] & 255) << 8 * k; int j = top - d; if (j == top) top++; if (big) ib.putInt(j); else ib.putShort((short) j); }
        return new Raw(name, v.flip(), ib.flip(), big, ni);
    }
    /** Once a frame; {@code all}: a movie is about to start, so finish now. */
    static void upload(boolean all) {
        do { Raw r = READY.poll(); if (r == null) { if (!all || loaded) break; Thread.onSpinWait(); continue; } put(r.name, r.v, r.i, r.big, r.count); MemoryUtil.memFree(r.v); MemoryUtil.memFree(r.i); } while (all);
        if (!skins && Minecraft.getInstance().level != null) { skins = true; SkinParts.build(); }
    }
    static void put(String name, ByteBuffer v, ByteBuffer i, boolean big, int count) {
        Mesh old = MESHES.put(name, new Mesh(RenderSystem.getDevice().createBuffer(() -> "cinema " + name, GpuBuffer.USAGE_VERTEX, v), RenderSystem.getDevice().createBuffer(() -> "cinema " + name + " index", GpuBuffer.USAGE_INDEX, i), big ? VertexFormat.IndexType.INT : VertexFormat.IndexType.SHORT, count));
        if (old != null) { old.vb.close(); old.ib.close(); }
    }
    /** A mesh somebody else keeps (the elf, whose points move). */
    static void use(String name, Mesh m) { MESHES.put(name, m); }
    static boolean ready() { return loaded && READY.isEmpty(); }
    static Mesh get(String name) { return MESHES.get(name); }

    /** An item's picture as a solid thing: every pixel a little block. Its handle's end is the origin and it points up (+y), one metre long. */
    static boolean item(String name, String texture, int glint) { return item(name, texture, glint, .62f); }
    /** deep: half its thickness in pixels; 8 makes a block of a block's picture. */
    static boolean item(String name, String texture, int glint, float deep) {
        try (InputStream in = Minecraft.getInstance().getResourceManager().open(ResourceLocation.withDefaultNamespace(texture)); NativeImage im = NativeImage.read(in)) {
            int n = im.getWidth(), cap = n * n * 24; ByteBuffer v = MemoryUtil.memAlloc(cap * 20), ib = MemoryUtil.memAlloc(n * n * 36 * 4); int q = 0; float s = (float) (1 / (n * Math.sqrt(2))), c = (float) Math.sqrt(.5);
            int[][] F = {{0, 0, 1}, {0, 0, -1}, {1, 0, 0}, {-1, 0, 0}, {0, 1, 0}, {0, -1, 0}};
            for (int x = 0; x < n; x++) for (int y = 0; y < n; y++) {
                int p = im.getPixel(x, y); if ((p >>> 24) < 128) continue; int r = p >> 16 & 255, g = p >> 8 & 255, b = p & 255;
                for (int[] f : F) {
                    if (f[2] == 0) { int xx = x + f[0], yy = y - f[1]; if (xx >= 0 && yy >= 0 && xx < n && yy < n && (im.getPixel(xx, yy) >>> 24) >= 128) continue; }
                    float[] u = f[2] != 0 ? new float[]{1, 0, 0} : f[0] != 0 ? new float[]{0, 1, 0} : new float[]{1, 0, 0}, w = f[2] != 0 ? new float[]{0, 1, 0} : new float[]{0, 0, 1};
                    int[][] E = {{-1, -1}, {1, -1}, {1, 1}, {-1, 1}};
                    for (int[] e : E) {
                        float px = x + .5f + (f[0] + u[0] * e[0] + w[0] * e[1]) * .5f, py = n - y - .5f + (f[1] + u[1] * e[0] + w[1] * e[1]) * .5f, pz = (f[2] + u[2] * e[0] + w[2] * e[1]) * deep;
                        v.putFloat((px - py) * c * s).putFloat((px + py) * c * s).putFloat(pz * s * 1.1f); float k = f[2] != 0 ? 1 : .72f; v.put((byte) (r * k)).put((byte) (g * k)).put((byte) (b * k)).put((byte) glint);
                        v.put((byte) ((f[0] - f[1]) * c * 127)).put((byte) ((f[0] + f[1]) * c * 127)).put((byte) (f[2] * 127)).put((byte) 0);
                    }
                    for (int k : new int[]{0, 1, 2, 0, 2, 3}) ib.putInt(q * 4 + k); q++;
                }
            }
            v.flip(); ib.flip(); put(name, v, ib, true, q * 6); MemoryUtil.memFree(v); MemoryUtil.memFree(ib); return true;
        } catch (Exception e) { LegendCinema.LOG.warn("[LegendCinema] no {} model: {}", name, e.toString()); return false; }
    }
}
