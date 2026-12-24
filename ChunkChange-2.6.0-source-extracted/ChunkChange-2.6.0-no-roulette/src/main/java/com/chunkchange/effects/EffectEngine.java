package com.chunkchange.effects;

import com.chunkchange.ChunkChange;
import com.chunkchange.Cooldowns;
import com.chunkchange.effects.camera.CameraDirector;
import com.chunkchange.effects.fx.FxEntities;
import com.chunkchange.effects.terrain.BlockBackup;
import com.chunkchange.effects.terrain.UndoJob;
import com.chunkchange.game.GameManager;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.server.MinecraftServer;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * ChunkChange native effects engine: runs every cinematic disaster through one place so they all share
 * limits, cooldowns, the per-tick block budget, emergency stop, shutdown, crash cleanup and undo.
 * <p>
 * Adding a new disaster = implement {@link EffectType} + {@link CinematicEffect} and call {@link #register}.
 */
public final class EffectEngine {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();

    private static final Map<String, EffectType> TYPES = new LinkedHashMap<>();
    private static final List<CinematicEffect> ACTIVE = new ArrayList<>();
    private static final Cooldowns COOLDOWNS = new Cooldowns();
    private static final CameraDirector CAMERAS = new CameraDirector();
    private static UndoJob undo;

    private static EffectsConfig cfg = new EffectsConfig();
    private static MinecraftServer server;
    private static long tick;
    private static long nextStrikeId;

    private EffectEngine() {}

    public record Result(boolean ok, String message, long strikeId) {
        static Result fail(String m) { return new Result(false, m, -1); }
    }

    // ------------------------------------------------------------------ registry + config

    public static void register(EffectType type) {
        TYPES.put(type.id().toLowerCase(Locale.ROOT), type);
    }

    public static EffectType type(String id) { return TYPES.get(id.toLowerCase(Locale.ROOT)); }

    public static EffectsConfig config() { return cfg; }

    public static CameraDirector cameras() { return CAMERAS; }

    public static MinecraftServer server() { return server; }

    public static long tickCount() { return tick; }

    public static Path dataDir() {
        return FabricLoader.getInstance().getConfigDir().resolve("chunkchange-effects");
    }

    private static Path cfgPath() {
        return FabricLoader.getInstance().getConfigDir().resolve("chunkchange-effects.json");
    }

    /** Load (or create) config/chunkchange-effects.json. A broken file is kept as .broken and defaults are used. */
    public static synchronized List<String> loadConfig() {
        EffectsConfig loaded = null;
        List<String> notes = new ArrayList<>();
        try {
            if (Files.exists(cfgPath())) loaded = GSON.fromJson(Files.readString(cfgPath(), StandardCharsets.UTF_8), EffectsConfig.class);
        } catch (Exception e) {
            notes.add("chunkchange-effects.json is invalid (" + e.getMessage() + "); defaults used, copy kept as .broken");
            try {
                Files.copy(cfgPath(), cfgPath().resolveSibling("chunkchange-effects.json.broken"), StandardCopyOption.REPLACE_EXISTING);
            } catch (Exception ignored) {
            }
        }
        EffectsConfig c = loaded == null ? new EffectsConfig() : loaded;
        notes.addAll(c.validate());
        cfg = c;
        save();
        for (String n : notes) ChunkChange.LOG.warn("[ChunkChange] effects config: {}", n);
        return notes;
    }

    public static synchronized void save() {
        try {
            Files.createDirectories(cfgPath().getParent());
            Path tmp = cfgPath().resolveSibling("chunkchange-effects.json.tmp");
            Files.writeString(tmp, GSON.toJson(cfg), StandardCharsets.UTF_8);
            Files.move(tmp, cfgPath(), StandardCopyOption.REPLACE_EXISTING);
        } catch (Exception e) {
            ChunkChange.LOG.error("[ChunkChange] Could not save chunkchange-effects.json: {}", e.toString());
        }
    }

    // ------------------------------------------------------------------ launch

    /**
     * Start an effect now (server thread). Checks, in order: engine/type enabled, emergency stop, cooldown,
     * concurrency limit, the type's own precheck, backup space. Cooldown is skipped for test runs.
     */
    public static Result launch(String typeId, EffectRequest req) {
        return launch(typeId, req, false);
    }

    /**
     * @param queued true for an event that was already bought and waits in the event queue: it skips the cooldown and
     *               the concurrency limit (the queue spaces these itself) and does not start a new cooldown.
     */
    public static Result launch(String typeId, EffectRequest req, boolean queued) {
        if (server == null) return Result.fail("server is not running");
        EffectType type = type(typeId);
        if (type == null) return Result.fail("unknown effect '" + typeId + "'");
        if (!cfg.global.enabled) return Result.fail("cinematic effects are disabled (chunkchange-effects.json)");
        if (!type.enabled(cfg)) return Result.fail(type.id() + " is disabled (chunkchange-effects.json)");
        if (GameManager.isStopped()) return Result.fail("events are stopped (emergency stop) - resume events first");
        if (undo != null) return Result.fail("an undo is still restoring blocks - try again in a moment");
        long wait = COOLDOWNS.remaining(type.id(), tick);
        if (wait > 0 && !req.test() && !queued) {
            // On cooldown: queue it. It starts when the cooldown ends, instead of being rejected.
            DEFERRED.add(new Deferred(tick + wait, typeId, req));
            GameManager.feed("event", "☢ " + type.id().toUpperCase(Locale.ROOT) + " queued: starts in " + ((wait + 19) / 20) + "s");
            return new Result(true, type.id() + " queued, starts in " + ((wait + 19) / 20) + "s", 0);
        }
        if (!queued && ACTIVE.size() >= cfg.global.maxActiveEffects) {
            return Result.fail("effect limit reached (" + ACTIVE.size() + "/" + cfg.global.maxActiveEffects + " running)");
        }
        String why = type.precheck(req, cfg);
        if (why != null) return Result.fail(why);
        boolean destructive = !req.test() && type.destructive(req, cfg);
        if (destructive && cfg.global.backupBeforeDestroy) {
            long mb = BlockBackup.folderBytes(dataDir().resolve("backups")) / (1024 * 1024);
            if (mb >= cfg.global.maxBackupFolderMb) {
                return Result.fail("backup folder is full (" + mb + " MB) - run /nuke undo or delete old files in config/chunkchange-effects/backups");
            }
        }

        long id = ++nextStrikeId;
        CinematicEffect fx;
        try {
            fx = type.create(req, cfg, id);
            fx.start();
        } catch (Exception e) {
            ChunkChange.LOG.error("[ChunkChange] {} failed to start", type.id(), e);
            return Result.fail("could not start: " + e.getClass().getSimpleName());
        }
        ACTIVE.add(fx);
        if (!req.test() && !queued) COOLDOWNS.use(type.id(), tick, type.cooldownSeconds(cfg));
        GameManager.feed("event", "☢ " + type.id().toUpperCase(Locale.ROOT) + " #" + id + (req.test() ? " (TEST)" : "")
                + (req.label().isEmpty() ? "" : " by " + req.label()));
        ChunkChange.LOG.info("[ChunkChange] Effect {} #{} started ({}){}", type.id(), id, req.source(), req.test() ? " [test]" : "");
        return new Result(true, type.id() + " #" + id + " launched", id);
    }

    /** Queued launches, waiting for a cooldown to end. */
    private record Deferred(long at, String typeId, EffectRequest req) {}
    private static final java.util.List<Deferred> DEFERRED = new java.util.ArrayList<>();

    private static void runDeferred() {
        if (DEFERRED.isEmpty()) return;
        java.util.List<Deferred> due = new java.util.ArrayList<>();
        for (Deferred d : DEFERRED) if (d.at() <= tick) due.add(d);
        if (due.isEmpty()) return;
        DEFERRED.removeAll(due);
        for (Deferred d : due) launch(d.typeId(), d.req(), false); // re-queues itself if the cooldown is still running
    }

    /** Unique id for a strike. Also continues after restarts by looking at existing backup names. */
    private static void seedStrikeIds() {
        nextStrikeId = Math.max(nextStrikeId, BlockBackup.highestId(dataDir().resolve("backups")));
    }

    // ------------------------------------------------------------------ tick

    public static void tick(MinecraftServer s) {
        server = s;
        tick++;
        sweepOrphans();
        runDeferred();
        TickBudget budget = TickBudget.forTick(cfg.global.maxBlocksPerTick, cfg.global.tickBudgetMs);
        if (undo != null) {
            try {
                if (!undo.tick(budget)) {
                    GameManager.feed("system", undo.summary());
                    undo = null;
                }
            } catch (Exception e) {
                ChunkChange.LOG.error("[ChunkChange] Undo failed", e);
                undo = null;
            }
        }
        // a copy: a blast can kill the player and so start a new round, which ends every effect while we are still in here
        for (CinematicEffect fx : new ArrayList<>(ACTIVE)) {
            if (!ACTIVE.contains(fx)) continue;
            boolean alive;
            try {
                alive = fx.tick(budget);
            } catch (Exception e) {
                ChunkChange.LOG.error("[ChunkChange] Effect {} #{} crashed and was stopped", fx.typeId(), fx.strikeId(), e);
                try { fx.cancel("crashed"); } catch (Exception ignored) { }
                alive = false;
            }
            if (!alive) {
                if (!ACTIVE.remove(fx)) continue;
                GameManager.feed("event", fx.typeId() + " #" + fx.strikeId() + " finished");
            }
        }
        try {
            CAMERAS.tick(s);
        } catch (Exception e) {
            ChunkChange.LOG.error("[ChunkChange] Camera tick failed; restoring all cameras", e);
            CAMERAS.endAll();
        }
    }

    // ------------------------------------------------------------------ control

    /** /nuke cancel, emergency stop, shutdown. @return {effects stopped, cameras restored} */
    public static int[] cancelAll(String reason) {
        int n = 0;
        for (CinematicEffect fx : new ArrayList<>(ACTIVE)) {
            try { fx.cancel(reason); } catch (Exception e) { ChunkChange.LOG.error("[ChunkChange] cancel failed", e); }
            n++;
        }
        ACTIVE.clear();
        int cams = CAMERAS.endAll();
        return new int[]{n, cams};
    }

    public static int activeCount() { return ACTIVE.size(); }

    /** How many running effects are of this type (e.g. "nuke"). */
    public static int activeCount(String typeId) {
        int n = 0;
        for (CinematicEffect fx : ACTIVE) if (fx.typeId().equals(typeId)) n++;
        return n;
    }

    /** True when no undo is restoring blocks right now. */
    public static boolean undoIdle() { return undo == null; }

    public static boolean busyWith(String typeId) {
        for (CinematicEffect fx : ACTIVE) if (fx.typeId().equals(typeId)) return true;
        return false;
    }

    public static List<String> status() {
        List<String> l = new ArrayList<>();
        l.add("Effects: " + ACTIVE.size() + "/" + cfg.global.maxActiveEffects + " running, cameras: " + CAMERAS.activeSessions()
                + (undo != null ? ", undo: " + undo.progress() : ""));
        for (CinematicEffect fx : ACTIVE) l.add(" - " + fx.typeId() + " #" + fx.strikeId() + ": " + fx.describe());
        for (EffectType t : TYPES.values()) {
            long w = COOLDOWNS.remaining(t.id(), tick);
            if (w > 0) l.add(" - " + t.id() + " cooldown " + ((w + 19) / 20) + "s");
        }
        List<BlockBackup.Info> b = BlockBackup.list(dataDir().resolve("backups"));
        l.add("Backups on disk: " + b.size() + (b.isEmpty() ? "" : " (latest #" + b.get(b.size() - 1).strikeId() + ")"));
        return l;
    }

    /** Restore the blocks of strike {@code id} (or the newest one when id <= 0). */
    public static String undo(long id) {
        if (server == null) return "server is not running";
        if (undo != null) return "an undo is already running (" + undo.progress() + ")";
        List<BlockBackup.Info> all = BlockBackup.list(dataDir().resolve("backups"));
        if (all.isEmpty()) return "nothing to undo (no backups in config/chunkchange-effects/backups)";
        BlockBackup.Info pick = null;
        if (id <= 0) pick = all.get(all.size() - 1);
        else for (BlockBackup.Info i : all) if (i.strikeId() == id) pick = i;
        if (pick == null) return "no backup for strike #" + id;
        for (CinematicEffect fx : ACTIVE) {
            if (fx.strikeId() == pick.strikeId() && fx.editingTerrain()) {
                fx.cancel("undo requested");
                ACTIVE.remove(fx);
                break;
            }
        }
        try {
            undo = UndoJob.open(server, pick);
        } catch (Exception e) {
            ChunkChange.LOG.error("[ChunkChange] Could not open backup {}", pick.file(), e);
            return "could not read backup #" + pick.strikeId() + ": " + e.getMessage();
        }
        return "restoring strike #" + pick.strikeId() + " (" + undo.total() + " blocks) over the next few seconds";
    }

    // ------------------------------------------------------------------ lifecycle

    public static void onServerStarted(MinecraftServer s) {
        server = s;
        tick = 0;
        ACTIVE.clear();
        COOLDOWNS.clear();
        undo = null;
        seedStrikeIds();
        FxEntities.resetSession();
        BlockBackup.prune(dataDir().resolve("backups"), cfg.global.keepBackups);
        CAMERAS.onServerStarted(s);
    }

    public static void onServerStopping(MinecraftServer s) {
        cancelAll("server stopping");
        undo = null;
        server = null;
    }

    /** Sweep effect entities that a crash left in the world (they are re-loaded with their chunk). */
    public static void onEntityLoad(net.minecraft.world.entity.Entity e) {
        if (!FxEntities.isOrphan(e)) return;
        ORPHANS.add(e);   // not safe to remove while the chunk is still adding it: done next tick
    }

    private static final List<net.minecraft.world.entity.Entity> ORPHANS = new ArrayList<>();

    private static void sweepOrphans() {
        if (ORPHANS.isEmpty()) return;
        int n = 0;
        for (net.minecraft.world.entity.Entity e : ORPHANS) {
            if (!e.isRemoved()) { e.discard(); n++; }
        }
        ORPHANS.clear();
        if (n > 0) ChunkChange.LOG.info("[ChunkChange] Removed {} leftover effect entities (crash cleanup)", n);
    }
}
