package com.legendcinema.client;

import com.legendcinema.LegendCinema;
import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.buffers.Std140Builder;
import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.platform.DestFactor;
import com.mojang.blaze3d.platform.SourceFactor;
import com.mojang.blaze3d.shaders.UniformType;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.AddressMode;
import com.mojang.blaze3d.textures.GpuTexture;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.textures.TextureFormat;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.blaze3d.vertex.VertexFormatElement;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.DynamicUniforms;
import net.minecraft.resources.ResourceLocation;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.system.MemoryUtil;

import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.OptionalDouble;
import java.util.OptionalInt;

/** Draws a {@link Stage}: shadows, sky, models, particles, bloom and grading, into our own picture or into the game's world. */
final class Gfx {
    private Gfx() {}
    private static final VertexFormat MESH = VertexFormat.builder().add("Position", VertexFormatElement.POSITION).add("Color", VertexFormatElement.COLOR).add("Normal", VertexFormatElement.NORMAL).padding(1).build();
    private static final VertexFormat SKIN = VertexFormat.builder().add("Position", VertexFormatElement.POSITION).add("Color", VertexFormatElement.COLOR).add("UV0", VertexFormatElement.UV0).add("Normal", VertexFormatElement.NORMAL).padding(1).build();
    private static ResourceLocation id(String p) { return ResourceLocation.fromNamespaceAndPath(LegendCinema.ID, p); }
    private static RenderPipeline.Builder base(String name) { return RenderPipeline.builder().withLocation(id("pipeline/" + name)).withUniform("Cine", UniformType.UNIFORM_BUFFER).withCull(false).withoutBlend(); }
    private static RenderPipeline.Builder lit(String name, VertexFormat f) { return base(name).withVertexShader(id("core/lit")).withFragmentShader(id("core/lit")).withUniform("DynamicTransforms", UniformType.UNIFORM_BUFFER).withSampler("ShadowMap").withVertexFormat(f, VertexFormat.Mode.TRIANGLES).withDepthTestFunction(DepthTestFunction.LEQUAL_DEPTH_TEST).withDepthWrite(true); }
    private static RenderPipeline.Builder full(String name) { return base(name).withVertexShader(ResourceLocation.withDefaultNamespace("core/screenquad")).withVertexFormat(DefaultVertexFormat.EMPTY, VertexFormat.Mode.TRIANGLES).withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST).withDepthWrite(false); }
    private static final RenderPipeline LIT = lit("lit", MESH).build(), LIT_SKIN = lit("lit_skin", SKIN).withShaderDefine("TEXTURED").withSampler("Skin").build(), EARTH = lit("earth", MESH).withShaderDefine("EARTH").build(),
            GLASS = lit("glass", MESH).withShaderDefine("GLASS").withDepthWrite(false).withBlend(new BlendFunction(SourceFactor.SRC_ALPHA, DestFactor.ONE_MINUS_SRC_ALPHA, SourceFactor.ZERO, DestFactor.ONE)).build(),
            FIRM = lit("firmament", MESH).withShaderDefine("FIRM").withDepthWrite(false).withBlend(new BlendFunction(SourceFactor.SRC_ALPHA, DestFactor.ONE_MINUS_SRC_ALPHA, SourceFactor.ZERO, DestFactor.ONE)).build(),
            SHADOW = base("shadow").withVertexShader(id("core/lit")).withFragmentShader(id("core/shadow")).withShaderDefine("SHADOW").withUniform("DynamicTransforms", UniformType.UNIFORM_BUFFER).withVertexFormat(MESH, VertexFormat.Mode.TRIANGLES).withDepthTestFunction(DepthTestFunction.LEQUAL_DEPTH_TEST).withDepthWrite(true).withDepthBias(1.5f, 2f).build(),
            SHADOW_SKIN = base("shadow_skin").withVertexShader(id("core/lit")).withFragmentShader(id("core/shadow")).withShaderDefine("SHADOW").withUniform("DynamicTransforms", UniformType.UNIFORM_BUFFER).withVertexFormat(SKIN, VertexFormat.Mode.TRIANGLES).withDepthTestFunction(DepthTestFunction.LEQUAL_DEPTH_TEST).withDepthWrite(true).withDepthBias(1.5f, 2f).build(),
            SKY = full("sky").withFragmentShader(id("core/sky")).build(),
            SMOKE = base("smoke").withVertexShader(id("core/particle")).withFragmentShader(id("core/particle")).withVertexFormat(SKIN, VertexFormat.Mode.QUADS).withDepthTestFunction(DepthTestFunction.LEQUAL_DEPTH_TEST).withDepthWrite(false).withBlend(new BlendFunction(SourceFactor.ONE, DestFactor.ONE_MINUS_SRC_ALPHA, SourceFactor.ZERO, DestFactor.ONE_MINUS_SRC_ALPHA)).build(),
            LIGHT = base("light").withVertexShader(id("core/particle")).withFragmentShader(id("core/particle")).withShaderDefine("ADDITIVE").withVertexFormat(SKIN, VertexFormat.Mode.QUADS).withDepthTestFunction(DepthTestFunction.LEQUAL_DEPTH_TEST).withDepthWrite(false).withBlend(BlendFunction.ADDITIVE).build(),
            BRIGHT = full("bright").withFragmentShader(id("core/bright")).withSampler("Src").build(), HALF = full("half").withFragmentShader(id("core/bright")).withShaderDefine("PLAIN").withSampler("Src").build(),
            BLUR_X = full("blur_x").withFragmentShader(id("core/blur")).withShaderDefine("ACROSS").withSampler("Src").build(), BLUR_Y = full("blur_y").withFragmentShader(id("core/blur")).withSampler("Src").build(),
            POST = full("post").withFragmentShader(id("core/post")).withSampler("Src").withSampler("BloomA").withSampler("BloomB").build();
    private static final RenderPipeline[] ALL = {LIT, LIT_SKIN, EARTH, GLASS, FIRM, SHADOW, SHADOW_SKIN, SKY, SMOKE, LIGHT, BRIGHT, HALF, BLUR_X, BLUR_Y, POST};

    /** A picture in the graphics card. */
    private static final class Tex {
        final GpuTexture t; final GpuTextureView v; final int w, h;
        Tex(String n, TextureFormat f, int w, int h, boolean smooth) { this.w = w; this.h = h; t = RenderSystem.getDevice().createTexture(() -> "cinema " + n, GpuTexture.USAGE_COPY_DST | GpuTexture.USAGE_COPY_SRC | GpuTexture.USAGE_TEXTURE_BINDING | GpuTexture.USAGE_RENDER_ATTACHMENT, f, w, h, 1, 1); t.setTextureFilter(smooth ? FilterMode.LINEAR : FilterMode.NEAREST, false); t.setAddressMode(AddressMode.CLAMP_TO_EDGE); v = RenderSystem.getDevice().createTextureView(t); }
        void close() { v.close(); t.close(); }
    }
    private static final int UBO = 3 * 64 + 16 * 16, SHADOWS = 2048, RING = 6;
    private static final GpuBuffer[] ubo = new GpuBuffer[RING], quads = new GpuBuffer[RING]; private static int turn;
    private static ByteBuffer pv;
    private static Tex color, depth, out, a1, a2, b1, b2, shadowD, shadowC, copy;
    private static Boolean works;
    static float quality = 1.5f; private static double slow;

    /** Compiles every shader. @return false when this graphics card cannot run them (then the movies stay off) */
    static boolean works() {
        if (works == null) {
            works = true;
            for (RenderPipeline p : ALL) try { if (!RenderSystem.getDevice().precompilePipeline(p).isValid()) { works = false; LegendCinema.LOG.error("[LegendCinema] {} did not compile", p.getLocation()); } } catch (Exception e) { works = false; LegendCinema.LOG.error("[LegendCinema] {} did not compile", p.getLocation(), e); }
            LegendCinema.LOG.info("[LegendCinema] graphics ready: {}", works);
        }
        return works;
    }
    /** Every frame's length while a movie plays: a slow card gets a smaller picture. */
    /** Lowers the picture's sharpness on a slow card. Slow is measured against what the player has set as the highest frame rate. */
    static void measure(double seconds) { if (seconds <= 0 || seconds > .5) return; double goal = Math.max(1 / 42.0, 1.35 / Math.max(10, Minecraft.getInstance().getFramerateLimitTracker().getFramerateLimit())); slow = slow * .93 + (seconds > goal ? 1 : seconds < goal * .56 ? -.25 : 0) * .07; if (slow > .55 && quality > .6f) { quality = quality > 1.2f ? 1f : quality > .9f ? .8f : .6f; slow = 0; } }

    private static void targets() {
        var win = Minecraft.getInstance().getWindow(); int w = Math.max(16, win.getWidth()), h = Math.max(16, win.getHeight()); float q = h > 1200 ? Math.min(quality, 1f) : quality; int sw = Math.max(16, Math.round(w * q)), sh = Math.max(16, Math.round(h * q));
        if (color == null || color.w != sw || color.h != sh) { if (color != null) { color.close(); depth.close(); } color = new Tex("picture", TextureFormat.RGBA8, sw, sh, true); depth = new Tex("depth", TextureFormat.DEPTH32, sw, sh, false); }
        if (out == null || out.w != w || out.h != h) {
            for (Tex t : new Tex[]{out, a1, a2, b1, b2}) if (t != null) t.close();
            out = new Tex("out", TextureFormat.RGBA8, w, h, true); a1 = new Tex("bloom", TextureFormat.RGBA8, Math.max(4, w / 4), Math.max(4, h / 4), true); a2 = new Tex("bloom", TextureFormat.RGBA8, a1.w, a1.h, true); b1 = new Tex("bloom", TextureFormat.RGBA8, Math.max(4, w / 12), Math.max(4, h / 12), true); b2 = new Tex("bloom", TextureFormat.RGBA8, b1.w, b1.h, true);
        }
        if (shadowD == null) { shadowD = new Tex("shadow", TextureFormat.DEPTH32, SHADOWS, SHADOWS, false); shadowC = new Tex("shadow", TextureFormat.RGBA8, SHADOWS, SHADOWS, false); }
    }
    /** After a movie: gives the big pictures back. */
    static void free() { for (Tex t : new Tex[]{color, depth, out, a1, a2, b1, b2, copy}) if (t != null) t.close(); color = depth = out = a1 = a2 = b1 = b2 = copy = null; }

    /** The whole screen is ours. @return the finished picture */
    static GpuTextureView picture(Stage s) {
        targets(); GpuBufferSlice u = uniforms(s, (float) out.w / out.h, out.w, out.h); GpuBufferSlice[] tr = transforms(s); int[] split = particles(s);
        shadows(s, u, tr); scene(s, u, tr, split, color.v, depth.v, true); return post(u, color.v);
    }
    /** The real world, filmed: only our lens is put over what the game drew. */
    static GpuTextureView lens(Stage s) {
        targets(); GpuTexture main = Minecraft.getInstance().getMainRenderTarget().getColorTexture(); int w = main.getWidth(0), h = main.getHeight(0);
        if (copy == null || copy.w != w || copy.h != h) { if (copy != null) copy.close(); copy = new Tex("world", TextureFormat.RGBA8, w, h, true); }
        s.world = true; if (s.givenProj == null) s.aim(); GpuBufferSlice u = uniforms(s, (float) w / h, w, h);
        RenderSystem.getDevice().createCommandEncoder().copyTextureToTexture(main, copy.t, 0, 0, 0, 0, 0, w, h); return post(u, copy.v);
    }
    /** Our effects inside the game's world, with its own depth. */
    static void inWorld(Stage s) {
        if (s.draws.isEmpty() && s.n == 0) return; targets(); var main = Minecraft.getInstance().getMainRenderTarget(); s.world = true; s.shadowDark = 0;
        GpuBufferSlice u = uniforms(s, 1, main.width, main.height); GpuBufferSlice[] tr = transforms(s); int[] split = particles(s); scene(s, u, tr, split, main.getColorTextureView(), main.getDepthTextureView(), false);
    }

    private static GpuBufferSlice uniforms(Stage s, float aspect, int w, int h) {
        turn = (turn + 1) % RING; Matrix4f vp, inv; Vector3f c = s.cam;
        if (s.givenProj != null) { vp = new Matrix4f(s.givenProj).mul(s.givenView); }
        else { float e = .02f; Vector3f at = new Vector3f(c).add(s.fwd); vp = new Matrix4f().perspective((float) Math.toRadians(s.fov), aspect, s.near, s.far).lookAt(c.x, c.y, c.z, at.x, at.y, at.z, s.up.x, s.up.y, s.up.z); }
        inv = new Matrix4f(vp).invert();
        Vector3f q = s.shadowAt, su = Math.abs(s.sun.y) > .98f ? new Vector3f(0, 0, 1) : new Vector3f(0, 1, 0); float R = s.shadowR;
        Matrix4f sm = new Matrix4f().ortho(-R, R, -R, R, .1f, R * 8).lookAt(q.x + s.sun.x * R * 4, q.y + s.sun.y * R * 4, q.z + s.sun.z * R * 4, q.x, q.y, q.z, su.x, su.y, su.z);
        if (ubo[turn] == null) ubo[turn] = RenderSystem.getDevice().createBuffer(() -> "cinema frame", GpuBuffer.USAGE_UNIFORM | GpuBuffer.USAGE_COPY_DST, UBO);
        try (MemoryStack st = MemoryStack.stackPush()) {
            Std140Builder b = Std140Builder.onStack(st, UBO); b.putMat4f(vp).putMat4f(sm).putMat4f(inv).putVec4(c.x, c.y, c.z, (float) (s.time % 3600)).putVec4(s.sun.x, s.sun.y, s.sun.z, s.shadowDark); v(b, s.sunCol, 0); v(b, s.sky, 0); v(b, s.ground, 0); v(b, s.fog, s.fogD);
            for (float[] l : new float[][]{s.l0, s.l1}) b.putVec4(l[0], l[1], l[2], l[3]).putVec4(l[4], l[5], l[6], 0);
            b.putVec4(s.skyMode, s.skyMix, s.moon, s.exposure).putVec4(s.bloom, s.vignette, s.grain, s.scan).putVec4(s.glitch, s.flash, s.fade, s.night).putVec4(s.split, s.saturation, (float) w / h, s.world ? 1 : 0); v(b, s.flashCol, 0); b.putVec4(w, h, 1f / w, 1f / h);
            RenderSystem.getDevice().createCommandEncoder().writeToBuffer(ubo[turn].slice(), b.get());
        }
        return ubo[turn].slice();
    }
    private static void v(Std140Builder b, Vector3f v, float w) { b.putVec4(v.x, v.y, v.z, w); }
    private static GpuBufferSlice[] transforms(Stage s) {
        s.draws.removeIf(d -> Meshes.get(d.mesh) == null); if (s.draws.isEmpty()) return new GpuBufferSlice[0];
        DynamicUniforms.Transform[] t = new DynamicUniforms.Transform[s.draws.size()]; Matrix4f none = new Matrix4f();
        for (int i = 0; i < t.length; i++) { Stage.Draw d = s.draws.get(i); t[i] = new DynamicUniforms.Transform(d.m, new Vector4f(d.r, d.g, d.b, d.hot), new Vector3f(d.glow, d.glint, d.gloss), none, d.hop); }
        return RenderSystem.getDynamicUniforms().writeTransforms(t);
    }
    private static void shadows(Stage s, GpuBufferSlice u, GpuBufferSlice[] tr) {
        try (RenderPass r = RenderSystem.getDevice().createCommandEncoder().createRenderPass(() -> "cinema shadows", shadowC.v, OptionalInt.empty(), shadowD.v, OptionalDouble.of(1))) {
            if (s.shadowDark <= 0) return;
            for (int k = 0; k < 2; k++) { boolean set = false; for (int i = 0; i < tr.length; i++) { Stage.Draw d = s.draws.get(i); if (!d.shadow || (d.skin != null) != (k == 1)) continue; if (!set) { r.setPipeline(k == 1 ? SHADOW_SKIN : SHADOW); r.setUniform("Cine", u); set = true; } one(r, d, tr[i]); } }
        }
    }
    private static void one(RenderPass r, Stage.Draw d, GpuBufferSlice t) { Meshes.Mesh m = Meshes.get(d.mesh); r.setUniform("DynamicTransforms", t); r.setVertexBuffer(0, m.vb()); r.setIndexBuffer(m.ib(), m.type()); r.drawIndexed(0, 0, m.count(), 1); }

    private static void scene(Stage s, GpuBufferSlice u, GpuBufferSlice[] tr, int[] split, GpuTextureView c, GpuTextureView z, boolean own) {
        var tm = Minecraft.getInstance().getTextureManager(); var seq = RenderSystem.getSequentialBuffer(VertexFormat.Mode.QUADS); GpuBuffer qi = split[1] > 0 ? seq.getBuffer(split[1] * 6) : null;
        List<GpuTextureView> skins = new ArrayList<>(); for (Stage.Draw d : s.draws) skins.add(d.skin == null ? null : tm.getTexture(d.skin).getTextureView());
        try (RenderPass r = RenderSystem.getDevice().createCommandEncoder().createRenderPass(() -> "cinema scene", c, own ? OptionalInt.of(0) : OptionalInt.empty(), z, own ? OptionalDouble.of(1) : OptionalDouble.empty())) {
            if (own) { r.setPipeline(SKY); r.setUniform("Cine", u); r.draw(0, 3); }
            RenderPipeline[] P = {LIT, LIT_SKIN, EARTH};
            for (int k = 0; k < 3; k++) { boolean set = false; for (int i = 0; i < tr.length; i++) { Stage.Draw d = s.draws.get(i); int kind = d.earth ? 2 : d.skin != null ? 1 : 0; if (d.glass || d.firm || kind != k) continue; if (!set) { set = true; r.setPipeline(P[k]); r.setUniform("Cine", u); r.bindSampler("ShadowMap", shadowD.v); } if (k == 1) r.bindSampler("Skin", skins.get(i)); one(r, d, tr[i]); } }
            { boolean set = false; for (int i = 0; i < tr.length; i++) if (s.draws.get(i).firm) { if (!set) { set = true; r.setPipeline(FIRM); r.setUniform("Cine", u); r.bindSampler("ShadowMap", shadowD.v); } one(r, s.draws.get(i), tr[i]); } }
            for (int k = 0; k < 2; k++) { int from = k == 0 ? 0 : split[0], num = (k == 0 ? split[0] : split[1] - split[0]); if (num <= 0) continue; r.setPipeline(k == 0 ? SMOKE : LIGHT); r.setUniform("Cine", u); r.setVertexBuffer(0, quads[turn]); r.setIndexBuffer(qi, seq.type()); r.drawIndexed(0, from * 6, num * 6, 1); }
            boolean set = false; for (int i = 0; i < tr.length; i++) if (s.draws.get(i).glass) { if (!set) { set = true; r.setPipeline(GLASS); r.setUniform("Cine", u); r.bindSampler("ShadowMap", shadowD.v); } one(r, s.draws.get(i), tr[i]); }
        }
    }
    /** @return {how many are drawn over what is behind them (far ones first), all of them} */
    private static int[] particles(Stage s) {
        if (s.n == 0) return new int[2]; if (pv == null) pv = MemoryUtil.memAlloc(Stage.MAX * 4 * 28); if (quads[turn] == null) quads[turn] = RenderSystem.getDevice().createBuffer(() -> "cinema particles", GpuBuffer.USAGE_VERTEX | GpuBuffer.USAGE_COPY_DST, Stage.MAX * 4 * 28);
        long[] order = new long[s.n]; int solid = 0; float[] p = s.p;
        for (int i = 0; i < s.n; i++) { int o = i * 16, k = s.kind[i]; boolean over = k == Stage.SMOKE || k == Stage.SNOW || k == Stage.SOLID || k == Stage.FIREBALL; float dx = p[o] - s.cam.x, dy = p[o + 1] - s.cam.y, dz = p[o + 2] - s.cam.z, d = dx * s.fwd.x + dy * s.fwd.y + dz * s.fwd.z; if (over) solid++; order[i] = (over ? 0L : 1L << 62) | ((long) (int) Math.max(0, 1e6 - Math.max(0, d) * 300) << 24) | i; }
        Arrays.sort(order); pv.clear(); Vector3f ax = new Vector3f(), ay = new Vector3f(), dir = new Vector3f(), q = new Vector3f();
        for (long l : order) {
            int i = (int) (l & 0xFFFFFF), o = i * 16, k = s.kind[i]; float sz = p[o + 3]; int col = c(p[o + 4]) | c(p[o + 5]) << 8 | c(p[o + 6]) << 16 | c(p[o + 7]) << 24; byte kb = (byte) k, seed = (byte) (Math.abs(p[o + 8] % 1f) * 127), age = (byte) (p[o + 9] * 127);
            if (p[o + 12] == 1) {
                dir.set(p[o + 13] - p[o], p[o + 14] - p[o + 1], p[o + 15] - p[o + 2]); q.set(p[o] + dir.x * .5f - s.cam.x, p[o + 1] + dir.y * .5f - s.cam.y, p[o + 2] + dir.z * .5f - s.cam.z); ax.set(dir).cross(q); if (ax.lengthSquared() < 1e-9) ax.set(s.right); ax.normalize(sz);
                vert(p[o] - ax.x, p[o + 1] - ax.y, p[o + 2] - ax.z, col, 0, 0, kb, seed, age); vert(p[o] + ax.x, p[o + 1] + ax.y, p[o + 2] + ax.z, col, 1, 0, kb, seed, age); vert(p[o + 13] + ax.x, p[o + 14] + ax.y, p[o + 15] + ax.z, col, 1, 1, kb, seed, age); vert(p[o + 13] - ax.x, p[o + 14] - ax.y, p[o + 15] - ax.z, col, 0, 1, kb, seed, age); continue;
            }
            if (p[o + 12] == 2) { float a = p[o + 10], b = a * .7f + p[o + 8] * 6; ax.set((float) Math.cos(a), .3f * (float) Math.sin(b), (float) Math.sin(a)).mul(sz); ay.set((float) (Math.sin(b) * Math.sin(a)), (float) Math.cos(b), (float) (-Math.sin(b) * Math.cos(a))).mul(sz * .6f); }
            else { float t = p[o + 10], cs = (float) Math.cos(t) * sz, sn = (float) Math.sin(t) * sz, h = p[o + 11]; ax.set(s.right).mul(cs).add(s.up.x * sn, s.up.y * sn, s.up.z * sn); ay.set(s.up).mul(cs * h).sub(s.right.x * sn * h, s.right.y * sn * h, s.right.z * sn * h); }
            for (int e = 0; e < 4; e++) { int ex = e == 1 || e == 2 ? 1 : -1, ey = e > 1 ? 1 : -1; vert(p[o] + ax.x * ex + ay.x * ey, p[o + 1] + ax.y * ex + ay.y * ey, p[o + 2] + ax.z * ex + ay.z * ey, col, (ex + 1) / 2, (ey + 1) / 2, kb, seed, age); }
        }
        pv.flip(); RenderSystem.getDevice().createCommandEncoder().writeToBuffer(quads[turn].slice(0, pv.remaining()), pv); return new int[]{solid, s.n};
    }
    private static int c(float v) { return Math.max(0, Math.min(255, (int) (v * 255 + .5f))); }
    private static void vert(float x, float y, float z, int col, int u, int v, byte k, byte seed, byte age) { pv.putFloat(x).putFloat(y).putFloat(z).putInt(col).putFloat(u).putFloat(v).put(k).put(seed).put(age).put((byte) 0); }

    private static GpuTextureView post(GpuBufferSlice u, GpuTextureView src) {
        step(BRIGHT, u, a1, src); step(BLUR_X, u, a2, a1.v); step(BLUR_Y, u, a1, a2.v); step(HALF, u, b1, a1.v); for (int k = 0; k < 2; k++) { step(BLUR_X, u, b2, b1.v); step(BLUR_Y, u, b1, b2.v); }
        try (RenderPass r = RenderSystem.getDevice().createCommandEncoder().createRenderPass(() -> "cinema post", out.v, OptionalInt.empty())) { r.setPipeline(POST); r.setUniform("Cine", u); r.bindSampler("Src", src); r.bindSampler("BloomA", a1.v); r.bindSampler("BloomB", b1.v); r.draw(0, 3); }
        return out.v;
    }
    private static void step(RenderPipeline p, GpuBufferSlice u, Tex to, GpuTextureView from) { try (RenderPass r = RenderSystem.getDevice().createCommandEncoder().createRenderPass(() -> "cinema bloom", to.v, OptionalInt.empty())) { r.setPipeline(p); r.setUniform("Cine", u); r.bindSampler("Src", from); r.draw(0, 3); } }
}
