package com.legendcinema.film;

import com.legendcinema.LegendCinema;
import com.legendcinema.client.CineClient;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.CameraType;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.DeathScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.resolver.ServerAddress;

import java.io.DataInputStream;
import java.net.Socket;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;

/** The CLEAR INVENTORY gift on a game's real server (FILM_BAG=1 with FILM_SERVER): the elf's movie plays, what the player has goes on its beat, whatever happens in between. */
final class Bag {
    private static final java.util.List<String> OURS = java.util.List.of("elf", "elf_zip", "dragon");
    private static int bad, port, started; private static boolean was; private static Socket rcon;
    private static void log(String s) { LegendCinema.LOG.info("[BAG] {}", s); }
    private static void check(String what, boolean ok) { if (!ok) bad++; log((ok ? "PASS " : "FAIL ") + what); }
    private static void send(int type, String body) throws Exception { byte[] b = body.getBytes(StandardCharsets.UTF_8); ByteBuffer o = ByteBuffer.allocate(14 + b.length).order(ByteOrder.LITTLE_ENDIAN); o.putInt(10 + b.length).putInt(7).putInt(type).put(b).put((byte) 0).put((byte) 0); rcon.getOutputStream().write(o.array()); }
    private static String read() throws Exception { DataInputStream in = new DataInputStream(rcon.getInputStream()); int n = Integer.reverseBytes(in.readInt()); byte[] b = new byte[n]; in.readFully(b); return new String(b, 8, n - 10, StandardCharsets.UTF_8); }
    private static String cmd(String c) { try { if (rcon == null) { rcon = new Socket("127.0.0.1", port); rcon.setSoTimeout(30000); send(3, "test"); read(); } send(2, c); String r = read(); log("> " + c + "  =  " + r.replace('\n', ' ')); return r; } catch (Exception e) { rcon = null; log("> " + c + "  FAILED " + e); return "FAILED"; } }
    private static void tick(ClientGameTestContext ctx) {
        ctx.waitTick(); boolean now = ctx.computeOnClient(c -> { if (c.player != null && c.player.isDeadOrDying() && c.screen instanceof DeathScreen && c.player.deathTime >= 20) { c.player.respawn(); c.setScreen(null); } return CineClient.playing() && OURS.contains(CineClient.now()); });
        if (now && !was) { started++; log(ctx.computeOnClient(c -> CineClient.now()) + " starts (" + started + ")"); } was = now;
    }
    private static void ticks(ClientGameTestContext ctx, int n) { for (int i = 0; i < n; i++) tick(ctx); }
    private interface Q { boolean ok(net.minecraft.client.Minecraft c); }
    private static boolean until(ClientGameTestContext ctx, int max, Q q) { for (int i = 0; i < max; i++) { if (ctx.computeOnClient(q::ok)) return true; tick(ctx); } return false; }
    private static boolean here(ClientGameTestContext ctx) { return ctx.computeOnClient(c -> c.player != null && c.level != null && c.getConnection() != null && c.getConnection().getConnection().isConnected()); }
    private static void join(ClientGameTestContext ctx) { String addr = "127.0.0.1:" + (port - 1); ctx.runOnClient(c -> ConnectScreen.startConnecting(new TitleScreen(), c, ServerAddress.parseString(addr), new ServerData("live", addr, ServerData.Type.OTHER), false, null)); for (int i = 0; i < 1500 && !here(ctx); i++) ctx.waitTick(); ticks(ctx, 60); }
    private static final String[] WORN = {"armor.head with minecraft:diamond_helmet", "armor.chest with minecraft:golden_chestplate", "armor.legs with minecraft:netherite_leggings", "armor.feet with minecraft:iron_boots", "weapon.offhand with minecraft:shield", "hotbar.0 with minecraft:diamond_sword", "inventory.4 with minecraft:golden_apple 12"};
    /** How many of the seven things above the server says they still have. */
    private static int has(String me) { String d = cmd("data get entity " + me + " Inventory") + cmd("data get entity " + me + " equipment"); int n = 0; for (String w : WORN) if (d.contains(w.substring(w.indexOf("minecraft:")).split(" ")[0])) n++; return n; }
    private static void dress(ClientGameTestContext ctx, String me) { cmd("clear " + me); for (String w : WORN) cmd("item replace entity " + me + " " + w); ticks(ctx, 20); }

