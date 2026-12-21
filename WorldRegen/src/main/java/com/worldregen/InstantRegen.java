package com.worldregen;

import com.worldregen.mixin.StatsCounterAccessor;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.advancements.AdvancementProgress;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.PlayerAdvancements;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BuiltinStructureSets;
import net.minecraft.world.level.levelgen.structure.StructureSet;
import net.minecraft.world.level.levelgen.structure.placement.ConcentricRingsStructurePlacement;
import net.minecraft.world.level.storage.LevelData;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.Vec3;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.entrypoint.EntrypointContainer;
import java.util.function.Consumer;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * Instant fresh worlds: /worldregen restart moves everyone to an untouched part of the world, around a stronghold no
 * earlier round used, and resets every player and the End. No server restart, no kick: it takes one tick.
 *
 * The next round's spawn is found and loaded in the background beforehand (chunks are generated asynchronously, never
 * on the server thread), so the round starts on terrain that is already there.
 *
 * State (round number and the strongholds rounds used) lives in the world folder, so a new seed at server start begins
 * again at round 0.
 */
public final class InstantRegen {
    static final String TAG_PREFIX = "worldregen_r";
    static final String STATE_FILE = "worldregen-rounds.txt";
    /** Chunks kept loaded around the prepared spawn (radius), so players arrive on finished terrain. */
    static final int READY_CHUNKS = 3;
    /** Ticks after server start before the next round is prepared (the start itself is busy enough). */
    static final int FIRST_PREPARE_DELAY = 200;
    /** Ticks after a round before the following one is prepared. */
    static final int NEXT_PREPARE_DELAY = 200;
    /** Ticks the old ready area stays loaded after a round starts (players are there by then). */
    static final int RELEASE_DELAY = 600;
    /** A requested round waits this long for the ready spawn before falling back to a server restart. */
    static final int WAIT_LIMIT = 1200;

    // Round state (loaded at server start).
    private static int round;
    /** Rounds that only fixed a bad start spawn: not a run of their own (the RUN # title skips them). */
    private static int uncounted;
    private static final List<long[]> used = new ArrayList<>();
    private static final List<long[]> skipped = new ArrayList<>();

    // Background preparation.
    private static int prepareIn = -1;
    private static long[] searchHold;
    private static List<int[]> searchPoints;
    private static int searchIndex;
    private static boolean waiting;
    private static BlockPos readySpawn;
    private static long[] readyHold;
    private static final List<ChunkPos> readyForced = new ArrayList<>();
    private static final List<ChunkPos> releaseForced = new ArrayList<>();
    private static int releaseIn = -1;

    // A requested round that is waiting for the ready spawn.
    private static String requestedBy;
    private static int requestedTicks;
    private static Runnable fallback;

    private InstantRegen() {}

    // ------------------------------------------------------------------ lifecycle

    /** After the server started and SpawnPlacer placed the spawn: load the round state and plan the next round. */
    public static void onServerStarted(MinecraftServer server) {
        round = 0;
        uncounted = 0;
        used.clear();
        skipped.clear();
        readySpawn = null;
        readyHold = null;
        readyForced.clear();
        releaseForced.clear();
        searchHold = null;
        requestedBy = null;
        movePending = null;
        moveIn = -1;
        loadState(server);
        // The stronghold of the current round counts as used.
        ServerLevel level = server.overworld();
        List<long[]> holds = holds(level);
        BlockPos spawn = level.getRespawnData().pos();
        long[] current = nearest(holds, spawn.getX(), spawn.getZ());
        if (current != null && !RegenMath.contains(used, current)) {
            used.add(current);
            saveState(server);
        }
        prepareIn = FIRST_PREPARE_DELAY;
    }

    public static void tick(MinecraftServer server) {
        if (moveIn > 0 && --moveIn == 0 && movePending != null) {
            PendingMove m = movePending;
            movePending = null;
            finishStart(server, m);
        }
        EndReset.tick(server);
        if (prepareIn > 0 && --prepareIn == 0) startSearch(server);
        if (searchHold != null && !waiting) tryNextPoint(server);
        if (releaseIn > 0 && --releaseIn == 0) {
            ServerLevel level = server.overworld();
            for (ChunkPos c : releaseForced) level.setChunkForced(c.x, c.z, false);
            releaseForced.clear();
        }
        if (requestedBy != null) {
            if (readySpawn != null && movePending == null) {
                String by = requestedBy;
                requestedBy = null;
                start(server, by);
            } else if (fallback != null && ++requestedTicks >= WAIT_LIMIT) {   // no fallback (server start): keep waiting
                WorldRegen.LOG.warn("[WorldRegen] no fresh area was ready in time; restarting the server for a fresh world instead");
                requestedBy = null;
                if (fallback != null) fallback.run();
            }
        }
    }

