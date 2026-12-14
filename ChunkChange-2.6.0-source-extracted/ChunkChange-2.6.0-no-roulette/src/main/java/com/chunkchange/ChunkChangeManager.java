package com.chunkchange;

import com.chunkchange.game.RestoreJournal;
import com.chunkchange.game.Snapshots;
import com.google.gson.Gson;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * All server-side state: vote loop, jail, chunk jobs, cooldowns and HUD/dashboard sync.
 * Every method here must run on the server thread (commands, tick events and the dashboard,
 * which hops onto the server thread via server.execute).
 */
public final class ChunkChangeManager {

    /** setBlock flags: 2 = send to clients, 16 = skip neighbour shape updates (no lag). */
    private static final int FAST_FLAGS = 2 | 16;
    private static final Gson GSON = new Gson();

    /** Simple result type shared by commands and the dashboard. */
    public record Outcome(boolean ok, String message) {
        static Outcome ok(String m) { return new Outcome(true, m); }
        static Outcome fail(String m) { return new Outcome(false, m); }
    }

    // ---- vote state ----
    private static final VoteRound<Block> round = new VoteRound<>();
    private static String flashName = "";
    private static int flashTicks = 0;
    private static String lastResult = "";

    // ---- cooldowns ----
    private static final Cooldowns cooldowns = new Cooldowns();
    private static long tickCounter = 0;

    // ---- jail state ----
    private static final class Jail {
        final ServerLevel level;
        final BlockPos center;
        String jailer;
        int ticks;
        String journalId = "";
        final Map<BlockPos, BlockState> saved = new LinkedHashMap<>();
        Jail(ServerLevel level, BlockPos center, String jailer, int ticks) {
            this.level = level; this.center = center; this.jailer = jailer; this.ticks = ticks;
        }
    }
    private static final Map<UUID, Jail> jails = new HashMap<>();
    private static final Set<BlockPos> jailProtected = new HashSet<>();

    // ---- chunk jobs (spread over ticks so the server never freezes) ----
    /** A unit of chunk work processed a little at a time inside the per-tick budget. */
    private abstract static class Job {
        final ServerLevel level;
        final int cx, cz;
        final String reason;
        /** true for a clear chunk job: lets a vote result that lands on the same chunk re-queue the clear. */
        boolean isClearChunk = false;
        Job(ServerLevel level, int cx, int cz, String reason) { this.level = level; this.cx = cx; this.cz = cz; this.reason = reason; }
        boolean sameChunk(ServerLevel l, int x, int z) { return level == l && cx == x && cz == z; }
        /** @return true when finished (or aborted). */
        abstract boolean step();

        /** Never force-load or generate: null means the chunk unloaded and the job must abort. */
        LevelChunk loadedChunk() {
            LevelChunk chunk = level.getChunkSource().getChunkNow(cx, cz);
            if (chunk == null) {
                ChunkChange.LOG.warn("[ChunkChange] Chunk job ({}) for chunk {},{} aborted: chunk is no longer loaded",
                        reason, cx, cz);
            }
            return chunk;
        }

        /** Feet + head of every player currently standing in this chunk. */
        Set<BlockPos> playersInChunk() {
            Set<BlockPos> players = new HashSet<>();
            for (ServerPlayer sp : level.players()) {
                // Body cells start half a block above the feet: standing ON a partial block (honey, soul sand, slab,
                // mud, farmland, path) puts y at N+0.5..N+0.94, and blockPosition() would wrongly protect that ground block.
                BlockPos bp = BlockPos.containing(sp.getX(), sp.getY() + 0.5, sp.getZ());
                if ((bp.getX() >> 4) == cx && (bp.getZ() >> 4) == cz) {
                    players.add(bp);
                    players.add(bp.above());
                }
            }
            return players;
        }

        static boolean untouchable(BlockState old) {
            return old.is(Blocks.END_PORTAL_FRAME) || old.is(Blocks.END_PORTAL);
        }
    }

    /**
     * Replace blocks in a chunk (the original ChunkChange swap), optionally limited to a vertical band
     * and optionally filling air instead of solid blocks (cobweb chunk) with a density.
     */
    private static final class ReplaceJob extends Job {
        final BlockState newState;
        final boolean keepBedrockFloor;
        final boolean connect;
        final int sections;
        final int minY, maxY;           // inclusive world-Y band
        final boolean fillAir;          // true: only air is replaced; false: only non-air
        final double density;           // 0..1 fraction of candidate blocks to change
        final java.util.Random rnd = new java.util.Random();
        int sec = 0;
        boolean protectLavaAndWebs = true;
        Set<BlockPos> keep = Set.of();

        ReplaceJob(ServerLevel level, int cx, int cz, BlockState newState, boolean keepBedrockFloor, String reason) {
            this(level, cx, cz, newState, keepBedrockFloor, reason, Integer.MIN_VALUE, Integer.MAX_VALUE, false, 1.0);
        }

        ReplaceJob(ServerLevel level, int cx, int cz, BlockState newState, boolean keepBedrockFloor, String reason,
                   int minY, int maxY, boolean fillAir, double density) {
            super(level, cx, cz, reason);
            this.newState = newState; this.keepBedrockFloor = keepBedrockFloor;
            this.connect = needsConnect(newState);
            this.sections = level.getSectionsCount();
            this.minY = minY; this.maxY = maxY; this.fillAir = fillAir; this.density = density;
            // skip whole sections outside the band
            int firstSection = minY == Integer.MIN_VALUE ? 0 : Math.max(0, (minY - level.getMinY()) >> 4);
            this.sec = Math.min(firstSection, sections);
        }

