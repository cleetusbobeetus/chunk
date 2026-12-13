package com.chunkchange.effects.camera;

import com.chunkchange.ChunkChange;
import com.chunkchange.effects.EffectEngine;
import com.chunkchange.effects.EffectsConfig;
import com.chunkchange.effects.fx.FxEntities;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Server-side cinematic camera for vanilla clients: the player is put in spectator mode and spectates an
 * invisible camera entity ({@link ServerPlayer#setCamera}). No client mod needed.
 * <p>
 * Safety: the original gamemode/position/flight is written to disk BEFORE anything changes and only deleted
 * after a successful restore, so quit, kick, death, /gamemode, emergency stop, server crash or /kill all end
 * with the player put back (immediately, or on their next join).
 */
public final class CameraDirector {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final long OWNER_ID = 0;   // camera rigs are owned by the director, not by a strike

    public enum EndMode { FULL, KEEP_GAMEMODE, DEFERRED }

    private final Map<UUID, CameraSession> sessions = new LinkedHashMap<>();
    private final Map<UUID, String> journal = new HashMap<>();
    private final List<Pending> pending = new ArrayList<>();
    private boolean internalChange;

    private record Pending(long due, UUID player) {}

    private static Path file() { return EffectEngine.dataDir().resolve("camera-state.json"); }

    // ------------------------------------------------------------------ journal

    private void loadJournal() {
        journal.clear();
        try {
            if (Files.exists(file())) {
                Map<String, String> m = GSON.fromJson(Files.readString(file(), StandardCharsets.UTF_8),
                        new TypeToken<Map<String, String>>() {}.getType());
                if (m != null) m.forEach((k, v) -> journal.put(UUID.fromString(k), v));
            }
        } catch (Exception e) {
            ChunkChange.LOG.error("[ChunkChange] camera-state.json unreadable: {}", e.toString());
        }
    }

    private void saveJournal() {
        try {
            Files.createDirectories(file().getParent());
            Map<String, String> m = new LinkedHashMap<>();
            journal.forEach((k, v) -> m.put(k.toString(), v));
            Path tmp = file().resolveSibling("camera-state.json.tmp");
            Files.writeString(tmp, GSON.toJson(m), StandardCharsets.UTF_8);
            Files.move(tmp, file(), StandardCopyOption.REPLACE_EXISTING);
        } catch (Exception e) {
            ChunkChange.LOG.error("[ChunkChange] Could not write camera-state.json: {}", e.toString());
        }
    }

    // ------------------------------------------------------------------ start / end

    /**
     * Lock {@code p}'s view to a chase camera. @return the session, or null if the player can't be filmed now
     * (already in a cinematic, or the state could not be saved - then nothing about the player is changed).
     */
    public CameraSession begin(ServerPlayer p, Vec3 missileCenter, Vec3 target, double modelLength, EffectsConfig.Camera s) {
        if (sessions.containsKey(p.getUUID()) || journal.containsKey(p.getUUID())) return null;
        ServerLevel level = p.level();
        SavedState st = new SavedState(p.gameMode().name(), level.dimension().location().toString(),
                p.getX(), p.getY(), p.getZ(), p.getYRot(), p.getXRot(),
                p.getAbilities().mayfly, p.getAbilities().flying);
        journal.put(p.getUUID(), st.serialize());
        saveJournal();
        if (!Files.exists(file())) {   // couldn't persist: don't touch the player at all
            journal.remove(p.getUUID());
            return null;
        }
        double[] side = CameraMath.sideOf(target.x, target.z, p.getX(), p.getZ(), p.getYRot());
        CameraMath.Pose pose = CameraMath.chase(missileCenter.x, missileCenter.y, missileCenter.z, side,
                CameraMath.safeDistance(s.distance, modelLength), s.height);
        Display.ItemDisplay cam = FxEntities.cameraRig(level, OWNER_ID, pose.x(), pose.y(), pose.z(), pose.yaw(), pose.pitch());
        CameraSession session = new CameraSession(this, p.getUUID(), level, s, side, cam);
        sessions.put(p.getUUID(), session);
        internalChange = true;
        try {
            p.setGameMode(GameType.SPECTATOR);
        } finally {
            internalChange = false;
        }
        p.teleportTo(level, pose.x(), pose.y(), pose.z(), Set.of(), pose.yaw(), pose.pitch(), false);
        return session;
    }

    void end(CameraSession s, EndMode mode) {
        if (s.phase == CameraSession.Phase.ENDED) return;
        s.phase = CameraSession.Phase.ENDED;
        sessions.remove(s.playerId);
        ServerPlayer p = player(s.playerId);
        if (p != null && p.getCamera() != p) p.setCamera(p);
        if (!s.cam.isRemoved()) s.cam.discard();
        if (p == null || mode == EndMode.DEFERRED) return;   // restored on join / respawn
        restore(p, mode != EndMode.KEEP_GAMEMODE);
    }

    /** Put the player back from the journal. */
    private void restore(ServerPlayer p, boolean gameMode) {
        SavedState st = SavedState.parse(journal.get(p.getUUID()));
        if (st == null) {
            journal.remove(p.getUUID());
            saveJournal();
            return;
        }
        MinecraftServer server = p.level().getServer();
        ServerLevel level = server.getLevel(ResourceKey.create(Registries.DIMENSION, ResourceLocation.parse(st.dimension())));
        if (level == null) level = server.overworld();
        Vec3 at = new Vec3(st.x(), st.y(), st.z());
        if (EffectEngine.config().nuke.camera.safeRestore) at = safeGround(level, at);
        internalChange = true;
        try {
            if (gameMode) {
                GameType gt;
                try { gt = GameType.valueOf(st.gameMode()); } catch (IllegalArgumentException e) { gt = GameType.SURVIVAL; }
                p.setGameMode(gt);
                if (st.mayFly() && gt != GameType.SPECTATOR) {
                    p.getAbilities().mayfly = true;
                    p.getAbilities().flying = st.flying();
                    p.onUpdateAbilities();
                }
            }
            p.teleportTo(level, at.x, at.y, at.z, Set.of(), st.yaw(), st.pitch(), false);
            p.setDeltaMovement(Vec3.ZERO);
            p.resetFallDistance();
        } finally {
            internalChange = false;
        }
        journal.remove(p.getUUID());
        saveJournal();
    }

    /** If the ground under the saved spot was blown away, use the top block of that column instead. */
    static Vec3 safeGround(ServerLevel level, Vec3 at) {
        BlockPos feet = BlockPos.containing(at);
        boolean standing = level.getBlockState(feet.below()).blocksMotion()
                && !level.getBlockState(feet).blocksMotion() && !level.getBlockState(feet.above()).blocksMotion();
        if (standing) return at;
        int top = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, feet.getX(), feet.getZ());
        if (top <= level.getMinY()) return at;   // empty column (void): keep the saved spot
        return new Vec3(at.x, top + 0.01, at.z);
    }

    // ------------------------------------------------------------------ tick + events

    public void tick(MinecraftServer server) {
        long now = EffectEngine.tickCount();
        for (Iterator<Pending> it = pending.iterator(); it.hasNext(); ) {
            Pending pd = it.next();
            if (pd.due() > now) continue;
            it.remove();
            ServerPlayer p = server.getPlayerList().getPlayer(pd.player());
            if (p != null && !sessions.containsKey(pd.player()) && journal.containsKey(pd.player()) && p.isAlive()) restore(p, true);
        }
        for (CameraSession s : new ArrayList<>(sessions.values())) {
            s.age++;
            ServerPlayer p = server.getPlayerList().getPlayer(s.playerId);
            if (p == null) { end(s, EndMode.DEFERRED); continue; }
            if (s.cam.isRemoved() || s.age > CameraSession.MAX_SESSION_TICKS || s.followTimedOut()) { end(s, EndMode.FULL); continue; }
            if (p.gameMode() != GameType.SPECTATOR) { end(s, EndMode.KEEP_GAMEMODE); continue; }   // someone ran /gamemode
            if (p.level() != s.level) { end(s, EndMode.FULL); continue; }
            if (!s.attached) {
                if (s.age >= CameraSession.ATTACH_DELAY_TICKS) { p.setCamera(s.cam); s.attached = true; }
                continue;
            }
            if (p.getCamera() != s.cam) {   // sneaked out or teleported via the spectator menu
                if (EffectEngine.config().nuke.camera.allowExit) end(s, EndMode.FULL);
                else p.setCamera(s.cam);
            }
        }
    }

    public void onJoin(ServerPlayer p) {
        if (journal.containsKey(p.getUUID())) pending.add(new Pending(EffectEngine.tickCount() + 2, p.getUUID()));
    }

    public void onDisconnect(ServerPlayer p) {
        CameraSession s = sessions.get(p.getUUID());
        if (s != null) end(s, EndMode.FULL);   // player data is saved after this, so they log back in restored
    }

    public void onDeath(ServerPlayer p) {
        CameraSession s = sessions.get(p.getUUID());
        if (s != null) end(s, EndMode.DEFERRED);
    }

    public void onRespawn(ServerPlayer p) {
        if (journal.containsKey(p.getUUID())) pending.add(new Pending(EffectEngine.tickCount() + 1, p.getUUID()));
    }

    public void onServerStarted(MinecraftServer server) {
        sessions.clear();
        pending.clear();
        loadJournal();
        if (!journal.isEmpty()) ChunkChange.LOG.info("[ChunkChange] {} player(s) will get their view restored on join (cinematic interrupted)", journal.size());
    }

    /** End every session and restore everyone online. @return sessions ended */
    public int endAll() {
        int n = 0;
        for (CameraSession s : new ArrayList<>(sessions.values())) { end(s, EndMode.FULL); n++; }
        return n;
    }

    /**
     * A new run (WorldRegen /l): ends every cinematic now and forgets every saved view, also of players who are offline,
     * so nobody is put back into the old run later (a nuke camera ending after /l used to teleport the player back to the
     * old crater, in the saved game mode). @return sessions ended
     */
    public int forgetAll() {
        int n = endAll();
        journal.clear();
        pending.clear();
        saveJournal();
        return n;
    }

    public int activeSessions() { return sessions.size(); }

    public boolean inCinematic(ServerPlayer p) { return sessions.containsKey(p.getUUID()); }

    public boolean owns(Entity e) {
        for (CameraSession s : sessions.values()) if (s.cam == e) return true;
        return false;
    }

    /** True while ChunkChange itself is switching a gamemode (so other listeners can ignore it). */
    public boolean changingGameMode() { return internalChange; }

    private static ServerPlayer player(UUID id) {
        MinecraftServer s = EffectEngine.server();
        return s == null ? null : s.getPlayerList().getPlayer(id);
    }

    @SuppressWarnings("unused")
    private static ResourceKey<Level> key(String dim) { return ResourceKey.create(Registries.DIMENSION, ResourceLocation.parse(dim)); }
}
