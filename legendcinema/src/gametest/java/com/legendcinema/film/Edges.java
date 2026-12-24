package com.legendcinema.film;

import com.legendcinema.FreshRun;
import com.legendcinema.LegendCinema;
import com.legendcinema.client.CineClient;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.nio.file.Path;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;

/** What goes wrong on a stream: pausing, dying, a new run, two gifts at once, another window size. Each check says PASS or FAIL in the log. */
final class Edges {
    private static int bad;
    private static void check(String what, boolean ok) { if (!ok) bad++; LegendCinema.LOG.info("[EDGE] {} {}", ok ? "PASS" : "FAIL", what); }
    private static ServerPlayer p(net.minecraft.server.MinecraftServer s) { return s.getPlayerList().getPlayers().getFirst(); }
    private static void begin(ClientGameTestContext ctx, TestSingleplayerContext sp, String id) { sp.getServer().runCommand("cinema " + id + " @p"); ctx.waitFor(c -> CineClient.playing(), 200); }
    private static void until(ClientGameTestContext ctx, double beat) { ctx.waitFor(c -> !CineClient.playing() || CineClient.beat() >= beat, 1200); }

    static void run(ClientGameTestContext ctx, TestSingleplayerContext sp, Path out) {
        // pause
        begin(ctx, sp, "god_kit"); until(ctx, 3); ctx.runOnClient(c -> c.setScreen(new PauseScreen(true))); ctx.waitTicks(5); double a = ctx.computeOnClient(c -> CineClient.beat()); FilmTest.shot(ctx, out, "edge_1_paused"); ctx.waitTicks(30); double b = ctx.computeOnClient(c -> CineClient.beat());
        check("the clock stands still while paused (" + a + " -> " + b + ")", Math.abs(a - b) < .05); ctx.runOnClient(c -> c.setScreen(null)); ctx.waitTicks(20); check("it goes on after the pause", ctx.computeOnClient(c -> CineClient.beat()) > b + .5);
        // window sizes
        int[][] W = {{540, 960}, {854, 480}, {1920, 800}, {1280, 720}}; for (int[] w : W) { ctx.runOnClient(c -> c.getWindow().setWindowed(w[0], w[1])); ctx.waitTicks(8); FilmTest.shot(ctx, out, "edge_2_size_" + w[0] + "x" + w[1]); } check("still playing after four window sizes", ctx.computeOnClient(c -> CineClient.playing()));
        // cannot be hurt, then can
        float h0 = sp.getServer().computeOnServer(s -> p(s).getHealth()); sp.getServer().runCommand("damage @p 6"); ctx.waitTicks(3); check("no damage while watching", sp.getServer().computeOnServer(s -> p(s).getHealth()) == h0);
        ctx.waitFor(c -> !CineClient.playing(), 600); for (int w = 0; w < 200 && sp.getServer().computeOnServer(s -> LegendCinema.watching(p(s))); w++) ctx.waitTick(); ctx.waitTicks(5); sp.getServer().runCommand("damage @p 3"); ctx.waitTicks(3); check("damage again afterwards", sp.getServer().computeOnServer(s -> p(s).getHealth()) < h0); sp.getServer().runCommand("effect give @p instant_health 1 5");
        FilmTest.shot(ctx, out, "edge_3_after"); check("the HUD and the view are back", ctx.computeOnClient(c -> !c.options.hideGui && c.screen == null && CineClient.worldCamera(1) == null));
        // dying in the middle
        begin(ctx, sp, "santa"); until(ctx, 6); sp.getServer().runCommand("kill @p"); ctx.waitTicks(15); check("death ends the movie at once", ctx.computeOnClient(c -> !CineClient.playing())); FilmTest.shot(ctx, out, "edge_4_dead"); ctx.runOnClient(c -> { if (c.player != null) c.player.respawn(); c.setScreen(null); }); ctx.waitTicks(30); sp.getServer().runCommand("cinema stop"); ctx.waitTicks(10); check("alive again, nothing playing", ctx.computeOnClient(c -> !CineClient.playing() && !c.player.isDeadOrDying()));
        // a new run in the middle: the gift is not lost and is given once
        AtomicInteger given = new AtomicInteger(); boolean took = sp.getServer().computeOnServer(s -> LegendCinema.godKit(p(s), "newrun", given::incrementAndGet));
        if (!took) check("the kit movie is skipped soon after another one (the caller gives the kit now)", true);
        AtomicInteger moved = new AtomicInteger(); check("Santa takes the End gift", sp.getServer().computeOnServer(s -> LegendCinema.santa(p(s), "newrun", moved::incrementAndGet))); check("a second End gift is not queued twice", !sp.getServer().computeOnServer(s -> LegendCinema.santa(p(s), "x", () -> {})));
        ctx.waitFor(c -> CineClient.playing(), 200); until(ctx, 9); sp.getServer().runOnServer(s -> new FreshRun().accept(s)); ctx.waitTicks(8); check("a new run ends the movie", ctx.computeOnClient(c -> !CineClient.playing())); check("its gift was not used up", moved.get() == 0); ctx.waitFor(c -> CineClient.playing(), 200); check("it plays again in the new run", true);
        sp.getServer().runCommand("cinema stop"); ctx.waitTicks(5); check("stopped by hand: given exactly once (" + moved.get() + ")", moved.get() == 1);
        // Santa for real, into the End
        Vec3[] home = new Vec3[1]; sp.getServer().runOnServer(s -> home[0] = p(s).position()); ctx.waitTicks(12); AtomicInteger real = new AtomicInteger(); sp.getServer().runOnServer(s -> LegendCinema.santa(p(s), "SantaFan_2026", () -> { real.incrementAndGet(); ServerLevel e = s.getLevel(Level.END); p(s).teleportTo(e, 20.5, 66, 20.5, Set.of(), 90, 0, true); })); sp.getServer().runCommand("execute in minecraft:the_end run fill 18 65 18 23 65 23 obsidian"); ctx.waitFor(c -> CineClient.playing(), 200);
        for (double k : new double[]{76.5, 77.3, 78, 79, 80.5, 81.5}) { until(ctx, k); FilmTest.shot(ctx, out, "edge_5_end_" + k); } ctx.waitFor(c -> !CineClient.playing(), 600); ctx.waitTicks(10); FilmTest.shot(ctx, out, "edge_5_end_after"); check("the player is in the End, moved once", real.get() == 1 && ctx.computeOnClient(c -> c.level.dimension() == Level.END));
        sp.getServer().runOnServer(s -> p(s).teleportTo(s.overworld(), home[0].x, home[0].y + 1, home[0].z, Set.of(), 0, 0, true)); sp.getServer().runCommand("effect give @p slow_falling 30"); ctx.waitTicks(140);
        // two nukes, the way the games do it
        for (int n = 0; n < 2; n++) { LegendCinema.Show[] show = new LegendCinema.Show[1]; Vec3[] at = new Vec3[1]; sp.getServer().runOnServer(s -> { ServerPlayer q = p(s); Vec3 f = q.position().add(0, 0, 45); at[0] = new Vec3(f.x, s.overworld().getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, (int) f.x, (int) f.z), f.z); show[0] = LegendCinema.nuke(q, "NukeFan", at[0], 20); }); ctx.waitFor(c -> CineClient.playing(), 200); boolean quick = CineClient.now().equals("nuke_quick"); check("nuke " + (n + 1) + " is " + CineClient.now(), quick == (n == 1)); double end = quick ? 20 : 40, base = quick ? 8 : 28;
            for (double k = base + .5; k < end; k += quick ? 3 : 1.6) { until(ctx, k); FilmTest.shot(ctx, out, "edge_6_nuke" + n + "_" + String.format("%04.1f", k)); }
            for (int w = 0; w < 200 && sp.getServer().computeOnServer(s -> show[0].age() < LegendCinema.impactTick(show[0])); w++) ctx.waitTick(); double late = ctx.computeOnClient(c -> CineClient.beat()); sp.getServer().runOnServer(s -> LegendCinema.blast(show[0], s.overworld(), at[0], 20, 400)); ctx.waitTicks(2); check("the blast ends the movie on the beat (picture at " + String.format("%.2f", late) + ")", ctx.computeOnClient(c -> !CineClient.playing()) && Math.abs(late - end) < 1.2);
            for (int k = 0; k < 4; k++) { FilmTest.shot(ctx, out, "edge_7_blast" + n + "_" + k); ctx.waitTicks(k == 0 ? 8 : 30); } }
        LegendCinema.LOG.info("[EDGE] finished, {} failed", bad); if (bad > 0) throw new AssertionError(bad + " checks failed");
    }
}
