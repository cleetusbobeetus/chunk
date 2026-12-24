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

/** The jail, lava and web chunks and the Heart Me alert on a game's real server (FILM_JAIL=1 with FILM_SERVER; owner, 2026-12-24): nothing opens the jail before its time, webs drop no string, a small gift's kit has its alert. */
final class Locked {
    static int bad, port, started; private static boolean was; private static Socket rcon;
    static void log(String s) { LegendCinema.LOG.info("[LOCK] {}", s); }
    static void check(String what, boolean ok) { if (!ok) bad++; log((ok ? "PASS " : "FAIL ") + what); }
    private static void send(int type, String body) throws Exception { byte[] b = body.getBytes(StandardCharsets.UTF_8); ByteBuffer o = ByteBuffer.allocate(14 + b.length).order(ByteOrder.LITTLE_ENDIAN); o.putInt(10 + b.length).putInt(7).putInt(type).put(b).put((byte) 0).put((byte) 0); rcon.getOutputStream().write(o.array()); }
    private static String read() throws Exception { DataInputStream in = new DataInputStream(rcon.getInputStream()); int n = Integer.reverseBytes(in.readInt()); byte[] b = new byte[n]; in.readFully(b); return new String(b, 8, n - 10, StandardCharsets.UTF_8); }
    static String cmd(String c) { try { if (rcon == null) { rcon = new Socket("127.0.0.1", port); rcon.setSoTimeout(30000); send(3, "test"); read(); } send(2, c); String r = read(); log("> " + c + "  =  " + r.replace('\n', ' ')); return r; } catch (Exception e) { rcon = null; log("> " + c + "  FAILED " + e); return "FAILED"; } }
    private static void tick(ClientGameTestContext ctx) {
        ctx.waitTick(); boolean now = ctx.computeOnClient(c -> { if (c.player != null && c.player.isDeadOrDying() && c.screen instanceof DeathScreen && c.player.deathTime >= 20) { c.player.respawn(); c.setScreen(null); } return CineClient.playing() && "elf".equals(CineClient.now()); });
        if (now && !was) { started++; log("the elf starts (" + started + ")"); } was = now;
    }
    static void ticks(ClientGameTestContext ctx, int n) { for (int i = 0; i < n; i++) tick(ctx); }
    interface Q { boolean ok(net.minecraft.client.Minecraft c); }
    static boolean until(ClientGameTestContext ctx, int max, Q q) { for (int i = 0; i < max; i++) { if (ctx.computeOnClient(q::ok)) return true; tick(ctx); } return false; }
    static boolean here(ClientGameTestContext ctx) { return ctx.computeOnClient(c -> c.player != null && c.level != null && c.getConnection() != null && c.getConnection().getConnection().isConnected()); }
    static void join(ClientGameTestContext ctx) { String addr = "127.0.0.1:" + (port - 1); ctx.runOnClient(c -> ConnectScreen.startConnecting(new TitleScreen(), c, ServerAddress.parseString(addr), new ServerData("live", addr, ServerData.Type.OTHER), false, null)); for (int i = 0; i < 1500 && !here(ctx); i++) ctx.waitTick(); ticks(ctx, 60); }

