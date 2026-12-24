package com.legendcinema.client;

import com.legendcinema.LegendCinema;
import com.legendcinema.Net;
import com.legendcinema.Score;
import com.mojang.blaze3d.textures.GpuTextureView;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.gui.render.state.BlitRenderState;
import net.minecraft.client.gui.render.state.GuiRenderState;
import net.minecraft.client.gui.screens.LevelLoadingScreen;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.core.Registry;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.PlayerSkin;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix3x2f;
import org.joml.Matrix4f;

/** The viewer's half: plays a movie over the whole screen, its soundtrack in step with it, and keeps the player's hands off the keys meanwhile. */
public final class CineClient implements ClientModInitializer {
    public static Matrix4f worldView, worldProj;
    static final Stage stage = new Stage(), fx = new Stage();
    private static Score.Movie movie; private static String viewer = ""; private static Vec3 at = Vec3.ZERO; private static int radius; private static double t, last, freeAt = -1; private static SoundInstance sound; private static double held; private static int frames; private static double worst, total;
    /** For the film test: stand still at this beat. */
    public static double seek = -1;

    @Override
    public void onInitializeClient() {
        ClientLifecycleEvents.CLIENT_STARTED.register(c -> { Meshes.start(); Hush.find(); }); net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents.END_CLIENT_TICK.register(c -> Hush.frame());
        // the server only sends movies to a game that says it can show them, so a card that cannot is simply never asked
        ClientPlayConnectionEvents.JOIN.register((h, s, c) -> { if (!Gfx.works()) return;
            ClientPlayNetworking.registerReceiver(Net.Play.TYPE, (p, x) -> start(p)); ClientPlayNetworking.registerReceiver(Net.Stop.TYPE, (p, x) -> stop()); ClientPlayNetworking.registerReceiver(Net.Blast.TYPE, (p, x) -> { if (movie != null && movie.nuke()) stop(); boom(new Vec3(p.x(), p.y(), p.z()), p.radius()); }); ClientPlayNetworking.registerReceiver(Net.Little.TYPE, (p, x) -> { }); ClientPlayNetworking.registerReceiver(Net.Naughty.TYPE, (p, x) -> { }); ClientPlayNetworking.registerReceiver(Net.Storm.TYPE, (p, x) -> { if (movie != null && movie.nuke()) stop(); boom(new Vec3(p.x(), p.y(), p.z()), p.radius()); }); });
        ClientPlayConnectionEvents.DISCONNECT.register((h, c) -> c.execute(() -> { stop(); Blast.end(); }));
    }
    static ResourceLocation id(String p) { return ResourceLocation.fromNamespaceAndPath(LegendCinema.ID, p); }
    private static SoundInstance play(String n) { SoundInstance s = new SimpleSoundInstance(id(n), SoundSource.MASTER, 1, 1, RandomSource.create(), false, 0, SoundInstance.Attenuation.NONE, 0, 0, 0, true); Minecraft.getInstance().getSoundManager().play(s); return s; }

    /** The explosion. The movie sets it off itself on its last beat (a slow server must not leave the sky empty there); the server's own word for it, a moment later, is then not a second one. */
    private static double boomed = -99; private static Vec3 boomedAt = Vec3.ZERO;
    private static void boom(Vec3 c, int r) { double n = System.nanoTime() / 1e9; if (n - boomed < 12 && boomedAt.distanceTo(c) < 6) { boomed = -99; return; } Blast.start(c, r); play("blast"); }