        @Override
        boolean step() {
            if (sec >= sections) return true;
            LevelChunk chunk = loadedChunk();
            if (chunk == null) return true;
            Set<BlockPos> players = playersInChunk();
            int idx = sec++;
            LevelChunkSection section = chunk.getSection(idx);
            int baseY = level.getMinY() + idx * 16;
            if (baseY > maxY) { sec = sections; return true; }
            if (fillAir || !section.hasOnlyAir()) {
                Snapshots.captureIfAbsent(level, cx, cz, idx, section);
                BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
                int worldMin = level.getMinY();
                for (int y = 0; y < 16; y++) {
                    int wy = baseY + y;
                    if (wy < minY || wy > maxY) continue;
                    for (int z = 0; z < 16; z++) {
                        for (int x = 0; x < 16; x++) {
                            BlockState old = section.getBlockState(x, y, z);
                            if (fillAir ? !old.isAir() : (old.isAir() || old == newState)) continue;
                            if (untouchable(old)) continue;
                            if (protectLavaAndWebs && (old.is(Blocks.LAVA) || old.is(Blocks.COBWEB))) continue;
                            if (keepBedrockFloor && wy < worldMin + 5 && old.is(Blocks.BEDROCK)) continue;
                            if (density < 1.0 && rnd.nextDouble() >= density) continue;
                            pos.set(cx * 16 + x, wy, cz * 16 + z);
                            if (!keep.isEmpty() && keep.contains(pos)) continue;          // target's space
                            if (!players.isEmpty() && players.contains(pos)) continue;    // anyone in the chunk
                            if (!jailProtected.isEmpty() && jailProtected.contains(pos)) continue; // cages/prisons
                            if (connect) {
                                BlockState fixed = Block.updateFromNeighbourShapes(newState, level, pos);
                                level.setBlock(pos, fixed, 2);
                            } else {
                                level.setBlock(pos, newState, FAST_FLAGS);
                            }
                        }
                    }
                }
            }
            return sec >= sections;
        }
    }

    /** Shuffle every movable block inside a vertical band of the chunk. Phase 1 collects, phase 2 writes in slices. */
    private static final class ShuffleJob extends Job {
        final int minY, maxY;
        List<BlockPos> positions;
        List<BlockState> states;
        int written = 0;

        ShuffleJob(ServerLevel level, int cx, int cz, int minY, int maxY, String reason) {
            super(level, cx, cz, reason);
            this.minY = Math.max(level.getMinY(), minY);
            this.maxY = Math.min(level.getMinY() + level.getHeight() - 1, maxY);
        }

        @Override
        boolean step() {
            LevelChunk chunk = loadedChunk();
            if (chunk == null) return true;
            if (positions == null) {
                positions = new ArrayList<>();
                states = new ArrayList<>();
                Set<BlockPos> players = playersInChunk();
                for (int wy = minY; wy <= maxY; wy++) {
                    int idx = (wy - level.getMinY()) >> 4;
                    LevelChunkSection section = chunk.getSection(idx);
                    if (section.hasOnlyAir()) { wy = level.getMinY() + idx * 16 + 15; continue; }
                    Snapshots.captureIfAbsent(level, cx, cz, idx, section);
                    int ly = (wy - level.getMinY()) & 15;
                    for (int z = 0; z < 16; z++) {
                        for (int x = 0; x < 16; x++) {
                            BlockState st = section.getBlockState(x, ly, z);
                            if (st.isAir() || untouchable(st) || st.is(Blocks.BEDROCK) || st.hasBlockEntity()) continue;
                            BlockPos pos = new BlockPos(cx * 16 + x, wy, cz * 16 + z);
                            if (players.contains(pos) || jailProtected.contains(pos)) continue;
                            positions.add(pos);
                            states.add(st);
                        }
                    }
                }
                java.util.Collections.shuffle(states);
                return positions.isEmpty();
            }
            int end = Math.min(positions.size(), written + 1024);
            for (; written < end; written++) level.setBlock(positions.get(written), states.get(written), FAST_FLAGS);
            return written >= positions.size();
        }
    }

    /** Put back the snapshot taken before ChunkChange first edited this chunk. */
    private static final class RestoreJob extends Job {
        final Map<Integer, BlockState[]> snapshot;
        final List<Integer> sectionOrder;
        int next = 0;

        RestoreJob(ServerLevel level, int cx, int cz, Map<Integer, BlockState[]> snapshot, String reason) {
            super(level, cx, cz, reason);
            this.snapshot = snapshot;
            this.sectionOrder = new ArrayList<>(snapshot.keySet());
            java.util.Collections.sort(sectionOrder);
        }

        @Override
        boolean step() {
            if (next >= sectionOrder.size()) return true;
            LevelChunk chunk = loadedChunk();
            if (chunk == null) return true;
            Set<BlockPos> players = playersInChunk();
            int idx = sectionOrder.get(next++);
            BlockState[] saved = snapshot.get(idx);
            LevelChunkSection section = chunk.getSection(idx);
            int baseY = level.getMinY() + idx * 16;
            BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
            for (int y = 0; y < 16; y++)
                for (int z = 0; z < 16; z++)
                    for (int x = 0; x < 16; x++) {
                        BlockState want = saved[(y << 8) | (z << 4) | x];
                        if (section.getBlockState(x, y, z) == want) continue;
                        pos.set(cx * 16 + x, baseY + y, cz * 16 + z);
                        if (players.contains(pos) || jailProtected.contains(pos)) continue;
                        level.setBlock(pos, want, 2);
                    }
            return next >= sectionOrder.size();
        }
    }

    private static boolean needsConnect(BlockState s) {
        return (s.hasProperty(BlockStateProperties.NORTH) && s.hasProperty(BlockStateProperties.EAST)
                && s.hasProperty(BlockStateProperties.SOUTH) && s.hasProperty(BlockStateProperties.WEST))
                || s.hasProperty(BlockStateProperties.NORTH_WALL);
    }
    private static final ArrayDeque<Job> jobs = new ArrayDeque<>();

    // ---- clear chunk retry window ----
    // A new job for a chunk drops any pending job for it ("latest wins"), so a vote result that ended
    // right after a clear chunk used to silently cancel the clear. For CLEAR_RETRY_TICKS after a clear
    // (counted from when its job finishes), a vote result on that chunk re-queues the clear behind it.
    static final int CLEAR_RETRY_TICKS = 40; // 2 seconds
    private static final class ClearGuard {
        final ServerLevel level;
        final int cx, cz;
        final String reason;
        long until;
        ClearGuard(ServerLevel level, int cx, int cz, String reason, long until) {
            this.level = level; this.cx = cx; this.cz = cz; this.reason = reason; this.until = until;
        }
    }
    private static final List<ClearGuard> clearGuards = new ArrayList<>();

    // ---- sync ----
    private static boolean dirty = true;
    private static int syncCounter = 0;
    private static volatile String dashboardJson = "{}";

