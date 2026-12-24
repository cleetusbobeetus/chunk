package com.legendcinema.client;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.resources.ResourceLocation;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.lwjgl.system.MemoryUtil;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;

/**
 * THE ELF, and THE LEPRECHAUN on the same bones: Candy Factory Legends' elf (assets-src/pack_elf.py), 1.1 m, facing +z, his right hand at -x. He has real bones: say where he floats and where
 * his hands are (in the world) and the arms find their way. Angles in degrees. `at` is the middle of his body, so he turns about his belt, as something that floats does.
 */
final class Elf {
    private static final int J = 18, HIPS = 1, SPINE = 2, CHEST = 3, NECK = 4, HEAD = 5, ARM_L = 6, ARM_R = 9, LEG_L = 12, LEG_R = 15;
    private static final int[] PARENT = {-1, 0, 1, 2, 3, 4, 3, 6, 7, 3, 9, 10, 1, 12, 13, 1, 15, 16};
    private static final float[][] REST = {{0, 0, 0}, {0, .245f, 0}, {0, .377f, 0}, {0, .466f, 0}, {0, .486f, 0}, {0, .516f, 0}, {.124f, .456f, 0}, {.241f, .456f, 0}, {.341f, .456f, 0}, {-.124f, .456f, 0}, {-.241f, .456f, 0}, {-.341f, .456f, 0}, {.095f, .245f, 0}, {.095f, .148f, 0}, {.095f, .054f, 0}, {-.095f, .245f, 0}, {-.095f, .148f, 0}, {-.095f, .054f, 0}};
    private static final float UPPER = .117f, LOWER = .148f, LIP = .574f;     // the hand holds things in its palm, not in its wrist
    /** Whose skin the bones move. */
    static final class Body {
    final String name; final ResourceLocation skin; Body(String n) { name = n; skin = CineClient.id("textures/" + n + ".png"); }
    private float[] pos, nor, uv; private byte[] brows, cheeks; private int[] joint; private float[] weight; private short[] index; private ByteBuffer mouthV, mouthI; private int mouthN;
    private final GpuBuffer[] RING = new GpuBuffer[4]; private GpuBuffer ib; private ByteBuffer out; private int turn;