    /** Santa takes them to another world: which one they leave, so the last picture can stay until they are out of it. */
    private static boolean away; private static net.minecraft.resources.ResourceKey<net.minecraft.world.level.Level> from;
    /** The soundtrack is the clock. A sound starts a little after it is asked for, so the picture asks the sound card where it is and slides onto it. */
    private static volatile double heard = -1, heardAt; private static double off, offMax; private static int asked;
    private static void listen(double n) {
        if (sound == null || beat() > movie.cue) return; var h = ((com.legendcinema.mixin.SoundEngineAccess) ((com.legendcinema.mixin.SoundManagerAccess) Minecraft.getInstance().getSoundManager()).legendcinema$engine()).legendcinema$channels().get(sound); if (h == null) return;      // the sound is off: the movie runs by itself
        final SoundInstance mine = sound; h.execute(c -> { int src = ((com.legendcinema.mixin.ChannelAccessor) c).legendcinema$source(); if (org.lwjgl.openal.AL10.alGetSourcei(src, org.lwjgl.openal.AL10.AL_SOURCE_STATE) == org.lwjgl.openal.AL10.AL_PLAYING) { double s = org.lwjgl.openal.AL10.alGetSourcef(src, org.lwjgl.openal.AL11.AL_SEC_OFFSET); if (mine == sound) { heardAt = System.nanoTime() / 1e9; heard = s; } } });
    }
    private static void follow(double n, double dt) {
        if (heard <= 0 || n - heardAt > .25 || beat() > movie.cue) return; double d = heard + (n - heardAt) - t; if (t > 1.5) { asked++; off += Math.abs(d); offMax = Math.max(offMax, Math.abs(d)); }
        t = Math.abs(d) > .3 ? t + d : t + d * Math.min(1, dt * 3);
    }
    private static void start(Net.Play p) {
        Score.Movie m = Score.Movie.of(p.movie()); if (m == null) return; stop(); Minecraft mc = Minecraft.getInstance(); if (mc.player == null) return;
        Meshes.upload(true); movie = m; viewer = p.viewer(); at = new Vec3(p.x(), p.y(), p.z()); radius = p.radius(); t = 0; heard = -1; off = offMax = 0; asked = 0; held = 0; last = System.nanoTime() / 1e9; frames = 0; worst = total = 0; WorldShots.begin(at);
        if (mc.screen != null && !(mc.screen instanceof PauseScreen)) mc.setScreen(null);
        mc.getMusicManager().stopPlaying(); away = (m.santa() || m == Score.Movie.NETHER) && p.radius() > 0; from = mc.level.dimension(); Cues.load(m.moon() ? m.id : ""); if (m == Score.Movie.ELF || m == Score.Movie.ELF_ZIP || m == Score.Movie.DRAGON || m == Score.Movie.JAIL || m == Score.Movie.NETHER) ElfMovie.begin(mc.player); if (m.gold()) Elf.LEP.ready(); if (m.elfNuke()) Elf.ELF.ready(); sound = play(m.id); LegendCinema.LOG.info("[LegendCinema] {} by a viewer: playing", m.id);
    }
    public static void stop() {
        if (movie == null) return; costs(); if (sound != null) Minecraft.getInstance().getSoundManager().stop(sound); if (frames > 0) LegendCinema.LOG.info("[LegendCinema] {} ended at beat {}: {} frames, {} fps, longest {} ms, picture x{}, sound and picture {} ms apart (most {})", movie.id, String.format("%.1f", beat()), frames, Math.round(frames / Math.max(.001, total)), Math.round(worst * 1000), Gfx.quality, asked == 0 ? "-" : Math.round(off / asked * 1000), Math.round(offMax * 1000));
        movie = null; sound = null; freeAt = System.nanoTime() / 1e9 + 20;
    }
    public static double beat() { return seek >= 0 ? seek : t / Score.BEAT; }
    /** The beat of the movie's own story (the quick nuke skips parts of it). */
    private static double film() { return movie.film(beat()); }
    public static boolean playing() { return movie != null; }
    public static String now() { return movie == null ? "" : movie.id; }

    /** Once per frame, before anything is drawn. */
    public static void frame() {
        Minecraft mc = Minecraft.getInstance(); double n = System.nanoTime() / 1e9, dt = Math.max(0, n - last); last = n; Meshes.upload(false); worldView = null;
        if (mc.level == null || mc.player == null) { if (movie != null && !(mc.screen instanceof LevelLoadingScreen)) stop(); return; }
        if (movie == null) { if (freeAt > 0 && n > freeAt && !Blast.on()) { freeAt = -1; Gfx.free(); } if (!mc.isPaused()) Blast.tick(dt); return; }
        if (mc.isPaused()) return;
        Gfx.measure(dt); frames++; total += dt; if (frames > 3) worst = Math.max(worst, dt);
        if (seek >= 0) return;
        t += beat() > movie.cue ? Math.min(dt, .1) : dt; listen(n); follow(n, dt); double b = beat();     // a teleport's hitch must not eat the last shot
        if (mc.player.isDeadOrDying()) { stop(); return; }
        if (b >= movie.beats) {
            boolean loading = mc.screen instanceof LevelLoadingScreen, nuke = movie.nuke();
            // the last picture stays until the bomb has gone off / the End has loaded, but never for long
            boolean waiting = away && mc.level.dimension().equals(from); held += Math.min(dt, .1); if (nuke) { Vec3 c = at; int r = radius, kind = movie.gold() ? 1 : movie.elfNuke() ? 2 : 0; stop(); boom(c, r); Blast.rain = kind; boomed = n; boomedAt = c; return; }
            if ((waiting && held < 6) || (loading && held < 10)) { t = movie.beats * Score.BEAT - .0001; return; }
            stop();
        }
    }
    /** True while our picture hides the whole world: then the game need not draw it. Not after a teleport: the new place must load. */
    public static boolean covered() { return movie != null && !(Minecraft.getInstance().screen instanceof PauseScreen) && beat() < Math.min(movie.world, movie.cue) - 2; }
    private static boolean outside() { return movie != null && beat() >= movie.world; }
    public static double[] worldCamera(float partial) { return !outside() || movie == Score.Movie.ELF_ZIP ? null : movie.elfNuke() || movie.gold() ? LittleShots.camera(film(), partial, movie.gold()) : movie.moon() ? MoonShots.camera(film(), partial) : WorldShots.camera(film(), partial); }
    public static float worldFov() { return outside() && movie != Score.Movie.ELF_ZIP ? (float) WorldShots.fov : 0; }
    public static double[] quake() { return movie == null ? Blast.quake() : null; }

