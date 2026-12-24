package com.chunkchange.alert;

import com.chunkchange.ChunkChange;
import com.chunkchange.ChunkChangeManager;
import com.chunkchange.game.EventCatalog;
import com.chunkchange.game.GameManager;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Universal gift attribution.
 *
 *  1. {@link #register} records WHO caused an action, once, from the real TikTok event (ledger in memory, bounded,
 *     plus an append-only log file so records are kept even when the screen is overloaded).
 *  2. The attribution id travels with the event (param "_att") through queue, sequences, combos and RNG.
 *  3. {@link #onExecuted} runs when the effect actually happened (or failed) and sends the alert to clients.
 * Thread-safety: register() may be called from any thread; everything else runs on the server thread.
 */
public final class AlertManager {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
    private static final Gson COMPACT = new GsonBuilder().disableHtmlEscaping().create();
    private static final int LEDGER_MAX = 5000;
    private static final long LOG_MAX_BYTES = 5L * 1024 * 1024;

    private static AlertConfig cfg = new AlertConfig();
    private static MinecraftServer server;

    // ledger: id -> attribution (LRU, bounded)
    private static final LinkedHashMap<Long, Attribution> LEDGER = new LinkedHashMap<>(256, 0.75f, false) {
        @Override protected boolean removeEldestEntry(Map.Entry<Long, Attribution> e) { return size() > LEDGER_MAX; }
    };

    /** Announced alerts (for the dashboard and for resending to reconnecting clients). */
    public static final class Sent {
        public long at;
        public long att;
        public String user;
        public String event;
        public String text;
        public String status;     // ok | failed | sample
        public String detail = "";
        public transient String json;
    }
    private static final ArrayDeque<Sent> RECENT = new ArrayDeque<>();
    private static long announced = 0, failed = 0, missingSender = 0;

    private AlertManager() {}

    // ------------------------------------------------------------------ config

    private static Path cfgPath() { return FabricLoader.getInstance().getConfigDir().resolve("chunkchange-alerts.json"); }
    private static Path logPath() { return FabricLoader.getInstance().getConfigDir().resolve("chunkchange-gift-log.jsonl"); }

    public static synchronized void load() {
        AlertConfig loaded = null;
        try {
            if (Files.exists(cfgPath())) loaded = GSON.fromJson(Files.readString(cfgPath(), StandardCharsets.UTF_8), AlertConfig.class);
        } catch (Exception e) {
            ChunkChange.LOG.error("[ChunkChange] chunkchange-alerts.json is invalid ({}); defaults used, backup saved as .broken", e.getMessage());
            try { Files.copy(cfgPath(), cfgPath().resolveSibling("chunkchange-alerts.json.broken"), StandardCopyOption.REPLACE_EXISTING); } catch (Exception ignored) { }
        }
        cfg = loaded == null ? new AlertConfig() : loaded;
        for (String f : cfg.validate(EventCatalog::exists)) ChunkChange.LOG.warn("[ChunkChange] alert config corrected: {}", f);
        save();
    }

    public static synchronized void save() {
        try {
            Files.createDirectories(cfgPath().getParent());
            Path tmp = cfgPath().resolveSibling("chunkchange-alerts.json.tmp");
            Files.writeString(tmp, GSON.toJson(cfg), StandardCharsets.UTF_8);
            Files.move(tmp, cfgPath(), StandardCopyOption.REPLACE_EXISTING);
        } catch (Exception e) {
            ChunkChange.LOG.error("[ChunkChange] Could not save alert config: {}", e.toString());
        }
    }

    public static AlertConfig config() { return cfg; }
    public static String configJson() { return GSON.toJson(cfg); }

    public static synchronized List<String> applyConfigJson(String json) {
        AlertConfig c = GSON.fromJson(json, AlertConfig.class);
        if (c == null) throw new IllegalArgumentException("empty alert config");
        List<String> fixes = c.validate(EventCatalog::exists);
        cfg = c;
        save();
        GameManager.feed("alert", "Username alert settings saved" + (fixes.isEmpty() ? "" : " (" + fixes.size() + " corrections)"));
        return fixes;
    }

    public static void onServerStarted(MinecraftServer s) { server = s; RECENT.clear(); }
    public static void onServerStopping(MinecraftServer s) { server = null; }

    // ------------------------------------------------------------------ ledger

    /**
     * Record one real event's sender. Thread-safe.
     * @return the attribution (its id goes into the event params as {@link Attribution#PARAM})
     */
    public static Attribution register(String user, String displayName, String giftName, int giftCount, long giftValue,
                                       String source, boolean paid, String msgId) {
        Attribution a = Attribution.of(user, displayName, giftName, giftCount, giftValue, source, paid, msgId);
        synchronized (LEDGER) {
            LEDGER.put(a.id(), a);
        }
        if (a.senderMissing()) {
            synchronized (AlertManager.class) { missingSender++; }
            ChunkChange.LOG.warn("[ChunkChange] {} event arrived without sender data (msgId={}); showing \"{}\"",
                    source, a.msgId().isEmpty() ? "-" : a.msgId(), Attribution.FALLBACK_NAME);
        }
        appendLog(a);
        return a;
    }

    public static Attribution get(String idParam) {
        if (idParam == null) return null;
        try {
            synchronized (LEDGER) { return LEDGER.get(Long.parseLong(idParam)); }
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static synchronized void appendLog(Attribution a) {
        try {
            Path p = logPath();
            Files.createDirectories(p.getParent());
            if (Files.exists(p) && Files.size(p) > LOG_MAX_BYTES) {
                Files.move(p, p.resolveSibling("chunkchange-gift-log.1.jsonl"), StandardCopyOption.REPLACE_EXISTING);
            }
            Files.writeString(p, COMPACT.toJson(a) + "\n", StandardCharsets.UTF_8,
                    StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        } catch (Exception ignored) {
        }
    }

    // ------------------------------------------------------------------ announcing

    private static int rgb(String hex) {
        try { return Integer.parseInt(hex.substring(1), 16); } catch (Exception e) { return 0x33E1FF; }
    }

    private static boolean wanted(Attribution a, String source) {
        if (!cfg.enabled || a == null) return false;
        if (source != null && source.startsWith("sequence:")) return false;        // one alert per sequence, not per step
        return a.paid() ? cfg.paidAlerts : cfg.freeAlerts;
    }

    /** Called by GameManager after an event ran (server thread). */
    public static void onExecuted(String eventId, Map<String, String> params, boolean ok, String detail, String source) {
        // A gift under 10 coins (the launcher adds quiet=1): no alert and no box above the hotbar. The mob it spawns
        // still carries the viewer's name above its head (owner, 2026-12-11).
        // The Heart Me Kit does get its alert: a whole kit is worth seeing, also for one coin (owner, 2026-12-24).
        if ("1".equals(params.get("quiet")) && !"cheap_kit".equals(eventId)) return;
        if ("join_bat".equals(eventId)) return;   // joins come in crowds: only the bat with the name shows it
        Attribution a = get(params.get(Attribution.PARAM));
        if (!wanted(a, source)) return;
        if (!ok && !cfg.showFailed) return;
        // the RNG reel already shows the spinner's name the whole spin: only failures / opt-in outcome alerts
        if (ok && "rng".equals(source) && !cfg.announceRngOutcome) return;
        if (ok && "rng_spin".equals(eventId)) return;
        int amount = 1;
        try { amount = Integer.parseInt(params.getOrDefault("count", "1")); } catch (NumberFormatException ignored) { }
        announce(a, eventId, ok, detail, amount, false);
    }

    /**
     * The top alert for an event that ran with no viewer behind it (dashboard, console, a test): used by the Black Hole,
     * which has no fixed duration, instead of a "BLACK HOLE / 8 seconds" title.
     */
    public static void announceEvent(String eventId, String name) {
        if (!cfg.enabled) return;
        announce(Attribution.of(name, name, "", 0, 0, "event", false, ""), eventId, true, "", 1, false);
    }

    /** RNG spin was queued behind others: credit the viewer immediately (server thread). */
    public static void onRngQueued(Attribution a, int position) {
        if (!wanted(a, "rng_queue")) return;
        announce(a, "rng_spin", true, position > 0 ? position + " spin(s) ahead" : "", 1, false);
    }

    /** A paid RNG spin was refused (cooldown, queue full, disabled): show it as failed instead of dropping it. */
    public static void onRngRefused(Attribution a, String why) {
        if (!wanted(a, "rng_queue") || !cfg.showFailed) return;
        announce(a, "rng_spin", false, why, 1, false);
    }

    private static void announce(Attribution a, String eventId, boolean ok, String detail, int amount, boolean sample) {
        EventCatalog.Def def = EventCatalog.get(eventId);
        String label = def == null ? eventId : def.label();
        AlertConfig.Template t = cfg.templateFor(eventId);
        String name = a.shown(cfg.useDisplayName);
        String text = ok ? AlertText.format(t.text, name, label, amount, a.giftName(), a.giftCount())
                : AlertText.failed(name, label);
        int priority = t.priority + (a.giftValue() >= cfg.highValueDiamonds && cfg.highValueDiamonds > 0 ? 2 : 0);

        JsonObject o = new JsonObject();
        o.addProperty("type", "alert");
        o.addProperty("id", a.id());
        o.addProperty("sender", name);
        o.addProperty("event", eventId);
        o.addProperty("text", text);
        o.addProperty("sub", cfg.showGiftLine ? AlertText.giftLine(a.giftName(), a.giftCount(), a.giftValue()) : "");
        o.addProperty("style", ok ? t.style : "GLITCH");
        o.addProperty("color", ok ? rgb(t.color) : 0x8A8F9C);
        o.addProperty("nameColor", rgb(cfg.nameColor));
        o.addProperty("icon", ok ? t.icon : "minecraft:barrier");
        o.addProperty("priority", priority);
        o.addProperty("failed", !ok);
        o.addProperty("sample", sample);
        o.addProperty("detail", ok ? "" : clip(detail, 60));
        o.add("layout", layout());
        String json = COMPACT.toJson(o);

        Sent s = new Sent();
        s.at = System.currentTimeMillis();
        s.att = a.id();
        s.user = name;
        s.event = eventId;
        s.text = text;
        s.status = sample ? "sample" : ok ? "ok" : "failed";
        s.detail = ok ? "" : detail;
        s.json = json;
        RECENT.addFirst(s);
        while (RECENT.size() > 60) RECENT.removeLast();
        if (!sample) { announced++; if (!ok) failed++; }
        broadcast(json, null);
    }

    private static String clip(String s, int n) { return s == null ? "" : s.length() > n ? s.substring(0, n) : s; }

    /** Look settings sent with every alert so clients always use the current dashboard settings. */
    private static JsonObject layout() {
        JsonObject l = new JsonObject();
        l.addProperty("anchor", cfg.anchor);
        l.addProperty("offsetX", cfg.offsetX);
        l.addProperty("offsetY", cfg.offsetY);
        l.addProperty("scale", cfg.scale);
        l.addProperty("nameScale", cfg.nameScale);
        l.addProperty("opacity", cfg.opacity);
        l.addProperty("intensity", cfg.intensity);
        l.addProperty("particles", cfg.particles);
        l.addProperty("avoidRng", cfg.avoidRng);
        l.addProperty("verticalSafeArea", cfg.verticalSafeArea);
        l.addProperty("maxScreenHeight", cfg.maxScreenHeight);
        l.addProperty("feedVisible", cfg.feedVisible);
        l.addProperty("feedSize", cfg.feedSize);
        l.addProperty("displaySeconds", cfg.displaySeconds);
        l.addProperty("minDisplaySeconds", cfg.minDisplaySeconds);
        l.addProperty("maxVisible", cfg.maxVisible);
        l.addProperty("maxPending", cfg.maxPending);
        l.addProperty("groupWindowSeconds", cfg.groupWindowSeconds);
        l.addProperty("sounds", cfg.sounds);
        l.addProperty("volume", cfg.volume);
        l.add("styleSounds", COMPACT.toJsonTree(cfg.styleSounds));
        return l;
    }

    private static boolean receives(ServerPlayer p) {
        return !"STREAMERS".equals(cfg.viewers) || ChunkChangeManager.isStreamer(p);
    }

    private static void broadcast(String json, ServerPlayer only) {
        if (server == null) return;
        AlertPayload payload = new AlertPayload(json.length() > AlertPayload.MAX ? "{\"type\":\"noop\"}" : json);
        for (ServerPlayer p : only != null ? List.of(only) : server.getPlayerList().getPlayers()) {
            if (!ServerPlayNetworking.canSend(p, AlertPayload.TYPE) || !receives(p)) continue;
            ServerPlayNetworking.send(p, payload);
        }
    }

    /** A player (re)joined: replay alerts from the last few seconds so nothing announced during a reconnect is lost. */
    public static void onJoin(ServerPlayer p) {
        if (cfg.resendOnJoinSeconds <= 0) return;
        long since = System.currentTimeMillis() - cfg.resendOnJoinSeconds * 1000L;
        List<Sent> replay = new ArrayList<>();
        for (Sent s : RECENT) if (s.at >= since && !"sample".equals(s.status)) replay.add(s);
        for (int i = replay.size() - 1; i >= 0; i--) broadcast(replay.get(i).json, p);
    }

    /** Clearly-labelled sample alerts for the live preview (no real sender, no effect). */
    public static int sample(int count) {
        String[] names = {"SAMPLE_NOAH", "SAMPLE_EMMA", "SAMPLE_JAKE", "SAMPLE_SARAH", "SAMPLE_ALEX", "SAMPLE_MIKE",
                "SAMPLE_LUCAS", "SAMPLE_SOPHIA"};
        String[] events = {"nuke", "god_kit", "clear_chunk", "tp_end", "spawn_wardens", "rng_spin", "clear_inventory", "lava_chunk"};
        int n = Math.max(1, Math.min(count, 8));
        for (int i = 0; i < n; i++) {
            Attribution a = Attribution.of(names[i], names[i], i % 2 == 0 ? "Galaxy" : "Rose", i % 2 == 0 ? 1 : 5,
                    i % 2 == 0 ? 1000 : 5, "sample", true, "");
            announce(a, events[i], true, "", events[i].equals("spawn_wardens") ? 3 : 1, true);
        }
        return n;
    }

    public static void clearClients() {
        broadcast("{\"type\":\"clear\"}", null);
    }

    // ------------------------------------------------------------------ dashboard

    public static Map<String, Object> state() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("enabled", cfg.enabled);
        m.put("announced", announced);
        m.put("failed", failed);
        m.put("missingSender", missingSender);
        List<Map<String, Object>> list = new ArrayList<>();
        for (Sent s : RECENT) {
            if (list.size() >= 25) break;
            Map<String, Object> x = new LinkedHashMap<>();
            x.put("at", s.at);
            x.put("user", s.user);
            x.put("event", s.event);
            x.put("text", s.text);
            x.put("status", s.status);
            x.put("detail", s.detail);
            list.add(x);
        }
        m.put("recent", list);
        return m;
    }

    /** Convenience for log/feed lines: "noah (Galaxy x2)". */
    public static String describe(String attParam) {
        Attribution a = get(attParam);
        if (a == null) return "";
        return a.user() + (a.giftName().isEmpty() ? "" : " (" + a.giftName() + (a.giftCount() > 1 ? " x" + a.giftCount() : "") + ")");
    }
}