    /** On the loader's own thread. */
    void read(byte[] file) {
        ByteBuffer s = ByteBuffer.wrap(file).order(ByteOrder.LITTLE_ENDIAN); s.getInt(); int n = s.getInt(), m = s.getInt(); float[] p = new float[n * 3], q = new float[n * 3], t = new float[n * 2], w = new float[n * 4]; byte[] br = new byte[n]; int[] jo = new int[n * 4];
        for (int i = 0; i < n; i++) { for (int k = 0; k < 3; k++) p[i * 3 + k] = s.getFloat(); for (int k = 0; k < 3; k++) q[i * 3 + k] = s.get() / 127f; br[i] = s.get(); for (int k = 0; k < 2; k++) t[i * 2 + k] = (s.getShort() & 0xFFFF) / 65535f; for (int k = 0; k < 4; k++) jo[i * 4 + k] = s.get(); for (int k = 0; k < 4; k++) w[i * 4 + k] = (s.get() & 255) / 255f; }
        short[] ix = new short[m]; for (int i = 0; i < m; i++) ix[i] = s.getShort();
        nor = q; uv = t; weight = w; brows = br; cheeks = new byte[n]; for (int i = 0; i < n; i++) { float hw = 0; for (int k = 0; k < 4; k++) if (jo[i * 4 + k] == HEAD) hw += w[i * 4 + k]; float y = p[i * 3 + 1]; cheeks[i] = (byte) (hw > .5f ? 127 * K.ease(.44, .56, y) * (1 - K.ease(.76, .84, y)) : 0); } joint = jo; index = ix; mouth(p); pos = p;
    }
    /** An open mouth that lies on his face: a dark D with teeth above and a tongue below. */
    private void mouth(float[] p) {
        int U = 18, V = 10; float[][] g = new float[(U + 1) * (V + 1)][]; for (int i = 0; i <= U; i++) for (int j = 0; j <= V; j++) { double u = i * 2.0 / U - 1, c = 1 - u * u; float x = (float) (.056 * u), y = (float) (LIP - .014 * c - .074 * Math.pow(c, .62) * j / V); g[i * (V + 1) + j] = new float[]{x, y, front(p, x, y) + .003f}; }
        mouthV = MemoryUtil.memAlloc(U * V * 4 * 20); mouthI = MemoryUtil.memAlloc(U * V * 24); int q = 0;
        for (int i = 0; i < U; i++) for (int j = 0; j < V; j++) { double u = (i + .5) * 2 / U - 1, v = (j + .5) / V; int col = v < .22 && Math.abs(u) < .86 ? 0x46F2F6F8 : v > .62 && Math.abs(u) < .62 ? 0x466A60E0 : 0x28160A48;
            for (int[] e : new int[][]{{0, 0}, {1, 0}, {1, 1}, {0, 1}}) { float[] a = g[(i + e[0]) * (V + 1) + j + e[1]]; mouthV.putFloat(a[0]).putFloat(a[1]).putFloat(a[2]).putInt(col).put((byte) 0).put((byte) 20).put((byte) 125).put((byte) 0); } for (int k : new int[]{0, 1, 2, 0, 2, 3}) mouthI.putInt(q * 4 + k); q++; }
        mouthV.flip(); mouthI.flip(); mouthN = q * 6;
    }
    /** How far forward his face is here. */
    private float front(float[] p, float x, float y) {
        float best = .2f; for (int i = 0; i < index.length; i += 3) { int a = (index[i] & 0xFFFF) * 3, b = (index[i + 1] & 0xFFFF) * 3, c = (index[i + 2] & 0xFFFF) * 3; float d = (p[b + 1] - p[c + 1]) * (p[a] - p[c]) + (p[c] - p[b]) * (p[a + 1] - p[c + 1]); if (Math.abs(d) < 1e-9) continue; float u = ((p[b + 1] - p[c + 1]) * (x - p[c]) + (p[c] - p[b]) * (y - p[c + 1])) / d, v = ((p[c + 1] - p[a + 1]) * (x - p[c]) + (p[a] - p[c]) * (y - p[c + 1])) / d; if (u < 0 || v < 0 || u + v > 1) continue; best = Math.max(best, u * p[a + 2] + v * p[b + 2] + (1 - u - v) * p[c + 2]); } return best;
    }
    /** On the render thread, before a movie with him begins. */
    boolean ready() {
        if (ib != null) return true; if (pos == null) return false; ByteBuffer b = MemoryUtil.memAlloc(index.length * 2); for (short s : index) b.putShort(s); b.flip(); ib = RenderSystem.getDevice().createBuffer(() -> "cinema " + name + " index", GpuBuffer.USAGE_INDEX, b); MemoryUtil.memFree(b);
        out = MemoryUtil.memAlloc(pos.length / 3 * 28); for (int i = 0; i < RING.length; i++) RING[i] = RenderSystem.getDevice().createBuffer(() -> "cinema " + name, GpuBuffer.USAGE_VERTEX | GpuBuffer.USAGE_COPY_DST, out.capacity());
        Meshes.put(name + "_mouth", mouthV, mouthI, true, mouthN); MemoryUtil.memFree(mouthV); MemoryUtil.memFree(mouthI); mouthV = mouthI = null; net.minecraft.client.Minecraft.getInstance().getTextureManager().getTexture(skin); return true;
    }
    }
    static final Body ELF = new Body("elf"), LEP = new Body("leprechaun"); final Body who;

    // ------------------------------------------------------------------ how he floats now
    final Vector3f at = new Vector3f(); double yaw, pitch, roll, scale = 1.35, lean, twist, hy, hp, hr, legL = 14, kneeL = 30, legR = -6, kneeR = 40, wide, brow, mouth, rage; private Matrix4f seat;
    private final Vector3f handR = new Vector3f(-.21f, .33f, .10f), handL = new Vector3f(.21f, .33f, .10f); private Vector3f holdR, holdL; private double gripR, gripL;
    final Matrix4f base = new Matrix4f(); private final Matrix4f[] bone = new Matrix4f[J];
    Elf(double x, double y, double z, double yaw) { this(ELF, x, y, z, yaw); }
    Elf(Body who, double x, double y, double z, double yaw) { this.who = who; at.set((float) x, (float) y, (float) z); this.yaw = yaw; }
    /** He sits or stands on something that moves: this is where his belt is on it. */
    Elf on(Matrix4f m) { seat = m; at.set(m.m30(), m.m31(), m.m32()); return this; }
    Elf head(double y, double p, double r) { hy = y; hp = p; hr = r; return this; }
    /** Where his hands are when they hold nothing, on his own body (metres before he is made bigger). */
    Elf hands(double rx, double ry, double rz, double lx, double ly, double lz) { handR.set((float) rx, (float) ry, (float) rz); handL.set((float) lx, (float) ly, (float) lz); return this; }
    /** A hand goes to this place in the world. w: 0 stays .. 1 is there (as far as his arm goes). */
    Elf hold(boolean right, Vector3f world, double w) { if (right) { holdR = world; gripR = w; } else { holdL = world; gripL = w; } return this; }
    private static Matrix4f about(float[] c, Matrix4f parent, Quaternionf q) { return new Matrix4f(parent).translate(c[0], c[1], c[2]).rotate(q).translate(-c[0], -c[1], -c[2]); }
    private static Quaternionf q(double x, double y, double z) { return new Quaternionf().rotateY((float) (y * K.D)).rotateX((float) (x * K.D)).rotateZ((float) (z * K.D)); }

