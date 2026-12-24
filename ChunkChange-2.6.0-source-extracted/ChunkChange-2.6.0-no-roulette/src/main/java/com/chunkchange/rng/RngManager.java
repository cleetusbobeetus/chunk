package com.chunkchange.rng;

import com.chunkchange.ChunkChange;
import com.chunkchange.ChunkChangeManager;
import com.chunkchange.game.EventCatalog;
import com.chunkchange.game.GameManager;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.SecureRandom;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Server side of LEGENDARY RNG. The server decides every outcome; clients only animate the reel they are sent.
 * All methods run on the server thread (commands, tick, GameManager, dashboard via server.submit).
 */
public final class RngManager {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
    private static final Gson COMPACT = new GsonBuilder().disableHtmlEscaping().create();

    private static RngConfig cfg = new RngConfig();
    private static final RngEngine ENGINE = new RngEngine(new SecureRandom());
    private static MinecraftServer server;

    /** Recent spins for the dashboard. */
    public static final class Entry {
        public long spin;
        public long at;
        public String viewer;
        public String outcome;
        public String kind;
        public String event;
        public double chance;
        public String status;     // spinning / pending / ok / failed / preview / cancelled
        public String message = "";
    }

    private static final ArrayDeque<Entry> HISTORY = new ArrayDeque<>();

    private RngManager() {}

    // ------------------------------------------------------------------ config

    private static Path path() { return FabricLoader.getInstance().getConfigDir().resolve("chunkchange-rng.json"); }

    public static synchronized void load() {
        RngConfig loaded = null;
        try {
            if (Files.exists(path())) loaded = GSON.fromJson(Files.readString(path(), StandardCharsets.UTF_8), RngConfig.class);
        } catch (Exception e) {
            ChunkChange.LOG.error("[ChunkChange] chunkchange-rng.json is invalid ({}); defaults used, backup saved as .broken", e.getMessage());
            try { Files.copy(path(), path().resolveSibling("chunkchange-rng.json.broken"), StandardCopyOption.REPLACE_EXISTING); } catch (Exception ignored) { }
        }
        cfg = loaded == null ? new RngConfig() : loaded;
        for (String f : cfg.validate(EventCatalog::exists)) ChunkChange.LOG.warn("[ChunkChange] RNG config corrected: {}", f);
        save();
    }

    public static synchronized void save() {
        try {
            Files.createDirectories(path().getParent());
            Path tmp = path().resolveSibling("chunkchange-rng.json.tmp");
            Files.writeString(tmp, GSON.toJson(cfg), StandardCharsets.UTF_8);
            Files.move(tmp, path(), StandardCopyOption.REPLACE_EXISTING);
        } catch (Exception e) {
            ChunkChange.LOG.error("[ChunkChange] Could not save RNG config: {}", e.toString());
        }
    }

    public static RngConfig config() { return cfg; }
    public static String configJson() { return GSON.toJson(cfg); }

    /** Why this wheel from the dashboard cannot be saved (it must add up to 100%), or null. */
    public static String saveProblem(String json) {
        RngConfig c = GSON.fromJson(json, RngConfig.class);
        return c == null ? "Empty wheel." : c.saveProblem(EventCatalog::exists);
    }

    /** Replace the RNG config from JSON (dashboard, add-on mods). @return corrections */
    public static synchronized List<String> applyConfigJson(String json) {
        RngConfig c = GSON.fromJson(json, RngConfig.class);
        if (c == null) throw new IllegalArgumentException("empty RNG config");
        List<String> fixes = c.validate(EventCatalog::exists);
        cfg = c;
        save();
        GameManager.feed("rng", "RNG settings saved" + (fixes.isEmpty() ? "" : " (" + fixes.size() + " corrections)"));
        return fixes;
    }

    public static void setEnabled(boolean v) {
        cfg.enabled = v;
        save();
        GameManager.feed("rng", "LEGENDARY RNG " + (v ? "enabled" : "disabled"));
    }

    // ------------------------------------------------------------------ lifecycle

    public static void onServerStarted(MinecraftServer s) {
        server = s;
        ENGINE.stop(LISTENER);
    }

    public static void onServerStopping(MinecraftServer s) {
        ENGINE.stop(LISTENER);
        server = null;
    }

    public static void tick(MinecraftServer s) {
        server = s;
        try {
            ENGINE.tick(cfg, LISTENER);
            fallbackTick();
        } catch (Exception e) {
            ChunkChange.LOG.error("[ChunkChange] RNG tick failed - stopping RNG spins", e);
            ENGINE.stop(LISTENER);
        }
    }

    // ------------------------------------------------------------------ controls

    /** Queue a spin. @return null if queued, else the reason it was refused (never silently dropped). */
    public static String spin(String viewer, String source, boolean preview, String forcedOutcome) {
        return spin(viewer, source, preview, forcedOutcome, "");
    }

