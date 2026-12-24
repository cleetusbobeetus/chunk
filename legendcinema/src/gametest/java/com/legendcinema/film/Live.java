package com.legendcinema.film;

import com.legendcinema.LegendCinema;
import com.legendcinema.client.CineClient;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.DeathScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Items;

import java.io.DataInputStream;
import java.net.Socket;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/** The way a streamer plays: a real server of its own with every mod of the game (FILM_SERVER = its port, RCON on the next one), and this game joined to it. */
final class Live {
    private static int bad; private static String was; private static final List<String> SEEN = new ArrayList<>();
    private static void log(String s) { LegendCinema.LOG.info("[LIVE] {}", s); }
    private static void check(String what, boolean ok) { if (!ok) bad++; log((ok ? "PASS " : "FAIL ") + what); }
    private static Socket rcon; private static int port;
    private static void send(int type, String body) throws Exception { byte[] b = body.getBytes(StandardCharsets.UTF_8); ByteBuffer o = ByteBuffer.allocate(14 + b.length).order(ByteOrder.LITTLE_ENDIAN); o.putInt(10 + b.length).putInt(7).putInt(type).put(b).put((byte) 0).put((byte) 0); rcon.getOutputStream().write(o.array()); }
    private static String read() throws Exception { DataInputStream in = new DataInputStream(rcon.getInputStream()); int n = Integer.reverseBytes(in.readInt()); byte[] b = new byte[n]; in.readFully(b); return new String(b, 8, n - 10, StandardCharsets.UTF_8); }
    private static String cmd(String c) { try { if (rcon == null) { rcon = new Socket("127.0.0.1", port); rcon.setSoTimeout(30000); send(3, "test"); read(); } send(2, c); String r = read(); log("> " + c + "  =  " + r.replace('\n', ' ')); return r; } catch (Exception e) { rcon = null; log("> " + c + "  FAILED " + e); return "FAILED"; } }

    /** One tick, the way a player lives it: gets up when dead, closes questions. Notes every movie that starts. */
    private static void tick(ClientGameTestContext ctx) {
        ctx.waitTick(); String now = ctx.computeOnClient(c -> { if (c.player != null && c.player.isDeadOrDying() && c.screen instanceof DeathScreen && c.player.deathTime >= 20) { c.player.respawn(); c.setScreen(null); } return CineClient.playing() ? CineClient.now() : null; });
        if (now != null && !now.equals(was)) { SEEN.add(now); log("movie: " + now); } if (now == null && was != null) log("movie over: " + was); was = now;
    }
    private static void ticks(ClientGameTestContext ctx, int n) { for (int i = 0; i < n; i++) tick(ctx); }
    private interface Q { boolean ok(net.minecraft.client.Minecraft c); }
    private static boolean until(ClientGameTestContext ctx, int max, Q q) { for (int i = 0; i < max; i++) { if (ctx.computeOnClient(q::ok)) return true; tick(ctx); } return false; }
    private static boolean here(ClientGameTestContext ctx) { return ctx.computeOnClient(c -> c.player != null && c.level != null && c.getConnection() != null && c.getConnection().getConnection().isConnected()); }
    private static String dim(ClientGameTestContext ctx) { return ctx.computeOnClient(c -> c.level == null ? "none" : c.level.dimension().location().getPath()); }
    private static void idle(ClientGameTestContext ctx, int quiet, int max) { int q = 0; for (int i = 0; i < max && q < quiet; i++) { tick(ctx); q = was == null ? q + 1 : 0; } }
    private static long movies(String like, int from) { return SEEN.subList(from, SEEN.size()).stream().filter(s -> s.startsWith(like)).count(); }

    private static long nukes(int from) { return movies("moon", from) + movies("nuke", from) + movies("elf_nuke", from) + movies("gold", from); }

