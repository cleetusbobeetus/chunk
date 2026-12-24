package com.chunkchange.game;

import com.chunkchange.BlockVoteMatcher;
import com.chunkchange.ChunkChange;
import com.chunkchange.ChunkChangeManager;
import com.chunkchange.ChunkChangeManager.Outcome;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParser;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.core.Holder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.projectile.LargeFireball;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.component.ItemContainerContents;
import java.util.Arrays;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.TurtleEggBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.item.Item;
import net.minecraft.core.particles.ParticleTypes;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import net.minecraft.world.entity.LivingEntity;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Interactive game runtime: TikTok triggers -> bounded queue -> events executed on the SERVER THREAD.
 * World edits use the per-tick budget of {@link ChunkChangeManager}; disasters are spread over ticks,
 * limited in number, and every spawned entity is tracked and cleaned up.
 */
public final class GameManager {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
    private static final Gson COMPACT = new GsonBuilder().disableHtmlEscaping().create();
    public static final String TEMP_TAG = "chunkchange_temp";

    private static EventsConfig cfg = new EventsConfig();
    private static final Random RND = new Random();

    private static final EventQueue QUEUE = new EventQueue(new EventQueue.Limits() {
        public int inboxCapacity() { return cfg.inboxCapacity; }
        public int pendingCapacity() { return cfg.pendingCapacity; }
        public int maxPerTick() { return cfg.maxEventsPerTick; }
        public double maxPerSecond() { return cfg.maxEventsPerSecond; }
        public int minIntervalTicks(String id) { return cfg.cooldownFor(id) * 20; }
        public int maxWaitTicks() { return cfg.maxWaitSeconds * 20; }
        public boolean keep(EventQueue.Request r) { return r.params().containsKey(com.chunkchange.alert.Attribution.PARAM); }
    });

    // live TikTok events from other threads (dashboard, commands) -> drained on the server thread
    private static final ConcurrentLinkedQueue<TriggerEngine.LiveEvent> LIVE = new ConcurrentLinkedQueue<>();
    private static final AtomicInteger LIVE_SIZE = new AtomicInteger();
    private static final int LIVE_CAP = 5000;
    private static long liveDropped = 0;

    private static final TriggerEngine TRIGGERS = new TriggerEngine();
    private static final Chaos.ComboDetector COMBOS = new Chaos.ComboDetector();
    private static SurvivalStats stats = new SurvivalStats();

    private static long tick = 0;
    private static boolean stopped = false;      // emergency stop latch (cleared by resumeAll)
    private static MinecraftServer server;

    // ---- live feed for the dashboard ----
    public record FeedLine(long at, String kind, String text) {}
    private static final ArrayDeque<FeedLine> FEED = new ArrayDeque<>();
    private static long feedSeq = 0;
    private static String lastGift = "";
    private static long liveEventsSeen = 0;

    // ---- temporary entities ----
    private record Temp(ServerLevel level, UUID id, long expireTick, String type) {}
    private static final ArrayDeque<Temp> TEMPS = new ArrayDeque<>();

    // =====================================================================
    //  lifecycle + config
    // =====================================================================

    private static Path cfgPath() { return FabricLoader.getInstance().getConfigDir().resolve("chunkchange-events.json"); }
    private static Path statsPath() { return FabricLoader.getInstance().getConfigDir().resolve("chunkchange-stats.json"); }

    public static synchronized void loadConfig() {
        EventsConfig loaded = null;
        try {
            if (Files.exists(cfgPath())) loaded = GSON.fromJson(Files.readString(cfgPath(), StandardCharsets.UTF_8), EventsConfig.class);
        } catch (Exception e) {
            ChunkChange.LOG.error("[ChunkChange] chunkchange-events.json is invalid ({}); defaults used, backup saved as .broken", e.getMessage());
            try { Files.copy(cfgPath(), cfgPath().resolveSibling("chunkchange-events.json.broken"), StandardCopyOption.REPLACE_EXISTING); } catch (Exception ignored) { }
        }
        cfg = loaded == null ? new EventsConfig() : loaded;
        for (String f : cfg.validate()) ChunkChange.LOG.warn("[ChunkChange] events config corrected: {}", f);
        Snapshots.setMaxChunks(cfg.restoreSnapshotChunks);
        saveConfig();
    }

    public static synchronized void saveConfig() {
        try {
            cfg.validate();
            Files.createDirectories(cfgPath().getParent());
            Path tmp = cfgPath().resolveSibling("chunkchange-events.json.tmp");
            Files.writeString(tmp, GSON.toJson(cfg), StandardCharsets.UTF_8);
            Files.move(tmp, cfgPath(), StandardCopyOption.REPLACE_EXISTING);
        } catch (Exception e) {
            ChunkChange.LOG.error("[ChunkChange] Could not save events config: {}", e.toString());
        }
    }

    /** Replace the whole events config from JSON (dashboard editor). @return list of corrections or an error. */
    public static synchronized List<String> applyConfigJson(String json) {
        EventsConfig c = GSON.fromJson(json, EventsConfig.class);
        if (c == null) throw new IllegalArgumentException("empty config");
        List<String> fixes = c.validate();
        cfg = c;
        Snapshots.setMaxChunks(cfg.restoreSnapshotChunks);
        saveConfig();
        feed("config", "Event settings saved" + (fixes.isEmpty() ? "" : " (" + fixes.size() + " corrections)"));
        return fixes;
    }

    public static String configJson() { return GSON.toJson(cfg); }
    public static EventsConfig config() { return cfg; }

    public static void onServerStarted(MinecraftServer s) {
        server = s;
        tick = 0;
        stopped = false;
        QUEUE.clear(); PARKED.clear();
        QUEUE.setPaused(false);
        TRIGGERS.resetSession();
        TEMPS.clear();
        RestoreJournal.recover(s);
        try {
            if (Files.exists(statsPath())) {
                SurvivalStats loaded = GSON.fromJson(Files.readString(statsPath(), StandardCharsets.UTF_8), SurvivalStats.class);
                if (loaded != null && loaded.players != null) stats = loaded;
            }
        } catch (Exception e) {
            ChunkChange.LOG.warn("[ChunkChange] Could not read survival stats: {}", e.toString());
        }
        feed("system", "Server ready - " + EventCatalog.all().size() + " events available");
    }

    public static void onServerStopping(MinecraftServer s) {
        endAllDisasters();
        removeAllTemps();
        QUEUE.clear(); PARKED.clear();
        saveStats();
        server = null;
    }

    private static void saveStats() {
        try {
            Files.createDirectories(statsPath().getParent());
            Files.writeString(statsPath(), GSON.toJson(stats), StandardCharsets.UTF_8);
        } catch (Exception ignored) { }
    }

    // =====================================================================
    //  intake (thread-safe)
    // =====================================================================

    /** Queue an event by id. Thread-safe. */
    public static boolean submit(String eventId, Map<String, String> params, String source, String user) {
        if (!EventCatalog.exists(eventId)) return false;
        // a nuke is never dropped (no cap, expiry or cooldown drop); it still waits its turn in canStart
        boolean ok = QUEUE.submit(new EventQueue.Request(eventId, params, source, user, 0, neverDropped(eventId)));
        if (!ok) feed("drop", "Queue full - dropped " + eventId + " from " + source);
        return ok;
    }

    private static void submitAt(String eventId, Map<String, String> params, String source, String user, long atTick) {
        QUEUE.submit(new EventQueue.Request(eventId, params, source, user, atTick, neverDropped(eventId)));
    }

    /** A TikTok LIVE event from the launcher (/chunkchange trigger over RCON) or the dashboard. Thread-safe. */
    public static boolean onLiveEvent(TriggerEngine.LiveEvent ev) {
        if (ev == null) return false;
        if (LIVE_SIZE.incrementAndGet() > LIVE_CAP) {
            LIVE_SIZE.decrementAndGet();
            synchronized (GameManager.class) { liveDropped++; }
            return false;
        }
        LIVE.add(ev);
        return true;
    }

    // =====================================================================
    //  feed
    // =====================================================================

    public static void feed(String kind, String text) {
        synchronized (FEED) {
            FEED.addLast(new FeedLine(System.currentTimeMillis(), kind, text));
            while (FEED.size() > 120) FEED.removeFirst();
            feedSeq++;
        }
    }

    public static List<FeedLine> feedSnapshot() {
        synchronized (FEED) { return new ArrayList<>(FEED); }
    }

    public static long feedSeq() { synchronized (FEED) { return feedSeq; } }

    // =====================================================================
    //  tick
    // =====================================================================

    public static void tick(MinecraftServer s) {
        server = s;
        tick++;
        // the gap starts the tick a nuke finishes
        boolean nukeNow = com.chunkchange.effects.EffectEngine.activeCount("nuke") > 0;
        if (nukeWasRunning && !nukeNow) nukeReadyTick = tick + NUKE_GAP_TICKS;
        nukeWasRunning = nukeNow;
        try { drainLive(); } catch (Exception e) { ChunkChange.LOG.error("[ChunkChange] Trigger processing failed", e); }
        if (tick % 20 == 0) {
            try { flushKitOverflow(s); } catch (Exception e) { ChunkChange.LOG.error("[ChunkChange] Kit overflow flush failed", e); }
        }

        if (!stopped) {
            List<EventQueue.Request> ready;
            try {
                ready = QUEUE.poll(tick, GameManager::canStart);
            } catch (Exception e) {
                ChunkChange.LOG.error("[ChunkChange] Event queue failed", e);
                ready = List.of();
            }
            for (EventQueue.Request r : ready) {
                try {
                    execute(r);
                } catch (Exception e) {
                    ChunkChange.LOG.error("[ChunkChange] Event {} failed", r.eventId(), e);
                    feed("error", r.eventId() + " failed: " + e.getClass().getSimpleName());
                }
            }
        }
        try { recordHistory(); } catch (Exception e) { ChunkChange.LOG.error("[ChunkChange] History tick failed", e); }
        try { tickDisasters(); } catch (Exception e) {
            ChunkChange.LOG.error("[ChunkChange] Disaster tick failed - ending all disasters", e);
            endAllDisasters();
        }
        if (tick % 20 == 0) {
            try { cleanupTemps(false); } catch (Exception e) { ChunkChange.LOG.error("[ChunkChange] Entity cleanup failed", e); }
        }
        if (tick % 1200 == 0) saveStats();
        if (tick % 5 == 0) publishState();
    }

    private static void drainLive() {
        TriggerEngine.LiveEvent ev;
        int n = 0;
        while (n++ < 500 && (ev = LIVE.poll()) != null) {
            LIVE_SIZE.decrementAndGet();
            liveEventsSeen++;
            if (ev.type().equals("gift")) lastGift = ev.user() + " sent " + ev.giftName() + " x" + ev.count();
            if (ev.type().equals("chat")) {
                try { com.chunkchange.phone.PhoneChat.forward(server, ev); } catch (Exception e) { ChunkChange.LOG.warn("[ChunkChange] Phone chat forward failed", e); }
            }
            try {   // gifts and follows are lines on the phone too, like the FREEFALL dropper phone
                if (ev.type().equals("gift")) com.chunkchange.phone.PhoneFeed.gift(server, ev);
                else if (ev.type().equals("follow")) com.chunkchange.phone.PhoneFeed.follow(server, ev);
            } catch (Exception e) { ChunkChange.LOG.warn("[ChunkChange] Phone feed line failed", e); }
            if (!cfg.triggersEnabled || stopped) continue;
            long now = System.currentTimeMillis();
            List<TriggerEngine.Fired> fired = TRIGGERS.handle(ev, cfg.mappings, now);
            com.chunkchange.alert.Attribution att = null;
            if (!fired.isEmpty()) {
                att = com.chunkchange.alert.AlertManager.register(ev.user(), ev.nickname(), ev.type().equals("gift") ? ev.giftName() : "",
                        ev.type().equals("gift") ? ev.count() : 0, ev.diamonds(), "tiktok:" + ev.type(), ev.paid(), ev.msgId());
            }
            for (TriggerEngine.Fired f : fired) {
                Map<String, String> p = new LinkedHashMap<>(f.mapping().params);
                p.put(com.chunkchange.alert.Attribution.PARAM, Long.toString(att.id()));
                p.putIfAbsent("by", att.shown(com.chunkchange.alert.AlertManager.config().useDisplayName));
                for (int i = 0; i < f.times(); i++) {
                    if (!submit(f.mapping().event, p, "tiktok:" + ev.type(), ev.user())) {
                        com.chunkchange.alert.AlertManager.onExecuted(f.mapping().event, p, false, "event queue full", "tiktok:" + ev.type());
                    }
                }
                feed("trigger", describe(ev) + " -> " + label(f.mapping().event) + (f.times() > 1 ? " x" + f.times() : ""));
            }
            if (ev.type().equals("gift")) {   // premium phone card reuses this gift + its fired actions (display only)
                String action = fired.isEmpty() ? "" : label(fired.get(0).mapping().event) + (fired.size() > 1 ? " +" + (fired.size() - 1) : "");
                try { com.chunkchange.phone.PhoneCalls.maybeRing(server, ev, action); } catch (Exception e) { ChunkChange.LOG.warn("[ChunkChange] Phone gift card failed", e); }
            }
        }
    }

