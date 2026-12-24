package com.chunkchange;

import com.chunkchange.game.GameManager;
import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.block.state.BlockState;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.security.MessageDigest;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Supplier;

/**
 * Private streamer dashboard on 127.0.0.1 only.
 *
 * Security:
 *  - binds to the loopback address; other computers cannot connect
 *  - every request needs the secret token (constant-time compare)
 *  - state-changing calls are POST /api/... with the token in the X-CC-Token HEADER (a web page on
 *    another site cannot set that header without a CORS preflight, which we never allow) -> no CSRF
 *  - Host must be 127.0.0.1/localhost (blocks DNS-rebinding); a cross-site Origin is rejected
 *  - all game actions run on the Minecraft server thread via server.submit(...)
 *
 * Live updates use Server-Sent Events (/events), pushed up to 5 times per second.
 */
public final class PrivateDashboard {
    private static final Gson GSON = new Gson();
    private static final int MAX_STREAMS = 6;

    private static HttpServer http;
    private static ExecutorService exec;
    private static volatile MinecraftServer mcServer;
    private static volatile boolean running;
    private static final AtomicInteger streams = new AtomicInteger();
    private static byte[] page;

    private PrivateDashboard() {}

    public static boolean isRunning() { return http != null; }

    public static void start(MinecraftServer server) {
        stop();
        ConfigData c = ChunkChangeConfig.get();
        if (!c.dashboardEnabled) return;
        mcServer = server;
        try (InputStream in = PrivateDashboard.class.getResourceAsStream("/assets/chunkchange/dashboard.html")) {
            page = in == null ? "dashboard.html missing from the jar".getBytes(StandardCharsets.UTF_8) : in.readAllBytes();
        } catch (IOException e) {
            page = ("could not load dashboard: " + e).getBytes(StandardCharsets.UTF_8);
        }
        try {
            http = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), c.dashboardPort), 16);
            exec = Executors.newFixedThreadPool(MAX_STREAMS + 4, r -> {
                Thread t = new Thread(r, "ChunkChange-Dashboard");
                t.setDaemon(true);
                return t;
            });
            http.setExecutor(exec);
            http.createContext("/", PrivateDashboard::handle);
            running = true;
            http.start();
            logUrl();
        } catch (IOException e) {
            ChunkChange.LOG.warn("[ChunkChange] Private dashboard could not start on port {} ({}). "
                    + "Change dashboardPort in config/chunkchange.json.", c.dashboardPort, e.getMessage());
            stop();
        }
    }

    public static void stop() {
        running = false;
        if (http != null) {
            http.stop(0);
            http = null;
        }
        if (exec != null) {
            exec.shutdownNow();
            exec = null;
        }
        streams.set(0);
        mcServer = null;
    }

    public static String url() {
        ConfigData c = ChunkChangeConfig.get();
        return "http://127.0.0.1:" + c.dashboardPort + "/?t=" + c.dashboardToken;
    }

    public static void logUrl() {
        if (http == null) return;
        String url = url();
        ChunkChange.LOG.info("[ChunkChange] Private streamer dashboard (open on THIS PC only): {}", url);
        try {
            Files.writeString(FabricLoader.getInstance().getConfigDir().resolve("chunkchange-dashboard-url.txt"),
                    url + System.lineSeparator(), StandardCharsets.UTF_8);
        } catch (IOException ignored) {
        }
    }

    // ------------------------------------------------------------------ request handling

    private static Map<String, String> query(URI uri) {
        Map<String, String> m = new HashMap<>();
        String q = uri.getRawQuery();
        if (q == null) return m;
        for (String part : q.split("&")) {
            int i = part.indexOf('=');
            if (i > 0) m.put(part.substring(0, i), java.net.URLDecoder.decode(part.substring(i + 1), StandardCharsets.UTF_8));
        }
        return m;
    }

    private static boolean tokenOk(String given) {
        String expected = ChunkChangeConfig.get().dashboardToken;
        if (given == null || expected == null || expected.isEmpty()) return false;
        return MessageDigest.isEqual(given.getBytes(StandardCharsets.UTF_8), expected.getBytes(StandardCharsets.UTF_8));
    }

    private static boolean hostOk(HttpExchange ex) {
        String host = ex.getRequestHeaders().getFirst("Host");
        if (host == null) return false;
        String h = host.toLowerCase();
        int colon = h.lastIndexOf(':');
        if (colon > 0 && !h.endsWith("]")) h = h.substring(0, colon);
        if (!(h.equals("127.0.0.1") || h.equals("localhost") || h.equals("[::1]"))) return false;
        String origin = ex.getRequestHeaders().getFirst("Origin");
        if (origin == null || origin.equals("null")) return true;
        String o = origin.toLowerCase();
        return o.startsWith("http://127.0.0.1:") || o.startsWith("http://localhost:");
    }

    private static void handle(HttpExchange ex) throws IOException {
        try {
            if (!hostOk(ex)) { send(ex, 403, "text/plain", "Forbidden host/origin"); return; }
            String path = ex.getRequestURI().getPath();
            Map<String, String> q = query(ex.getRequestURI());
            String method = ex.getRequestMethod().toUpperCase();

            if (method.equals("GET")) {
                if (!tokenOk(q.get("t"))) { send(ex, 403, "text/plain", "Forbidden: missing or wrong token"); return; }
                switch (path) {
                    case "/" -> send(ex, 200, "text/html; charset=utf-8", page);
                    case "/state" -> send(ex, 200, "application/json", GameManager.stateJson());
                    case "/catalog" -> send(ex, 200, "application/json", GameManager.catalogJson());
                    case "/feed" -> send(ex, 200, "application/json", GSON.toJson(GameManager.feedSnapshot()));
                    case "/config" -> send(ex, 200, "application/json", GameManager.configJson());
                    case "/rngconfig" -> send(ex, 200, "application/json", com.chunkchange.rng.RngManager.configJson());
                    case "/alertconfig" -> send(ex, 200, "application/json", com.chunkchange.alert.AlertManager.configJson());
                    case "/alertdefaults" -> send(ex, 200, "application/json", GSON.toJson(new com.chunkchange.alert.AlertConfig()));
                    case "/events" -> stream(ex);
                    default -> send(ex, 404, "text/plain", "Not found");
                }
                return;
            }
            if (!method.equals("POST") || !path.startsWith("/api/")) { send(ex, 405, "text/plain", "Method not allowed"); return; }
            if (!tokenOk(ex.getRequestHeaders().getFirst("X-CC-Token"))) { send(ex, 403, "text/plain", "Forbidden: token header required"); return; }
            byte[] bodyBytes = ex.getRequestBody().readNBytes(512 * 1024);
            JsonObject body;
            try {
                body = bodyBytes.length == 0 ? new JsonObject() : JsonParser.parseString(new String(bodyBytes, StandardCharsets.UTF_8)).getAsJsonObject();
            } catch (Exception e) {
                send(ex, 400, "text/plain", "Body must be a JSON object");
                return;
            }
            MinecraftServer server = mcServer;
            if (server == null) { send(ex, 503, "text/plain", "Server not running"); return; }
            String action = path.substring(5);
            String result = onServer(server, () -> api(server, action, body));
            send(ex, 200, "application/json", GSON.toJson(Map.of("message", result)));
        } catch (Exception e) {
            send(ex, 500, "text/plain", "Error: " + e.getClass().getSimpleName() + ": " + e.getMessage());
        } finally {
            ex.close();
        }
    }

    private static String onServer(MinecraftServer server, Supplier<String> work) throws Exception {
        return server.submit(work).get(10, TimeUnit.SECONDS);
    }

    private static String str(JsonObject b, String k) {
        return b.has(k) && !b.get(k).isJsonNull() ? b.get(k).getAsString() : "";
    }

    /** Runs on the server thread. */
    private static String api(MinecraftServer server, String action, JsonObject b) {
        String by = "dashboard";
        switch (action) {
            case "start": return ChunkChangeManager.start(by).message();
            case "stop": return ChunkChangeManager.stop(by).message();
            case "pause": return ChunkChangeManager.pauseVoting() ? "Voting paused" : "Voting is not running or already paused";
            case "resume": return ChunkChangeManager.resumeVoting() ? "Voting resumed" : "Voting is not paused";
            case "skip": return ChunkChangeManager.skip(server, by).message();
            case "cancel": return ChunkChangeManager.cancel(by).message();
            case "duration": {
                int s = ConfigData.clampVoteSeconds(b.get("seconds").getAsInt());
                ChunkChangeConfig.get().voteDuration = s;
                ChunkChangeConfig.save();
                ChunkChangeManager.onConfigChanged();
                return "Vote duration " + s + "s (from next round)";
            }
            case "manual": {
                BlockState st = GameManager.blockById(str(b, "block"));
                if (st == null) return "Unknown block id: " + str(b, "block");
                return ChunkChangeManager.manual(server, st, by).message();
            }
            case "run": {
                Map<String, String> p = new LinkedHashMap<>();
                if (b.has("params") && b.get("params").isJsonObject()) {
                    for (var e : b.getAsJsonObject("params").entrySet()) p.put(e.getKey(), e.getValue().getAsString());
                }
                p.putIfAbsent("by", "streamer");
                return GameManager.submit(str(b, "event"), p, "dashboard", "streamer") ? "Queued " + str(b, "event") : "Unknown event or queue full";
            }
            case "stopall": return GameManager.emergencyStop(by);
            case "worldregen": {
                // Same as an op typing /l: WorldRegen starts the next run instantly (no restart, nobody is kicked).
                if (!net.fabricmc.loader.api.FabricLoader.getInstance().isModLoaded("worldregen")) return "WorldRegen is not on this server";
                server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), "worldregen restart");
                GameManager.feed("warn", "New run (dashboard)");
                return "New run: everyone starts over.";
            }
            case "resumeevents": return GameManager.resumeAll(by);
            case "queuepause": GameManager.setQueuePaused(b.get("paused").getAsBoolean()); return "OK";
            case "toggle": return GameManager.setEventEnabled(str(b, "event"), b.get("enabled").getAsBoolean()) ? "Saved" : "Unknown event";
            case "feature": return GameManager.setFeature(str(b, "name"), b.get("enabled").getAsBoolean()) ? "Saved" : "Unknown feature";
            case "test": {
                // simulate a TikTok event through the real trigger pipeline
                String type = str(b, "type");
                int count = b.has("count") ? Math.max(1, b.get("count").getAsInt()) : 1;
                String evType = type.equals("command") ? "chat" : (type.equals("gift_streak") ? "gift" : type);
                String name = str(b, "name");
                var ev = new com.chunkchange.game.TriggerEngine.LiveEvent(evType, "test_viewer",
                        evType.equals("gift") ? name : "", "", evType.equals("chat") ? (type.equals("command") ? "!" + name : name) : "",
                        count, false, true, "");
                return GameManager.onLiveEvent(ev) ? "Simulated " + type + " sent through triggers" : "Trigger inbox full";
            }
            case "rng": {
                String a = str(b, "action");
                String outcome = str(b, "outcome");
                return switch (a) {
                    case "spin" -> { String why = com.chunkchange.rng.RngManager.spin(str(b, "viewer").isEmpty() ? "streamer" : str(b, "viewer"), "dashboard", false, null);
                        yield why == null ? "RNG spin queued" : "Refused: " + why; }
                    case "preview" -> { String why = com.chunkchange.rng.RngManager.spin("streamer", "preview", true, outcome.isEmpty() ? null : outcome);
                        yield why == null ? "Preview queued (no effect will run)" : "Refused: " + why; }
                    case "stop" -> { com.chunkchange.rng.RngManager.stop(by); yield "RNG stopped (current spin cancelled, no effect)"; }
                    case "enable" -> { com.chunkchange.rng.RngManager.setEnabled(true); yield "RNG enabled"; }
                    case "disable" -> { com.chunkchange.rng.RngManager.setEnabled(false); yield "RNG disabled"; }
                    default -> "Unknown RNG action";
                };
            }
            case "rngconfig": {
                String bad = com.chunkchange.rng.RngManager.saveProblem(b.get("json").getAsString());
                if (bad != null) return "Not saved: " + bad;   // the last good wheel keeps running
                List<String> fixes = com.chunkchange.rng.RngManager.applyConfigJson(b.get("json").getAsString());
                return fixes.isEmpty() ? "RNG settings saved" : "Saved with corrections: " + String.join("; ", fixes);
            }
            case "alertconfig": {
                List<String> fixes = com.chunkchange.alert.AlertManager.applyConfigJson(b.get("json").getAsString());
                return fixes.isEmpty() ? "Username alert settings saved" : "Saved with corrections: " + String.join("; ", fixes);
            }
            case "alerttest": {
                int n = b.has("count") ? b.get("count").getAsInt() : 4;
                return "Showing " + com.chunkchange.alert.AlertManager.sample(n) + " SAMPLE alerts in game (no effects run)";
            }
            case "alertclear": com.chunkchange.alert.AlertManager.clearClients(); return "Username alerts cleared on screen";
            case "config": {
                List<String> fixes = GameManager.applyConfigJson(b.get("json").getAsString());
                return fixes.isEmpty() ? "Event settings saved" : "Saved with corrections: " + String.join("; ", fixes);
            }
            default: return "Unknown action " + action;
        }
    }

    /** Server-Sent Events: pushes state when it changes (max 5/s) and new feed lines. */
    private static void stream(HttpExchange ex) throws IOException {
        if (streams.incrementAndGet() > MAX_STREAMS) {
            streams.decrementAndGet();
            send(ex, 429, "text/plain", "Too many dashboard windows open");
            return;
        }
        try {
            ex.getResponseHeaders().set("Content-Type", "text/event-stream; charset=utf-8");
            ex.getResponseHeaders().set("Cache-Control", "no-store");
            ex.sendResponseHeaders(200, 0);
            OutputStream os = ex.getResponseBody();
            String lastState = "";
            long lastFeed = -1;
            long lastBeat = System.currentTimeMillis();
            while (running) {
                String st = GameManager.stateJson();
                if (!st.equals(lastState)) {
                    os.write(("event: state\ndata: " + st + "\n\n").getBytes(StandardCharsets.UTF_8));
                    lastState = st;
                }
                long seq = GameManager.feedSeq();
                if (seq != lastFeed) {
                    os.write(("event: feed\ndata: " + GSON.toJson(GameManager.feedSnapshot()) + "\n\n").getBytes(StandardCharsets.UTF_8));
                    lastFeed = seq;
                }
                if (System.currentTimeMillis() - lastBeat > 10_000) {
                    os.write(": ping\n\n".getBytes(StandardCharsets.UTF_8));
                    lastBeat = System.currentTimeMillis();
                }
                os.flush();
                Thread.sleep(200);
            }
        } catch (IOException | InterruptedException ignored) {
            // browser closed the window or server stopping
        } finally {
            streams.decrementAndGet();
        }
    }

    private static void send(HttpExchange ex, int code, String type, String body) throws IOException {
        send(ex, code, type, body.getBytes(StandardCharsets.UTF_8));
    }

    private static void send(HttpExchange ex, int code, String type, byte[] b) throws IOException {
        ex.getResponseHeaders().set("Content-Type", type);
        ex.getResponseHeaders().set("Cache-Control", "no-store");
        ex.getResponseHeaders().set("X-Frame-Options", "DENY");
        ex.getResponseHeaders().set("Referrer-Policy", "no-referrer");
        ex.getResponseHeaders().set("Content-Security-Policy",
                "default-src 'self'; script-src 'unsafe-inline' 'self'; style-src 'unsafe-inline' 'self'; connect-src 'self'; frame-ancestors 'none'");
        ex.sendResponseHeaders(code, b.length);
        try (OutputStream os = ex.getResponseBody()) {
            os.write(b);
        }
    }
}
