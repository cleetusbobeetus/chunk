package com.legendcinema.film;

import com.legendcinema.client.CineClient;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.world.level.Level;

import java.nio.file.Path;

import static com.legendcinema.film.Locked.*;

/** The JAIL and TELEPORT TO NETHER gifts on a game's real server (FILM_NAUGHTY=1 with FILM_SERVER): the movie, then the real thing on its beat, whatever happens in between. */
final class Naughty {
    private static boolean caged(ClientGameTestContext ctx) { c = ctx.computeOnClient(m -> new int[]{m.player.blockPosition().getX(), m.player.blockPosition().getY(), m.player.blockPosition().getZ()}); return cage(ctx) == 45; }
    private static boolean nether(ClientGameTestContext ctx) { return ctx.computeOnClient(m -> m.level != null && m.level.dimension() == Level.NETHER); }
    private static boolean plays(ClientGameTestContext ctx, int wait, String id) { return until(ctx, wait, m -> CineClient.playing() && id.equals(CineClient.now())); }
    private static void beat(ClientGameTestContext ctx, double b) { until(ctx, 300, m -> !CineClient.playing() || CineClient.beat() >= b); }
    private static void end(ClientGameTestContext ctx) { until(ctx, 600, m -> !CineClient.playing()); }
    private static boolean lockedSoon(ClientGameTestContext ctx, int max) { for (int i = 0; i < max; i += 5) { if (here(ctx) && ctx.computeOnClient(m -> !m.player.isDeadOrDying()) && caged(ctx)) return true; ticks(ctx, 5); } return false; }
    private static void free(ClientGameTestContext ctx) { for (int i = 0; i < 3000; i += 20) { if (!caged(ctx)) break; ticks(ctx, 20); } ticks(ctx, 20); }
    private static void home(ClientGameTestContext ctx, String me) { cmd("execute in minecraft:overworld run tp " + me + " 0 200 0"); cmd("effect give " + me + " slow_falling 30 0 true"); until(ctx, 400, m -> m.level != null && m.level.dimension() == Level.OVERWORLD); ticks(ctx, 200); }