    static int[] c;      // the middle of the cage
    /** How many of the cage's 44 blocks (floor, bars, roof) this game's own screen shows; the middle has to be free. */
    static int cage(ClientGameTestContext ctx) { return ctx.computeOnClient(m -> { int n = 0; for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) for (int y = -1; y <= 3; y++) { var s = m.level.getBlockState(new net.minecraft.core.BlockPos(c[0] + x, c[1] + y, c[2] + z)); if (y == -1 || y == 3 ? s.is(net.minecraft.world.level.block.Blocks.IRON_BLOCK) : x == 0 && z == 0 ? s.isAir() : s.is(net.minecraft.world.level.block.Blocks.IRON_BARS)) n++; } return n; }); }
    static boolean in(ClientGameTestContext ctx) { return ctx.computeOnClient(m -> m.player != null && !m.player.isDeadOrDying() && Math.abs(m.player.getX() - c[0] - .5) < 1.1 && Math.abs(m.player.getZ() - c[2] - .5) < 1.1 && Math.abs(m.player.getY() - c[1]) < 2.1); }
    static void holds(ClientGameTestContext ctx, String what) { ticks(ctx, 12); int n = cage(ctx); boolean i = in(ctx); check(what + ": the cage is whole (" + n + " of 45), the player in it (" + i + ")", n == 45 && i); }
    private static int items(String id) { java.util.regex.Matcher m = java.util.regex.Pattern.compile("count: (\\d+)").matcher(cmd("execute if entity @e[type=item,nbt={Item:{id:\"minecraft:" + id + "\"}}]")); return m.find() ? Integer.parseInt(m.group(1)) : 0; }
    private static int blocks(ClientGameTestContext ctx, net.minecraft.world.level.block.Block b) { return ctx.computeOnClient(m -> { int n = 0, cx = m.player.blockPosition().getX() >> 4 << 4, cz = m.player.blockPosition().getZ() >> 4 << 4, y0 = m.player.blockPosition().getY(); for (int x = 0; x < 16; x++) for (int z = 0; z < 16; z++) for (int y = y0 - 20; y < y0 + 20; y++) if (m.level.getBlockState(new net.minecraft.core.BlockPos(cx + x, y, cz + z)).is(b)) n++; return n; }); }

    static void run(ClientGameTestContext ctx, Path out, String server, String root) {
        port = Integer.parseInt(server) + 1; String word = System.getenv().getOrDefault("FILM_WORD", "run"), gift = root + " " + word + " "; boolean jail = !"obfd".equals(root), chat = "chunkchange".equals(root) || "acrandomvote".equals(root);
        join(ctx); check("joined the server", here(ctx)); if (!here(ctx)) { FilmTest.shot(ctx, out, "lock_nojoin"); return; }
        String me = ctx.computeOnClient(m -> m.player.getName().getString()); cmd("op " + me); cmd("gamemode survival @a"); cmd(root + " start"); ticks(ctx, 200); if (chat) cmd(root + " stop"); cmd("gamerule doMobSpawning false"); cmd("difficulty peaceful"); cmd("gamerule keepInventory true"); ctx.runOnClient(m -> m.setScreen(null));
        // the kit for one coin has its alert, a small mob gift still has none
        cmd(gift + "cheap_kit HeartFan gift=Heart_Me quiet=1"); ticks(ctx, 25); FilmTest.shot(ctx, out, "lock_1_heartme"); ticks(ctx, 100);
        // webs drop no string, by hand or by water
        String at = ctx.computeOnClient(m -> { var q = m.player.blockPosition(); return q.getX() + " " + (q.getY() + 12) + " " + q.getZ(); }); String[] a = at.split(" "); int ax = Integer.parseInt(a[0]), ay = Integer.parseInt(a[1]), az = Integer.parseInt(a[2]);
        cmd("kill @e[type=item]"); cmd("fill " + (ax - 3) + " " + ay + " " + (az - 3) + " " + (ax + 3) + " " + ay + " " + (az + 3) + " cobweb"); cmd("fill " + (ax - 3) + " " + ay + " " + (az - 3) + " " + (ax - 1) + " " + ay + " " + (az + 3) + " air destroy"); cmd("setblock " + ax + " " + (ay + 1) + " " + az + " water"); ticks(ctx, 80); check("webs broken by hand and by water: no string (" + items("string") + ")", items("string") == 0); cmd("setblock " + ax + " " + (ay + 1) + " " + az + " air"); ticks(ctx, 40);
        if (jail) {
            boolean jenny = "jenny".equals(root); if (chat || jenny) cmd((jenny ? "chunkchange" : root) + " config jailduration 60"); for (int i = 0; i < (chat || jenny ? 1 : 7); i++) cmd(gift + "jail JailFan"); until(ctx, 1500, m -> CineClient.playing()); until(ctx, 600, m -> !CineClient.playing()); ticks(ctx, 40);
            c = ctx.computeOnClient(m -> new int[]{m.player.blockPosition().getX(), m.player.blockPosition().getY(), m.player.blockPosition().getZ()}); holds(ctx, "jailed"); FilmTest.shot(ctx, out, "lock_2_jail"); String mid = c[0] + " " + c[1] + " " + c[2];
            cmd("effect give " + me + " resistance 200 4 true"); for (int i = 0; i < 4; i++) cmd("summon tnt " + (c[0] + 2.5) + " " + (c[1] + 1) + " " + (c[2] + .5) + " {fuse:5}"); ticks(ctx, 30); holds(ctx, "four TNT against the bars"); check("no iron on the ground (" + (items("iron_bars") + items("iron_block")) + ")", items("iron_bars") + items("iron_block") == 0);
            cmd("setblock " + (c[0] + 1) + " " + (c[1] + 1) + " " + c[2] + " water"); cmd("setblock " + (c[0] + 1) + " " + (c[1] + 4) + " " + c[2] + " water"); cmd("fill " + (c[0] - 1) + " " + (c[1] - 1) + " " + (c[2] - 1) + " " + (c[0] + 1) + " " + (c[1] + 3) + " " + (c[2] + 1) + " air"); holds(ctx, "water and a fill of air");
            cmd("tp " + me + " " + (c[0] + 40) + " " + (c[1] + 10) + " " + c[2]); holds(ctx, "teleported away"); cmd("execute in minecraft:the_nether run tp " + me + " 0 80 0"); ticks(ctx, 60); until(ctx, 200, m -> m.level != null && m.level.dimension() == net.minecraft.world.level.Level.OVERWORLD); ticks(ctx, 40); holds(ctx, "sent to the Nether");
            cmd(gift + "tp_random TravelFan"); ticks(ctx, 40); holds(ctx, "a teleport gift waits");
            cmd(gift + "lava_chunk LavaFan"); ticks(ctx, 120); holds(ctx, "a lava chunk around it"); FilmTest.shot(ctx, out, "lock_3_lava"); check("lava came (" + blocks(ctx, net.minecraft.world.level.block.Blocks.LAVA) + ")", blocks(ctx, net.minecraft.world.level.block.Blocks.LAVA) > 500);
            cmd("effect clear " + me); cmd("kill " + me); ticks(ctx, 60); until(ctx, 200, m -> m.player != null && !m.player.isDeadOrDying()); cmd("effect give " + me + " resistance 200 4 true"); cmd("effect give " + me + " fire_resistance 300 0 true"); ticks(ctx, 40); holds(ctx, "killed, back after the respawn");
            ctx.runOnClient(m -> m.getConnection().getConnection().disconnect(net.minecraft.network.chat.Component.literal("bye"))); for (int i = 0; i < 200 && ctx.computeOnClient(m -> m.level != null); i++) ctx.waitTick(); ctx.waitTicks(40); join(ctx); holds(ctx, "left the game and came back");
            int waited = 0; while (waited < 2600 && in(ctx)) { tick(ctx); waited++; } log("over after " + waited / 20 + " more seconds"); check("the time is over: free, and the teleport that waited came", waited < 2600 && waited > 60); ticks(ctx, 60); FilmTest.shot(ctx, out, "lock_4_free");
            cmd("tp " + me + " " + mid); ticks(ctx, 60); int left = cage(ctx); check("the cage is gone (" + left + " blocks look like it)", left < 12);
            // a lava chunk stays when water comes, and so does a web chunk, with no string
            int l0 = blocks(ctx, net.minecraft.world.level.block.Blocks.LAVA); cmd(gift + "water_chunk WaterFan"); ticks(ctx, 160); int l1 = blocks(ctx, net.minecraft.world.level.block.Blocks.LAVA); check("a water chunk leaves the lava chunk (" + l0 + " -> " + l1 + ")", l0 > 300 && l1 > l0 * .8);
            cmd("effect give " + me + " slow_falling 60 0 true"); cmd("tp " + me + " " + ((c[0] + 64 >> 4 << 4) + 8) + " " + (c[1] + 30) + " " + ((c[2] >> 4 << 4) + 8));   // the middle: at the edge the water pushes them into the next chunk and the webs of that one are counted
            ticks(ctx, 60); cmd("kill @e[type=item]"); cmd(gift + "cobweb_chunk WebFan"); ticks(ctx, 200); int w0 = blocks(ctx, net.minecraft.world.level.block.Blocks.COBWEB); long t = System.nanoTime(); cmd(gift + "water_chunk WaterFan"); ticks(ctx, jenny ? 700 : 200); double tick = (System.nanoTime() - t) / 2e8; int w1 = blocks(ctx, net.minecraft.world.level.block.Blocks.COBWEB); FilmTest.shot(ctx, out, "lock_5_webs");
            check("water into a web chunk: webs " + w0 + " -> " + w1 + ", string " + items("string") + ", " + Math.round(tick) + " ms a tick", w0 > 500 && w1 > w0 / 2 && items("string") == 0);
            // a new run opens it
            if (chat) { cmd("tp " + me + " " + (c[0] + 200) + " " + (c[1] + 30) + " " + c[2]); ticks(ctx, 60); cmd(gift + "jail RunFan"); until(ctx, 1500, m -> CineClient.playing()); until(ctx, 600, m -> !CineClient.playing()); ticks(ctx, 30); c = ctx.computeOnClient(m -> new int[]{m.player.blockPosition().getX(), m.player.blockPosition().getY(), m.player.blockPosition().getZ()}); holds(ctx, "jailed in the air"); cmd(gift + "nuke NukeFan"); ticks(ctx, 700); until(ctx, 200, m -> m.player != null && !m.player.isDeadOrDying() && !CineClient.playing()); ticks(ctx, 60); holds(ctx, "a nuke"); FilmTest.shot(ctx, out, "lock_6_nuke"); ctx.runOnClient(m -> m.getConnection().sendCommand("l")); ticks(ctx, 200); check("a new run opens the jail", here(ctx) && !in(ctx)); }
        }
        check("the server answers", !cmd("list").equals("FAILED")); log("finished " + root + ", " + bad + " failed"); cmd("stop"); for (int i = 0; i < 400 && ctx.computeOnClient(m -> m.level != null); i++) ctx.waitTick(); ctx.runOnClient(m -> m.setScreen(new TitleScreen())); ctx.waitTicks(10);
    }
}