    /**
     * Starts a fresh round now if the next area is ready, otherwise as soon as it is (then {@code fallbackRestart} runs
     * if it never gets ready). Returns true when the round started right away.
     */
    public static boolean request(MinecraftServer server, String by, Runnable fallbackRestart) {
        if (readySpawn != null && movePending == null) {
            start(server, by);
            return true;
        }
        requestedBy = by;
        requestedTicks = 0;
        fallback = fallbackRestart;
        if (searchHold == null) prepareIn = 1;   // nothing being prepared: start now
        return false;
    }

    /** True while a requested round waits for its area (so repeated triggers start one round, not many). */
    public static boolean pending() { return requestedBy != null; }

    /** Players who were offline during a round get the fresh start when they join. */
    public static void onJoin(ServerPlayer p, MinecraftServer server) {
        String tag = TAG_PREFIX + round;
        if (round > 0 && !p.getTags().contains(tag)) {
            ServerLevel level = server.overworld();
            BlockPos spawn = level.getRespawnData().pos();
            resetPlayer(p, level, spawn);
            WorldRegen.LOG.info("[WorldRegen] {} joined after a fresh round; they start fresh at spawn", p.getGameProfile().name());
        }
        retag(p, tag);
    }

    // ------------------------------------------------------------------ the round

    private static void start(MinecraftServer server, String by) {
        ServerLevel level = server.overworld();
        BlockPos spawn = readySpawn;
        long[] hold = readyHold;
        readySpawn = null;
        readyHold = null;

        round++;
        if ("server start".equals(by)) uncounted++;
        used.add(hold);
        saveState(server);

        // Add-on gift mods first (Twerk Wheel, Orbital Strike): a twerk or an orbital strike holds the player in a
        // cutscene. Before the new spawn is set: ending a strike can move the world spawn onto its rescue platform.
        AddonMods.endForNewRun("ended: a new world started");

        // World: spawn, morning, clear weather.
        level.setRespawnData(LevelData.RespawnData.of(Level.OVERWORLD, spawn, 0.0F, 0.0F));
        level.setDayTime(0);
        level.setWeatherParameters(12000, 0, false, false);

        // Game mods first (ChunkChange, Mob Spawn): they end their cinematics, disasters and event mobs and forget saved
        // camera views, so a nuke camera that ends after the reset cannot teleport a player back into the old run.
        notifyGames(server);
        // Boss mods next (Goku, Wither Storm, black holes): their fights live in the mods, not only in the entities, so
        // removing the entities alone let Goku rebuild next to the player and kept the player in his cutscene camera.
        clearBosses(server);

        // Players move SETTLE_TICKS later: ending a cutscene puts its player back where it began on the next tick (the
        // Wither Storm does), which used to undo the move to the new spawn and leave the player in the old run.
        movePending = new PendingMove(spawn, hold, by);
        moveIn = SETTLE_TICKS;
    }

    /** Ticks between ending the old run (games, bosses) and moving everyone to the new spawn. */
    static final int SETTLE_TICKS = 10;
    private record PendingMove(BlockPos spawn, long[] hold, String by) {}
    private static PendingMove movePending;
    private static int moveIn = -1;

