package com.legendcinema.film;

import com.legendcinema.client.CineClient;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.InactivityFpsLimit;
import net.minecraft.client.Screenshot;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Boots the game in a small window, stops a movie at given beats and saves the pictures.
 * FILM_SHOTS="nuke:1,4,8.2;god_kit:2"  FILM_OUT=folder  FILM_RUN="nuke god_kit": plays them for real and prints the frame rate.
 */
public class FilmTest implements FabricClientGameTest {
    private static String env(String k, String d) { String v = System.getenv(k); return v == null || v.isBlank() ? d : v; }
    @Override
    public void runTest(ClientGameTestContext ctx) {
        Path out = Path.of(env("FILM_OUT", "build/film")); int w = Integer.parseInt(env("FILM_W", "1280")), h = Integer.parseInt(env("FILM_H", "720"));
        ctx.runOnClient(c -> { c.getWindow().setWindowed(w, h); c.options.inactivityFpsLimit().set(InactivityFpsLimit.MINIMIZED); c.options.framerateLimit().set(Integer.parseInt(env("FILM_FPS", "30"))); c.options.pauseOnLostFocus = false; c.options.enableVsync().set(false); c.options.renderDistance().set(8); c.options.getSoundSourceOptionInstance(net.minecraft.sounds.SoundSource.MASTER).set(Double.parseDouble(env("FILM_VOL", "0.8"))); });
        if (!env("FILM_SERVER", "").isEmpty()) { try { Files.createDirectories(out); } catch (Exception e) { throw new RuntimeException(e); } if (!env("FILM_HUSH", "").isEmpty()) Quiet.run(ctx, out, env("FILM_SERVER", ""), env("FILM_GAME", "chunkchange")); else if (!env("FILM_NAUGHTY", "").isEmpty()) Naughty.run(ctx, out, env("FILM_SERVER", ""), env("FILM_GAME", "")); else if (!env("FILM_JAIL", "").isEmpty()) Locked.run(ctx, out, env("FILM_SERVER", ""), env("FILM_GAME", "")); else if (!env("FILM_BAG", "").isEmpty()) Bag.run(ctx, out, env("FILM_SERVER", ""), env("FILM_GAME", "")); else if (!env("FILM_ORBITAL", "").isEmpty()) Orbital.run(ctx, out, env("FILM_SERVER", ""), env("FILM_GAME", "")); else Live.run(ctx, out, env("FILM_SERVER", ""), env("FILM_GAME", "")); return; }
        try (TestSingleplayerContext sp = (env("FILM_FLAT", "").isEmpty() ? ctx.worldBuilder().setUseConsistentSettings(false).adjustSettings(s -> s.setSeed(env("FILM_SEED", "legend7"))) : ctx.worldBuilder()).create()) {
            ctx.waitTicks(80); Files.createDirectories(out); sp.getServer().runCommand("time set day"); sp.getServer().runCommand("weather clear"); sp.getServer().runCommand("gamemode survival @a");
            ctx.runOnClient(c -> c.options.fov().set(Integer.parseInt(env("FILM_FOV", "70"))));
            if (!env("FILM_BOX", "").isEmpty()) { sp.getServer().runCommand("effect give @p minecraft:levitation 3 0 true"); sp.getServer().runCommand("tp @p 0.5 200 0.5"); ctx.waitTicks(80); for (String c : new String[]{"fill -15 195 -15 15 214 15 minecraft:bedrock", "fill 0 200 0 0 201 0 minecraft:air", "effect clear @p", "tp @p 0.5 200 0.5"}) sp.getServer().runCommand(c); ctx.waitTicks(20); if (!sp.getServer().computeOnServer(q -> q.overworld().getBlockState(new net.minecraft.core.BlockPos(5, 202, 5)).is(net.minecraft.world.level.block.Blocks.BEDROCK))) throw new AssertionError("the box was not built"); }     // walled in: the camera has nowhere to go
            for (String part : env("FILM_SHOTS", "").split(";")) { if (part.isBlank()) continue; String id = part.substring(0, part.indexOf(':'));
                CineClient.seek = 0; sp.getServer().runCommand("cinema " + id + " @p"); ctx.waitFor(c -> CineClient.playing(), 200);
                for (String b : part.substring(part.indexOf(':') + 1).split(",")) { CineClient.seek = Double.parseDouble(b); ctx.waitTicks(2); shot(ctx, out, id + "_" + String.format("%05.2f", CineClient.seek)); }
                CineClient.seek = -1; ctx.runOnClient(c -> CineClient.stop()); sp.getServer().runCommand("cinema stop"); ctx.waitTicks(12);
            }
            for (String s : env("FILM_BLAST", "").split(",")) { if (s.isBlank()) continue; ctx.runOnClient(c -> CineClient.testBlast(12, 0, 34, 20, Double.parseDouble(s))); ctx.waitTicks(1); shot(ctx, out, "blast_" + String.format("%05.2f", Double.parseDouble(s))); }
            for (String id : env("FILM_RUN", "").split(" ")) { if (id.isBlank()) continue; sp.getServer().runCommand("cinema " + id + " @p"); ctx.waitFor(c -> CineClient.playing(), 200); ctx.waitFor(c -> !CineClient.playing(), 1200); ctx.waitTicks(20); }
            if (!env("FILM_EDGE", "").isEmpty()) Edges.run(ctx, sp, out);
            if (!env("FILM_GAME", "").isEmpty()) Games.run(ctx, sp, out, env("FILM_GAME", ""), !env("FILM_ISLAND", "").isEmpty());
        } catch (Exception e) { throw new RuntimeException(e); }
    }
    static void shot(ClientGameTestContext ctx, Path out, String name) {
        boolean[] done = {false}; ctx.runOnClient(c -> Screenshot.takeScreenshot(c.getMainRenderTarget(), im -> { try (im) { im.writeToFile(new File(out.toFile(), name + ".png")); } catch (Exception e) { throw new RuntimeException(e); } done[0] = true; })); ctx.waitFor(c -> done[0], 100);
    }
}