    private static String describe(TriggerEngine.LiveEvent ev) {
        return switch (ev.type()) {
            case "gift" -> ev.user() + " gift " + ev.giftName() + " x" + ev.count();
            case "like" -> ev.user() + " liked x" + ev.count();
            case "chat" -> ev.user() + ": " + (ev.text().length() > 40 ? ev.text().substring(0, 40) + "..." : ev.text());
            default -> ev.user() + " " + ev.type();
        };
    }

    // =====================================================================
    //  controls
    // =====================================================================

    /** One-click emergency stop: queue cleared, disasters ended, temp mobs removed, voting stopped, jobs cancelled. */
    public static String emergencyStop(String by) {
        stopped = true;
        QUEUE.clear(); PARKED.clear();
        LIVE.clear();
        LIVE_SIZE.set(0);
        endAllDisasters();
        com.chunkchange.effects.EffectEngine.cancelAll("emergency stop by " + by);
        JennyHook.stopAll("emergency stop by " + by);
        int removed = removeAllTemps();
        com.chunkchange.rng.RngManager.stop(by);
        Outcome r = ChunkChangeManager.reset(by);
        feed("stop", "EMERGENCY STOP by " + by + ": " + r.message() + ", " + removed + " event mobs removed");
        ChunkChange.LOG.warn("[ChunkChange] EMERGENCY STOP by {}", by);
        return "Emergency stop done. Events are blocked until you press Resume events.";
    }

    /**
     * WorldRegen started a new run (/l): called before anyone is moved. Ends what belongs to the old run (disasters,
     * cinematics and their saved views, event mobs, work in the old area) so none of it pulls a player back or blocks the
     * next gifts. Queued gifts stay queued: viewers paid for them, so they play in the new run.
     */
    public static void onFreshRun(String by) {
        endAllDisasters();
        int[] fx = com.chunkchange.effects.EffectEngine.cancelAll("new run by " + by);
        int views = com.chunkchange.effects.EffectEngine.cameras().forgetAll();
        int temps = removeAllTemps();
        ChunkChangeManager.onFreshRun();
        feed("system", "New run by " + by + ": " + fx[0] + " effects ended, " + temps + " event mobs removed");
        ChunkChange.LOG.info("[ChunkChange] new run by {}: {} effects and {} camera views ended, {} event mobs removed", by, fx[0], views, temps);
    }

    public static String resumeAll(String by) {
        stopped = false;
        QUEUE.setPaused(false);
        feed("system", "Events resumed by " + by);
        return "Events resumed";
    }

    public static void setQueuePaused(boolean p) {
        QUEUE.setPaused(p);
        feed("system", p ? "Event queue paused (events wait)" : "Event queue running");
    }

    public static boolean isStopped() { return stopped; }

    // =====================================================================
    //  execution
    // =====================================================================

    private static String label(String id) {
        EventCatalog.Def d = EventCatalog.get(id);
        return d == null ? id : d.label();
    }

    /** Nukes run one at a time, and each new one waits this long after the previous one ends. */
    private static final int NUKE_GAP_TICKS = 3 * 20;
    private static long nukeReadyTick = 0;
    private static boolean nukeWasRunning = false;
    private static long nukeClaimTick = -1;

    /**
     * Gate for the queue. Nukes: one at a time with the gap, never blocking other events. Other disasters keep the
     * configured limit (nuke effects do not count against it); everything else runs.
     */
    private static boolean canStart(EventQueue.Request r) {
        boolean parked = PARKED.contains(r);
        if (parked && targetIsDead()) return false;          // still on the death screen: keep waiting
        boolean ok = canStartNow(r);
        if (ok && parked) PARKED.remove(r);
        return ok;
    }

    /** Requests held until the target respawns (identity set, server thread only). */
    private static final Set<EventQueue.Request> PARKED = Collections.newSetFromMap(new java.util.IdentityHashMap<>());
    private static final int MAX_PARKED = 500;
    /** A summon or effect that cannot run yet (boss limit, mob cap, no space, no living target) tries again this often... */
    static final int RETRY_TICKS = 40;
    /** ...for up to 10 minutes. Only failures that waiting cannot fix (switched off, mod missing) show FAILED at once. */
    static final int MAX_TRIES = 300;

    /** Summons and disasters are never dropped by cooldowns, the rate limit, expiry or a full queue (owner, 2026-12-09). */
    static boolean neverDropped(String eventId) {
        if (eventId == null) return false;
        if ("nuke".equals(eventId) || "jenny".equals(eventId) || eventId.startsWith("spawn_")) return true;      // every Jenny gift is one more Jenny (owner, 2026-12-23)
        EventCatalog.Def d = EventCatalog.get(eventId);
        return d != null && d.disaster();
    }

    /** Whether waiting can fix this failure, so the event is tried again instead of shown as FAILED. */
    static boolean retryable(String result, int tries) {
        if (result == null || result.startsWith("OK")) return false;
        String m = result.toLowerCase(Locale.ROOT);
        if (m.contains("disabled in the event settings") || m.contains("is not on this server") || m.contains("unknown ")
                || m.contains("sequence '") || m.contains("emergency stop")) return false;
        if (m.contains("internal error")) return tries < 3;   // a crash is retried a little, not for 10 minutes
        return tries < MAX_TRIES;
    }

    /** True when the streamer's target is online and on the death screen (dead but not yet respawned). */
    static boolean targetIsDead() {
        if (server == null) return false;
        ServerPlayer p = ChunkChangeManager.getTarget(server);
        return p != null && p.isDeadOrDying();
    }

    /**
     * Events that act on the target player (or the nuke's spot on the target) wait for a respawn instead of
     * running into a dead player and doing nothing (disasters included). kill_player is excluded: killing a dead player is pointless.
     */
    static boolean needsLivingTarget(String eventId) {
        if ("nuke".equals(eventId)) return true;
        EventCatalog.Def d = EventCatalog.get(eventId);
        if (d == null || "kill_player".equals(eventId)) return false;
        // Every disaster (Black Hole, Wither Storm, meteors...) runs at the target: a gift that lands while the streamer
        // is dead waits for the respawn instead of failing with "no living target player".
        if (d.disaster()) return true;
        return "target".equals(d.defaults().get("who"));
    }

    private static boolean canStartNow(EventQueue.Request r) {
        EventCatalog.Def d = EventCatalog.get(r.eventId());
        if (d == null) return true;
        if ("nuke".equals(r.eventId())) {
            if (nukeClaimTick == tick) return false;              // one nuke starts per tick
            boolean free = tick >= nukeReadyTick
                    && com.chunkchange.effects.EffectEngine.activeCount("nuke") == 0
                    && com.chunkchange.effects.EffectEngine.undoIdle();
            if (!free) return false;
            nukeClaimTick = tick;
            return true;
        }
        if (d.disaster()) {
            int others = DISASTERS.size() + com.chunkchange.effects.EffectEngine.activeCount()
                    - com.chunkchange.effects.EffectEngine.activeCount("nuke");
            return others < cfg.maxConcurrentDisasters;
        }
        return true;
    }

    private static Map<String, String> params(EventCatalog.Def d, Map<String, String> request) {
        Map<String, String> m = new LinkedHashMap<>(d.defaults());
        m.putAll(cfg.paramsFor(d.id()));
        m.putAll(request);
        return m;
    }

    private static int i(Map<String, String> p, String k, int def, int lo, int hi) {
        try { return Math.max(lo, Math.min(hi, (int) Math.round(Double.parseDouble(p.getOrDefault(k, "" + def))))); }
        catch (Exception e) { return def; }
    }

    private static double d(Map<String, String> p, String k, double def, double lo, double hi) {
        try { double v = Double.parseDouble(p.getOrDefault(k, "" + def)); return Double.isNaN(v) ? def : Math.max(lo, Math.min(hi, v)); }
        catch (Exception e) { return def; }
    }

    private static boolean b(Map<String, String> p, String k) {
        return "true".equalsIgnoreCase(p.getOrDefault(k, "false")) || "1".equals(p.get(k));
    }

    private static List<ServerPlayer> players(String who) {
        List<ServerPlayer> out = new ArrayList<>();
        if (server == null) return out;
        String w = who == null ? "target" : who.toLowerCase(Locale.ROOT);
        if (w.equals("all")) {
            for (ServerPlayer p : server.getPlayerList().getPlayers()) if (alive(p)) out.add(p);
        } else if (w.equals("random")) {
            List<ServerPlayer> all = new ArrayList<>();
            for (ServerPlayer p : server.getPlayerList().getPlayers()) if (alive(p)) all.add(p);
            if (!all.isEmpty()) out.add(all.get(RND.nextInt(all.size())));
        } else if (!w.equals("target")) {
            ServerPlayer p = server.getPlayerList().getPlayerByName(who);
            if (alive(p)) out.add(p);
        } else {
            ServerPlayer p = ChunkChangeManager.getTarget(server);
            if (alive(p)) out.add(p);
        }
        return out;
    }

    private static boolean alive(ServerPlayer p) {
        return p != null && !p.isRemoved() && !p.isDeadOrDying() && !p.isSpectator();
    }

    private static ServerPlayer target() {
        List<ServerPlayer> l = players("target");
        return l.isEmpty() ? null : l.get(0);
    }

    /** Execute one event on the server thread. */
    private static void execute(EventQueue.Request r) {
        EventCatalog.Def def = EventCatalog.get(r.eventId());
        if (def == null) return;
        if (needsLivingTarget(def.id()) && targetIsDead()) {
            // on the death screen: hold it (priority = not expired) and run it when the target respawns
            if (PARKED.size() >= MAX_PARKED) {
                ChunkChange.LOG.warn("[ChunkChange] {} dropped: {} events already waiting for a respawn", def.id(), PARKED.size());
                feed("warn", def.label() + " dropped: too many waiting for respawn");
                return;
            }
            EventQueue.Request held = new EventQueue.Request(r.eventId(), r.params(), r.source(), r.user(), 0, true);
            PARKED.add(held);
            QUEUE.addPriority(held, tick);
            feed("info", def.label() + " waits for " + (r.user().isEmpty() ? "the target" : r.user()) + " to respawn");
            return;
        }
        Map<String, String> p = params(def, r.params());
        String by = p.getOrDefault("by", r.user().isEmpty() ? r.source() : r.user());
        String result;
        if (!cfg.isEnabled(def.id())) {
            result = fail(def.label() + " is disabled in the event settings");
        } else {
            try {
                String wait = Jails.mustWait(def.id(), ChunkChangeManager.getTarget(server));
                result = wait != null ? fail(wait) : run(def, p, by);
            } catch (Exception e) {
                ChunkChange.LOG.error("[ChunkChange] Event {} crashed", def.id(), e);
                result = fail("internal error: " + e.getClass().getSimpleName());
            }
        }
        boolean ok = result.startsWith("OK");
        int tries = 0;
        try { tries = Integer.parseInt(r.params().getOrDefault("_try", "0")); } catch (NumberFormatException ignored) { }
        if (!ok && !stopped && retryable(result, tries)) {
            // not now (boss limit, mob cap, no space, no living target...): it runs as soon as it can, never "FAILED"
            Map<String, String> again = new LinkedHashMap<>(r.params());
            again.put("_try", Integer.toString(tries + 1));
            QUEUE.addPriority(new EventQueue.Request(r.eventId(), again, r.source(), r.user(), tick + RETRY_TICKS, true), tick);
            if (tries == 0) feed("info", def.label() + (by.isEmpty() ? "" : " (" + by + ")") + " waits: "
                    + result.replaceFirst("^(OK|FAIL): ?", "") + " (runs as soon as it can)");
            return;
        }
        if (r.params().containsKey("_rngSpin")) {
            com.chunkchange.rng.RngManager.onEffectResult(r.params().get("_rngSpin"), ok, result.replaceFirst("^(OK|FAIL): ?", ""));
        }
        feed(ok ? "event" : "fail", def.label() + (by.isEmpty() ? "" : " (" + by + ")") + ": " + result.replaceFirst("^(OK|FAIL): ?", ""));
        try {
            com.chunkchange.alert.AlertManager.onExecuted(def.id(), p, ok, result.replaceFirst("^(OK|FAIL): ?", ""), r.source());
            // A viewer's gift already gets its alert above (and a spin its reel); without one the Black Hole still gets the top alert.
            if (ok && def.id().equals("black_hole") && !r.source().equals("rng")
                    && com.chunkchange.alert.AlertManager.get(p.get(com.chunkchange.alert.Attribution.PARAM)) == null) {
                com.chunkchange.alert.AlertManager.announceEvent(def.id(), r.user().isEmpty() ? "STREAMER" : r.user());
            }
        } catch (Exception e) {
            ChunkChange.LOG.error("[ChunkChange] Username alert failed for {}", def.id(), e);
        }
        if (ok) ChunkChange.LOG.info("[ChunkChange] Event {} by {} via {}", def.id(), by, r.source());
        if (ok && cfg.combosEnabled && Chaos.countsForCombos(r.source())) {
            for (Chaos.ComboRule c : COMBOS.record(def.id(), System.currentTimeMillis(), cfg.combos)) {
                feed("combo", "COMBO \"" + c.name + "\" -> " + label(c.then));
                Map<String, String> cp = new LinkedHashMap<>();
                cp.put("by", by);
                com.chunkchange.alert.Attribution.inherit(r.params(), cp);
                submit(c.then, cp, "combo:" + c.name, by);
            }
        }
    }