    /** The second half of a round: everyone to the new spawn, leftovers cleared, a new End. */
    private static void finishStart(MinecraftServer server, PendingMove m) {
        ServerLevel level = server.overworld();
        BlockPos spawn = m.spawn();
        long[] hold = m.hold();
        String by = m.by();

        // Everyone online: fresh player at the new spawn.
        String tag = TAG_PREFIX + round;
        String title = "RUN #" + runNumber();   // never "fresh/new world": it loses viewers (owner, 2026-12-10)
        for (ServerPlayer p : new ArrayList<>(server.getPlayerList().getPlayers())) {
            resetPlayer(p, level, spawn);
            retag(p, tag);
            p.connection.send(new ClientboundSetTitlesAnimationPacket(5, 50, 15));
            p.connection.send(new ClientboundSetTitleTextPacket(Component.literal(title)));
            p.connection.send(new ClientboundSetSubtitleTextPacket(Component.literal("Find the stronghold!")));
        }

        // Mobs, items and bosses left behind around the old area go (nothing near the new spawn is touched).
        clearLeftovers(level, spawn);
        ServerLevel nether = server.getLevel(Level.NETHER);
        if (nether != null) clearLeftovers(nether, null);

        // The End gets a brand-new island and dragon.
        EndReset.begin(server, round);

        // The ready area stays loaded a little longer, then the next round is prepared.
        releaseForced.addAll(readyForced);
        readyForced.clear();
        releaseIn = RELEASE_DELAY;
        prepareIn = NEXT_PREPARE_DELAY;

        WorldRegen.LOG.warn("[WorldRegen] fresh round {} started by {}: spawn {} ({} blocks from the stronghold at {}, {})",
                round, by, spawn, SpawnPlacer.DISTANCE, hold[0], hold[1]);
    }

    /** The run players are on: the first world of a seed is run 1, every fresh round after it one more. */
    public static int runNumber() { return Math.max(1, round + 1 - uncounted); }

    /** A player still in the End while it is rebuilt goes to the overworld spawn (nothing else about them changes). */
    static void sendHome(ServerPlayer p, MinecraftServer server) {
        ServerLevel level = server.overworld();
        BlockPos spawn = level.getRespawnData().pos();
        p.stopRiding();
        p.teleportTo(level, spawn.getX() + 0.5, spawn.getY(), spawn.getZ() + 0.5, Set.of(), 0.0F, 0.0F, false);
    }

    /** Fabric entrypoint other mods declare to hear about a new run: a {@code Consumer<MinecraftServer>}. */
    static final String FRESH_RUN_ENTRYPOINT = "worldregen_fresh_run";

    /** Tells every mod with a "worldregen_fresh_run" entrypoint that a new run starts (one failing mod never stops it). */
    @SuppressWarnings({"unchecked", "rawtypes"})
    static void notifyGames(MinecraftServer server) {
        for (EntrypointContainer<Consumer> c : FabricLoader.getInstance().getEntrypointContainers(FRESH_RUN_ENTRYPOINT, Consumer.class)) {
            try {
                c.getEntrypoint().accept(server);
            } catch (RuntimeException | LinkageError e) {
                WorldRegen.LOG.error("[WorldRegen] {} failed to reset for the new run", c.getProvider().getMetadata().getId(), e);
            }
        }
    }

    /** Each boss mod's own "remove them all" command (run only when that mod is installed). */
    static final String[][] BOSS_CLEAR = {{"blackhole", "blackhole kill"}, {"goku", "goku stop"}, {"witherstorm", "witherstorm kill"}};