    private ChunkChangeManager() {}

    private static ConfigData cfg() { return ChunkChangeConfig.get(); }

    public static void markDirty() { dirty = true; }

    /** Call after any config change so new durations apply from the next round. */
    public static void onConfigChanged() {
        round.setDurations(cfg().voteDuration, cfg().intermissionSeconds);
        dirty = true;
    }

    // =====================================================================
    //  target
    // =====================================================================

    public static ServerPlayer getTarget(MinecraftServer server) {
        String name = cfg().target;
        if (name != null && !name.isBlank()) {
            return server.getPlayerList().getPlayerByName(name);
        }
        List<ServerPlayer> all = server.getPlayerList().getPlayers();
        return all.isEmpty() ? null : all.get(0);
    }

    /** Target that can safely receive an event right now (online, alive, not spectating). */
    private static ServerPlayer usableTarget(MinecraftServer server) {
        ServerPlayer p = getTarget(server);
        if (p == null || p.isRemoved() || p.isDeadOrDying() || p.isSpectator()) return null;
        return p;
    }

    private static String targetProblem(MinecraftServer server) {
        ServerPlayer p = getTarget(server);
        if (p == null) return "No target player online (check /chunkchange config target)";
        if (p.isDeadOrDying()) return "Target " + p.getScoreboardName() + " is dead - try again after respawn";
        if (p.isSpectator()) return "Target " + p.getScoreboardName() + " is in spectator mode";
        return "Target is not available";
    }

    // =====================================================================
    //  cooldowns + event gates
    // =====================================================================

    private static String gate(String event) {
        if (!cfg().isEventEnabled(event)) return "Event '" + event + "' is disabled (/chunkchange event " + event + " true)";
        long left = cooldowns.remaining(event, tickCounter);
        if (left > 0) return "Event '" + event + "' is on cooldown (" + String.format("%.1f", left / 20.0) + "s left)";
        return null;
    }

    private static void used(String event) {
        cooldowns.use(event, tickCounter, cfg().cooldownSeconds(event));
    }

    // =====================================================================
    //  voting
    // =====================================================================

    public static boolean isVotingRunning() { return round.isRunning(); }

    public static Outcome start(String by) {
        if (!cfg().isEventEnabled(ConfigData.EVENT_VOTE)) return Outcome.fail("Voting is disabled (event vote=false)");
        if (round.isRunning()) {
            return Outcome.fail("Voting is already running (round " + round.roundNumber()
                    + "). Use stop, skip or cancel first.");
        }
        round.start(cfg().voteDuration, cfg().intermissionSeconds);
        dirty = true;
        ChunkChange.LOG.info("[ChunkChange] Voting started by {} ({}s rounds, {}s intermission)",
                by, round.voteSeconds(), round.intermissionSeconds());
        return Outcome.ok("Chunk voting STARTED (" + round.voteSeconds() + "s rounds"
                + (round.intermissionSeconds() > 0 ? ", " + round.intermissionSeconds() + "s break" : "") + ")");
    }

    public static Outcome stop(String by) {
        if (!round.isRunning()) return Outcome.fail("Voting is not running");
        round.stop();
        flashTicks = 0;
        dirty = true;
        ChunkChange.LOG.info("[ChunkChange] Voting stopped by {}", by);
        return Outcome.ok("Chunk voting STOPPED");
    }

    /** End the current round now and apply the winner. */
    public static Outcome skip(MinecraftServer server, String by) {
        if (!round.isVoting()) return Outcome.fail("No voting round in progress");
        VoteRound.Result<Block> r = round.endNow();
        ChunkChange.LOG.info("[ChunkChange] Round {} ended early by {}", r.round(), by);
        applyResult(server, r);
        dirty = true;
        return Outcome.ok("Round " + r.round() + " ended early" + (r.winner() == null ? " (no votes)" : ""));
    }

    /** Throw away the current votes and restart this round's timer. */
    public static Outcome cancel(String by) {
        if (!round.cancelRound()) return Outcome.fail("No voting round in progress");
        dirty = true;
        ChunkChange.LOG.info("[ChunkChange] Round {} cancelled by {} (votes discarded)", round.roundNumber(), by);
        return Outcome.ok("Round " + round.roundNumber() + " cancelled: votes discarded, timer restarted");
    }

    public static boolean isVoting() { return round.isVoting(); }

    /** @return the block that got the vote, or null if the vote was ignored (silently). */
    public static Block vote(String username, String comment, int weight) {
        if (!round.isVoting() || !cfg().isEventEnabled(ConfigData.EVENT_VOTE)) return null;
        if (round.hasVoted(username)) return null;  // cheap check before fuzzy matching
        Block block = BlockVoteMatcher.match(comment);
        if (block == null) return null;
        int w = ConfigData.clamp(weight, 1, cfg().maxVoteWeight);
        if (round.vote(username, block, w) != VoteRound.VoteOutcome.ACCEPTED) return null;
        dirty = true;
        return block;
    }

    private static void applyResult(MinecraftServer server, VoteRound.Result<Block> r) {
        if (r == null) return;
        if (r.winner() == null) {
            lastResult = "Round " + r.round() + ": no votes";
            return;
        }
        String name = BlockVoteMatcher.displayName(r.winner());
        ServerPlayer target = usableTarget(server);
        if (target == null) {
            lastResult = "Round " + r.round() + ": " + name + " won but was skipped (" + targetProblem(server) + ")";
            ChunkChange.LOG.warn("[ChunkChange] {}", lastResult);
            return;
        }
        Outcome o = queueChunkSwap(target, withChestFix(r.winner().defaultBlockState()), "vote round " + r.round(), true);
        if (!o.ok()) {
            lastResult = "Round " + r.round() + ": " + name + " won but was skipped (" + o.message() + ")";
            ChunkChange.LOG.warn("[ChunkChange] {}", lastResult);
            return;
        }
        lastResult = "Round " + r.round() + ": " + name + " (" + r.winnerVotes() + " votes, " + r.totalVoters() + " voters)";
        ChunkChange.LOG.info("[ChunkChange] {}", lastResult);
        flashName = name;
        flashTicks = 40;
        announce(server, name);
        if (cfg().announceWinner) {
            server.getPlayerList().broadcastSystemMessage(Component.literal("Chunk -> " + name), true);
        }
    }