    private static String ok(String m) { return "OK: " + m; }
    private static String fail(String m) { return "FAIL: " + m; }
    private static String of(Outcome o) { return (o.ok() ? "OK: " : "FAIL: ") + o.message(); }

    private static String run(EventCatalog.Def def, Map<String, String> p, String by) {
        String id = def.id();
        // ---------- meta ----------
        if (id.equals("rng_spin")) {
            com.chunkchange.alert.Attribution a = com.chunkchange.alert.AlertManager.get(p.get(com.chunkchange.alert.Attribution.PARAM));
            String who = a != null ? a.shown(com.chunkchange.alert.AlertManager.config().useDisplayName)
                    : by.isEmpty() ? com.chunkchange.alert.Attribution.FALLBACK_NAME : by;
            int ahead = com.chunkchange.rng.RngManager.queued() + (com.chunkchange.rng.RngManager.isBusy() ? 1 : 0);
            String why = com.chunkchange.rng.RngManager.spin(who, "event", false, null, a == null ? "" : Long.toString(a.id()));
            if (why == null && a != null) com.chunkchange.alert.AlertManager.onRngQueued(a, ahead);
            return why == null ? ok("spin queued") : fail(why);
        }
        // ---------- a viewer joined the LIVE ----------
        if (id.equals("join_bat")) return joinBat(by);
        if (id.equals("apocalypse")) {
            String name = p.getOrDefault("sequence", "apocalypse");
            List<Chaos.Step> steps = cfg.sequences.get(name);
            if (steps == null || steps.isEmpty()) return fail("sequence '" + name + "' not found");
            for (Chaos.Step s : steps) {
                Map<String, String> sp = new LinkedHashMap<>(s.params);
                sp.putIfAbsent("by", by);
                com.chunkchange.alert.Attribution.inherit(p, sp);
                submitAt(s.event, sp, "sequence:" + name, by, tick + Math.round(s.delaySeconds * 20));
            }
            warnAll("☠ APOCALYPSE", "Survive " + steps.size() + " waves");
            return ok("sequence started (" + steps.size() + " steps)");
        }

        // ---------- Jenny Companion add-on ----------
        if (id.equals("jenny")) {
            ServerPlayer t = target();
            if (t == null) return fail("no living target player");
            String why = JennyHook.start(t, p, by);
            return why == null ? ok("Jenny is with " + t.getScoreboardName()) : fail(why);
        }

        // ---------- disasters ----------
        if (def.disaster()) {
            ServerPlayer t = target();
            if (t == null) return fail("no living target player");
            if (def.destructive()) {
                String deny = ChunkChangeManager.protectionAt(t);
                if (deny != null) return fail("protected: " + deny);
            }
            if (id.equals("nuke")) return nukeViaEngine(t, p, by);   // cinematic NukeStrike port (effects engine)
            // The Wither Storm is the Wither Storm mod (witherstorm): its mixin takes this event over at the start of run().
            // Reaching this line means the mod is not on the server.
            if (id.equals("wither_storm")) return fail("the Wither Storm mod is not on this server");
            Disaster dis = switch (id) {
                case "meteor_shower" -> new MeteorShower(t, p);
                case "creeper_avalanche" -> new CreeperAvalanche(t, p);
                case "mob_tornado" -> new MobTornado(t, p);
                case "gravity_chaos" -> new GravityChaos(t, p);
                case "tnt_rain" -> new TntRain(t, p);
                case "anvil_rain" -> new AnvilRain(t, p);
                case "black_hole" -> new BlackHole(t, p);
                case "tornado" -> new Tornado(t, p);
                case "floor_is_lava" -> new FloorIsLava(t, p);
                case "ender_dragon" -> activeBosses() >= cfg.maxActiveBosses ? null : new DragonEncounter(t, p);
                case "goku" -> activeBosses() >= cfg.maxActiveBosses ? null : new SaiyanFighter(t, p);
                default -> null;
            };
            if (dis == null) return fail(Set.of("ender_dragon", "goku").contains(id)
                    ? "boss limit reached (" + cfg.maxActiveBosses + " active)" : "unknown disaster");
            startDisaster(dis);
            return ok("started for " + (dis.ticksTotal / 20) + "s");
        }

        // ---------- chunk events ----------
        if (def.category() == EventCatalog.Category.CHUNK) {
            if (id.equals("jail")) return of(ChunkChangeManager.jail(server, by.isEmpty() ? "someone" : by));
            if (id.equals("clear9")) return of(ChunkChangeManager.clear9(server, by));
            ServerPlayer t = target();
            if (t == null) return fail("no living target player");
            int below = i(p, "below", -1, -1, 384), above = i(p, "above", -1, -1, 384);
            return switch (id) {
                case "clear_chunk" -> of(ChunkChangeManager.clearChunk(t, by));
                // Lava and webs stay in every chunk change (owner, 2026-12-24): only the clear chunks take them away.
                case "lava_chunk" -> of(ChunkChangeManager.chunkEdit(t, Blocks.LAVA.defaultBlockState(), below, above, false, 1, true, "Lava chunk", by));
                case "water_chunk" -> of(ChunkChangeManager.chunkEdit(t, Blocks.WATER.defaultBlockState(), below, above, false, 1, true, "Water chunk", by));
                case "bedrock_chunk" -> of(ChunkChangeManager.chunkEdit(t, Blocks.BEDROCK.defaultBlockState(), below, above, false, 1, true, "Bedrock chunk", by));
                case "cobweb_chunk" -> of(ChunkChangeManager.chunkEdit(t, Blocks.COBWEB.defaultBlockState(), below, above, true,
                        d(p, "density", 0.35, 0, 1), true, "Cobweb chunk", by));
                // Four eggs a cell (owner, 2026-12-20), like the bedrock chunk: air, lava and webs stay. Eggs only
                // hatch on sand, which this chunk no longer has.
                case "turtle_egg_chunk" -> of(ChunkChangeManager.chunkEdit(t,
                        Blocks.TURTLE_EGG.defaultBlockState().setValue(TurtleEggBlock.EGGS, 4), below, above, false, 1, true,
                        "Turtle egg chunk", by));
                case "tnt_chunk" -> {
                    Outcome o = ChunkChangeManager.chunkEdit(t, Blocks.TNT.defaultBlockState(), below, above, false, 1, true, "TNT chunk", by);
                    if (o.ok() && b(p, "ignite")) {
                        ServerLevel lvl = (ServerLevel) t.level();
                        BlockPos at = t.blockPosition().below();
                        PrimedTnt tnt = new PrimedTnt(lvl, at.getX() + 0.5, at.getY(), at.getZ() + 0.5, null);
                        tnt.setFuse(80);
                        lvl.addFreshEntity(tnt);
                        track(lvl, tnt, "tnt");
                    }
                    yield of(o);
                }
                case "random_chunk" -> {
                    Block blk = BlockVoteMatcher.randomBlock(RND);
                    if (blk == null) yield fail("vote pool is empty");
                    yield of(ChunkChangeManager.chunkEdit(t, blk.defaultBlockState(), -1, -1, false, 1, true,
                            BlockVoteMatcher.displayName(blk) + " chunk", by));
                }
                case "swap_chunk" -> {
                    BlockState st = blockById(p.get("block"));
                    if (st == null) yield fail("unknown block " + p.get("block"));
                    yield of(ChunkChangeManager.manual(server, st, by));
                }
                case "chunk_shuffle" -> of(ChunkChangeManager.shuffleChunk(t, i(p, "below", 8, 0, 64), i(p, "above", 8, 0, 64), by));
                case "chunk_restore" -> of(ChunkChangeManager.restoreChunk(t, by));
                case "chunk_prison" -> of(ChunkChangeManager.chunkPrison(t, i(p, "seconds", 20, 1, 600), i(p, "height", 6, 3, 20), by));
                default -> fail("unknown chunk event");
            };
        }

        // ---------- player events ----------
        if (id.startsWith("spawn_")) return spawnMobs(id, p, by);
        if (id.equals("clear_mobs")) return clearMobs(p);
        List<ServerPlayer> who = players(p.getOrDefault("who", "target"));
        if (who.isEmpty()) return fail("no living player for who=" + p.getOrDefault("who", "target"));
        int done = 0;
        for (ServerPlayer pl : who) {
            if (playerEvent(id, pl, p)) done++;
        }
        return done > 0 ? ok("applied to " + done + " player(s)") : fail("could not apply");
    }

    public static BlockState blockById(String raw) {
        if (raw == null) return null;
        ResourceLocation rl = ResourceLocation.tryParse(raw.trim().toLowerCase(Locale.ROOT));
        if (rl == null) return null;
        Optional<Block> b = BuiltInRegistries.BLOCK.getOptional(rl);
        return b.map(Block::defaultBlockState).orElse(null);
    }


    public static Item itemById(String raw) {
        if (raw == null) return null;
        ResourceLocation rl = ResourceLocation.tryParse(raw.trim().toLowerCase(Locale.ROOT));
        if (rl == null) return null;
        Optional<Item> it = BuiltInRegistries.ITEM.getOptional(rl);
        return it.filter(x -> x != Items.AIR).orElse(null);
    }

    public static Holder<MobEffect> effectById(String raw) {
        if (raw == null) return null;
        ResourceLocation rl = ResourceLocation.tryParse(raw.trim().toLowerCase(Locale.ROOT));
        if (rl == null) return null;
        Optional<MobEffect> e = BuiltInRegistries.MOB_EFFECT.getOptional(rl);
        return e.map(BuiltInRegistries.MOB_EFFECT::wrapAsHolder).orElse(null);
    }

    /** Remove hostile mobs (anything that is an Enemy, incl. wardens/withers) around the target. */
    /** Join bats carry this tag: the newest JOIN_BAT_MAX stay, and a viewer who joins again gets theirs moved. */
    static final String JOIN_BAT_TAG = "lul_join_bat";
    private static final int JOIN_BAT_MAX = 30;

    /**
     * A viewer joined the LIVE (owner, 2026-12-23): a bat with their name above its head flies out next to the streamer.
     * One bat per viewer, at most JOIN_BAT_MAX in the world (the oldest goes), and never an alert (AlertManager).
     */
    private static String joinBat(String by) {
        ServerPlayer t = target();
        if (t == null) return fail("no living target player");
        String name = by == null || by.isBlank() ? "viewer" : by.strip();
        if (name.length() > 24) name = name.substring(0, 24);
        List<net.minecraft.world.entity.ambient.Bat> bats = new java.util.ArrayList<>();
        for (ServerLevel l : t.level().getServer().getAllLevels()) {
            for (net.minecraft.world.entity.Entity e : l.getAllEntities()) {
                if (!(e instanceof net.minecraft.world.entity.ambient.Bat b) || b.isRemoved() || !b.getTags().contains(JOIN_BAT_TAG)) continue;
                if (b.getCustomName() != null && name.equals(b.getCustomName().getString())) b.discard();   // their old bat
                else bats.add(b);
            }
        }
        bats.sort(java.util.Comparator.comparingInt(net.minecraft.world.entity.Entity::getId));   // oldest first
        for (int i = 0; i <= bats.size() - JOIN_BAT_MAX; i++) bats.get(i).discard();
        ServerLevel level = (ServerLevel) t.level();
        var bat = net.minecraft.world.entity.EntityType.BAT.create(level, net.minecraft.world.entity.EntitySpawnReason.COMMAND);
        if (bat == null) return fail("the bat could not be made");
        double a = java.util.concurrent.ThreadLocalRandom.current().nextDouble(Math.PI * 2);
        bat.setPos(t.getX() + Math.cos(a) * 2, t.getEyeY() + 1, t.getZ() + Math.sin(a) * 2);
        bat.setCustomName(net.minecraft.network.chat.Component.literal(name));
        bat.setCustomNameVisible(true);
        bat.setPersistenceRequired();
        bat.setResting(false);
        bat.addTag(JOIN_BAT_TAG);
        level.addFreshEntity(bat);
        return ok(name + " joined: their bat is out");
    }

    /**
     * Every hostile mob in every dimension goes (owner, 2026-12-23; it was 48 blocks around the streamer), except the
     * big ones: Goku, the Wither Storm, Jenny and the games' bosses (their tags or their own mod's entity types), the
     * Wither, the Ender Dragon and Wardens.
     */
    private static String clearMobs(Map<String, String> p) {
        ServerPlayer t = target();
        if (t == null) return fail("no living target player");
        int removed = 0;
        for (ServerLevel level : t.level().getServer().getAllLevels()) {
            List<Mob> gone = new java.util.ArrayList<>();
            for (net.minecraft.world.entity.Entity e : level.getAllEntities()) {
                if (e instanceof Mob m && m instanceof Enemy && !m.isRemoved() && !keptByClearMobs(m)) gone.add(m);
            }
            for (Mob m : gone) {
                level.sendParticles(ParticleTypes.POOF, m.getX(), m.getY() + 0.5, m.getZ(), 8, 0.3, 0.4, 0.3, 0.02);
                m.discard();
            }
            removed += gone.size();
        }
        return ok("removed " + removed + " hostile mobs");
    }