    /**
     * Ends every running boss (Black Hole, Goku, Wither Storm) with the mod's own command, without chat spam.
     * "blackhole kill" only clears the dimension it runs in, so it runs in every dimension: a black hole left in the
     * End stayed through /L (owner, 2026-12-19).
     */
    static void clearBosses(MinecraftServer server) {
        for (String[] b : BOSS_CLEAR) {
            try {
                if (server.getCommands().getDispatcher().getRoot().getChild(b[0]) == null) continue;
                if (PER_DIMENSION.contains(b[0])) {
                    for (ServerLevel level : server.getAllLevels())
                        server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withLevel(level).withSuppressedOutput(), b[1]);
                } else {
                    server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withSuppressedOutput(), b[1]);
                }
            } catch (RuntimeException e) {
                WorldRegen.LOG.warn("[WorldRegen] {} could not be cleared", b[0], e);
            }
        }
    }

    /** Boss commands that act only on the dimension of whoever runs them. */
    static final Set<String> PER_DIMENSION = Set.of("blackhole");

    static void resetPlayer(ServerPlayer p, ServerLevel level, BlockPos spawn) {
        MinecraftServer server = level.getServer();
        p.stopRiding();
        p.ejectPassengers();
        // A cutscene camera, spectator mode, a launch or no-gravity from the old run must not follow the player: gifts
        // skip a target in spectator mode, and a launched player fell out of the world at the new spawn.
        p.setCamera(p);
        p.setGameMode(server.getDefaultGameType());
        p.setNoGravity(false);
        p.setInvulnerable(false);
        p.setDeltaMovement(Vec3.ZERO);
        p.hurtMarked = true;
        if (!p.isDeadOrDying()) {
            p.teleportTo(level, spawn.getX() + 0.5, spawn.getY(), spawn.getZ() + 0.5, Set.of(), 0.0F, 0.0F, false);
        }
        p.getInventory().clearContent();
        p.getEnderChestInventory().clearContent();
        p.setExperienceLevels(0);
        p.setExperiencePoints(0);
        p.removeAllEffects();
        p.setHealth(p.getMaxHealth());
        p.setAbsorptionAmount(0);
        p.getFoodData().setFoodLevel(20);
        p.getFoodData().setSaturation(5.0F);
        p.clearFire();
        p.resetFallDistance();
        p.setRespawnPosition(null, false);
        p.resetRecipes(server.getRecipeManager().getRecipes());
        PlayerAdvancements adv = p.getAdvancements();
        for (AdvancementHolder holder : server.getAdvancements().getAllAdvancements()) {
            AdvancementProgress progress = adv.getOrStartProgress(holder);
            List<String> done = new ArrayList<>();
            progress.getCompletedCriteria().forEach(done::add);
            for (String criterion : done) adv.revoke(holder, criterion);
        }
        ((StatsCounterAccessor) p.getStats()).worldregen$stats().clear();
        p.getStats().markAllDirty();
    }

    private static void retag(ServerPlayer p, String tag) {
        for (String t : new ArrayList<>(p.getTags())) if (t.startsWith(TAG_PREFIX) && !t.equals(tag)) p.removeTag(t);
        p.addTag(tag);
    }

    /** Removes every loaded non-player entity that is not within 256 blocks of {@code keepNear} (null: remove all). */
    private static void clearLeftovers(ServerLevel level, BlockPos keepNear) {
        List<Entity> gone = new ArrayList<>();
        for (Entity e : level.getAllEntities()) {
            if (e == null || e.isRemoved() || e instanceof Player) continue;
            if (e.getVehicle() instanceof Player || e.hasPassenger(x -> x instanceof Player)) continue;
            if (keepNear != null) {
                double dx = e.getX() - keepNear.getX(), dz = e.getZ() - keepNear.getZ();
                if (dx * dx + dz * dz < 256.0 * 256.0) continue;
            }
            gone.add(e);
        }
        for (Entity e : gone) e.discard();
    }

    // ------------------------------------------------------------------ preparing the next round

    private static void startSearch(MinecraftServer server) {
        if (readySpawn != null || searchHold != null) return;
        ServerLevel level = server.overworld();
        List<long[]> holds = holds(level);
        int i = RegenMath.pickHold(holds, used, skipped);
        if (i < 0) {
            WorldRegen.LOG.error("[WorldRegen] no unused stronghold left in this world; the next fresh world needs a server restart");
            return;
        }
        searchHold = holds.get(i);
        searchPoints = RegenMath.sampleCircle(SpawnPlacer.DISTANCE, searchHold[0], searchHold[1]);
        searchIndex = 0;
        waiting = false;
    }

    private static void tryNextPoint(MinecraftServer server) {
        ServerLevel level = server.overworld();
        List<long[]> holds = holds(level);
        while (searchIndex < searchPoints.size()) {
            int[] c = searchPoints.get(searchIndex++);
            long x = searchHold[0] + c[0], z = searchHold[1] + c[1];
            if (!RegenMath.isNearest(holds, searchHold, x, z)) continue;   // another stronghold would be closer
            if (SpawnPlacer.oceanBetween(level, x, z, searchHold[0], searchHold[1])) continue;   // >15% ocean on the way
            int bx = (int) x, bz = (int) z;
            long[] hold = searchHold;
            waiting = true;
            // Never getChunkFuture here: on the server thread it waits until the chunk is done, and behind a big chunk
            // queue (an Orbital Strike loads ~5,000) that froze the tick for 60 s and the watchdog crashed the server.
            // A loading ticket only queues the chunk; it stays loaded for 20 ticks after it is done (then expires).
            level.getChunkSource().addTicketAndLoadWithRadius(net.minecraft.server.level.TicketType.PLAYER_SPAWN,
                    new ChunkPos(bx >> 4, bz >> 4), 0).whenComplete((res, err) ->
                    server.execute(() -> {
                        waiting = false;
                        if (searchHold != hold) return;   // superseded
                        ChunkAccess chunk = err == null ? level.getChunkSource().getChunkNow(bx >> 4, bz >> 4) : null;
                        if (chunk != null) checkLand(server, chunk, bx, bz);
                    }));
            return;
        }
        // No dry land around this stronghold: skip it and try another.
        skipped.add(searchHold);
        WorldRegen.LOG.info("[WorldRegen] no dry land with a dry way {} blocks from the stronghold at {}, {}; trying another",
                SpawnPlacer.DISTANCE, searchHold[0], searchHold[1]);
        searchHold = null;
        prepareIn = 1;
    }

    private static void checkLand(MinecraftServer server, ChunkAccess chunk, int x, int z) {
        // The top solid block, ignoring leaves (WORLD_SURFACE counted leaves and plants: a spawn on a tree top).
        int top = chunk.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
        if (!SpawnPlacer.standable(chunk, x, top, z)) return;          // water, lava, a tree or no headroom: keep looking
        readySpawn = new BlockPos(x, top + 1, z);
        readyHold = searchHold;
        searchHold = null;
        ServerLevel level = server.overworld();
        ChunkPos center = new ChunkPos(readySpawn);
        for (int dx = -READY_CHUNKS; dx <= READY_CHUNKS; dx++) {
            for (int dz = -READY_CHUNKS; dz <= READY_CHUNKS; dz++) {
                ChunkPos c = new ChunkPos(center.x + dx, center.z + dz);
                level.setChunkForced(c.x, c.z, true);
                readyForced.add(c);
            }
        }
        WorldRegen.LOG.info("[WorldRegen] next fresh world is ready: spawn {} ({} blocks from the stronghold at {}, {})",
                readySpawn, SpawnPlacer.DISTANCE, readyHold[0], readyHold[1]);
    }

    // ------------------------------------------------------------------ strongholds

    /** Every stronghold of this world (X/Z of the spot the Eye of Ender and the tracker point at). */
    static List<long[]> holds(ServerLevel level) {
        List<long[]> out = new ArrayList<>();
        Holder.Reference<StructureSet> set = level.registryAccess().lookupOrThrow(Registries.STRUCTURE_SET)
                .getOrThrow(BuiltinStructureSets.STRONGHOLDS);
        if (!(set.value().placement() instanceof ConcentricRingsStructurePlacement rings)) return out;
        List<ChunkPos> ring = level.getChunkSource().getGeneratorState().getRingPositionsFor(rings);
        if (ring == null) return out;
        for (ChunkPos c : ring) {
            BlockPos p = rings.getLocatePos(c);
            out.add(new long[]{p.getX(), p.getZ()});
        }
        return out;
    }

    static long[] nearest(List<long[]> holds, long x, long z) {
        long[] best = null;
        double bestD = Double.MAX_VALUE;
        for (long[] h : holds) {
            double d = RegenMath.dist(x, z, h[0], h[1]);
            if (d < bestD) { bestD = d; best = h; }
        }
        return best;
    }

    // ------------------------------------------------------------------ state file (in the world folder)

    private static Path statePath(MinecraftServer server) {
        return server.getWorldPath(LevelResource.ROOT).resolve(STATE_FILE);
    }

    private static void loadState(MinecraftServer server) {
        try {
            Path p = statePath(server);
            if (!Files.isRegularFile(p)) return;
            for (String line : Files.readAllLines(p)) {
                String t = line.trim();
                if (t.startsWith("round=")) round = Integer.parseInt(t.substring(6).trim());
                else if (t.startsWith("used=")) {
                    String[] xz = t.substring(5).trim().split(",");
                    used.add(new long[]{Long.parseLong(xz[0].trim()), Long.parseLong(xz[1].trim())});
                }
            }
        } catch (Exception e) {
            WorldRegen.LOG.warn("[WorldRegen] could not read {}; starting at round 0: {}", STATE_FILE, e.toString());
            round = 0;
            used.clear();
        }
    }

    private static void saveState(MinecraftServer server) {
        try {
            StringBuilder sb = new StringBuilder("round=").append(round).append('\n');
            for (long[] u : used) sb.append("used=").append(u[0]).append(',').append(u[1]).append('\n');
            Path p = statePath(server);
            Files.createDirectories(p.getParent());
            Files.writeString(p, sb.toString());
        } catch (Exception e) {
            WorldRegen.LOG.warn("[WorldRegen] could not save {}: {}", STATE_FILE, e.toString());
        }
    }
}