    Elf pose() {
        (seat == null ? base.translation(at) : base.set(seat)).rotateY((float) (yaw * K.D)).rotateX((float) (pitch * K.D)).rotateZ((float) (roll * K.D)).scale((float) scale).translate(0, -.5f, 0);
        bone[0] = new Matrix4f(); bone[HIPS] = new Matrix4f(); bone[SPINE] = about(REST[SPINE], bone[HIPS], q(lean * .5, twist * .5, 0)); bone[CHEST] = about(REST[CHEST], bone[SPINE], q(lean * .5, twist * .5, 0)); bone[NECK] = about(REST[NECK], bone[CHEST], q(hp * .3, hy * .3, hr * .3)); bone[HEAD] = about(REST[HEAD], bone[NECK], q(hp * .7, hy * .7, hr * .7));
        Matrix4f in = new Matrix4f(base).invert(); for (int k = 0; k < 2; k++) { boolean r = k == 0; Vector3f g = bone[CHEST].transformPosition(new Vector3f(r ? handR : handL)), h = r ? holdR : holdL; if (h != null) g.lerp(in.transformPosition(new Vector3f(h)), (float) (r ? gripR : gripL)); arm(r ? ARM_R : ARM_L, r ? -1 : 1, g); }
        for (int k = 0; k < 2; k++) { int l = k == 0 ? LEG_L : LEG_R; double s = k == 0 ? legL : legR, n = k == 0 ? kneeL : kneeR; bone[l] = about(REST[l], bone[HIPS], q(-s, 0, k == 0 ? 6 + wide : -6 - wide)); bone[l + 1] = about(REST[l + 1], bone[l], q(n, 0, 0)); bone[l + 2] = about(REST[l + 2], bone[l + 1], q(14, 0, 0)); }
        return this;
    }
    private void arm(int a, int side, Vector3f goal) {
        Vector3f s = bone[CHEST].transformPosition(new Vector3f(REST[a])), d = new Vector3f(goal).sub(s); float l = Math.max(.06f, Math.min(UPPER + LOWER - .002f, d.length())); if (d.lengthSquared() < 1e-8) d.set(side, 0, 0); d.normalize(); float along = (UPPER * UPPER - LOWER * LOWER + l * l) / (2 * l), off = (float) Math.sqrt(Math.max(0, UPPER * UPPER - along * along));
        Vector3f hint = bone[CHEST].transformDirection(new Vector3f(side * .7f, -.7f, -.35f)); hint.sub(new Vector3f(d).mul(hint.dot(d))); if (hint.lengthSquared() < 1e-6) hint.set(0, -1, 0); hint.normalize(); Vector3f e = new Vector3f(s).add(new Vector3f(d).mul(along)).add(hint.mul(off)), end = new Vector3f(s).add(d.mul(l));
        Quaternionf chest = bone[CHEST].getNormalizedRotation(new Quaternionf()); Vector3f rest = chest.transform(new Vector3f(side, 0, 0));
        for (int k = 0; k < 2; k++) { Vector3f from = k == 0 ? s : e, dir = new Vector3f(k == 0 ? e : end).sub(from).normalize(); float[] c = REST[a + k]; bone[a + k] = new Matrix4f().translation(from).rotate(new Quaternionf().rotationTo(rest, dir).mul(chest)).translate(-c[0], -c[1], -c[2]); } bone[a + 2] = bone[a + 1];
    }
    /** His head's and his chest's own space, in rest pose metres: for a hat, a star. */
    Matrix4f headAt() { return new Matrix4f(base).mul(bone[HEAD]); }
    Matrix4f chestAt() { return new Matrix4f(base).mul(bone[CHEST]); }
    /** A place on his head in the world: x, y, z as in his rest pose. */
    Vector3f onHead(double x, double y, double z) { return new Matrix4f(base).mul(bone[HEAD]).transformPosition(new Vector3f((float) x, (float) y, (float) z)); }
    Vector3f palm(boolean right) { int a = right ? ARM_R : ARM_L; return new Matrix4f(base).mul(bone[a + 1]).transformPosition(new Vector3f((right ? -1 : 1) * (.241f + LOWER), .456f, 0)); }

