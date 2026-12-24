package com.legendcinema.film;

import com.legendcinema.LegendCinema;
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

/**
 * The ORBITAL STRIKE gift on a game's real server, as Live does it (FILM_ORBITAL = the strikes to play, by comma: "gift" is the game's own
 * gift, "newrun" is the gift with /l (ONE BLOCK: a round reset) in the middle of it, a weapon (ring warship swarm eye star) is that one's test strike).
 * After each one the player must be back to normal: own camera, seen, not flying, can be hurt, and the server means the same place.
 */
final class Orbital {
    private static int bad, port; private static Socket rcon;
    private static void log(String s) { LegendCinema.LOG.info("[ORBITAL] {}", s); }
    private static void check(String what, boolean ok) { if (!ok) bad++; log((ok ? "PASS " : "FAIL ") + what); }
    private static void send(int type, String body) throws Exception { byte[] b = body.getBytes(StandardCharsets.UTF_8); ByteBuffer o = ByteBuffer.allocate(14 + b.length).order(ByteOrder.LITTLE_ENDIAN); o.putInt(10 + b.length).putInt(7).putInt(type).put(b).put((byte) 0).put((byte) 0); rcon.getOutputStream().write(o.array()); }
    private static String read() throws Exception { DataInputStream in = new DataInputStream(rcon.getInputStream()); int n = Integer.reverseBytes(in.readInt()); byte[] b = new byte[n]; in.readFully(b); return new String(b, 8, n - 10, StandardCharsets.UTF_8); }
    private static String cmd(String c) { try { if (rcon == null) { rcon = new Socket("127.0.0.1", port); rcon.setSoTimeout(30000); send(3, "test"); read(); } send(2, c); String r = read(); log("> " + c + "  =  " + r.replace('\n', ' ')); return r; } catch (Exception e) { rcon = null; log("> " + c + "  FAILED " + e); return "FAILED"; } }
    private static Object ask(String m) { try { return Class.forName("dev.orbitalstrike.client.OrbitalClient").getMethod(m).invoke(null); } catch (Exception e) { throw new RuntimeException(e); } }
    private static String state() { return (String) ask("stateName"); }
    private static int at() { return (Integer) ask("ticks"); }
    private static void tick(ClientGameTestContext ctx) { ctx.waitTick(); ctx.runOnClient(c -> { if (c.player != null && c.player.isDeadOrDying() && c.screen instanceof DeathScreen && c.player.deathTime >= 20) { c.player.respawn(); c.setScreen(null); } }); }
    private static void ticks(ClientGameTestContext ctx, int n) { for (int i = 0; i < n; i++) tick(ctx); }
    private interface Q { boolean ok(); }
    private static boolean until(ClientGameTestContext ctx, int max, Q q) { for (int i = 0; i < max; i++) { if (ctx.computeOnClient(c -> q.ok())) return true; tick(ctx); } return false; }
    private static boolean here(ClientGameTestContext ctx) { return ctx.computeOnClient(c -> c.player != null && c.level != null && c.getConnection() != null && c.getConnection().getConnection().isConnected()); }

    private static void normal(ClientGameTestContext ctx, String me, String when) {
        check(when + ": own camera, alive", here(ctx) && ctx.computeOnClient(c -> c.options.getCameraType() == CameraType.FIRST_PERSON && !c.player.isDeadOrDying() && !c.player.isInvisible() && c.smartCull));
        String d = cmd("data get entity " + me); check(when + ": seen, not flying, can be hurt", !d.contains("Invisible: 1b") && !d.contains("NoGravity: 1b") && !d.contains("Invulnerable: 1b") && !d.equals("FAILED"));
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("\\[(-?[0-9.E]+)d, (-?[0-9.E]+)d, (-?[0-9.E]+)d]").matcher(cmd("data get entity " + me + " Pos")); double[] a = ctx.computeOnClient(c -> new double[]{c.player.getX(), c.player.getZ()});
        check(when + ": server and game mean the same place", m.find() && Math.hypot(Double.parseDouble(m.group(1)) - a[0], Double.parseDouble(m.group(3)) - a[1]) < 8);
    }

    static void run(ClientGameTestContext ctx, Path out, String server, String root) {
        port = Integer.parseInt(server) + 1; String addr = "127.0.0.1:" + server, gift = root + " " + System.getenv().getOrDefault("FILM_WORD", "run") + " orbital_strike StrikeFan";
        ctx.runOnClient(c -> ConnectScreen.startConnecting(new TitleScreen(), c, ServerAddress.parseString(addr), new ServerData("live", addr, ServerData.Type.OTHER), false, null));
        for (int i = 0; i < 1500 && !here(ctx); i++) ctx.waitTick(); check("joined the server", here(ctx)); if (!here(ctx)) { FilmTest.shot(ctx, out, "orb_nojoin"); return; }
        ticks(ctx, 60); String me = ctx.computeOnClient(c -> c.player.getName().getString()); cmd("op " + me); cmd("gamemode survival @a"); cmd(root + " start"); ticks(ctx, 200); ctx.runOnClient(c -> c.setScreen(null));
        for (String s : System.getenv("FILM_ORBITAL").split(",")) {
            boolean own = s.equals("gift") || s.equals("newrun"); cmd(own ? gift : "orbitalstrike test " + s);
            check(s + ": the strike starts", until(ctx, 400, () -> state().equals("COUNTDOWN"))); ticks(ctx, 50); FilmTest.shot(ctx, out, "orb_" + s + "_000");
            check(s + ": the cutscene plays", until(ctx, 300, () -> state().equals("CINEMATIC")));
            if (s.equals("newrun")) { until(ctx, 600, () -> at() > 240); if (root.equals("obfd")) cmd("obfd reset"); else ctx.runOnClient(c -> c.getConnection().sendCommand("l")); check("a new run ends the strike", until(ctx, 200, () -> state().equals("IDLE"))); ticks(ctx, 160); FilmTest.shot(ctx, out, "orb_newrun_after"); normal(ctx, me, s); continue; }
            for (int t : new int[]{60, 120, 150, 197, 215, 250, 330, 405, 418, 470, 640}) { until(ctx, 900, () -> at() >= t || state().equals("IDLE")); FilmTest.shot(ctx, out, String.format("orb_%s_%03d", s, t)); }
            check(s + ": it ends by itself", until(ctx, 600, () -> state().equals("IDLE"))); ticks(ctx, 40); FilmTest.shot(ctx, out, "orb_" + s + "_after"); ticks(ctx, 240); normal(ctx, me, s); FilmTest.shot(ctx, out, "orb_" + s + "_later");
        }
        check("the server answers", !cmd("list").equals("FAILED")); log("finished " + root + ", " + bad + " failed"); cmd("stop"); for (int i = 0; i < 400 && ctx.computeOnClient(c -> c.level != null); i++) ctx.waitTick(); ctx.runOnClient(c -> c.setScreen(new TitleScreen())); ctx.waitTicks(10);
    }
}