    // =====================================================================
    //  chunk operations
    // =====================================================================

    private static void announce(MinecraftServer server, String text) {
        if (!cfg().ttsEnabled) return;
        AnnouncePayload payload = new AnnouncePayload(text);
        for (ServerPlayer sp : server.getPlayerList().getPlayers()) {
            if (ServerPlayNetworking.canSend(sp, AnnouncePayload.TYPE)) ServerPlayNetworking.send(sp, payload);
        }
    }

    private static BlockState withChestFix(BlockState state) {
        if (state.hasProperty(BlockStateProperties.CHEST_TYPE)) {
            state = state.setValue(BlockStateProperties.CHEST_TYPE, ChestType.SINGLE);
        }
        if (state.hasProperty(BlockStateProperties.WATERLOGGED)) {
            state = state.setValue(BlockStateProperties.WATERLOGGED, false);
        }
        return state;
    }

    private static void enderSound(ServerPlayer p) {
        ServerLevel level = (ServerLevel) p.level();
        level.playSound(null, p.blockPosition(), SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 1.0f, 1.0f);
    }

    private static String dimensionId(ServerLevel level) {
        return level.dimension().location().toString();
    }

    /** @return null if chunk (cx,cz) may be edited, else the reason it is protected. */
    private static String protection(ServerLevel level, int cx, int cz) {
        String dim = dimensionId(level);
        if (!cfg().allowedDimensions.contains(dim)) return "dimension " + dim + " is not in allowedDimensions";
        BlockPos centre = new BlockPos(cx * 16 + 8, level.getMinY() + 1, cz * 16 + 8);
        if (!level.getWorldBorder().isWithinBounds(centre)) return "chunk is outside the world border";
        for (ConfigData.Zone z : cfg().zones()) {
            if (z.touchesChunk(dim, cx, cz)) return "chunk is inside protected zone " + z.serialize();
        }
        return null;
    }

    private static boolean hasJobFor(ServerLevel level, int cx, int cz) {
        for (Job j : jobs) if (j.sameChunk(level, cx, cz)) return true;
        return false;
    }

    private static void enqueue(Job job) {
        // latest request for a chunk wins: drop older pending jobs for the same chunk
        jobs.removeIf(j -> j.sameChunk(job.level, job.cx, job.cz));
        jobs.add(job);
        dirty = true;
    }

    private static Outcome queueChunkSwap(ServerPlayer p, BlockState state, String reason) {
        return queueChunkSwap(p, state, reason, false);
    }

    private static Outcome queueChunkSwap(ServerPlayer p, BlockState state, String reason, boolean voteResult) {
        ServerLevel level = (ServerLevel) p.level();
        BlockPos bp = p.blockPosition();
        int cx = bp.getX() >> 4, cz = bp.getZ() >> 4;
        String deny = protection(level, cx, cz);
        if (deny != null) return Outcome.fail("Protected: " + deny);
        if (jobs.size() >= cfg().maxQueuedJobs && !hasJobFor(level, cx, cz)) {
            return Outcome.fail("Chunk job queue is full (" + jobs.size() + "/" + cfg().maxQueuedJobs + ")");
        }
        ReplaceJob job = new ReplaceJob(level, cx, cz, state, false, reason);
        job.keep = bodyCells(p);
        enqueue(job);
        if (voteResult) requeueGuardedClear(level, cx, cz, reason);
        enderSound(p);
        noteChange(BlockVoteMatcher.displayName(state.getBlock()) + " at chunk " + cx + "," + cz + " (" + reason + ")");
        return Outcome.ok("queued");
    }

    /** /chunkchange manual <block> */
    public static Outcome manual(MinecraftServer server, BlockState state, String by) {
        String g = gate(ConfigData.EVENT_MANUAL);
        if (g != null) return Outcome.fail(g);
        if (state.isAir()) return Outcome.fail("Refusing to swap a chunk to air - use clear9 for clearing");
        if (!BlockVoteMatcher.canSpawn(state.getBlock()))
            return Outcome.fail(ChunkChangeConfig.idOf(state.getBlock()) + " is blacklisted and cannot be spawned");
        ServerPlayer p = usableTarget(server);
        if (p == null) return Outcome.fail(targetProblem(server));
        Outcome o = queueChunkSwap(p, withChestFix(state), "manual by " + by);
        if (!o.ok()) return o;
        used(ConfigData.EVENT_MANUAL);
        String name = BlockVoteMatcher.displayName(state.getBlock());
        announce(server, name);
        ChunkChange.LOG.info("[ChunkChange] Manual swap to {} by {}", name, by);
        return Outcome.ok("Manual chunk swap to " + name + " queued");
    }

