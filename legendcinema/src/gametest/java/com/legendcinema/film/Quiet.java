package com.legendcinema.film;

import com.legendcinema.client.CineClient;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.gui.screens.TitleScreen;
import org.lwjgl.openal.AL10;

import java.nio.file.Path;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.ConcurrentHashMap;

import static com.legendcinema.film.Locked.*;

/** Only our sound under a movie, only the song under a twerk (FILM_HUSH=1 with FILM_SERVER; owner, 2026-12-24): what the sound card really plays, sound by sound. */
final class Quiet {
    /** Every playing sound's file and how loud it is. */
    private static Map<String, Float> heard(ClientGameTestContext ctx) {
        Map<String, Float> out = new ConcurrentHashMap<>();
        ctx.runOnClient(m -> ((com.legendcinema.mixin.SoundEngineAccess) ((com.legendcinema.mixin.SoundManagerAccess) m.getSoundManager()).legendcinema$engine()).legendcinema$channels().forEach((s, h) -> h.execute(c -> {
            int src = ((com.legendcinema.mixin.ChannelAccessor) c).legendcinema$source(); if (AL10.alGetSourcei(src, AL10.AL_SOURCE_STATE) == AL10.AL_PLAYING) out.merge(s.getLocation().toString(), AL10.alGetSourcef(src, AL10.AL_GAIN), Math::max); })));
        ctx.waitTicks(2); return new TreeMap<>(out);
    }
    private static float loud(Map<String, Float> m, String mod, boolean ours) { float v = 0; for (var e : m.entrySet()) if (e.getKey().startsWith(mod + ":") == ours) v = Math.max(v, e.getValue()); return v; }
    private static void quiet(ClientGameTestContext ctx, String what, String mod) {
        var m = heard(ctx); check(what + ": only our own sound " + m, loud(m, mod, true) > .1 && loud(m, mod, false) == 0 && m.size() > 1);
    }
    static void run(ClientGameTestContext ctx, Path out, String server, String root) {
        port = Integer.parseInt(server) + 1; String word = System.getenv().getOrDefault("FILM_WORD", "run"), gift = root + " " + word + " "; boolean chat = "chunkchange".equals(root) || "acrandomvote".equals(root);
        join(ctx); check("joined the server", here(ctx)); if (!here(ctx)) return; String me = ctx.computeOnClient(m -> m.player.getName().getString());
        cmd("op " + me); cmd("gamemode survival @a"); cmd(root + " start"); ticks(ctx, 200); if (chat) cmd(root + " stop"); cmd("difficulty peaceful"); cmd("effect give " + me + " resistance 9999 4 true"); ctx.runOnClient(m -> m.setScreen(null));
        String disc = "execute at " + me + " run playsound minecraft:music_disc.pigstep record @a ~ ~ ~ 4", growl = "execute at " + me + " run playsound minecraft:entity.ender_dragon.growl hostile @a ~ ~ ~ 4";
        cmd(disc); ticks(ctx, 40); var a = heard(ctx); float was = a.getOrDefault("minecraft:music_disc.pigstep", 0f); check("a record plays " + a, was > .1);
        cmd(gift + "clear_inventory viewer=QuietFan"); check("the movie", until(ctx, 1500, m -> CineClient.playing())); ticks(ctx, 20); quiet(ctx, "movie", "legendcinema"); cmd(growl); ticks(ctx, 6); quiet(ctx, "movie, a dragon growls next to the player", "legendcinema");
        until(ctx, 900, m -> !CineClient.playing()); ticks(ctx, 24); var b = heard(ctx); check("after the movie the record is there again " + b, Math.abs(b.getOrDefault("minecraft:music_disc.pigstep", 0f) - was) < .02);
        cmd(gift + "twerk viewer=QuietFan"); boolean on = until(ctx, 600, m -> m.getSoundManager() != null && m.options.getCameraType() != net.minecraft.client.CameraType.FIRST_PERSON); check("the twerk", on); ticks(ctx, 30); quiet(ctx, "twerk", "twerkwheel"); cmd(growl); ticks(ctx, 6); quiet(ctx, "twerk, a dragon growls", "twerkwheel"); FilmTest.shot(ctx, out, "quiet_twerk");
        until(ctx, 1200, m -> m.options.getCameraType() == net.minecraft.client.CameraType.FIRST_PERSON); ticks(ctx, 24); cmd(growl); ticks(ctx, 6); var d = heard(ctx); check("after the twerk the world is loud again " + d, d.getOrDefault("minecraft:entity.ender_dragon.growl", 0f) > .1);
        check("the server answers", !cmd("list").equals("FAILED")); log("finished " + root + ", " + bad + " failed"); cmd("stop"); for (int i = 0; i < 400 && ctx.computeOnClient(m -> m.level != null); i++) ctx.waitTick(); ctx.runOnClient(m -> m.setScreen(new TitleScreen())); ctx.waitTicks(10);
    }
}