    /** What CLEAR MOBS never removes: bosses, Wardens, Ender Dragons, Withers and every add-on mod's mobs. */
    static boolean keptByClearMobs(net.minecraft.world.entity.Entity e) {
        if (e instanceof net.minecraft.world.entity.boss.enderdragon.EnderDragon || e instanceof net.minecraft.world.entity.boss.wither.WitherBoss
                || e instanceof net.minecraft.world.entity.monster.warden.Warden) return true;
        if (!"minecraft".equals(net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(e.getType()).getNamespace())) return true;
        for (String tag : e.getTags()) {
            String s = tag.toLowerCase(java.util.Locale.ROOT);
            if (s.contains("goku") || s.contains("storm") || s.contains("jenny") || s.contains("boss")) return true;
        }
        net.minecraft.world.entity.Entity v = e.getVehicle();
        return v != null && v != e && keptByClearMobs(v);
    }

    /**
     * RNG path: the viewer already SAW this outcome, so it must not be dropped by cooldowns or rate limits.
     * Runs through the queue as a priority request (still waits if another disaster is active).
     * @return null if accepted, else why it cannot run.
     */
    public static String submitPriority(String eventId, Map<String, String> params, String source, String user) {
        if (!EventCatalog.exists(eventId)) return "unknown event " + eventId;
        if (!cfg.isEnabled(eventId)) return label(eventId) + " is disabled in the event settings";
        if (stopped) return "events are stopped (emergency stop)";
        QUEUE.addPriority(new EventQueue.Request(eventId, params, source, user, 0, true), tick);
        return null;
    }

