package com.chunkchange.rng;

import io.netty.buffer.Unpooled;
import net.minecraft.network.RegistryFriendlyByteBuf;

public class PipelineCheck {
    public static void main(String[] a) throws Exception {
        final java.io.PrintStream OUT = System.out; final java.io.PrintStream ERR = System.err;
        net.minecraft.SharedConstants.tryDetectVersion();
        net.minecraft.server.Bootstrap.bootStrap(); System.setOut(OUT); System.setErr(ERR);
        RngConfig cfg = new RngConfig();
        RngEngine eng = new RngEngine(new java.util.Random(1));
        final RngEngine.Spin[] got = new RngEngine.Spin[1];
        RngEngine.Listener l = new RngEngine.Listener() {
            public void onSpinStart(RngEngine.Spin s) { got[0] = s; }
            public void onFire(RngEngine.Spin s) {}
            public void onSpinEnd(RngEngine.Spin s) {}
            public void onDropped(RngEngine.Request r, String why) { throw new RuntimeException(why); }
        };
        eng.request(new RngEngine.Request("noah_TEST", "command", false, null), cfg, l);
        eng.tick(cfg, l);
        String json = RngManager.spinJson(got[0]);
        System.out.println("json bytes=" + json.length());
        // encode/decode over a real buffer with the real codec
        RegistryFriendlyByteBuf buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), null);
        RngPayload.CODEC.encode(buf, new RngPayload(json));
        RngPayload back = RngPayload.CODEC.decode(buf);
        System.out.println("roundtrip equal=" + back.json().equals(json));
        // client parse, exactly as the receiver does, but WITHOUT swallowing errors
        java.lang.reflect.Method parse = Class.forName("com.chunkchange.client.RngOverlay").getDeclaredMethod("parse", com.google.gson.JsonObject.class);
        parse.setAccessible(true);
        Object spin = parse.invoke(null, com.google.gson.JsonParser.parseString(back.json()).getAsJsonObject());
        System.out.println("parsed spin OK: " + spin);
        // late join: elapsedMs carried
        com.google.gson.JsonObject j = com.google.gson.JsonParser.parseString(json).getAsJsonObject(); j.addProperty("elapsedMs", 2500);
        Object late = parse.invoke(null, j);
        java.lang.reflect.Field f = late.getClass().getDeclaredField("elapsedMs"); f.setAccessible(true);
        System.out.println("late-join elapsedMs=" + f.get(late));
        // malformed packets must be rejected by parse (accept() swallows + logs once)
        String[] bad = {"{}", "{\"type\":\"spin\"}", json.replace("\"reel\":[", "\"reel\":[999999,"), json.replace("\"stop\":", "\"stop\":-5,\"x\":")};
        int rejected = 0;
        for (String b : bad) { try { parse.invoke(null, com.google.gson.JsonParser.parseString(b).getAsJsonObject()); } catch (Exception ex) { rejected++; } }
        System.out.println("malformed rejected=" + rejected + "/" + bad.length + " (reel index clamp is tolerated by design)");
        // accept() must never throw on garbage
        Class.forName("com.chunkchange.client.RngOverlay").getMethod("accept", String.class).invoke(null, "not json {{{");
        System.out.println("accept(garbage) did not throw");
    }
}