    /** Inside the game's world, after its blocks and mobs. */
    public static void world() {
        if (worldView == null) return; boolean shots = outside(); if (!shots && !Blast.on()) return; Vec3 c = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
        fx.reset(shots ? beat() * Score.BEAT : Blast.age()); fx.givenView = worldView; fx.givenProj = worldProj; fx.cam.set(0, 0, 0); Matrix4f v = worldView; fx.right.set(v.m00(), v.m10(), v.m20()); fx.up.set(v.m01(), v.m11(), v.m21()); fx.fwd.set(-v.m02(), -v.m12(), -v.m22());
        if (shots) { if (movie == Score.Movie.ELF_ZIP) ElfZip.effects(fx, beat(), c); else if (movie.elfNuke() || movie.gold()) LittleShots.effects(fx, film(), c, movie.gold()); else if (movie.moon()) MoonShots.effects(fx, film(), c); else WorldShots.effects(fx, film(), c); } if (Blast.on()) Blast.effects(fx, c); Gfx.inWorld(fx);
    }

    /** Over everything else on the screen. */
    public static void overlay(GuiRenderState gui) {
        Minecraft mc = Minecraft.getInstance(); if (mc.player == null) return; GuiGraphics g = new GuiGraphics(mc, gui); int w = g.guiWidth(), h = g.guiHeight();
        if (movie == null) { double f = Blast.flash(); if (f > .004) { gui.nextStratum(); g.fill(0, 0, w, h, (int) (Math.min(1, f) * 255) << 24 | 0xFFF6E4); } return; }
        if (mc.screen instanceof PauseScreen) return;
        double b = beat(), f = film(); long built = System.nanoTime(); stage.reset(b * Score.BEAT); Cues.at(b * Score.BEAT); GpuTextureView v; float alpha = 1;
        if (outside()) { if (movie == Score.Movie.ELF_ZIP) ElfZip.look(stage, b); else if (movie.elfNuke() || movie.gold()) LittleShots.look(stage, f); else if (movie.moon()) MoonShots.look(stage, f); else WorldShots.look(stage, f); v = Gfx.lens(stage); }
        else { switch (movie) { case NUKE, NUKE_QUICK -> NukeMovie.shoot(stage, f); case MOON, MOON_QUICK -> MoonMovie.shoot(stage, f); case GOD_KIT -> KitMovie.shoot(stage, b); case SANTA -> SantaMovie.shoot(stage, b); case SANTA_HOP -> SantaHop.shoot(stage, b); case ELF -> ElfMovie.shoot(stage, b); case ELF_NUKE, ELF_NUKE_QUICK -> ElfNuke.shoot(stage, f); case GOLD, GOLD_QUICK -> GoldMovie.shoot(stage, f); case DRAGON -> DragonMovie.shoot(stage, b); case JAIL -> JailMovie.shoot(stage, b); case NETHER -> NetherMovie.shoot(stage, b); case ELF_ZIP -> { } } if (movie.moon()) stage.shake(1.6 * Cues.get(Cues.HIT)); if (movie.world > 90) alpha = (float) (1 - K.ease(movie.beats - 1.1, movie.beats - .05, b)); stage.aim(); if (TIME) org.lwjgl.opengl.GL11.glFinish(); long t0 = System.nanoTime(); v = Gfx.picture(stage); long t1 = System.nanoTime(); if (TIME) { org.lwjgl.opengl.GL11.glFinish(); long t2 = System.nanoTime(); cost((int) b, (t0 - built) / 1e6, (t1 - t0) / 1e6, (t2 - t0) / 1e6); } }
        gui.nextStratum(); gui.submitBlitToCurrentLayer(new BlitRenderState(alpha < 1 ? RenderPipelines.GUI_TEXTURED : RenderPipelines.GUI_OPAQUE_TEXTURED_BACKGROUND, TextureSetup.singleTexture(v), new Matrix3x2f(), 0, 0, w, h, 0, 1, 1, 0, (int) (alpha * 255) << 24 | 0xFFFFFF, null));
        gui.nextStratum(); double bars = (movie == Score.Movie.ELF_ZIP ? 0 : .055) * h * K.ease(0, .8, b) * alpha; int k = (int) Math.round(bars); if (k > 0) { g.fill(0, 0, w, k, 0xFF000000); g.fill(0, h - k, w, h, 0xFF000000); }
        switch (movie) { case NUKE, NUKE_QUICK -> NukeMovie.words(g, movie, b, f, viewer); case MOON, MOON_QUICK -> MoonMovie.words(g, movie, b, f, viewer); case GOD_KIT -> KitMovie.words(g, b, viewer); case SANTA -> SantaMovie.words(g, b, viewer); case SANTA_HOP -> SantaHop.words(g, b, viewer); case ELF -> ElfMovie.words(g, b, viewer); case ELF_NUKE, ELF_NUKE_QUICK -> ElfNuke.words(g, movie, b, f, viewer); case GOLD, GOLD_QUICK -> GoldMovie.words(g, movie, b, f, viewer); case ELF_ZIP -> ElfZip.words(g, b, viewer); case DRAGON -> DragonMovie.words(g, b, viewer); case JAIL -> JailMovie.words(g, b, viewer); case NETHER -> NetherMovie.words(g, b, viewer); }
    }