    /** @param att gift attribution id (see AlertManager) or "" - the spin result credits that viewer. */
    public static String spin(String viewer, String source, boolean preview, String forcedOutcome, String att) {
        if (!preview && GameManager.isStopped()) return "events are stopped (emergency stop)";
        if (forcedOutcome != null && cfg.find(forcedOutcome) == null) return "unknown outcome '" + forcedOutcome + "'";
        return ENGINE.request(new RngEngine.Request(clean(viewer), source, preview, forcedOutcome, att == null ? "" : att), cfg, LISTENER);
    }

    public static int queued() { return ENGINE.queued(); }
    public static boolean isBusy() { return ENGINE.phase() != RngEngine.Phase.IDLE; }

    /** RNG emergency stop: cancel the spin on screen (its effect never fires) and clear the queue. */
    public static boolean stop(String by) {
        boolean any = ENGINE.stop(LISTENER);
        for (Entry e : HISTORY) {
            if (e.status.equals("pending")) { e.status = "cancelled"; e.message = "stopped by " + by + " before the effect ran"; }
        }
        GameManager.feed("rng", "RNG stopped by " + by + (any ? "" : " (nothing was running)"));
        return any;
    }

    private static String clean(String s) {
        if (s == null) return com.chunkchange.alert.Attribution.FALLBACK_NAME;
        String t = s.replaceAll("[\\p{Cntrl}§]", "").trim();
        if (t.length() > 32) t = t.substring(0, 32);
        return t.isEmpty() ? com.chunkchange.alert.Attribution.FALLBACK_NAME : t;
    }

    // ------------------------------------------------------------------ engine callbacks

    private static final RngEngine.Listener LISTENER = new RngEngine.Listener() {
        @Override
        public void onSpinStart(RngEngine.Spin s) {
            Entry e = new Entry();
            e.spin = s.id();
            e.at = System.currentTimeMillis();
            e.viewer = s.viewer();
            e.outcome = s.winner().name;
            e.kind = s.winner().kind.name();
            e.event = s.winner().event;
            e.chance = s.chance();
            e.status = s.preview() ? "preview" : "spinning";
            HISTORY.addFirst(e);
            while (HISTORY.size() > 25) HISTORY.removeLast();
            broadcast(spinJson(s));
            GameManager.feed("rng", (s.preview() ? "RNG PREVIEW" : "RNG spin by " + s.viewer()) + " -> landing on "
                    + s.winner().name + String.format(Locale.ROOT, " (%.1f%%)", s.chance() * 100));
            ChunkChange.LOG.info("[ChunkChange] RNG spin #{} by {} via {}: {} ({}){}", s.id(), s.viewer(), s.source(),
                    s.winner().id, String.format(Locale.ROOT, "%.2f%%", s.chance() * 100), s.preview() ? " [preview]" : "");
        }

        @Override
        public void onFire(RngEngine.Spin s) {
            RngConfig.Outcome o = s.winner();
            try { announceRare(s); } catch (Exception ex) { ChunkChange.LOG.warn("[ChunkChange] rare announce failed: {}", ex.toString()); }
            Map<String, String> p = new LinkedHashMap<>(o.params);
            p.put("by", s.viewer());
            p.put("_rngSpin", Long.toString(s.id()));
            if (!s.att().isEmpty()) p.put(com.chunkchange.alert.Attribution.PARAM, s.att());
            String why = GameManager.submitPriority(o.event, p, "rng", s.viewer());
            Entry e = find(s.id());
            if (why == null) {
                if (e != null) e.status = "pending";
            } else {
                // never silently replace the result: report loudly instead
                if (e != null) { e.status = "failed"; e.message = why; }
                GameManager.feed("fail", "RNG result " + o.name + " could not run: " + why);
                ChunkChange.LOG.warn("[ChunkChange] RNG spin #{} result {} could not run: {}", s.id(), o.id, why);
                tellStreamers("RNG: " + o.name + " could not run (" + why + ")");
            }
        }

        @Override
        public void onSpinEnd(RngEngine.Spin s) {
            Entry e = find(s.id());
            if (e != null && e.status.equals("spinning")) e.status = "cancelled";
            JsonObject o = new JsonObject();
            o.addProperty("type", "end");
            o.addProperty("id", s.id());
            broadcast(COMPACT.toJson(o));
        }

        @Override
        public void onDropped(RngEngine.Request r, String reason) {
            GameManager.feed("drop", "RNG spin from " + r.viewer() + " refused: " + reason);
        }
    };

    /** Called by GameManager when an RNG effect has actually executed. */
    public static void onEffectResult(String spinId, boolean ok, String message) {
        try {
            Entry e = find(Long.parseLong(spinId));
            if (e == null) return;
            e.status = ok ? "ok" : "failed";
            e.message = message;
            if (!ok) tellStreamers("RNG: " + e.outcome + " failed (" + message + ")");
        } catch (NumberFormatException ignored) {
        }
    }