    /** /chunkchange clear9 */
    public static Outcome clear9(MinecraftServer server, String by) {
        String g = gate(ConfigData.EVENT_CLEAR9);
        if (g != null) return Outcome.fail(g);
        ServerPlayer p = usableTarget(server);
        if (p == null) return Outcome.fail(targetProblem(server));
        ServerLevel level = (ServerLevel) p.level();
        BlockPos bp = p.blockPosition();
        int cx = bp.getX() >> 4, cz = bp.getZ() >> 4;
        boolean keepFloor = level.dimension() != Level.END;
        BlockState air = Blocks.AIR.defaultBlockState();

        List<int[]> allowed = new ArrayList<>();
        int skipped = 0;
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                if (protection(level, cx + dx, cz + dz) != null) skipped++;
                else allowed.add(new int[]{cx + dx, cz + dz});
            }
        }
        if (allowed.isEmpty()) return Outcome.fail("All 9 chunks are protected - nothing cleared");
        int newJobs = 0;
        for (int[] c : allowed) if (!hasJobFor(level, c[0], c[1])) newJobs++;
        if (jobs.size() + newJobs > cfg().maxQueuedJobs) {
            return Outcome.fail("Chunk job queue is full (" + jobs.size() + "/" + cfg().maxQueuedJobs
                    + "), clear9 needs " + newJobs + " more slots");
        }
        for (int[] c : allowed) {
            ReplaceJob job = new ReplaceJob(level, c[0], c[1], air, keepFloor, "clear9 by " + by);
            job.protectLavaAndWebs = false;
            enqueue(job);
        }
        used(ConfigData.EVENT_CLEAR9);
        enderSound(p);
        ChunkChange.LOG.info("[ChunkChange] clear9 by {} at chunk {},{} ({} chunks, {} protected)",
                by, cx, cz, allowed.size(), skipped);
        return Outcome.ok("Clearing " + allowed.size() + " chunks" + (skipped > 0 ? " (" + skipped + " protected, skipped)" : ""));
    }

    // =====================================================================
    //  jail
    // =====================================================================

    public static boolean isJailed(UUID id) { return jails.containsKey(id); }

    /** Block-break gate: jailed players can't break anything, nobody can break a jail cage. */
    public static boolean canBreak(Player player, BlockPos pos) {
        if (isJailed(player.getUUID())) return false;
        return jailProtected.isEmpty() || !jailProtected.contains(pos);
    }

    public static Outcome jail(MinecraftServer server, String jailer) {
        String g = gate(ConfigData.EVENT_JAIL);
        if (g != null) return Outcome.fail(g);
        ServerPlayer p = usableTarget(server);
        if (p == null) return Outcome.fail(targetProblem(server));
        int add = cfg().jailDuration * 20;
        int max = cfg().maxJailSeconds * 20;

        Jail existing = jails.get(p.getUUID());
        if (existing != null) {
            existing.ticks = Math.min(existing.ticks + add, max);
            existing.jailer = jailer;
            used(ConfigData.EVENT_JAIL);
            dirty = true;
            ChunkChange.LOG.info("[ChunkChange] Jail extended by {} ({}s left)", jailer, existing.ticks / 20);
            return Outcome.ok("Jail time extended by " + jailer + " (" + existing.ticks / 20 + "s left, max "
                    + cfg().maxJailSeconds + "s)");
        }

        ServerLevel level = (ServerLevel) p.level();
        BlockPos c = p.blockPosition();
        int top = level.getMinY() + level.getHeight() - 1;
        if (c.getY() - 1 < level.getMinY() || c.getY() + 3 > top) {
            return Outcome.fail("Not enough vertical room to build the jail here");
        }
        String deny = protection(level, c.getX() >> 4, c.getZ() >> 4);
        if (deny != null) return Outcome.fail("Protected: " + deny);

        Jail jail = new Jail(level, c, jailer, Math.min(add, max));
        int skipped = 0;
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                for (int dy = -1; dy <= 3; dy++) {
                    BlockPos pos = c.offset(dx, dy, dz);
                    // never overwrite chests, signs, spawners... (their contents can't be restored)
                    if (level.getBlockEntity(pos) != null || jailProtected.contains(pos)) { skipped++; continue; }
                    jail.saved.put(pos, level.getBlockState(pos));
                }
            }
        }

        jail.journalId = "jail-" + p.getUUID();
        RestoreJournal.begin(jail.journalId, level, jail.saved);   // written BEFORE building = crash-safe
        BlockState iron = Blocks.IRON_BLOCK.defaultBlockState();
        BlockState bars = Blocks.IRON_BARS.defaultBlockState();
        BlockState air = Blocks.AIR.defaultBlockState();
        for (BlockPos pos : jail.saved.keySet()) {
            int dx = pos.getX() - c.getX(), dy = pos.getY() - c.getY(), dz = pos.getZ() - c.getZ();
            BlockState st;
            if (dy == -1 || dy == 3) st = iron;                 // floor + roof
            else if (dx == 0 && dz == 0) st = air;              // breathing room
            else st = bars;                                      // walls
            // flag 2 (with shape updates) so iron bars connect properly; only ~45 blocks
            level.setBlock(pos, st, 2);
        }

        p.stopRiding();
        p.teleportTo(c.getX() + 0.5, c.getY(), c.getZ() + 0.5);
        jails.put(p.getUUID(), jail);
        jailProtected.addAll(jail.saved.keySet());
        used(ConfigData.EVENT_JAIL);
        dirty = true;
        ChunkChange.LOG.info("[ChunkChange] {} jailed by {} at {} {} {}{}", p.getScoreboardName(), jailer,
                c.getX(), c.getY(), c.getZ(), skipped > 0 ? " (" + skipped + " cage blocks skipped)" : "");
        return Outcome.ok("Jailed by " + jailer + (skipped > 0 ? " (" + skipped + " protected blocks left in place)" : ""));
    }

    private static void releaseJail(Jail jail) {
        for (Map.Entry<BlockPos, BlockState> e : jail.saved.entrySet()) {
            try {
                jail.level.setBlock(e.getKey(), e.getValue(), 2);
            } catch (Exception ex) {
                ChunkChange.LOG.error("[ChunkChange] Could not restore jail block at {}: {}", e.getKey(), ex.toString());
            }
        }
        jailProtected.removeAll(jail.saved.keySet());
        if (!jail.journalId.isEmpty()) RestoreJournal.end(jail.journalId);
    }

    /** Released immediately when the jailed player dies, so the cage never outlives the jail. */
    public static void onPlayerDeath(ServerPlayer p) {
        Jail j = jails.remove(p.getUUID());
        if (j != null) {
            releaseJail(j);
            dirty = true;
            ChunkChange.LOG.info("[ChunkChange] {} died while jailed - cage removed", p.getScoreboardName());
        }
    }

    private static void tickJails(MinecraftServer server) {
        Iterator<Map.Entry<UUID, Jail>> it = jails.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<UUID, Jail> en = it.next();
            Jail j = en.getValue();
            boolean offline = server.getPlayerList().getPlayer(en.getKey()) == null;
            if (offline || --j.ticks <= 0) {
                releaseJail(j);
                it.remove();
                dirty = true;
            }
        }
    }


    // =====================================================================
    //  API for the interactive event system (com.chunkchange.game)
    // =====================================================================

    private static String lastChange = "";
    private static final List<Jail> prisons = new ArrayList<>();

    private static void noteChange(String what) {
        lastChange = what;
        dirty = true;
    }

    public static String lastChange() { return lastChange; }
    public static int queuedJobs() { return jobs.size(); }
    public static int maxQueuedJobs() { return cfg().maxQueuedJobs; }
    public static boolean pauseVoting() { boolean ok = round.pause(); dirty = true; return ok; }
    public static boolean resumeVoting() { boolean ok = round.resume(); dirty = true; return ok; }
    public static boolean isVotePaused() { return round.isPaused(); }

    /** @return null if the player's chunk may be edited, else the reason. */
    public static String protectionAt(ServerPlayer p) {
        ServerLevel level = (ServerLevel) p.level();
        BlockPos bp = p.blockPosition();
        return protection(level, bp.getX() >> 4, bp.getZ() >> 4);
    }

    /** Is this exact block position editable (dimension, border, protected zones)? */
    public static boolean editableAt(ServerLevel level, BlockPos pos) {
        return protection(level, pos.getX() >> 4, pos.getZ() >> 4) == null;
    }

    private static Outcome checkSlot(ServerLevel level, int cx, int cz) {
        String deny = protection(level, cx, cz);
        if (deny != null) return Outcome.fail("Protected: " + deny);
        if (jobs.size() >= cfg().maxQueuedJobs && !hasJobFor(level, cx, cz)) {
            return Outcome.fail("Chunk job queue is full (" + jobs.size() + "/" + cfg().maxQueuedJobs + ")");
        }
        return null;
    }

    /**
     * Fill/replace inside the player's chunk.
     * @param below blocks below the player's feet (-1 = down to the bottom of the world)
     * @param above blocks above the feet (-1 = up to the top)
     */
    /** Feet + head cells of a player, measured from half a block above the feet so a partial block they stand on (honey, soul sand, slab) is ground, not 'feet'. */
    static Set<BlockPos> bodyCells(ServerPlayer p) {
        BlockPos b = BlockPos.containing(p.getX(), p.getY() + 0.5, p.getZ());
        return Set.of(b, b.above());
    }

    public static Outcome chunkEdit(ServerPlayer p, BlockState state, int below, int above, boolean fillAir,
                                    double density, boolean protectLavaAndWebs, String label, String reason) {
        ServerLevel level = (ServerLevel) p.level();
        BlockPos bp = p.blockPosition();
        int cx = bp.getX() >> 4, cz = bp.getZ() >> 4;
        Outcome bad = checkSlot(level, cx, cz);
        if (bad != null) return bad;
        int minY = below < 0 ? Integer.MIN_VALUE : bp.getY() - below;
        int maxY = above < 0 ? Integer.MAX_VALUE : bp.getY() + above;
        ReplaceJob job = new ReplaceJob(level, cx, cz, withChestFix(state), true, reason, minY, maxY, fillAir,
                Math.max(0, Math.min(1, density)));
        job.protectLavaAndWebs = protectLavaAndWebs;
        job.keep = bodyCells(p);
        enqueue(job);
        enderSound(p);
        noteChange(label + " at chunk " + cx + "," + cz + " (" + reason + ")");
        return Outcome.ok(label + " queued");
    }

    /** Clear only the player's own chunk (bedrock floor kept outside the End). */
    public static Outcome clearChunk(ServerPlayer p, String reason) {
        ServerLevel level = (ServerLevel) p.level();
        BlockPos bp = p.blockPosition();
        int cx = bp.getX() >> 4, cz = bp.getZ() >> 4;
        Outcome bad = checkSlot(level, cx, cz);
        if (bad != null) return bad;
        enqueue(newClearJob(level, cx, cz, reason));
        guardClear(level, cx, cz, reason);
        enderSound(p);
        noteChange("Clear chunk " + cx + "," + cz + " (" + reason + ")");
        return Outcome.ok("Clearing chunk");
    }

    private static ReplaceJob newClearJob(ServerLevel level, int cx, int cz, String reason) {
        ReplaceJob job = new ReplaceJob(level, cx, cz, Blocks.AIR.defaultBlockState(), level.dimension() != Level.END, reason);
        job.protectLavaAndWebs = false;
        job.isClearChunk = true;
        return job;
    }

    private static ClearGuard findClearGuard(ServerLevel level, int cx, int cz) {
        for (ClearGuard g : clearGuards) {
            if (g.level == level && g.cx == cx && g.cz == cz) return g;
        }
        return null;
    }

    private static void guardClear(ServerLevel level, int cx, int cz, String reason) {
        ClearGuard g = findClearGuard(level, cx, cz);
        if (g != null) clearGuards.remove(g);
        clearGuards.add(new ClearGuard(level, cx, cz, reason, tickCounter + CLEAR_RETRY_TICKS));
    }

    /** A vote result just replaced whatever was queued for this chunk: if a clear is still in its window, run it again after. */
    private static void requeueGuardedClear(ServerLevel level, int cx, int cz, String by) {
        ClearGuard g = findClearGuard(level, cx, cz);
        if (g == null) return;
        // added directly (not via enqueue) so the vote job just queued is kept and the clear runs after it
        jobs.add(newClearJob(level, cx, cz, g.reason));
        g.until = tickCounter + CLEAR_RETRY_TICKS;
        dirty = true;
        ChunkChange.LOG.info("[ChunkChange] Clear chunk {},{} ({}) re-queued after {} landed on it", cx, cz, g.reason, by);
    }

    /** Keep each window open while its clear is still queued; drop it CLEAR_RETRY_TICKS after the clear finished. */
    private static void tickClearGuards() {
        clearGuards.removeIf(g -> {
            for (Job j : jobs) {
                if (j.isClearChunk && j.sameChunk(g.level, g.cx, g.cz)) {
                    g.until = tickCounter + CLEAR_RETRY_TICKS;
                    return false;
                }
            }
            return tickCounter > g.until;
        });
    }

    public static Outcome shuffleChunk(ServerPlayer p, int below, int above, String reason) {
        ServerLevel level = (ServerLevel) p.level();
        BlockPos bp = p.blockPosition();
        int cx = bp.getX() >> 4, cz = bp.getZ() >> 4;
        Outcome bad = checkSlot(level, cx, cz);
        if (bad != null) return bad;
        enqueue(new ShuffleJob(level, cx, cz, bp.getY() - Math.max(0, below), bp.getY() + Math.max(0, above), reason));
        enderSound(p);
        noteChange("Shuffle chunk " + cx + "," + cz + " (" + reason + ")");
        return Outcome.ok("Shuffling chunk");
    }

    public static Outcome restoreChunk(ServerPlayer p, String reason) {
        ServerLevel level = (ServerLevel) p.level();
        BlockPos bp = p.blockPosition();
        int cx = bp.getX() >> 4, cz = bp.getZ() >> 4;
        if (!Snapshots.has(level, cx, cz)) return Outcome.fail("Nothing to restore: ChunkChange has not edited this chunk (or it was forgotten)");
        Outcome bad = checkSlot(level, cx, cz);
        if (bad != null) return bad;
        // cancel pending edits of this chunk first so they don't undo the restore
        jobs.removeIf(j -> j.sameChunk(level, cx, cz));
        enqueue(new RestoreJob(level, cx, cz, Snapshots.take(level, cx, cz), reason));
        noteChange("Restore chunk " + cx + "," + cz + " (" + reason + ")");
        return Outcome.ok("Restoring chunk");
    }

    /** Glass walls around the player's whole chunk plus a ceiling, removed (restored) after N seconds. */
    public static Outcome chunkPrison(ServerPlayer p, int seconds, int height, String by) {
        ServerLevel level = (ServerLevel) p.level();
        BlockPos bp = p.blockPosition();
        int cx = bp.getX() >> 4, cz = bp.getZ() >> 4;
        String deny = protection(level, cx, cz);
        if (deny != null) return Outcome.fail("Protected: " + deny);
        int h = Math.max(3, Math.min(20, height));
        int top = level.getMinY() + level.getHeight() - 1;
        int y0 = Math.max(level.getMinY(), bp.getY() - 1);
        int y1 = Math.min(top, bp.getY() + h);
        Jail prison = new Jail(level, bp, by, Math.max(1, Math.min(600, seconds)) * 20);
        BlockState glass = Blocks.GLASS.defaultBlockState();
        Map<BlockPos, BlockState> plan = new LinkedHashMap<>();
        for (int x = 0; x < 16; x++) {
            for (int z = 0; z < 16; z++) {
                boolean edge = x == 0 || z == 0 || x == 15 || z == 15;
                for (int y = y0; y <= y1; y++) {
                    boolean ceiling = y == y1;
                    if (!edge && !ceiling) continue;
                    plan.put(new BlockPos(cx * 16 + x, y, cz * 16 + z), glass);
                }
            }
        }
        for (BlockPos pos : plan.keySet()) {
            if (level.getBlockEntity(pos) != null || jailProtected.contains(pos)) continue;
            prison.saved.put(pos, level.getBlockState(pos));
        }
        prison.journalId = "prison-" + level.dimension().location() + "-" + cx + "-" + cz + "-" + tickCounter;
        RestoreJournal.begin(prison.journalId, level, prison.saved);
        for (BlockPos pos : prison.saved.keySet()) level.setBlock(pos, glass, 2);
        jailProtected.addAll(prison.saved.keySet());
        prisons.add(prison);
        enderSound(p);
        noteChange("Chunk prison at " + cx + "," + cz + " for " + seconds + "s (" + by + ")");
        ChunkChange.LOG.info("[ChunkChange] Chunk prison by {} at chunk {},{} ({} blocks, {}s)", by, cx, cz, prison.saved.size(), seconds);
        return Outcome.ok("Chunk prison built for " + seconds + "s");
    }

    private static void tickPrisons() {
        for (Iterator<Jail> it = prisons.iterator(); it.hasNext(); ) {
            Jail pr = it.next();
            if (--pr.ticks <= 0) {
                releaseJail(pr);
                it.remove();
                dirty = true;
            }
        }
    }

    public static int activePrisons() { return prisons.size(); }
    public static int activeJails() { return jails.size(); }

    // =====================================================================
    //  admin
    // =====================================================================

    /** Emergency reset: stop voting, cancel all queued chunk jobs, free all jails, clear cooldowns. */
    /** A new run: chunk jobs and jails of the old area go; voting keeps running (unlike reset). */
    public static void onFreshRun() {
        jobs.clear();
        clearGuards.clear();
        for (Jail j : jails.values()) releaseJail(j);
        jails.clear();
        for (Jail pr : prisons) releaseJail(pr);
        prisons.clear();
        jailProtected.clear();
        flashTicks = 0;
        flashName = "";
        dirty = true;
    }

    public static Outcome reset(String by) {
        int jobCount = jobs.size(), jailCount = jails.size();
        round.stop();
        jobs.clear();
        clearGuards.clear();
        for (Jail j : jails.values()) releaseJail(j);
        jails.clear();
        for (Jail pr : prisons) releaseJail(pr);
        prisons.clear();
        jailProtected.clear();
        cooldowns.clear();
        flashTicks = 0;
        flashName = "";
        dirty = true;
        ChunkChange.LOG.warn("[ChunkChange] RESET by {}: voting stopped, {} jobs cancelled, {} jails released",
                by, jobCount, jailCount);
        return Outcome.ok("Reset: voting stopped, " + jobCount + " chunk jobs cancelled, " + jailCount + " jails released");
    }

    public static List<String> status(MinecraftServer server) {
        List<String> out = new ArrayList<>();
        ConfigData c = cfg();
        out.add("Voting: " + round.phase() + (round.isRunning() ? " (round " + round.roundNumber() + ", "
                + String.format("%.1f", round.ticksLeft() / 20.0) + "s left, " + round.voterCount() + " voters)" : ""));
        Block lead = round.leader();
        if (lead != null) out.add("Leading: " + BlockVoteMatcher.displayName(lead));
        ServerPlayer t = getTarget(server);
        out.add("Target: " + (t == null ? "none online" : t.getScoreboardName())
                + (c.target.isBlank() ? " (first online player)" : ""));
        out.add("Rounds: " + c.voteDuration + "s vote, " + c.intermissionSeconds + "s break");
        out.add("Chunk jobs queued: " + jobs.size() + "/" + c.maxQueuedJobs + ", jails: " + jails.size());
        out.add("Events: " + c.events + "  cooldowns(s): " + c.cooldowns);
        out.add("Panel: " + c.panelModeEnum() + " @ " + c.panelAnchorEnum() + (c.hudEnabled ? "" : " (disabled)"));
        if (!lastResult.isEmpty()) out.add("Last: " + lastResult);
        return out;
    }

    // =====================================================================
    //  tick + sync
    // =====================================================================

    public static void tick(MinecraftServer server) {
        tickCounter++;
        // each subsystem is isolated: an exception is logged and the rest keeps running
        try {
            VoteRound.Result<Block> r = round.tick();
            if (r != null) applyResult(server, r);
            if (flashTicks > 0) flashTicks--;
        } catch (Exception e) {
            ChunkChange.LOG.error("[ChunkChange] Vote tick failed, stopping voting to stay safe", e);
            round.stop();
            dirty = true;
        }

        try {
            tickJails(server);
            tickPrisons();
        } catch (Exception e) {
            ChunkChange.LOG.error("[ChunkChange] Jail tick failed", e);
        }

        long deadline = System.nanoTime() + cfg().jobBudgetMs * 1_000_000L;
        while (!jobs.isEmpty() && System.nanoTime() < deadline) {
            Job job = jobs.peek();
            try {
                if (job.step()) { jobs.poll(); dirty = true; }
            } catch (Exception e) {
                ChunkChange.LOG.error("[ChunkChange] Chunk job ({}) at {},{} failed and was dropped",
                        job.reason, job.cx, job.cz, e);
                jobs.poll();
                dirty = true;
            }
        }
        tickClearGuards();

        boolean active = round.isRunning() || !jails.isEmpty() || flashTicks > 0 || !jobs.isEmpty();
        if (dirty || (active && ++syncCounter >= 5)) {
            try {
                sync(server);
            } catch (Exception e) {
                ChunkChange.LOG.error("[ChunkChange] HUD sync failed", e);
            }
            dirty = false;
            syncCounter = 0;
        }
    }

    /** Clears every bit of state. Called on server start and stop (singleplayer keeps statics). */
    public static void resetAll(MinecraftServer server) {
        for (Jail j : jails.values()) {
            try { releaseJail(j); } catch (Exception ignored) { }
        }
        jails.clear();
        for (Jail pr : prisons) {
            try { releaseJail(pr); } catch (Exception ignored) { }
        }
        prisons.clear();
        jailProtected.clear();
        jobs.clear();
        clearGuards.clear();
        Snapshots.clear();
        round.stop();
        cooldowns.clear();
        flashTicks = 0;
        flashName = "";
        lastResult = "";
        lastChange = "";
        tickCounter = 0;
        dirty = true;
        onConfigChanged();
    }

    public static void shutdown(MinecraftServer server) {
        resetAll(server);
    }

    /** Is this player a streamer (listed in "streamers", or any operator when the list is empty)? */
    public static boolean isStreamer(ServerPlayer p) {
        ConfigData c = cfg();
        return c.streamers.isEmpty() ? p.hasPermissions(2) : c.isStreamer(p.getScoreboardName());
    }

    /** Can this player see the private vote panel? */
    public static boolean isPanelViewer(ServerPlayer p) {
        ConfigData c = cfg();
        if (!c.hudEnabled) return false;
        return switch (c.panelModeEnum()) {
            case OFF -> false;
            case EVERYONE -> true;
            case STREAMER_ONLY -> c.streamers.isEmpty() ? p.hasPermissions(2) : c.isStreamer(p.getScoreboardName());
        };
    }

    private static void sync(MinecraftServer server) {
        ConfigData c = cfg();
        Block lead = round.leader();
        List<HudStatePayload.Entry> top = new ArrayList<>();
        for (VoteRound.Tally<Block> t : round.top(5)) {
            top.add(new HudStatePayload.Entry(BlockVoteMatcher.displayName(t.key()), t.count(), ChunkChangeConfig.idOf(t.key())));
        }
        String leadName = lead == null ? "" : BlockVoteMatcher.displayName(lead);
        String leadIcon = lead == null ? "" : ChunkChangeConfig.idOf(lead);
        int totalMs = (round.phase() == VoteRound.Phase.INTERMISSION ? round.intermissionSeconds() : round.voteSeconds()) * 1000;
        int msLeft = round.ticksLeft() * 50;
        int flashMs = flashTicks * 50;

        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            // vanilla clients (viewers without the mod) never get our packets
            if (!ServerPlayNetworking.canSend(p, HudStatePayload.TYPE)) continue;
            boolean viewer = isPanelViewer(p);
            Jail j = jails.get(p.getUUID());
            HudStatePayload payload = new HudStatePayload(
                    viewer,
                    viewer ? round.phase().ordinal() : 0,
                    viewer ? round.roundNumber() : 0,
                    viewer ? msLeft : 0,
                    viewer ? totalMs : 0,
                    viewer ? leadName : "",
                    viewer ? leadIcon : "",
                    viewer ? top : List.of(),
                    viewer ? round.voterCount() : 0,
                    viewer ? jobs.size() : 0,
                    viewer ? flashName : "",
                    viewer ? flashMs : 0,
                    j == null ? 0 : j.ticks * 50, j == null ? "" : j.jailer,
                    c.jailPopupEnabled,
                    c.panelAnchorEnum().ordinal(),
                    c.hudX, c.hudY, c.jailHudX, c.jailHudY, c.hudScale);
            ServerPlayNetworking.send(p, payload);
        }
        updateDashboard(server, leadName, top);
    }

    private static void updateDashboard(MinecraftServer server, String leadName, List<HudStatePayload.Entry> top) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("phase", round.phase().name());
        m.put("round", round.roundNumber());
        m.put("secondsLeft", round.ticksLeft() / 20.0);
        m.put("voteSeconds", cfg().voteDuration);
        m.put("intermissionSeconds", cfg().intermissionSeconds);
        m.put("leading", leadName);
        m.put("top", top);
        m.put("voters", round.voterCount());
        m.put("queuedJobs", jobs.size());
        m.put("maxQueuedJobs", cfg().maxQueuedJobs);
        m.put("jails", jails.size());
        ServerPlayer t = getTarget(server);
        m.put("target", t == null ? "" : t.getScoreboardName());
        m.put("lastResult", lastResult);
        m.put("events", cfg().events);
        dashboardJson = GSON.toJson(m);
    }

    /** Thread-safe snapshot for the private dashboard (read from the web thread). */
    public static String dashboardJson() { return dashboardJson; }
}