    static void run(ClientGameTestContext ctx, Path out, String server, String root) {
        port = Integer.parseInt(server) + 1; boolean jenny = "jenny".equals(root); int wait = jenny ? 1500 : 300;      /* JENNY MOD leaves 30 seconds between two of the same gift */ boolean regen = !"obfd".equals(root) && !"mobspawn".equals(root); String gift = root + " " + System.getenv().getOrDefault("FILM_WORD", "run") + " clear_inventory viewer=";
        join(ctx); check("joined the server", here(ctx)); if (!here(ctx)) { FilmTest.shot(ctx, out, "bag_nojoin"); return; }
        String me = ctx.computeOnClient(c -> c.player.getName().getString()); cmd("op " + me); cmd("gamemode survival @a"); cmd(root + " start"); ticks(ctx, 200); ctx.runOnClient(c -> c.setScreen(null));
        // the whole of it
        dress(ctx, me); check("dressed", has(me) == 7); cmd("cinema next elf"); cmd(gift + "ElfFan"); check("the elf comes", until(ctx, wait, c -> CineClient.playing() && "elf".equals(CineClient.now())));
        for (double b : new double[]{2.6, 5.3, 8.5, 10.6}) { until(ctx, 200, c -> CineClient.beat() >= b); FilmTest.shot(ctx, out, String.format("bag_%04.1f", b)); }
        until(ctx, 200, c -> CineClient.beat() >= 12.5); check("still theirs before the elf is gone", has(me) == 7); until(ctx, 200, c -> CineClient.beat() >= 15.2 || !CineClient.playing()); check("nothing left when he is", has(me) == 0); FilmTest.shot(ctx, out, "bag_15.2");
        check("it ends by itself", until(ctx, 200, c -> !CineClient.playing())); ticks(ctx, 20); check("own camera, empty on the player's own screen too", ctx.computeOnClient(c -> c.options.getCameraType() == CameraType.FIRST_PERSON && c.player.getInventory().isEmpty())); FilmTest.shot(ctx, out, "bag_after");
        // the other two: theirs until the beat it happens on, then gone
        for (String id : new String[]{"elf_zip", "dragon"}) { boolean zip = id.equals("elf_zip"); double cue = zip ? 6 : 17; dress(ctx, me); cmd("cinema next " + id); cmd(gift + "Fan"); check(id + " comes", until(ctx, wait, c -> CineClient.playing() && id.equals(CineClient.now())));
            for (double b : zip ? new double[]{2.4, 4} : new double[]{7, 10.4, 13}) { until(ctx, 200, c -> CineClient.beat() >= b || !CineClient.playing()); FilmTest.shot(ctx, out, String.format("bag_%s_%04.1f", id, b)); } if (!zip) check(id + ": still theirs", has(me) == 7); until(ctx, 200, c -> CineClient.beat() >= cue + 1 || !CineClient.playing()); check(id + ": nothing left", has(me) == 0); check(id + " ends by itself", until(ctx, 200, c -> !CineClient.playing())); ticks(ctx, 20); check(id + ": own camera", ctx.computeOnClient(c -> c.options.getCameraType() == CameraType.FIRST_PERSON && c.player.getInventory().isEmpty())); FilmTest.shot(ctx, out, "bag_" + id + "_after"); }
        // twice at once: one movie or two, but the second never leaves anything
        dress(ctx, me); int n = started; cmd(gift + "One"); cmd(gift + "Two"); if (jenny) { until(ctx, wait, c -> CineClient.playing()); until(ctx, 900, c -> !CineClient.playing()); until(ctx, wait, c -> CineClient.playing()); } ticks(ctx, 60); until(ctx, 900, c -> !CineClient.playing()); ticks(ctx, 80); until(ctx, 400, c -> !CineClient.playing()); check("two gifts at once: " + (started - n) + " movie(s), empty", started > n && has(me) == 0);
        // killed in the middle, items kept
        cmd("gamerule keepInventory true"); dress(ctx, me); cmd("cinema next dragon"); cmd(gift + "DeadFan"); until(ctx, wait, c -> CineClient.playing()); until(ctx, 200, c -> CineClient.beat() > 5); cmd("kill " + me); ticks(ctx, 100); until(ctx, 900, c -> !CineClient.playing() && !c.player.isDeadOrDying()); ticks(ctx, 60); until(ctx, 600, c -> !CineClient.playing()); check("killed in the middle: back, alive, empty", here(ctx) && has(me) == 0);
        // a new run in the middle
        if (regen) { dress(ctx, me); cmd("cinema next dragon"); cmd(gift + "RunFan"); until(ctx, wait, c -> CineClient.playing()); until(ctx, 200, c -> CineClient.beat() > 5); ctx.runOnClient(c -> c.getConnection().sendCommand("l")); check("/l ends the movie", until(ctx, 100, c -> !CineClient.playing())); ticks(ctx, 200); until(ctx, 600, c -> !CineClient.playing()); check("in the new run, alive, empty", here(ctx) && ctx.computeOnClient(c -> !c.player.isDeadOrDying()) && has(me) == 0); }
        // gone in the middle, and back
        dress(ctx, me); cmd("cinema next elf"); cmd(gift + "LeaveFan"); until(ctx, wait, c -> CineClient.playing()); until(ctx, 200, c -> CineClient.beat() > 5); ctx.runOnClient(c -> { c.getConnection().getConnection().disconnect(net.minecraft.network.chat.Component.literal("bye")); }); for (int i = 0; i < 200 && ctx.computeOnClient(c -> c.level != null); i++) ctx.waitTick(); ctx.waitTicks(40); join(ctx); until(ctx, 600, c -> !CineClient.playing()); log("left in the middle: has " + has(me) + " of 7"); check("back after leaving, no movie stuck", here(ctx) && ctx.computeOnClient(c -> !CineClient.playing()));
        // and it still works
        dress(ctx, me); cmd(gift + "Last"); check("it plays again", until(ctx, wait, c -> CineClient.playing())); until(ctx, 600, c -> !CineClient.playing()); ticks(ctx, 20); check("and takes it all again", has(me) == 0);
        check("the server answers", !cmd("list").equals("FAILED")); log("finished " + root + ", " + bad + " failed"); cmd("stop"); for (int i = 0; i < 400 && ctx.computeOnClient(c -> c.level != null); i++) ctx.waitTick(); ctx.runOnClient(c -> c.setScreen(new TitleScreen())); ctx.waitTicks(10);
    }
}