    private static Entry find(long id) {
        for (Entry e : HISTORY) if (e.spin == id) return e;
        return null;
    }

    private static void tellStreamers(String msg) {
        if (server == null) return;
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            if (ChunkChangeManager.isStreamer(p)) p.displayClientMessage(Component.literal("§c" + msg), false);
        }
    }

    // ------------------------------------------------------------------ network

    private static int colorOf(RngConfig.Outcome o) {
        String hex = !o.color.isEmpty() ? o.color : switch (o.kind) {
            case HELPFUL -> cfg.style.helpfulColor;
            case RARE -> cfg.style.rareColor;
            default -> cfg.style.dangerColor;
        };
        return Integer.parseInt(hex.substring(1), 16);
    }

    static int rarityColor(String tier) {
        String hex = switch (tier) {
            case "UNCOMMON" -> cfg.style.uncommonColor;
            case "RARE" -> cfg.style.rareTierColor;
            case "LEGENDARY" -> cfg.style.legendaryColor;
            case "MYTHIC" -> cfg.style.mythicColor;
            default -> cfg.style.commonColor;
        };
        try { return Integer.parseInt(hex.substring(1), 16); } catch (Exception e) { return 0xB0C3D9; }
    }

    /** LEGENDARY / MYTHIC rolls get a server-wide announcement with the viewer's name. */
    static void announceRare(RngEngine.Spin s) {
        if (server == null || s.preview()) return;
        String tier = cfg.rarityOf(s.winner());
        if (!tier.equals("LEGENDARY") && !tier.equals("MYTHIC")) return;
        boolean mythic = tier.equals("MYTHIC");
        Component line = Component.literal((mythic ? "§d§l✦ MYTHIC ROLL ✦ " : "§6§l★ LEGENDARY ROLL ★ ")
                + "§f" + RngConfig.revealMessage(s.winner(), s.viewer()));
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            p.displayClientMessage(line, false);
            if (mythic) {
                net.minecraft.core.registries.BuiltInRegistries.SOUND_EVENT.getOptional(
                        net.minecraft.resources.ResourceLocation.withDefaultNamespace("ui.toast.challenge_complete")).ifPresent(ev ->
                        p.level().playSound(null, p.blockPosition(), ev, net.minecraft.sounds.SoundSource.MASTER, 1.0f, 0.8f));
            }
        }
    }

    static String spinJson(RngEngine.Spin s) {
        JsonObject o = new JsonObject();
        o.addProperty("type", "spin");
        o.addProperty("id", s.id());
        o.addProperty("viewer", s.viewer());
        o.addProperty("preview", s.preview());
        o.addProperty("spinMs", s.spinTicks() * 50);
        o.addProperty("revealMs", s.revealTicks() * 50);
        o.addProperty("stop", s.stopIndex());
        o.addProperty("chance", s.chance());
        JsonArray cells = new JsonArray();
        for (RngConfig.Outcome oc : s.outcomes()) {
            JsonObject c = new JsonObject();
            c.addProperty("name", oc.name);
            c.addProperty("icon", oc.icon);
            c.addProperty("kind", oc.kind.name());
            c.addProperty("color", colorOf(oc));
            String tier = cfg.rarityOf(oc);
            c.addProperty("rarity", tier);
            c.addProperty("rarityColor", rarityColor(tier));
            if (!oc.revealSound.isEmpty()) c.addProperty("sound", oc.revealSound);
            cells.add(c);
        }
        o.add("cells", cells);
        JsonArray reel = new JsonArray();
        for (int i : s.reel()) reel.add(i);
        o.add("reel", reel);
        o.add("style", COMPACT.toJsonTree(cfg.style));
        o.addProperty("message", s.preview() ? "PREVIEW - no effect" : RngConfig.revealMessage(s.winner(), s.viewer()));
        return COMPACT.toJson(o);
    }

    /**
     * Players WITHOUT the ChunkChange client mod can't draw the wheel. They get a vanilla fallback instead
     * (action-bar reel + title on the result) so a missing client mod is never silent.
     */
    private static boolean fallbackFor(ServerPlayer p) {
        if (ServerPlayNetworking.canSend(p, RngPayload.TYPE)) return false;
        return !"STREAMERS".equals(cfg.viewers) || ChunkChangeManager.isStreamer(p);
    }

    private static int lastFallbackCell = Integer.MIN_VALUE;

    /** Called every tick while a spin is on screen. */
    private static void fallbackTick() {
        RngEngine.Spin s = ENGINE.current();
        if (server == null || s == null) return;
        int age = ENGINE.age();
        boolean spinning = age < s.spinTicks();
        List<ServerPlayer> targets = new ArrayList<>();
        for (ServerPlayer p : server.getPlayerList().getPlayers()) if (fallbackFor(p)) targets.add(p);
        if (targets.isEmpty()) return;
        if (spinning) {
            double pos = RngAnim.position(cfg.style.easing, s.stopIndex(), age * 50.0, s.spinTicks() * 50.0);
            int cell = Math.max(0, Math.min(s.reel().length - 1, (int) Math.floor(pos + 0.5)));
            if (cell == lastFallbackCell) return;
            lastFallbackCell = cell;
            String name = s.outcomes().get(s.reel()[cell]).name;
            Component bar = Component.literal("§6§l" + cfg.style.title + " §r§7» §f§l" + name + " §7« §8@" + s.viewer());
            for (ServerPlayer p : targets) p.displayClientMessage(bar, true);
        } else if (age == s.spinTicks()) {
            lastFallbackCell = Integer.MIN_VALUE;
            RngConfig.Outcome o = s.winner();
            String color = o.kind == RngConfig.Kind.HELPFUL ? "§a" : o.kind == RngConfig.Kind.RARE ? "§6" : "§c";
            for (ServerPlayer p : targets) {
                p.connection.send(new net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket(3, 40, 10));
                p.connection.send(new net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket(
                        Component.literal("§7spun by §f@" + s.viewer() + (s.preview() ? " §8(preview)" : ""))));
                p.connection.send(new net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket(
                        Component.literal(color + "§l" + o.name)));
            }
        }
    }

    /** A player (re)joined mid-spin: send the spin that is on screen right now, already advanced. */
    public static void onJoin(ServerPlayer p) {
        RngEngine.Spin s = ENGINE.current();
        if (!ServerPlayNetworking.canSend(p, RngPayload.TYPE)) {
            if (ChunkChangeManager.isStreamer(p)) {
                p.displayClientMessage(Component.literal("§c[ChunkChange] The ChunkChange client mod is not installed in this Minecraft."
                        + " §7The RNG wheel and username alerts can't be drawn - showing a basic title fallback instead."
                        + " Put §fchunkchange-*.jar§7 + Fabric API in §f.minecraft/mods§7."), false);
            }
            ChunkChange.LOG.warn("[ChunkChange] {} joined WITHOUT the ChunkChange client mod: RNG wheel and alerts use the vanilla fallback",
                    p.getScoreboardName());
            return;
        }
        if (s == null) return;
        if (!"STREAMERS".equals(cfg.viewers) || ChunkChangeManager.isStreamer(p)) {
            JsonObject o = COMPACT.fromJson(spinJson(s), JsonObject.class);
            o.addProperty("elapsedMs", ENGINE.age() * 50);
            ServerPlayNetworking.send(p, new RngPayload(COMPACT.toJson(o)));
        }
    }

    private static void broadcast(String json) {
        if (server == null) return;
        RngPayload payload = new RngPayload(json.length() > RngPayload.MAX ? "{\"type\":\"stop\"}" : json);
        boolean streamersOnly = "STREAMERS".equals(cfg.viewers);
        int sentTo = 0;
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            if (!ServerPlayNetworking.canSend(p, RngPayload.TYPE)) continue;
            if (streamersOnly && !ChunkChangeManager.isStreamer(p)) continue;
            ServerPlayNetworking.send(p, payload);
            sentTo++;
        }
        if (sentTo == 0 && json.contains("\"type\":\"spin\"") && !server.getPlayerList().getPlayers().isEmpty()) {
            ChunkChange.LOG.warn("[ChunkChange] RNG wheel not shown on any screen: nobody online has the ChunkChange client mod (vanilla title fallback used)");
        }
    }

    // ------------------------------------------------------------------ dashboard

    public static Map<String, Object> state() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("enabled", cfg.enabled);
        m.put("phase", ENGINE.phase().name());
        m.put("queued", ENGINE.queued());
        m.put("queueCapacity", cfg.queueCapacity);
        m.put("spins", ENGINE.spins());
        m.put("fires", ENGINE.fires());
        m.put("dropped", ENGINE.dropped());
        RngEngine.Spin cur = ENGINE.current();
        if (cur != null) {
            Map<String, Object> c = new LinkedHashMap<>();
            c.put("viewer", cur.viewer());
            c.put("outcome", cur.winner().name);
            c.put("kind", cur.winner().kind.name());
            c.put("preview", cur.preview());
            double total = (cur.spinTicks() + cur.revealTicks()) / 20.0;
            c.put("secondsLeft", Math.max(0, total - ENGINE.age() / 20.0));
            m.put("current", c);
        }
        m.put("helpfulShare", cfg.helpfulShare());
        m.put("history", new ArrayList<>(HISTORY));
        return m;
    }
}