    /** The server and the player's own game mean the same player: what they are given shows up, and both know the same place. */
    private static void agree(ClientGameTestContext ctx, String me, String when) {
        cmd("item replace entity " + me + " inventory.20 with minecraft:nether_star 3");      // not /give: that one sends the bag by itself, also for a player the server has stopped ticking
         boolean item = until(ctx, 60, c -> c.player != null && c.player.getInventory().hasAnyMatching(i -> i.is(Items.NETHER_STAR))); cmd("clear " + me + " minecraft:nether_star");
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("\\[(-?[0-9.E]+)d, (-?[0-9.E]+)d, (-?[0-9.E]+)d]").matcher(cmd("data get entity " + me + " Pos")); double[] at = ctx.computeOnClient(c -> new double[]{c.player.getX(), c.player.getY(), c.player.getZ()}); double off = m.find() ? Math.hypot(Double.parseDouble(m.group(1)) - at[0], Double.parseDouble(m.group(3)) - at[2]) : 9999;
        check(when + ": server and game agree (item " + item + ", " + Math.round(off) + " blocks apart)", item && off < 8);
    }

    static void run(ClientGameTestContext ctx, Path out, String server, String root) {
        port = Integer.parseInt(server) + 1; String addr = "127.0.0.1:" + server, gift = root + " " + System.getenv().getOrDefault("FILM_WORD", "run") + " "; boolean regen = !"obfd".equals(root);
        ctx.runOnClient(c -> ConnectScreen.startConnecting(new TitleScreen(), c, ServerAddress.parseString(addr), new ServerData("live", addr, ServerData.Type.OTHER), false, null));
        for (int i = 0; i < 1500 && !here(ctx); i++) ctx.waitTick(); check("joined the server", here(ctx)); if (!here(ctx)) { FilmTest.shot(ctx, out, "live_0_nojoin"); return; }
        ticks(ctx, 60); String me = ctx.computeOnClient(c -> c.player.getName().getString()); cmd("op " + me); cmd("gamemode survival @a"); cmd(root + " start"); ticks(ctx, 200); ctx.runOnClient(c -> { if (c.screen != null) { log("closing " + c.screen.getTitle().getString()); c.setScreen(null); } }); FilmTest.shot(ctx, out, "live_1_start");
        // a new run in the middle of TO THE MOON
        cmd("cinema next moon"); cmd(gift + "nuke viewer=MoonFan"); check("a nuke gift plays TO THE MOON", until(ctx, 600, c -> "moon".equals(CineClient.now()) && CineClient.playing()));
        if (regen) { until(ctx, 600, c -> CineClient.beat() > 20 || !CineClient.playing()); ctx.runOnClient(c -> c.getConnection().sendCommand("l")); check("/l ends the movie", until(ctx, 300, c -> !CineClient.playing())); ticks(ctx, 100); check("in the new run, in the overworld and alive", here(ctx) && dim(ctx).equals("overworld") && ctx.computeOnClient(c -> !c.player.isDeadOrDying())); FilmTest.shot(ctx, out, "live_2_newrun"); idle(ctx, 200, 1600); }
        else idle(ctx, 200, 1600);
        // a new run in the middle of a movie that carries a gift: it stops at once, plays again in the new run, and the gift comes once
        if (regen) for (String g : new String[]{"god_kit", "tp_end"}) { boolean kit = g.equals("god_kit"); if (kit) { cmd("clear " + me); ticks(ctx, 20); } int n = SEEN.size(); cmd(gift + g + " viewer=RunFan"); check(g + ": the movie plays", until(ctx, 900, c -> CineClient.playing())); until(ctx, 300, c -> CineClient.beat() > 5 || !CineClient.playing()); ctx.runOnClient(c -> c.getConnection().sendCommand("l"));
            check(g + ": /l ends the movie at once", until(ctx, 40, c -> !CineClient.playing())); check(g + ": it plays again in the new run", until(ctx, 400, c -> CineClient.playing())); until(ctx, 900, c -> !CineClient.playing()); ticks(ctx, 60); check(g + ": played twice, no more " + SEEN.subList(n, SEEN.size()), SEEN.size() - n == 2);
            if (kit) check("the kit is there, once", ctx.computeOnClient(c -> { int k = 0; for (int i = 0; i < c.player.getInventory().getContainerSize(); i++) if (c.player.getInventory().getItem(i).is(Items.NETHERITE_CHESTPLATE)) k++; return k == 1; })); else check("in the End", dim(ctx).equals("the_end")); if (!kit) { cmd("execute in minecraft:overworld run tp " + me + " 0 200 0"); cmd("effect give " + me + " slow_falling 30"); ticks(ctx, 60); ctx.runOnClient(c -> c.getConnection().sendCommand("l")); ticks(ctx, 200); } }
        // a whole nuke of each kind, to the bang
        for (String which : new String[]{"moon", "classic", "elf_nuke", "gold"}) { int n = SEEN.size(); cmd("cinema next " + which); cmd(gift + "nuke viewer=NukeFan"); String id = which.equals("classic") ? "nuke" : which; until(ctx, 1200, c -> CineClient.playing()); check("nuke: " + which, movies(id, n) > 0 || CineClient.playing() && CineClient.now().startsWith(id)); until(ctx, 900, c -> !CineClient.playing()); ticks(ctx, 12); FilmTest.shot(ctx, out, "live_3_" + which); idle(ctx, 160, 1600); check("still joined and alive after it", here(ctx) && ctx.computeOnClient(c -> !c.player.isDeadOrDying())); }
        // God Kit, twice with a death between
        for (int k = 0; k < 2; k++) { cmd("kill " + me); ticks(ctx, 100); idle(ctx, 60, 1600); agree(ctx, me, "after death " + (k + 1)); int n = SEEN.size(); cmd(gift + "god_kit viewer=KitFan"); check("God Kit movie " + (k + 1), until(ctx, 1200, c -> "god_kit".equals(CineClient.now()) && CineClient.playing())); check("God Kit " + (k + 1) + " is worn or in the bag", until(ctx, 900, c -> c.player != null && (c.player.getItemBySlot(EquipmentSlot.CHEST).is(Items.NETHERITE_CHESTPLATE) || c.player.getInventory().contains(new net.minecraft.world.item.ItemStack(Items.NETHERITE_CHESTPLATE)) || c.player.getInventory().hasAnyMatching(i -> i.is(Items.NETHERITE_CHESTPLATE))))); until(ctx, 600, c -> !CineClient.playing()); }
        idle(ctx, 60, 600); FilmTest.shot(ctx, out, "live_4_kit");
        // killed in the middle of the ride: they get to the End when they are back
        if (regen) { cmd("clear " + me); cmd(gift + "tp_end viewer=DeadFan"); until(ctx, 600, c -> CineClient.playing()); until(ctx, 200, c -> CineClient.beat() > 5); cmd("kill " + me); check("killed on the ride: in the End after the respawn", until(ctx, 600, c -> c.level != null && c.level.dimension() == net.minecraft.world.level.Level.END && c.player != null && !c.player.isDeadOrDying())); ticks(ctx, 40); agree(ctx, me, "killed on the ride"); cmd("execute in minecraft:overworld run tp " + me + " 0 200 0"); cmd("effect give " + me + " slow_falling 30"); ticks(ctx, 100); }
        // a pile of gifts in the same second
        int n = SEEN.size(); if (regen) cmd(gift + "tp_end viewer=EndFan"); for (int i = 0; i < 3; i++) cmd(gift + "nuke viewer=Pile" + i); boolean end = false; int quiet = 0;
        for (int i = 0; i < 4200 && (nukes(n) < 3 || was != null) ; i++) { tick(ctx); if (dim(ctx).equals("the_end")) end = true; } for (int i = 0; i < 100; i++) tick(ctx);
        if (regen) { check("pile: the ride to the End played", movies("santa", n) >= 1); check("pile: the player got to the End", end); } check("pile: all three nukes played (" + SEEN.subList(n, SEEN.size()) + ")", nukes(n) == 3); check("still joined after the pile", here(ctx)); FilmTest.shot(ctx, out, "live_5_pile");
        if (regen) { if (!dim(ctx).equals("the_end")) { cmd("execute in minecraft:the_end run tp " + me + " 0 90 0"); ticks(ctx, 60); } ctx.runOnClient(c -> c.getConnection().sendCommand("l")); check("/l from the End leads to the overworld", until(ctx, 600, c -> c.level != null && c.level.dimension() == net.minecraft.world.level.Level.OVERWORLD)); ticks(ctx, 100); check("alive in the new run, nothing playing", ctx.computeOnClient(c -> !c.player.isDeadOrDying() && !CineClient.playing())); FilmTest.shot(ctx, out, "live_6_last"); }
        check("the server answers", !cmd("list").equals("FAILED")); log("movies: " + SEEN); log("finished " + root + ", " + bad + " failed"); cmd("stop"); for (int i = 0; i < 400 && ctx.computeOnClient(c -> c.level != null); i++) ctx.waitTick(); ctx.runOnClient(c -> c.setScreen(new TitleScreen())); ctx.waitTicks(10);
    }
}