    static void run(ClientGameTestContext ctx, Path out, String server, String root) {
        port = Integer.parseInt(server) + 1; String word = System.getenv().getOrDefault("FILM_WORD", "run"), gift = root + " " + word + " "; boolean jenny = "jenny".equals(root), chat = "chunkchange".equals(root) || "acrandomvote".equals(root), regen = chat || jenny; int wait = jenny ? 1500 : 400;
        join(ctx); check("joined the server", here(ctx)); if (!here(ctx)) { FilmTest.shot(ctx, out, "naughty_nojoin"); return; }
        String me = ctx.computeOnClient(m -> m.player.getName().getString()); cmd("op " + me); cmd("gamemode survival @a"); cmd(root + " start"); ticks(ctx, 200); if (chat) cmd(root + " stop"); cmd("gamerule keepInventory true"); cmd("difficulty peaceful"); if (regen) cmd((jenny ? "chunkchange" : root) + " config jailduration 15"); ctx.runOnClient(m -> m.setScreen(null)); String eff = "effect give " + me + " fire_resistance 9999 0 true"; cmd(eff);
        // jail: the movie first, the cage on its beat; a trip to the Nether that comes meanwhile waits for the end of the jail
        cmd(gift + "jail viewer=CopFan"); check("jail: the movie plays", plays(ctx, wait, "jail")); beat(ctx, 5); cmd(gift + "tp_nether viewer=TripFan"); beat(ctx, 12.4); FilmTest.shot(ctx, out, "naughty_1_jail"); check("jail: no cage before the cue", !caged(ctx)); beat(ctx, 16.6); check("jail: the real cage stands on its beat", lockedSoon(ctx, 20)); end(ctx); ticks(ctx, 20); holds(ctx, "jail: after the movie"); FilmTest.shot(ctx, out, "naughty_2_jailed");
        check("the trip waited for the jail to end, then Santa comes", plays(ctx, jenny ? 3000 : 1500, "nether") && !caged(ctx)); beat(ctx, 8); FilmTest.shot(ctx, out, "naughty_3_nether"); check("nether: not there yet", !nether(ctx)); end(ctx); check("nether: there", nether(ctx) || until(ctx, 100, m -> m.level.dimension() == Level.NETHER)); ticks(ctx, 40); check("nether: alive, own camera", ctx.computeOnClient(m -> !m.player.isDeadOrDying() && m.options.getCameraType() == net.minecraft.client.CameraType.FIRST_PERSON)); FilmTest.shot(ctx, out, "naughty_4_there");
        home(ctx, me);
        // killed in the middle of either: locked up, or in the Nether, after the respawn
        cmd(gift + "jail viewer=DeadFan"); check("jail again", plays(ctx, wait, "jail")); beat(ctx, 6); cmd("kill " + me); ticks(ctx, 60); check("killed in the arrest: locked up after the respawn", lockedSoon(ctx, 400)); free(ctx); cmd(eff);
        cmd(gift + "tp_nether viewer=DeadFan"); check("nether again", plays(ctx, wait, "nether")); beat(ctx, 6); cmd("kill " + me); check("killed on the way: in the Nether after the respawn", until(ctx, 500, m -> m.level != null && m.level.dimension() == Level.NETHER && m.player != null && !m.player.isDeadOrDying())); cmd(eff); ticks(ctx, 40); home(ctx, me);
        // leaves in the middle and comes back
        cmd(gift + "jail viewer=LeaveFan"); plays(ctx, wait, "jail"); beat(ctx, 5); ctx.runOnClient(m -> m.getConnection().getConnection().disconnect(net.minecraft.network.chat.Component.literal("bye"))); for (int i = 0; i < 200 && ctx.computeOnClient(m -> m.level != null); i++) ctx.waitTick(); ctx.waitTicks(40); join(ctx); check("left in the arrest: locked up on coming back", lockedSoon(ctx, 200)); free(ctx);
        // two arrests at once: one movie, the time of both
        cmd(gift + "jail viewer=One"); cmd(gift + "jail viewer=Two"); check("two at once: the movie", plays(ctx, wait, "jail")); end(ctx); check("two at once: locked up", lockedSoon(ctx, 40)); check("two at once: no second movie in the cell", !until(ctx, 100, m -> CineClient.playing())); free(ctx); ticks(ctx, jenny ? 700 : 60); free(ctx);
        // a new run in the middle: the gift was paid for, so it plays again there
        if (regen) { for (String id : new String[]{"jail", "nether"}) { cmd(gift + (id.equals("jail") ? "jail" : "tp_nether") + " viewer=RunFan"); plays(ctx, wait, id); beat(ctx, 5); ctx.runOnClient(m -> m.getConnection().sendCommand("l")); check(id + ": /l ends the movie", until(ctx, 100, m -> !CineClient.playing())); check(id + ": it plays in the new run", plays(ctx, 600, id)); end(ctx); ticks(ctx, 40); check(id + ": and does what it says", id.equals("jail") ? lockedSoon(ctx, 60) : nether(ctx)); if (id.equals("jail")) free(ctx); } home(ctx, me); }
        // an emergency stop in the middle: nobody is locked up afterwards
        if (chat) { cmd(gift + "jail viewer=StopFan"); plays(ctx, wait, "jail"); beat(ctx, 5); cmd(root + " reset"); end(ctx); ticks(ctx, 60); check("a reset in the middle: free", !caged(ctx)); }
        check("the server answers", !cmd("list").equals("FAILED")); log("finished " + root + ", " + bad + " failed"); cmd("stop"); for (int i = 0; i < 400 && ctx.computeOnClient(m -> m.level != null); i++) ctx.waitTick(); ctx.runOnClient(m -> m.setScreen(new TitleScreen())); ctx.waitTicks(10);
    }
}