    private static int red(int k) { return 0x2C << 24 | (255 - k) << 16 | (255 - k * 9 / 10) << 8 | 255; }
    /** Steam out of both ears, like a kettle. k: how hard. */
    Elf steam(Stage s, double k) {
        if (k <= .01) return this; double t = s.time; for (int e = -1; e < 2; e += 2) { Vector3f a = onHead(e * .24, .69, -.01), d = new Matrix4f(base).mul(bone[HEAD]).transformDirection(new Vector3f(e, .38f, 0)).normalize(); for (int i = 0; i < 22; i++) { double u = (i / 22.0 + t * 1.9) % 1, r = scale * (.10 + .95 * u) * k; s.puff(Stage.SMOKE, a.x + d.x * r + Fx.rr(i, 1) * .05 * u, a.y + d.y * r + .22 * u * u, a.z + d.z * r + Fx.rr(i, 2) * .08 * u, scale * (.035 + .20 * u), .97, .97, 1, .85 * k * (1 - u) * Math.min(1, u * 9), Fx.r(i, 3), u, i); } } return this;
    }
    /** Once a picture: there is one of each of them. */
    Elf draw(Stage s) {
        if (!who.ready()) return this; float[] pos = who.pos, nor = who.nor, uv = who.uv, weight = who.weight; int[] joint = who.joint; byte[] brows = who.brows, cheeks = who.cheeks; ByteBuffer out = who.out; int hot = (int) (185 * Math.max(0, Math.min(1, rage))); float[] m = new float[J * 12]; for (int j = 0; j < J; j++) { Matrix4f b = bone[j]; int o = j * 12; m[o] = b.m00(); m[o + 1] = b.m10(); m[o + 2] = b.m20(); m[o + 3] = b.m30(); m[o + 4] = b.m01(); m[o + 5] = b.m11(); m[o + 6] = b.m21(); m[o + 7] = b.m31(); m[o + 8] = b.m02(); m[o + 9] = b.m12(); m[o + 10] = b.m22(); m[o + 11] = b.m32(); }
        int n = pos.length / 3; out.clear(); float[] a = new float[12]; float down = (float) brow;
        for (int i = 0; i < n; i++) {
            java.util.Arrays.fill(a, 0); for (int k = 0; k < 4; k++) { float w = weight[i * 4 + k]; if (w <= 0) continue; int o = joint[i * 4 + k] * 12; for (int c = 0; c < 12; c++) a[c] += m[o + c] * w; }
            float x = pos[i * 3], y = pos[i * 3 + 1], z = pos[i * 3 + 2]; if (brows[i] != 0 && down != 0) { float w = Math.abs(brows[i]) / 127f * down, inner = (.165f - Math.abs(x)) / .11f; y -= w * (.060f * inner - .020f); x -= Math.signum(x) * w * .012f; }
            float u = nor[i * 3], v = nor[i * 3 + 1], w = nor[i * 3 + 2], nx = a[0] * u + a[1] * v + a[2] * w, ny = a[4] * u + a[5] * v + a[6] * w, nz = a[8] * u + a[9] * v + a[10] * w, l = 126f / Math.max(1e-6f, (float) Math.sqrt(nx * nx + ny * ny + nz * nz));
            out.putFloat(a[0] * x + a[1] * y + a[2] * z + a[3]).putFloat(a[4] * x + a[5] * y + a[6] * z + a[7]).putFloat(a[8] * x + a[9] * y + a[10] * z + a[11]).putInt(red(cheeks[i] * hot / 127)).putFloat(uv[i * 2]).putFloat(uv[i * 2 + 1]).put((byte) (nx * l)).put((byte) (ny * l)).put((byte) (nz * l)).put((byte) 0);
        }
        out.flip(); who.turn = (who.turn + 1) % who.RING.length; GpuBuffer vb = who.RING[who.turn]; RenderSystem.getDevice().createCommandEncoder().writeToBuffer(vb.slice(), out); Meshes.use(who.name, new Meshes.Mesh(vb, who.ib, VertexFormat.IndexType.SHORT, who.index.length)); s.draw(who.name, base).skin(who.skin);
        if (mouth > .05) s.draw(who.name + "_mouth", new Matrix4f(base).mul(bone[HEAD]).translate(0, LIP, 0).scale(1, (float) Math.min(1.1, mouth), 1).translate(0, -LIP, 0)).noShadow(); return this;
    }
}