    private static boolean playerEvent(String id, ServerPlayer pl, Map<String, String> p) {
        ServerLevel level = (ServerLevel) pl.level();
        switch (id) {
            case "clear_inventory" -> {      // the elf takes it off them; it is gone when he flies away
                UUID who = pl.getUUID();
                Runnable clear = () -> { ServerPlayer now = server == null ? null : server.getPlayerList().getPlayer(who); (now == null ? pl : now).getInventory().clearContent(); };
                if (!com.legendcinema.LegendCinema.clearInventory(pl, sender(p), clear)) clear.run();
            }
            case "god_kit" -> {
                UUID who = pl.getUUID();     // the suit-up movie hands the kit over on its white flash; without the movie it is given right away
                if (!com.legendcinema.LegendCinema.godKit(pl, sender(p), () -> kitAfterMovie(who, pl, p))) deliverKit(pl, KIT_GOD);
            }
            case "cheap_kit" -> deliverKit(pl, KIT_HEART);
            case "randomize_inventory" -> {
                Inventory inv = pl.getInventory();
                int n = Math.min(36, inv.getContainerSize());
                List<ItemStack> items = new ArrayList<>();
                for (int s = 0; s < n; s++) items.add(inv.getItem(s).copy());
                Collections.shuffle(items, RND);
                for (int s = 0; s < n; s++) inv.setItem(s, items.get(s));
            }
            case "drop_held" -> {
                ItemStack held = pl.getMainHandItem();
                if (held.isEmpty()) return false;
                ItemStack copy = held.copy();
                pl.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
                pl.drop(copy, true, false);
            }
            case "drop_inventory" -> pl.getInventory().dropAll();
            case "launch" -> {
                double power = d(p, "power", 2.5, 0.2, 6);
                double ang = RND.nextDouble() * Math.PI * 2;
                pl.setDeltaMovement(Math.cos(ang) * power * 0.4, power, Math.sin(ang) * power * 0.4);
                pl.hurtMarked = true;
            }
            case "lightning" -> {
                int count = i(p, "count", 1, 1, 10);
                for (int k = 0; k < count; k++) {
                    BlockPos at = k == 0 ? pl.blockPosition() : around(level, pl.blockPosition(), 4);
                    if (at != null) lightning(level, at);
                }
            }
            case "blindness" -> effect(pl, MobEffects.BLINDNESS, p);
            case "slowness" -> effect(pl, MobEffects.SLOWNESS, p);
            case "levitation" -> effect(pl, MobEffects.LEVITATION, p);
            case "tp_nether" -> { return tpNether(pl, sender(p)); }
            case "tp_end" -> { return tpEnd(pl, sender(p)); }
            case "tp_random" -> {
                int radius = i(p, "radius", 48, 8, 256);
                for (int tries = 0; tries < 16; tries++) {
                    BlockPos dest = around(level, pl.blockPosition(), radius);
                    if (dest == null) continue;
                    BlockState below = level.getBlockState(dest.below());
                    if (!below.getFluidState().isEmpty() || below.isAir()) continue;
                    pl.stopRiding();
                    pl.teleportTo(dest.getX() + 0.5, dest.getY(), dest.getZ() + 0.5);
                    return true;
                }
                return false;
            }
            case "kill_player" -> pl.kill(level);
            case "heal" -> {
                pl.setHealth(pl.getMaxHealth());
                pl.getFoodData().setFoodLevel(20);
                pl.getFoodData().setSaturation(20f);
                pl.clearFire();
            }
            case "give_item" -> {
                Item item = itemById(p.get("item"));
                if (item == null) return false;
                int count = i(p, "count", 1, 1, 64 * 36);
                while (count > 0) {
                    int n = Math.min(count, new ItemStack(item).getMaxStackSize());
                    give(pl, new ItemStack(item, n));
                    count -= n;
                }
            }
            case "effect" -> {
                Holder<MobEffect> eff = effectById(p.get("effect"));
                if (eff == null) return false;
                effect(pl, eff, p);
            }
            case "invincibility" -> {
                int t = i(p, "seconds", 20, 1, 600) * 20;
                pl.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, t, 4));
                pl.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, t, 0));
                pl.addEffect(new MobEffectInstance(MobEffects.WATER_BREATHING, t, 0));
                pl.addEffect(new MobEffectInstance(MobEffects.GLOWING, t, 0));
            }
            case "regeneration" -> effect(pl, MobEffects.REGENERATION, p);
            case "protection" -> {
                int t = i(p, "seconds", 30, 1, 600) * 20;
                pl.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, t, 1));
                pl.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, t, 2));
            }
            case "god_mode" -> {
                int t = i(p, "seconds", 20, 1, 600) * 20;
                pl.setHealth(pl.getMaxHealth());
                pl.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, t, 4));
                pl.addEffect(new MobEffectInstance(MobEffects.REGENERATION, t, 2));
                pl.addEffect(new MobEffectInstance(MobEffects.STRENGTH, t, 2));
                pl.addEffect(new MobEffectInstance(MobEffects.SPEED, t, 1));
                pl.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, t, 0));
                pl.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, t, 4));
                pl.addEffect(new MobEffectInstance(MobEffects.GLOWING, t, 0));
                level.sendParticles(net.minecraft.core.particles.ParticleTypes.TOTEM_OF_UNDYING, pl.getX(), pl.getY() + 1, pl.getZ(), 60, 0.6, 1, 0.6, 0.3);
                sound(level, pl.blockPosition(), "minecraft:block.beacon.activate", 1.0f, 1.2f);
            }
            case "reverse_gravity" -> {
                int t = i(p, "seconds", 6, 1, 60) * 20;
                pl.addEffect(new MobEffectInstance(MobEffects.LEVITATION, t, i(p, "level", 2, 0, 9)));
                // the way back down is survivable: slow falling outlasts the levitation
                pl.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, t + 160, 0));
                sound(level, pl.blockPosition(), "minecraft:entity.shulker.shoot", 1.0f, 0.6f);
            }
            case "time_rewind" -> { return timeRewind(pl, i(p, "seconds", 10, 2, 60)); }
            case "admin_sword" -> AdminSword.give(pl);
            case "diamond_gear" -> {
                pl.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.DIAMOND_HELMET));
                pl.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.DIAMOND_CHESTPLATE));
                pl.setItemSlot(EquipmentSlot.LEGS, new ItemStack(Items.DIAMOND_LEGGINGS));
                pl.setItemSlot(EquipmentSlot.FEET, new ItemStack(Items.DIAMOND_BOOTS));
                give(pl, new ItemStack(Items.DIAMOND_SWORD));
                give(pl, new ItemStack(Items.DIAMOND_PICKAXE));
            }
            default -> { return false; }
        }
        return true;
    }

    // ------------------------------------------------------------------ v2.5 helpers

    static void sound(ServerLevel level, BlockPos at, String id, float volume, float pitch) {
        net.minecraft.resources.ResourceLocation rl = net.minecraft.resources.ResourceLocation.tryParse(id);
        if (rl == null) return;
        net.minecraft.core.registries.BuiltInRegistries.SOUND_EVENT.getOptional(rl).ifPresent(ev ->
                level.playSound(null, at, ev, net.minecraft.sounds.SoundSource.HOSTILE, volume, pitch));
    }

    /** Position/health snapshots for Time Rewind: one per second, last 60 s, per player. */
    private record Past(ServerLevel level, double x, double y, double z, float yRot, float xRot, float health, int food, long tick) {}
    private static final Map<UUID, ArrayDeque<Past>> HISTORY = new HashMap<>();

    private static void recordHistory() {
        if (server == null || tick % 20 != 0) return;
        Set<UUID> online = new HashSet<>();
        for (ServerPlayer pl : server.getPlayerList().getPlayers()) {
            online.add(pl.getUUID());
            if (!alive(pl)) continue;
            ArrayDeque<Past> h = HISTORY.computeIfAbsent(pl.getUUID(), k -> new ArrayDeque<>());
            h.addLast(new Past((ServerLevel) pl.level(), pl.getX(), pl.getY(), pl.getZ(), pl.getYRot(), pl.getXRot(),
                    pl.getHealth(), pl.getFoodData().getFoodLevel(), tick));
            while (h.size() > 61) h.pollFirst();
        }
        HISTORY.keySet().retainAll(online);   // no leak for players who left
    }

    private static boolean timeRewind(ServerPlayer pl, int seconds) {
        ArrayDeque<Past> h = HISTORY.get(pl.getUUID());
        if (h == null || h.isEmpty()) return false;
        Past best = null;
        for (Past past : h) if (past.tick() <= tick - seconds * 20L) best = past;
        if (best == null) best = h.peekFirst();
        ServerLevel lvl = best.level();
        pl.level().getServer();
        lvl.sendParticles(net.minecraft.core.particles.ParticleTypes.REVERSE_PORTAL, pl.getX(), pl.getY() + 1, pl.getZ(), 80, 0.5, 1, 0.5, 0.05);
        pl.stopRiding();
        pl.teleportTo(lvl, best.x(), best.y(), best.z(), Set.of(), best.yRot(), best.xRot(), true);
        pl.setHealth(Math.max(pl.getHealth(), best.health()));
        pl.getFoodData().setFoodLevel(Math.max(pl.getFoodData().getFoodLevel(), best.food()));
        pl.clearFire();
        pl.fallDistance = 0;
        lvl.sendParticles(net.minecraft.core.particles.ParticleTypes.REVERSE_PORTAL, best.x(), best.y() + 1, best.z(), 80, 0.5, 1, 0.5, 0.05);
        sound(lvl, pl.blockPosition(), "minecraft:block.respawn_anchor.deplete", 1.0f, 0.7f);
        return true;
    }

    private static int activeBosses() {
        int n = 0;
        for (Disaster d : DISASTERS) if (d instanceof BossDisaster) n++;
        return n;
    }

    /** Mythic/legendary arrival: visual-only lightning ring + global sound + title. */
    private static void bossArrival(ServerLevel level, BlockPos at, String title, String sub, String soundId) {
        for (int k = 0; k < 6; k++) {
            LightningBolt bolt = EntityType.LIGHTNING_BOLT.create(level, EntitySpawnReason.COMMAND);
            if (bolt == null) continue;
            double a = k * Math.PI / 3;
            bolt.setPos(at.getX() + Math.cos(a) * 6, at.getY(), at.getZ() + Math.sin(a) * 6);
            bolt.setVisualOnly(true);
            level.addFreshEntity(bolt);
        }
        sound(level, at, soundId, 4.0f, 0.8f);
        warnAll(title, sub);
    }

    /**
     * Items that did not fit in the player's inventory. They are never dropped into the world; they wait
     * here and are retried every second by {@link #flushKitOverflow}. Memory only: lost on server restart.
     */
    private static final Map<UUID, List<ItemStack>> KIT_OVERFLOW = new HashMap<>();

    /**
     * Gives a stack to a player. Splits it into legal stack sizes (never above the item's max stack size,
     * which is the limit the save codec enforces: a larger count makes the container fail to save and
     * triggers the serialization errors that preceded the God Kit crashes). Leftovers wait in KIT_OVERFLOW.
     */
    private static void give(ServerPlayer pl, ItemStack stack) {
        ItemStack rest = stack.copy();
        while (!rest.isEmpty()) {
            ItemStack part = rest.split(rest.getMaxStackSize());
            pl.getInventory().add(part);           // returns false when full; part keeps what did not fit
            if (!part.isEmpty()) {
                KIT_OVERFLOW.computeIfAbsent(pl.getUUID(), k -> new ArrayList<>()).add(part);
                ChunkChange.LOG.warn("[ChunkChange] Inventory full for {}: {} x{} queued until there is room",
                        pl.getName().getString(), part.getItem(), part.getCount());
            }
        }
    }

    /** Moves queued kit overflow into inventories that now have room. Runs on the server thread. */
    private static void flushKitOverflow(MinecraftServer s) {
        if (KIT_OVERFLOW.isEmpty()) return;
        Iterator<Map.Entry<UUID, List<ItemStack>>> it = KIT_OVERFLOW.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<UUID, List<ItemStack>> e = it.next();
            ServerPlayer pl = s.getPlayerList().getPlayer(e.getKey());
            if (pl == null) continue;              // offline: keep waiting
            Iterator<ItemStack> si = e.getValue().iterator();
            while (si.hasNext()) {
                ItemStack st = si.next();
                pl.getInventory().add(st);
                if (st.isEmpty()) si.remove();
            }
            if (e.getValue().isEmpty()) it.remove();
        }
    }

    /** Digging tools: Efficiency 3 and Unbreaking 3. */
    private static ItemStack tool(ServerPlayer pl, ItemStack stack) {
        return enchanted(pl, enchanted(pl, stack, Enchantments.EFFICIENCY, 3), Enchantments.UNBREAKING, 3);
    }

    static final int KIT_NONE = 0, KIT_HEART = 1, KIT_GOD = 2;

    /** Which kit tier the player is wearing, judged by the chestplate. */
    private static int wornKit(ServerPlayer pl) {
        ItemStack chest = pl.getItemBySlot(EquipmentSlot.CHEST);
        if (chest.is(Items.NETHERITE_CHESTPLATE)) return KIT_GOD;
        if (chest.is(Items.DIAMOND_CHESTPLATE)) return KIT_HEART;
        return KIT_NONE;
    }

    /** The viewer behind an event, for a movie's title. */
    private static String sender(Map<String, String> p) {
        var a = com.chunkchange.alert.AlertManager.get(p.get(com.chunkchange.alert.Attribution.PARAM));
        String s = a != null ? a.shown(false) : null;
        return s == null ? "" : s;
    }

    /** The movie's cue. Somebody who died or left meanwhile still gets the kit: after the respawn, or before they are saved. */
    private static void kitAfterMovie(UUID who, ServerPlayer then, Map<String, String> p) {
        ServerPlayer now = server == null ? null : server.getPlayerList().getPlayer(who);
        if (now == null) now = then;
        if (now.isDeadOrDying()) submitPriority("god_kit", p, "movie", sender(p)); else deliverKit(now, KIT_GOD);
    }

    /**
     * Gives a kit. If the player already wears this tier or a higher one, the whole kit goes into a
     * shulker box. Otherwise the kit is equipped, and the old armor goes into the inventory.
     */
    private static void deliverKit(ServerPlayer pl, int tier) {
        EquipmentSlot[] slots = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
        ItemStack[] armor;
        List<ItemStack> items = new ArrayList<>();
        if (tier == KIT_GOD) {
            armor = new ItemStack[]{
                enchanted(pl, new ItemStack(Items.NETHERITE_HELMET), Enchantments.PROTECTION, 1),
                enchanted(pl, new ItemStack(Items.NETHERITE_CHESTPLATE), Enchantments.PROTECTION, 1),
                enchanted(pl, new ItemStack(Items.NETHERITE_LEGGINGS), Enchantments.PROTECTION, 1),
                enchanted(pl, enchanted(pl, new ItemStack(Items.NETHERITE_BOOTS), Enchantments.PROTECTION, 1), Enchantments.FEATHER_FALLING, 3)};  // owner, 2026-12-12: Feather Falling 3
            items.add(enchanted(pl, enchanted(pl, new ItemStack(Items.NETHERITE_SWORD), Enchantments.SHARPNESS, 1), Enchantments.UNBREAKING, 3));
            items.add(tool(pl, new ItemStack(Items.NETHERITE_PICKAXE)));
            items.add(tool(pl, new ItemStack(Items.NETHERITE_SHOVEL)));
            items.add(tool(pl, new ItemStack(Items.NETHERITE_AXE)));
            items.add(enchanted(pl, enchanted(pl, new ItemStack(Items.BOW), Enchantments.POWER, 1), Enchantments.INFINITY, 1));
            items.add(new ItemStack(Items.ARROW));
            items.add(new ItemStack(Items.ENDER_PEARL, 16));
            items.add(new ItemStack(Items.ENDER_EYE, 16));
            items.add(new ItemStack(Items.GOLDEN_APPLE, 16));
            items.add(new ItemStack(Items.COOKED_BEEF, 32));
            items.add(new ItemStack(Items.OBSIDIAN, 64));   // max stack size is 64; 128 broke the save codec
            items.add(new ItemStack(Items.WATER_BUCKET));
            items.add(new ItemStack(Items.TNT, 64));          // owner, 2026-12-12: a stack of TNT and a lighter in both kits
            items.add(new ItemStack(Items.FLINT_AND_STEEL));
        } else {
            armor = new ItemStack[]{
                new ItemStack(Items.DIAMOND_HELMET),
                new ItemStack(Items.DIAMOND_CHESTPLATE),
                new ItemStack(Items.DIAMOND_LEGGINGS),
                enchanted(pl, new ItemStack(Items.DIAMOND_BOOTS), Enchantments.FEATHER_FALLING, 3)};  // owner, 2026-12-12: Feather Falling 3
            items.add(enchanted(pl, enchanted(pl, new ItemStack(Items.DIAMOND_SWORD), Enchantments.SHARPNESS, 1), Enchantments.UNBREAKING, 3));
            items.add(tool(pl, new ItemStack(Items.DIAMOND_SHOVEL)));
            items.add(tool(pl, new ItemStack(Items.DIAMOND_AXE)));
            items.add(new ItemStack(Items.GOLDEN_APPLE, 5));
            items.add(new ItemStack(Items.ENDER_PEARL, 16));
            items.add(new ItemStack(Items.ENDER_EYE, 16));
            items.add(new ItemStack(Items.WATER_BUCKET));
            items.add(new ItemStack(Items.OBSIDIAN, 32));
            items.add(new ItemStack(Items.BOW));
            items.add(new ItemStack(Items.ARROW, 64));
            items.add(enchanted(pl, new ItemStack(Items.DIAMOND_PICKAXE), Enchantments.EFFICIENCY, 5));
            items.add(new ItemStack(Items.TNT, 64));
            items.add(new ItemStack(Items.FLINT_AND_STEEL));
        }

        if (tier == KIT_GOD) {
            // owner, 2026-12-12: the God kit heals to full and puts its totem straight into the off hand.
            pl.setHealth(pl.getMaxHealth());
            ItemStack totem = new ItemStack(Items.TOTEM_OF_UNDYING);
            ItemStack off = pl.getItemBySlot(EquipmentSlot.OFFHAND);
            if (off.is(Items.TOTEM_OF_UNDYING)) {
                items.add(totem);                       // already holds one: the spare goes with the kit
            } else {
                if (!off.isEmpty()) give(pl, off.copy());
                pl.setItemSlot(EquipmentSlot.OFFHAND, totem);
            }
        }

        int worn = wornKit(pl);
        if (worn != KIT_NONE && worn >= tier) {
            List<ItemStack> all = new ArrayList<>(Arrays.asList(armor));
            all.addAll(items);
            ItemStack box = new ItemStack(Items.SHULKER_BOX);
            box.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(all));
            box.set(DataComponents.CUSTOM_NAME, Component.literal(tier == KIT_GOD ? "GOD KIT" : "HEART ME KIT"));
            give(pl, box);
            return;
        }
        for (int i = 0; i < slots.length; i++) {
            ItemStack old = pl.getItemBySlot(slots[i]);
            if (!old.isEmpty()) give(pl, old.copy());
            pl.setItemSlot(slots[i], armor[i]);
        }
        for (ItemStack s2 : items) give(pl, s2);
    }

    /** Adds one enchantment to a stack, looked up from the server's own registry. */
    private static ItemStack enchanted(ServerPlayer pl, ItemStack stack, ResourceKey<Enchantment> key, int level) {
        Holder<Enchantment> ench = pl.level().registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(key);
        stack.enchant(ench, level);
        return stack;
    }

    private static void effect(ServerPlayer pl, Holder<MobEffect> effect, Map<String, String> p) {
        pl.addEffect(new MobEffectInstance(effect, i(p, "seconds", 8, 1, 600) * 20, i(p, "level", 0, 0, 9)));
    }

    private static void lightning(ServerLevel level, BlockPos at) {
        LightningBolt bolt = EntityType.LIGHTNING_BOLT.create(level, EntitySpawnReason.COMMAND);
        if (bolt == null) return;
        bolt.setPos(at.getX() + 0.5, at.getY(), at.getZ() + 0.5);
        level.addFreshEntity(bolt);
    }

    /** Players who died while being sent to the Nether: they are sent when they respawn. */
    private static final java.util.Set<UUID> NETHER_WAITING = new java.util.HashSet<>();

    /** Santa's trapdoor (Legend Cinema), and on its cue the Nether; at once when there is no movie to show. */
    private static boolean tpNether(ServerPlayer pl, String viewer) {
        ServerLevel nether = server.getLevel(Level.NETHER);
        if (nether == null || pl.level().dimension() == Level.NETHER) return false;
        UUID who = pl.getUUID();
        // The land there is made while the movie plays (the ticket ends by itself), or a first trip stops the server for seconds.
        nether.getChunkSource().addTicketWithRadius(net.minecraft.server.level.TicketType.PORTAL, new net.minecraft.world.level.ChunkPos(
                (int) Math.floor(pl.getX() / 8) >> 4, (int) Math.floor(pl.getZ() / 8) >> 4), 3);
        return com.legendcinema.LegendCinema.nether(pl, viewer, () -> {
            ServerPlayer now = server == null ? null : server.getPlayerList().getPlayer(who);
            if (now == null) now = pl;
            if (now.isDeadOrDying()) NETHER_WAITING.add(who);
            else arriveInNether(now);
        }) || arriveInNether(pl);
    }
    private static boolean arriveInNether(ServerPlayer pl) {
        ServerLevel nether = server.getLevel(Level.NETHER);
        if (nether == null || pl.level() == nether) return false;
        int x = (int) Math.floor(pl.getX() / 8), z = (int) Math.floor(pl.getZ() / 8);
        nether.getChunk(x >> 4, z >> 4);   // like a portal: the destination chunk is loaded (generated if new)
        BlockPos safe = null;
        for (int y = 100; y > 32 && safe == null; y--) {
            BlockPos pos = new BlockPos(x, y, z);
            BlockState floor = nether.getBlockState(pos.below());
            if (nether.getBlockState(pos).isAir() && nether.getBlockState(pos.above()).isAir()
                    && !floor.isAir() && floor.getFluidState().isEmpty()) safe = pos;
        }
        if (safe == null) {          // build a small obsidian platform with air above, like a portal would
            safe = new BlockPos(x, 64, z);
            for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) {
                nether.setBlock(safe.offset(dx, -1, dz), Blocks.OBSIDIAN.defaultBlockState(), 3);
                nether.setBlock(safe.offset(dx, 0, dz), Blocks.AIR.defaultBlockState(), 3);
                nether.setBlock(safe.offset(dx, 1, dz), Blocks.AIR.defaultBlockState(), 3);
            }
        }
        pl.stopRiding();
        return pl.teleportTo(nether, safe.getX() + 0.5, safe.getY(), safe.getZ() + 0.5, Set.of(), pl.getYRot(), pl.getXRot(), true);
    }

    /** Santa's ride, which ends in the End. @return false when there is no movie to show, so they go now */
    private static boolean santaRide(ServerPlayer pl, String viewer) {
        UUID who = pl.getUUID();
        return server.getLevel(Level.END) != null && pl.level().dimension() != Level.END && com.legendcinema.LegendCinema.santa(pl, viewer, () -> {
            ServerPlayer now = server == null ? null : server.getPlayerList().getPlayer(who);
            if (now == null) now = pl;
            if (now.isDeadOrDying()) END_WAITING.put(who, viewer == null ? "" : viewer);
            else if (now.level().dimension() != Level.END) arriveInEnd(now, viewer);
        });
    }

    private static boolean tpEnd(ServerPlayer pl, String viewer) {
        ServerLevel end = server.getLevel(Level.END);
        if (end == null || pl.level() == end) return false;
        return santaRide(pl, viewer) || arriveInEnd(pl, viewer) == null;
    }

    /** Players who died while being sent to the End (uuid -> viewer name). They are sent when they respawn. */
    private static final Map<UUID, String> END_WAITING = new HashMap<>();

    /**
     * /chunkchange endtp: send a player to the End's obsidian platform (the old Paper EndTeleport plugin, ported).
     * A dead player is sent as soon as they respawn.
     * @return null when sent or queued, else the reason it could not run
     */
    public static String endTeleport(ServerPlayer pl, String viewer) {
        if (server == null) return "server is not ready";
        if (pl.isDeadOrDying() || Jails.isJailed(pl.getUUID())) {      // after the respawn, or when the jail is over
            END_WAITING.put(pl.getUUID(), viewer);
            return null;
        }
        return santaRide(pl, viewer) ? null : arriveInEnd(pl, viewer);
    }

    /** Called after a respawn: sends a player who died while waiting for the End. */
    public static void onRespawn(ServerPlayer newPlayer) {
        if (Jails.isJailed(newPlayer.getUUID())) return;
        if (NETHER_WAITING.remove(newPlayer.getUUID())) arriveInNether(newPlayer);
        String viewer = END_WAITING.remove(newPlayer.getUUID());
        if (viewer != null) arriveInEnd(newPlayer, viewer);
    }

    /** Builds the platform, teleports the player to it facing 90 degrees, stops falling and shows the title. */
    private static String arriveInEnd(ServerPlayer pl, String viewer) {
        ServerLevel end = server.getLevel(Level.END);
        if (end == null) return "No End world is loaded";
        BlockPos base = new BlockPos(100, 49, 0);   // same spot as the Paper plugin and the vanilla End arrival
        end.getChunk(base.getX() >> 4, base.getZ() >> 4);   // load it before editing blocks
        for (int dx = -2; dx <= 2; dx++) for (int dz = -2; dz <= 2; dz++) {
            end.setBlock(base.offset(dx, -1, dz), Blocks.OBSIDIAN.defaultBlockState(), 3);
            for (int dy = 0; dy <= 2; dy++) end.setBlock(base.offset(dx, dy, dz), Blocks.AIR.defaultBlockState(), 3);
        }
        pl.stopRiding();
        if (!pl.teleportTo(end, base.getX() + 0.5, base.getY(), base.getZ() + 0.5, Set.of(), 90f, 0f, true)) {
            return "teleport to the End failed";
        }
        pl.setDeltaMovement(Vec3.ZERO);
        pl.resetFallDistance();
        pl.hurtMarked = true;
        end.playSound(null, base.getX() + 0.5, base.getY(), base.getZ() + 0.5,
                SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 1f, 1f);
        pl.connection.send(new ClientboundSetTitlesAnimationPacket(10, 60, 10));
        pl.connection.send(new ClientboundSetTitleTextPacket(
                Component.literal("Welcome to the End").withStyle(ChatFormatting.LIGHT_PURPLE)));
        pl.connection.send(new ClientboundSetSubtitleTextPacket(
                Component.literal(viewer == null || viewer.isBlank() ? "" : "sent by " + viewer).withStyle(ChatFormatting.GRAY)));
        return null;
    }

    /** Random standable surface position within radius, only in already-loaded chunks (never generates). */
    private static BlockPos around(ServerLevel level, BlockPos c, int radius) {
        for (int tries = 0; tries < 10; tries++) {
            int x = c.getX() + RND.nextInt(radius * 2 + 1) - radius;
            int z = c.getZ() + RND.nextInt(radius * 2 + 1) - radius;
            if (!level.hasChunk(x >> 4, z >> 4)) continue;
            int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
            if (y <= level.getMinY()) continue;
            if (level.dimension() == Level.NETHER) {
                // the nether heightmap hits the roof; search down for open space instead
                y = Math.min(y, c.getY() + 8);
                while (y > c.getY() - 16 && !(level.getBlockState(new BlockPos(x, y, z)).isAir()
                        && !level.getBlockState(new BlockPos(x, y - 1, z)).isAir())) y--;
            }
            return new BlockPos(x, y, z);
        }
        return null;
    }

    // =====================================================================
    //  temporary entities
    // =====================================================================

    private static void track(ServerLevel level, Entity e, String type) {
        e.addTag(TEMP_TAG);
        TEMPS.addLast(new Temp(level, e.getUUID(), tick + cfg.tempEntityLifetimeSeconds * 20L, type));
        while (TEMPS.size() > cfg.maxTempEntities) removeTemp(TEMPS.pollFirst());
    }

    private static void removeTemp(Temp t) {
        if (t == null) return;
        Entity e = t.level().getEntity(t.id());
        if (e != null && !e.isRemoved()) e.discard();
    }

    private static int countType(String type) {
        int n = 0;
        for (Temp t : TEMPS) {
            if (!t.type().equals(type)) continue;
            Entity e = t.level().getEntity(t.id());
            if (e != null && !e.isRemoved()) n++;
        }
        return n;
    }

    private static void cleanupTemps(boolean all) {
        for (Iterator<Temp> it = TEMPS.iterator(); it.hasNext(); ) {
            Temp t = it.next();
            Entity e = t.level().getEntity(t.id());
            if (e == null || e.isRemoved()) { it.remove(); continue; }   // died / exploded / unloaded
            if (all || t.expireTick() <= tick) { e.discard(); it.remove(); }
        }
    }

    private static int removeAllTemps() {
        int n = TEMPS.size();
        cleanupTemps(true);
        TEMPS.clear();
        return n;
    }

    @SuppressWarnings("unchecked")
    private static String spawnMobs(String id, Map<String, String> p, String by) {
        ServerPlayer t = target();
        if (t == null) return fail("no living target player");
        ServerLevel level = (ServerLevel) t.level();
        int count = i(p, "count", 1, 1, id.equals("spawn_ghasts") ? 250 : 50);
        int radius = i(p, "radius", 6, 2, 32);
        EntityType<? extends Mob>[] pool;
        String type;
        switch (id) {
            case "spawn_wardens" -> {
                pool = new EntityType[]{EntityType.WARDEN};
                type = "warden";
                count = Math.min(count, Math.max(0, cfg.maxWardens - countType(type)));
            }
            case "spawn_withers" -> {
                if (ChunkChangeManager.protectionAt(t) != null) return fail("protected: withers break blocks");
                pool = new EntityType[]{EntityType.WITHER};
                type = "wither";
                count = Math.min(count, Math.max(0, cfg.maxWithers - countType(type)));
            }
            case "spawn_ghasts" -> {
                pool = new EntityType[]{EntityType.GHAST};
                type = "ghast";
            }
            default -> {
                pool = new EntityType[]{EntityType.ZOMBIE, EntityType.SKELETON, EntityType.SPIDER, EntityType.CREEPER, EntityType.HUSK};
                type = "hostile";
            }
        }
        if (count <= 0) return fail("limit reached for " + type + " (see maxWithers / maxWardens)");
        int spawned = 0;
        for (int k = 0; k < count; k++) {
            BlockPos at = around(level, t.blockPosition(), radius);
            if (at == null) continue;
            Mob m = pool[RND.nextInt(pool.length)].spawn(level, at, EntitySpawnReason.COMMAND);
            if (m == null) continue;
            m.setPersistenceRequired();
            track(level, m, type);
            spawned++;
        }
        return spawned > 0 ? ok("spawned " + spawned + " " + type) : fail("no space to spawn");
    }

    // =====================================================================
    //  disasters
    // =====================================================================

    private static final List<Disaster> DISASTERS = new ArrayList<>();

    private abstract static class Disaster {
        final String id;
        final String label;
        final ServerLevel level;
        final UUID focus;
        BlockPos center;
        final int ticksTotal;
        int age = 0;

        Disaster(String id, ServerPlayer t, int seconds) {
            this.id = id;
            this.label = EventCatalog.get(id).label();
            this.level = (ServerLevel) t.level();
            this.focus = t.getUUID();
            this.center = t.blockPosition();
            this.ticksTotal = Math.max(20, seconds * 20);
        }

        /** Follows the target while they stay in the same dimension. */
        ServerPlayer focus() {
            ServerPlayer p = server == null ? null : server.getPlayerList().getPlayer(focus);
            if (alive(p) && p.level() == level) { center = p.blockPosition(); return p; }
            return null;
        }

        boolean done() { return age >= ticksTotal; }
        abstract void step();
        void finish() {}

        /** Spread {@code total} spawns evenly over the duration. */
        int dueThisTick(int total) {
            long before = (long) total * age / ticksTotal;
            long after = (long) total * (age + 1) / ticksTotal;
            return (int) (after - before);
        }

        BlockPos sky(int radius, int height) {
            BlockPos g = around(level, center, radius);
            if (g == null) return null;
            if (!ChunkChangeManager.editableAt(level, g)) return null;
            int y = Math.min(level.getMinY() + level.getHeight() - 2, g.getY() + height);
            BlockPos s = new BlockPos(g.getX(), y, g.getZ());
            return level.getBlockState(s).isAir() ? s : null;
        }
    }

    private static void startDisaster(Disaster d) {
        DISASTERS.add(d);
        if (cfg.survivalTracking) stats.onDisasterStart(onlineNames());
        // The Black Hole mod runs the hole (no fixed length): no "8 seconds" title, the top alert announces it.
        if (!d.id.equals("black_hole")) warnAll(d.label.toUpperCase(Locale.ROOT), d.ticksTotal / 20 + " seconds");
    }

    private static void tickDisasters() {
        for (Iterator<Disaster> it = DISASTERS.iterator(); it.hasNext(); ) {
            Disaster d = it.next();
            try {
                d.focus();
                d.step();
                d.age++;
            } catch (Exception e) {
                ChunkChange.LOG.error("[ChunkChange] Disaster {} crashed and was stopped", d.id, e);
                d.age = d.ticksTotal;
            }
            if (d.done()) {
                try { d.finish(); } catch (Exception ignored) { }
                it.remove();
                feed("event", d.label + " ended");
                if (cfg.survivalTracking) {
                    for (String n : stats.onDisasterEnd(onlineNames(), System.currentTimeMillis())) {
                        feed("challenge", n + " completed a survival challenge!");
                    }
                }
            }
        }
    }

    private static void endAllDisasters() {
        for (Disaster d : DISASTERS) {
            try { d.finish(); } catch (Exception ignored) { }
        }
        DISASTERS.clear();
    }

    private static List<String> onlineNames() {
        List<String> l = new ArrayList<>();
        if (server != null) for (ServerPlayer p : server.getPlayerList().getPlayers()) l.add(p.getScoreboardName());
        return l;
    }

    private static void warnAll(String title, String subtitle) {
        if (!cfg.publicDisasterWarnings || server == null) return;
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            p.connection.send(new ClientboundSetTitlesAnimationPacket(5, 40, 10));
            p.connection.send(new ClientboundSetSubtitleTextPacket(Component.literal(subtitle)));
            p.connection.send(new ClientboundSetTitleTextPacket(Component.literal(title)));
        }
    }

    // ================================================================== v2.5 disasters

    /** Black hole: pulls mobs, players and items into a point; hurts what reaches the core. No block damage. */
    private static final class BlackHole extends Disaster {
        final int radius; final double pull; final float damage; final Vec3 core;
        BlackHole(ServerPlayer t, Map<String, String> p) {
            super("black_hole", t, i(p, "seconds", 8, 3, 60));
            radius = i(p, "radius", 14, 4, 32);
            pull = d(p, "pull", 0.12, 0.02, 0.5);
            damage = (float) d(p, "damage", 2, 0, 20);
            Vec3 look = t.getLookAngle();
            core = new Vec3(t.getX() + look.x * 7, t.getY() + 2.5, t.getZ() + look.z * 7);
            sound(level, BlockPos.containing(core), "minecraft:block.end_portal.spawn", 2.0f, 0.5f);
        }
        @Override void step() {
            double spin = age * 0.35;
            for (int k = 0; k < 3; k++) {
                double a = spin + k * 2.09, r = 2.5 + (age % 20) / 8.0;
                level.sendParticles(net.minecraft.core.particles.ParticleTypes.REVERSE_PORTAL, core.x + Math.cos(a) * r, core.y, core.z + Math.sin(a) * r, 2, 0.05, 0.05, 0.05, 0.0);
            }
            level.sendParticles(net.minecraft.core.particles.ParticleTypes.SQUID_INK, core.x, core.y, core.z, 3, 0.3, 0.3, 0.3, 0.0);
            if (age % 30 == 0) sound(level, BlockPos.containing(core), "minecraft:block.portal.ambient", 1.5f, 0.5f);
            net.minecraft.world.phys.AABB box = new net.minecraft.world.phys.AABB(core, core).inflate(radius);
            for (Entity e : level.getEntities((Entity) null, box, e -> e instanceof LivingEntity || e instanceof net.minecraft.world.entity.item.ItemEntity)) {
                if (e instanceof ServerPlayer sp && (sp.isCreative() || sp.isSpectator())) continue;
                Vec3 to = core.subtract(e.position());
                double dist = Math.max(0.5, to.length());
                if (dist > radius) continue;
                Vec3 v = to.normalize().scale(pull * (1.4 - dist / radius));
                e.setDeltaMovement(e.getDeltaMovement().add(v));
                e.hurtMarked = true;
                if (dist < 1.6 && damage > 0 && age % 10 == 0 && e instanceof LivingEntity le) le.hurtServer(level, level.damageSources().magic(), damage);
            }
        }
        @Override void finish() {
            level.sendParticles(net.minecraft.core.particles.ParticleTypes.EXPLOSION_EMITTER, core.x, core.y, core.z, 1, 0, 0, 0, 0);
            sound(level, BlockPos.containing(core), "minecraft:entity.generic.explode", 1.5f, 0.6f);
        }
    }

    /** Tornado: a moving funnel that drifts toward the target and throws entities around. No block damage. */
    private static final class Tornado extends Disaster {
        final int radius; final double speed, lift; double tx, tz;
        Tornado(ServerPlayer t, Map<String, String> p) {
            super("tornado", t, i(p, "seconds", 12, 3, 60));
            radius = i(p, "radius", 5, 2, 12);
            speed = d(p, "speed", 0.10, 0.02, 0.4);
            lift = d(p, "lift", 0.45, 0.1, 1.5);
            double a = RND.nextDouble() * Math.PI * 2;
            tx = t.getX() + Math.cos(a) * 14; tz = t.getZ() + Math.sin(a) * 14;
        }
        @Override void step() {
            ServerPlayer f = focus();
            if (f != null) {
                double dx = f.getX() - tx, dz = f.getZ() - tz, l = Math.max(0.01, Math.sqrt(dx * dx + dz * dz));
                tx += dx / l * speed + (RND.nextDouble() - 0.5) * 0.15;
                tz += dz / l * speed + (RND.nextDouble() - 0.5) * 0.15;
            }
            int gy = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, (int) Math.floor(tx), (int) Math.floor(tz));
            for (int h = 0; h < 22; h += 2) {        // ~11 particles per tick: cheap
                double a = age * 0.6 + h * 0.7, r = 0.6 + h * 0.18;
                level.sendParticles(net.minecraft.core.particles.ParticleTypes.CLOUD, tx + Math.cos(a) * r, gy + h, tz + Math.sin(a) * r, 1, 0, 0, 0, 0);
            }
            if (age % 40 == 0) sound(level, BlockPos.containing(tx, gy, tz), "minecraft:entity.breeze.wind_burst", 2.0f, 0.6f);
            Vec3 c = new Vec3(tx, gy, tz);
            net.minecraft.world.phys.AABB box = new net.minecraft.world.phys.AABB(tx - radius, gy - 1, tz - radius, tx + radius, gy + 24, tz + radius);
            for (Entity e : level.getEntities((Entity) null, box, e -> e instanceof LivingEntity || e instanceof net.minecraft.world.entity.item.ItemEntity)) {
                if (e instanceof ServerPlayer sp && (sp.isCreative() || sp.isSpectator())) continue;
                double dx = e.getX() - tx, dz = e.getZ() - tz, dist = Math.sqrt(dx * dx + dz * dz);
                if (dist > radius) continue;
                Vec3 tangent = new Vec3(-dz, 0, dx).normalize().scale(0.35);
                Vec3 in = new Vec3(-dx, 0, -dz).normalize().scale(0.08);
                double up = e.getY() - c.y > 18 ? -0.2 : lift * 0.5;
                e.setDeltaMovement(tangent.x + in.x, up, tangent.z + in.z);
                e.hurtMarked = true;
                e.fallDistance = Math.min(e.fallDistance, 6);  // a ride, not an instant death
            }
        }
    }

    /** Floor is lava: the ground under the target turns to magma (or another block) and is ALWAYS restored. */
    private static final class FloorIsLava extends Disaster {
        final Map<BlockPos, BlockState> saved = new LinkedHashMap<>();
        final String journalId = "floor_is_lava_" + System.nanoTime();
        FloorIsLava(ServerPlayer t, Map<String, String> p) {
            super("floor_is_lava", t, i(p, "seconds", 10, 3, 60));
            int radius = i(p, "radius", 5, 1, 8);
            Block b = Blocks.MAGMA_BLOCK;
            net.minecraft.resources.ResourceLocation rl = net.minecraft.resources.ResourceLocation.tryParse(p.getOrDefault("block", "minecraft:magma_block"));
            if (rl != null) b = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getOptional(rl).orElse(Blocks.MAGMA_BLOCK);
            if (b != Blocks.MAGMA_BLOCK && !BlockVoteMatcher.canSpawn(b)) b = Blocks.MAGMA_BLOCK;     // never blacklisted blocks
            BlockPos c = t.blockPosition();
            for (int dx = -radius; dx <= radius; dx++) for (int dz = -radius; dz <= radius; dz++) {
                if (dx * dx + dz * dz > radius * radius) continue;
                for (int dy = 0; dy >= -3; dy--) {
                    BlockPos pos = c.offset(dx, dy - 1, dz);
                    if (!level.isLoaded(pos) || !ChunkChangeManager.editableAt(level, pos)) break;
                    BlockState st = level.getBlockState(pos);
                    if (st.isAir() || !st.getFluidState().isEmpty() || st.hasBlockEntity() || st.getDestroySpeed(level, pos) < 0) continue;
                    if (!level.getBlockState(pos.above()).isAir() && dy != 0) continue;
                    saved.put(pos.immutable(), st);
                    break;
                }
            }
            RestoreJournal.begin(journalId, level, saved);   // restored even after a crash/restart
            for (BlockPos pos : saved.keySet()) level.setBlock(pos, b.defaultBlockState(), 2);
            sound(level, c, "minecraft:block.lava.ambient", 2.0f, 1.0f);
        }
        @Override void step() {
            if (age % 4 != 0 || saved.isEmpty()) return;
            int k = 0;
            for (BlockPos pos : saved.keySet()) {
                if ((k++ + age) % 9 != 0) continue;
                level.sendParticles(net.minecraft.core.particles.ParticleTypes.LAVA, pos.getX() + 0.5, pos.getY() + 1.05, pos.getZ() + 0.5, 1, 0.2, 0, 0.2, 0);
            }
        }
        @Override void finish() {
            for (Map.Entry<BlockPos, BlockState> e : saved.entrySet()) {
                if (level.isLoaded(e.getKey())) level.setBlock(e.getKey(), e.getValue(), 2);
            }
            RestoreJournal.end(journalId);
            saved.clear();
        }
    }

    /** Base for limited, time-boxed boss encounters: the boss is removed when time runs out or on stop. */
    private abstract static class BossDisaster extends Disaster {
        Mob boss;
        BossDisaster(String id, ServerPlayer t, int seconds) { super(id, t, seconds); }
        boolean bossGone() { return boss == null || boss.isRemoved() || !boss.isAlive(); }
        @Override boolean done() { return super.done() || (age > 40 && bossGone()); }
        void setup(Mob m, String name, double health, int nameColor) {
            boss = m;
            m.setCustomName(Component.literal(name).withStyle(s -> s.withColor(nameColor).withBold(true)));
            m.setCustomNameVisible(true);
            m.setPersistenceRequired();
            var hp = m.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH);
            if (hp != null) { hp.setBaseValue(health); m.setHealth((float) health); }
            m.addTag(TEMP_TAG);
        }
        @Override void finish() {
            if (!bossGone()) {
                level.sendParticles(net.minecraft.core.particles.ParticleTypes.POOF, boss.getX(), boss.getY() + 1, boss.getZ(), 40, 1, 1, 1, 0.05);
                boss.discard();
            }
        }
    }

    private static final class SaiyanFighter extends BossDisaster {
        final float beamDamage; int charge = -1; Vec3 beamTo;
        SaiyanFighter(ServerPlayer t, Map<String, String> p) {
            super("goku", t, i(p, "seconds", 30, 10, 300));
            beamDamage = (float) d(p, "beam_damage", 6, 0, 40);
            String name = p.getOrDefault("name", "GOKU");
            name = name.replaceAll("[\\u00a7\\p{Cntrl}]", "");
            if (name.isBlank() || name.length() > 24) name = "GOKU";
            bossArrival(level, t.blockPosition(), "§6§l" + name, "§eMYTHIC ROLL", "minecraft:entity.lightning_bolt.thunder");
            BlockPos at = around(level, t.blockPosition(), 6);
            Mob m = EntityType.HUSK.spawn(level, at == null ? t.blockPosition() : at, EntitySpawnReason.COMMAND);
            if (m == null) return;
            setup(m, name, d(p, "health", 200, 20, 1024), 0xFFA21F);
            m.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.GOLDEN_HELMET));
            m.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.GOLDEN_CHESTPLATE));
            m.setItemSlot(EquipmentSlot.LEGS, new ItemStack(Items.GOLDEN_LEGGINGS));
            m.setItemSlot(EquipmentSlot.FEET, new ItemStack(Items.GOLDEN_BOOTS));
            var spd = m.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED);
            if (spd != null) spd.setBaseValue(0.36);
            var atk = m.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE);
            if (atk != null) atk.setBaseValue(7);
        }
        @Override void step() {
            if (bossGone()) return;
            ServerPlayer f = focus();
            level.sendParticles(net.minecraft.core.particles.ParticleTypes.FLAME, boss.getX(), boss.getY() + 1, boss.getZ(), 2, 0.35, 0.6, 0.35, 0.01);
            if (f == null) return;
            boss.setTarget(f);
            if (age % 70 == 35 && charge < 0) {            // instant transmission: behind the player
                Vec3 back = f.getLookAngle().multiply(-2.5, 0, -2.5);
                BlockPos to = BlockPos.containing(f.getX() + back.x, f.getY(), f.getZ() + back.z);
                if (level.getBlockState(to).isAir() && level.getBlockState(to.above()).isAir()) {
                    level.sendParticles(net.minecraft.core.particles.ParticleTypes.END_ROD, boss.getX(), boss.getY() + 1, boss.getZ(), 20, 0.3, 0.6, 0.3, 0.05);
                    boss.teleportTo(to.getX() + 0.5, to.getY(), to.getZ() + 0.5);
                    sound(level, to, "minecraft:entity.enderman.teleport", 1.0f, 1.6f);
                }
            }
            if (age % 140 == 100 && charge < 0) {           // start charging the beam
                charge = 30;
                sound(level, boss.blockPosition(), "minecraft:block.beacon.power_select", 2.0f, 1.4f);
            }
            if (charge > 0) {
                charge--;
                level.sendParticles(net.minecraft.core.particles.ParticleTypes.ELECTRIC_SPARK, boss.getX(), boss.getY() + 1.2, boss.getZ(), 6, 0.3, 0.3, 0.3, 0.1);
                beamTo = f.position().add(0, 1, 0);
            } else if (charge == 0) {
                charge = -1;
                Vec3 from = boss.position().add(0, 1.3, 0);
                Vec3 dir = beamTo.subtract(from);
                double len = Math.min(32, dir.length());
                dir = dir.normalize();
                for (double s = 0; s < len; s += 0.6) {
                    Vec3 pt = from.add(dir.scale(s));
                    level.sendParticles(net.minecraft.core.particles.ParticleTypes.END_ROD, pt.x, pt.y, pt.z, 1, 0.05, 0.05, 0.05, 0);
                }
                sound(level, boss.blockPosition(), "minecraft:entity.warden.sonic_boom", 2.0f, 1.3f);
                // hit only what is actually on the beam line
                Vec3 to = from.add(dir.scale(len));
                net.minecraft.world.phys.AABB box = new net.minecraft.world.phys.AABB(from, to).inflate(1.0);
                for (LivingEntity le : level.getEntitiesOfClass(LivingEntity.class, box, e -> e != boss)) {
                    Vec3 rel = le.position().add(0, 1, 0).subtract(from);
                    double along = rel.dot(dir);
                    if (along < 0 || along > len || rel.subtract(dir.scale(along)).length() > 1.3) continue;
                    if (beamDamage > 0) le.hurtServer(level, level.damageSources().magic(), beamDamage);
                    le.setDeltaMovement(le.getDeltaMovement().add(dir.scale(0.8)).add(0, 0.3, 0));
                    le.hurtMarked = true;
                }
            }
        }
    }

    /** Ender Dragon encounter in the current world: real dragon, re-aimed at the player every few seconds,
     *  removed when the encounter ends. Terrain it flies through can be destroyed (mobGriefing). */
    private static final class DragonEncounter extends BossDisaster {
        DragonEncounter(ServerPlayer t, Map<String, String> p) {
            super("ender_dragon", t, i(p, "seconds", 40, 10, 300));
            bossArrival(level, t.blockPosition(), "§5§lENDER DRAGON", "§dLEGENDARY ROLL", "minecraft:entity.ender_dragon.growl");
            var dragon = EntityType.ENDER_DRAGON.create(level, EntitySpawnReason.COMMAND);
            if (dragon == null) return;
            dragon.setPos(t.getX(), t.getY() + 30, t.getZ());
            dragon.setFightOrigin(t.blockPosition());
            level.addFreshEntity(dragon);
            dragon.getPhaseManager().setPhase(net.minecraft.world.entity.boss.enderdragon.phases.EnderDragonPhase.HOLDING_PATTERN);
            setup(dragon, "ENDER DRAGON", d(p, "health", 200, 20, 1024), 0xC66BFF);
        }
        @Override void step() {
            if (bossGone()) return;
            ServerPlayer f = focus();
            if (f == null || age % 120 != 60) return;
            var dragon = (net.minecraft.world.entity.boss.enderdragon.EnderDragon) boss;
            dragon.setFightOrigin(f.blockPosition());
            dragon.getPhaseManager().setPhase(net.minecraft.world.entity.boss.enderdragon.phases.EnderDragonPhase.CHARGING_PLAYER);
            var ph = dragon.getPhaseManager().getPhase(net.minecraft.world.entity.boss.enderdragon.phases.EnderDragonPhase.CHARGING_PLAYER);
            ph.setTarget(f.position());
        }
    }

    private static final class MeteorShower extends Disaster {
        final int count, radius;
        MeteorShower(ServerPlayer t, Map<String, String> p) {
            super("meteor_shower", t, i(p, "seconds", 12, 3, 120));
            count = i(p, "count", 24, 1, 200);
            radius = i(p, "radius", 24, 4, 64);
        }
        @Override void step() {
            for (int k = dueThisTick(count); k > 0; k--) {
                BlockPos s = sky(radius, 40);
                if (s == null) continue;
                LargeFireball f = EntityType.FIREBALL.create(level, EntitySpawnReason.COMMAND);
                if (f == null) continue;
                f.setPos(s.getX() + 0.5, s.getY(), s.getZ() + 0.5);
                f.setDeltaMovement(new Vec3((RND.nextDouble() - 0.5) * 0.3, -1.6, (RND.nextDouble() - 0.5) * 0.3));
                level.addFreshEntity(f);
                track(level, f, "projectile");
            }
        }
    }

    private static final class CreeperAvalanche extends Disaster {
        final int count, radius;
        CreeperAvalanche(ServerPlayer t, Map<String, String> p) {
            super("creeper_avalanche", t, i(p, "seconds", 8, 2, 120));
            count = i(p, "count", 12, 1, 200);
            radius = i(p, "radius", 10, 3, 48);
        }
        @Override void step() {
            for (int k = dueThisTick(count); k > 0; k--) {
                BlockPos s = sky(radius, 14);
                if (s == null) continue;
                Mob m = EntityType.CREEPER.spawn(level, s, EntitySpawnReason.COMMAND);
                if (m != null) track(level, m, "hostile");
            }
        }
    }

    private static final class TntRain extends Disaster {
        final int count, radius, fuse;
        TntRain(ServerPlayer t, Map<String, String> p) {
            super("tnt_rain", t, i(p, "seconds", 10, 2, 120));
            count = i(p, "count", 20, 1, 120);
            radius = i(p, "radius", 16, 3, 48);
            fuse = i(p, "fuse", 60, 10, 200);
        }
        @Override void step() {
            for (int k = dueThisTick(count); k > 0; k--) {
                BlockPos s = sky(radius, 20);
                if (s == null) continue;
                PrimedTnt tnt = new PrimedTnt(level, s.getX() + 0.5, s.getY(), s.getZ() + 0.5, null);
                tnt.setFuse(fuse);
                level.addFreshEntity(tnt);
                track(level, tnt, "tnt");
            }
        }
    }

    private static final class AnvilRain extends Disaster {
        final int count, radius;
        AnvilRain(ServerPlayer t, Map<String, String> p) {
            super("anvil_rain", t, i(p, "seconds", 10, 2, 120));
            count = i(p, "count", 30, 1, 200);
            radius = i(p, "radius", 10, 2, 48);
        }
        @Override void step() {
            for (int k = dueThisTick(count); k > 0; k--) {
                BlockPos s = sky(radius, 24);
                if (s == null) continue;
                FallingBlockEntity fb = FallingBlockEntity.fall(level, s, Blocks.ANVIL.defaultBlockState());
                fb.setHurtsEntities(2.0f, 40);
                track(level, fb, "projectile");
            }
        }
    }

    private static final class MobTornado extends Disaster {
        final int count, radius;
        final List<UUID> mobs = new ArrayList<>();
        MobTornado(ServerPlayer t, Map<String, String> p) {
            super("mob_tornado", t, i(p, "seconds", 10, 3, 60));
            count = i(p, "count", 10, 1, 40);
            radius = i(p, "radius", 6, 2, 24);
        }
        @Override void step() {
            if (age == 0) {
                EntityType<?>[] pool = {EntityType.ZOMBIE, EntityType.SKELETON, EntityType.SPIDER};
                for (int k = 0; k < count; k++) {
                    BlockPos at = around(level, center, radius);
                    if (at == null) continue;
                    Entity e = pool[k % pool.length].spawn(level, at, EntitySpawnReason.COMMAND);
                    if (e instanceof Mob m) {
                        m.setNoAi(true);
                        track(level, m, "hostile");
                        mobs.add(m.getUUID());
                    }
                }
            }
            double spin = age * 0.25;
            for (int k = 0; k < mobs.size(); k++) {
                Entity e = level.getEntity(mobs.get(k));
                if (e == null || e.isRemoved()) continue;
                double a = spin + k * (Math.PI * 2 / Math.max(1, mobs.size()));
                double r = radius * (0.6 + 0.4 * Math.sin(age * 0.05 + k));
                double tx = center.getX() + 0.5 + Math.cos(a) * r;
                double tz = center.getZ() + 0.5 + Math.sin(a) * r;
                double ty = center.getY() + 1 + (k % 4) * 1.5 + Math.sin(age * 0.1 + k);
                Vec3 to = new Vec3(tx - e.getX(), ty - e.getY(), tz - e.getZ()).scale(0.35);
                e.setDeltaMovement(to);
                e.hurtMarked = true;
            }
        }
        @Override void finish() {
            for (UUID id : mobs) {
                Entity e = level.getEntity(id);
                if (e instanceof Mob m && !m.isRemoved()) m.setNoAi(false);
            }
        }
    }

    private static final class GravityChaos extends Disaster {
        final String who;
        GravityChaos(ServerPlayer t, Map<String, String> p) {
            super("gravity_chaos", t, i(p, "seconds", 12, 3, 120));
            who = p.getOrDefault("who", "all");
        }
        @Override void step() {
            if (age % 30 != 0) return;
            for (ServerPlayer pl : players(who)) {
                switch (RND.nextInt(4)) {
                    case 0 -> pl.addEffect(new MobEffectInstance(MobEffects.LEVITATION, 30, 1));
                    case 1 -> pl.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 60, 0));
                    case 2 -> { pl.setDeltaMovement(pl.getDeltaMovement().add(0, 1.2, 0)); pl.hurtMarked = true; }
                    default -> {
                        double a = RND.nextDouble() * Math.PI * 2;
                        pl.setDeltaMovement(Math.cos(a) * 1.2, 0.4, Math.sin(a) * 1.2);
                        pl.hurtMarked = true;
                    }
                }
            }
        }
        @Override void finish() {
            for (ServerPlayer pl : players(who)) {
                pl.removeEffect(MobEffects.LEVITATION);
                pl.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 100, 0));  // land safely
            }
        }
    }

    /**
     * The "nuke" event (LEGENDARY RNG, TikTok gifts, combos, sequences, dashboard) runs the cinematic nuke from the
     * effects engine. The target streamer's camera follows the missile when nuke.camera.consoleFollowsTarget is on.
     */
    private static String nukeViaEngine(ServerPlayer t, Map<String, String> p, String by) {
        com.chunkchange.effects.EffectsConfig ec = com.chunkchange.effects.EffectEngine.config();
        com.chunkchange.alert.Attribution a = com.chunkchange.alert.AlertManager.get(p.get(com.chunkchange.alert.Attribution.PARAM));
        String label = a != null ? a.shown(false) : com.chunkchange.alert.Attribution.sanitize(by == null ? "" : by);
        Map<String, String> params = new LinkedHashMap<>();
        if (i(p, "radius", 0, 0, 200) > 0) params.put("radius", p.get("radius").trim());   // 0/missing = config radius
        ServerLevel lvl = t.level();
        int y = lvl.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, t.getBlockX(), t.getBlockZ());
        net.minecraft.world.phys.Vec3 at = new net.minecraft.world.phys.Vec3(t.getBlockX() + 0.5, y, t.getBlockZ() + 0.5);
        ServerPlayer viewer = ec.nuke.camera.consoleFollowsTarget ? t : null;
        com.chunkchange.effects.EffectEngine.Result r = com.chunkchange.effects.EffectEngine.launch("nuke",
                new com.chunkchange.effects.EffectRequest(lvl, at, t, viewer, label == null ? "" : label, "event", params, false),
                true);   // already bought and queued: skips cooldown/limit, the queue spaces nukes
        return r.ok() ? ok(r.message()) : fail(r.message());
    }

    // =====================================================================
    //  survival hooks
    // =====================================================================

    public static void onPlayerDeath(ServerPlayer p) {
        if (!cfg.survivalTracking) return;
        stats.onDeath(p.getScoreboardName(), System.currentTimeMillis());
        feed("death", p.getScoreboardName() + " died");
    }

    public static void onPlayerJoin(ServerPlayer p) {
        if (cfg.survivalTracking) stats.onJoin(p.getScoreboardName(), System.currentTimeMillis());
    }

    // =====================================================================
    //  dashboard state
    // =====================================================================

    private static volatile String stateJson = "{}";

    public static String stateJson() { return stateJson; }

    private static void publishState() {
        Map<String, Object> m = new LinkedHashMap<>();
        try {
            m.put("vote", JsonParser.parseString(ChunkChangeManager.dashboardJson()));
        } catch (Exception e) {
            m.put("vote", Map.of());
        }
        m.put("votePaused", ChunkChangeManager.isVotePaused());
        m.put("lastChange", ChunkChangeManager.lastChange());
        m.put("chunkJobs", ChunkChangeManager.queuedJobs());
        m.put("maxChunkJobs", ChunkChangeManager.maxQueuedJobs());
        m.put("jails", ChunkChangeManager.activeJails());
        m.put("prisons", ChunkChangeManager.activePrisons());
        m.put("stopped", stopped);
        m.put("queuePaused", QUEUE.isPaused());

        List<Map<String, Object>> active = new ArrayList<>();
        for (Disaster d : DISASTERS) {
            Map<String, Object> x = new LinkedHashMap<>();
            x.put("id", d.id);
            x.put("label", d.label);
            x.put("secondsLeft", Math.max(0, (d.ticksTotal - d.age) / 20.0));
            x.put("progress", d.ticksTotal == 0 ? 1 : d.age / (double) d.ticksTotal);
            active.add(x);
        }
        m.put("disasters", active);

        List<Map<String, Object>> upcoming = new ArrayList<>();
        for (EventQueue.Request r : QUEUE.pendingSnapshot(12)) {
            Map<String, Object> x = new LinkedHashMap<>();
            x.put("event", label(r.eventId()));
            x.put("by", r.user().isEmpty() ? r.source() : r.user());
            x.put("inSeconds", Math.max(0, (r.notBeforeTick() - tick) / 20.0));
            EventCatalog.Def d = EventCatalog.get(r.eventId());
            x.put("danger", d != null && (d.disaster() || d.destructive()));
            upcoming.add(x);
        }
        m.put("upcoming", upcoming);

        Map<String, Object> q = new LinkedHashMap<>();
        q.put("pending", QUEUE.pendingSize());
        q.put("inbox", QUEUE.inboxSize());
        q.put("executed", QUEUE.executedCount());
        q.put("dropped", QUEUE.droppedTotal());
        q.put("liveSeen", liveEventsSeen);
        q.put("liveDropped", liveDropped);
        m.put("queue", q);

        m.put("lastGift", lastGift);
        m.put("likes", TRIGGERS.likeTotal());
        m.put("tempEntities", TEMPS.size());

        if (server != null) {
            double mspt = server.getAverageTickTimeNanos() / 1_000_000.0;
            m.put("mspt", Math.round(mspt * 10) / 10.0);
            m.put("tps", Math.round(Math.min(20.0, mspt <= 0 ? 20.0 : 1000.0 / mspt) * 10) / 10.0);
            m.put("players", server.getPlayerList().getPlayerCount());
        }

        List<Map<String, Object>> surv = new ArrayList<>();
        long now = System.currentTimeMillis();
        if (server != null) {
            for (ServerPlayer pl : server.getPlayerList().getPlayers()) {
                SurvivalStats.Player sp = stats.view(pl.getScoreboardName());
                if (sp == null) continue;
                Map<String, Object> x = new LinkedHashMap<>();
                x.put("name", sp.name);
                x.put("deaths", sp.deaths);
                x.put("streak", sp.currentStreakSeconds(now));
                x.put("best", Math.max(sp.bestStreakSeconds, sp.currentStreakSeconds(now)));
                x.put("survived", sp.disastersSurvived);
                x.put("challenges", sp.challengesCompleted);
                surv.add(x);
            }
        }
        m.put("survival", surv);

        Map<String, Boolean> features = new LinkedHashMap<>();
        features.put("triggersEnabled", cfg.triggersEnabled);
        features.put("combosEnabled", cfg.combosEnabled);
        features.put("survivalTracking", cfg.survivalTracking);
        features.put("publicDisasterWarnings", cfg.publicDisasterWarnings);
        m.put("features", features);
        m.put("enabled", cfg.enabled);
        m.put("rng", com.chunkchange.rng.RngManager.state());
        m.put("alerts", com.chunkchange.alert.AlertManager.state());
        m.put("feedSeq", feedSeq());
        stateJson = COMPACT.toJson(m);
    }

    /** Static list of events for the dashboard (ids, labels, categories, default params). */
    public static String catalogJson() {
        List<Map<String, Object>> l = new ArrayList<>();
        for (EventCatalog.Def d : EventCatalog.all()) {
            Map<String, Object> x = new LinkedHashMap<>();
            x.put("id", d.id());
            x.put("label", d.label());
            x.put("category", d.category().name());
            x.put("destructive", d.destructive());
            x.put("disaster", d.disaster());
            x.put("defaults", d.defaults());
            l.add(x);
        }
        return COMPACT.toJson(l);
    }

    /** Toggle one of the master feature switches by name (dashboard). */
    public static synchronized boolean setFeature(String name, boolean v) {
        switch (name) {
            case "triggersEnabled" -> cfg.triggersEnabled = v;
            case "combosEnabled" -> cfg.combosEnabled = v;
            case "survivalTracking" -> cfg.survivalTracking = v;
            case "publicDisasterWarnings" -> cfg.publicDisasterWarnings = v;
            default -> { return false; }
        }
        saveConfig();
        feed("config", name + " = " + v);
        return true;
    }

    public static synchronized boolean setEventEnabled(String id, boolean v) {
        if (!EventCatalog.exists(id)) return false;
        cfg.enabled.put(id, v);
        saveConfig();
        feed("config", label(id) + (v ? " enabled" : " disabled"));
        return true;
    }

}