    /** -Dlegendcinema.time=true: what a picture costs, per beat (scene, sending it, until the card is done), in ms. */
    private static final boolean TIME = Boolean.getBoolean("legendcinema.time"); private static final double[][] COST = new double[64][5];
    private static void cost(int b, double scene, double send, double all) { double[] c = COST[Math.min(63, b)]; c[0]++; c[1] += scene; c[2] += send; c[3] += all; c[4] = Math.max(c[4], scene + all); }
    private static void costs() { StringBuilder s = new StringBuilder(); for (int i = 0; i < 64; i++) if (COST[i][0] > 0) { double[] c = COST[i]; s.append(String.format(" %d: %.1f+%.1f/%.1f(%.0f)", i, c[1] / c[0], c[2] / c[0], c[3] / c[0], c[4])); java.util.Arrays.fill(c, 0); } if (!s.isEmpty()) LegendCinema.LOG.info("[LegendCinema] cost{}", s); }

    // ------------------------------------------------------------------ words
    /** A line in the middle of the screen, always inside the 9:16 column. y, size: parts of the height. on: 0 gone .. 1 there (it stamps in). */
    static void text(GuiGraphics g, String s, double y, double size, int rgb, double on, double b) {
        if (on <= .01 || s.isEmpty()) return; Minecraft mc = Minecraft.getInstance(); int w = g.guiWidth(), h = g.guiHeight(); var font = mc.font; Component c = Component.literal(s).withStyle(Style.EMPTY.withBold(true)); int tw = font.width(c);
        double sc = Math.min(size * h / 8, h * 9 / 16.0 * .90 / tw), z = sc * (1 + .9 * Math.pow(1 - Math.min(1, on), 2)) * (1 + .025 * K.beat(b)); int a = (int) (255 * Math.min(1, on * 1.4)); var p = g.pose(); p.pushMatrix(); p.translate((float) (w / 2.0), (float) (y * h)); p.scale((float) z, (float) z);
        int x = -tw / 2, yy = -4, dark = a << 24 | 0x0B0710; for (int i = 0; i < 9; i++) if (i != 4) g.drawString(font, c, x + i % 3 - 1, yy + i / 3 - 1, dark, false); g.drawString(font, c, x, yy + 2, dark, false); g.drawString(font, c, x, yy, a << 24 | rgb, false); p.popMatrix();
    }
    /** The giver's name, small, while the picture needs the room. */
    static void tag(GuiGraphics g, String who, double b, double from, double to) { text(g, "@" + who.toUpperCase(), .10, .042, 0xFFC93C, show(b, from, to), .5); }
    static double show(double b, double from, double to) { return K.ramp(from, from + .35, b) * (1 - K.ramp(to - .3, to, b)); }

    /** For the film test: a blast this far from the player, at this age. */
    public static void testBlast(double dx, double dy, double dz, int r, double age) { Vec3 p = Minecraft.getInstance().player.position(); Blast.start(p.add(dx, dy, dz), r); Blast.seek(age); }
    static PlayerSkin skin() { return Minecraft.getInstance().player.getSkin(); }
    private static final ResourceLocation ARMOUR = ResourceLocation.withDefaultNamespace("textures/entity/equipment/humanoid/netherite.png"), LEGS = ResourceLocation.withDefaultNamespace("textures/entity/equipment/humanoid_leggings/netherite.png");
    static ResourceLocation armour(String metal, boolean legs) { return metal.equals("netherite") ? armour(legs) : ResourceLocation.withDefaultNamespace("textures/entity/equipment/humanoid" + (legs ? "_leggings/" : "/") + metal + ".png"); }
    static ResourceLocation armour(boolean legs) { return legs ? LEGS : ARMOUR; }
}
