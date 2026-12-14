package com.worldregen;

import com.worldregen.mixin.ChunkMapAccessor;
import com.worldregen.mixin.EndDragonFightAccessor;
import com.worldregen.mixin.EntityManagerAccessor;
import com.worldregen.mixin.EntityStorageAccessor;
import com.worldregen.mixin.ServerLevelAccessor;
import it.unimi.dsi.fastutil.longs.LongIterator;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ChunkMap;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.chunk.PalettedContainerFactory;
import net.minecraft.world.level.chunk.ProtoChunk;
import net.minecraft.world.level.chunk.UpgradeData;
import net.minecraft.world.level.chunk.storage.EntityStorage;
import net.minecraft.world.level.dimension.DimensionType;
import net.minecraft.world.level.dimension.end.EndDragonFight;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.blending.Blender;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.SpikeFeature;
import net.minecraft.world.level.levelgen.feature.configurations.SpikeConfiguration;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.AABB;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.concurrent.CompletableFuture;

/**
 * Gives the End a brand-new main island without restarting the server, once per fresh round:
 * <ol>
 *   <li>the arena (chunks -8..8, every block the dragon fight and its gateways use) is loaded;</li>
 *   <li>every entity there goes (dragon, crystals, items, mobs) and every player still in the End is sent home;</li>
 *   <li>the island is generated again from the world generator (off the server thread) and copied over the old one, so
 *       broken blocks, placed blocks, beds, the lit exit portal, gateways and the egg are all gone;</li>
 *   <li>new obsidian pillars are built: heights, widths and cages change every round (the pillar circle stays where
 *       the dragon fight expects it);</li>
 *   <li>a fight that has never been won replaces the old one (a new dragon when the first player arrives);</li>
 *   <li>the rest of the End (outer islands, End cities, ships, exit gateways, anything built or broken out there) is
 *       deleted from the save chunk by chunk as soon as each chunk is unloaded, so it generates untouched again the
 *       next time someone goes there: new loot, elytra, shulkers, chorus (owner, 2026-12-13: "the end world isnt a new
 *       one when u instant reset /L").</li>
 * </ol>
 * Runs on the server thread only.
 */
public final class EndReset {
    /** Chunks around (0, 0) rebuilt: the same -8..8 area vanilla scans for portals; the main island fits inside. */
    static final int ARENA_CHUNKS = 8;
    /** Ticks to let the forced chunks and their entities load before the arena is changed. */
    static final int LOAD_TICKS = 60;
    /** Chunks copied per tick (each is at most a few milliseconds). */
    static final int CHUNKS_PER_TICK = 6;
    /** Ticks the arena stays loaded afterwards, so the new island is saved. */
    static final int HOLD_TICKS = 200;
    /** Give up waiting for the generator after this many ticks (the old island is then rebuilt where it was). */
    static final int GENERATE_LIMIT = 1200;
    /** setBlock flags: tell clients, no neighbour updates, no drops (a whole island is replaced at once). */
    private static final int FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;

    /** Outer End chunks deleted per tick (each is one queued write of nothing). */
    static final int WIPES_PER_TICK = 512;
    /** Outer chunks still loaded after this many ticks (a player flew out there) keep their blocks this round. */
    static final int WIPE_LIMIT = 6000;

    private enum Phase { IDLE, LOADING, COPYING, HOLDING, WIPING }

    private static Phase phase = Phase.IDLE;
    private static int ticks;
    private static long round;
    private static final Deque<Pending> pending = new ArrayDeque<>();
    private static int copied, changed;
    private static final LongOpenHashSet wipe = new LongOpenHashSet();
    private static int wiped;

    private record Pending(ChunkPos pos, CompletableFuture<ChunkAccess> fresh) {}

    private EndReset() {}

    /** Starts a reset for this round (restarts the countdown if one is already running). */
    public static void begin(MinecraftServer server, long newRound) {
        ServerLevel end = server.getLevel(Level.END);
        if (end == null) return;
        pending.clear();
        wipe.clear();
        force(end, true);
        round = newRound;
        phase = Phase.LOADING;
        ticks = LOAD_TICKS;
    }

    public static boolean busy() { return phase != Phase.IDLE; }

    public static void tick(MinecraftServer server) {
        if (phase == Phase.IDLE) return;
        ServerLevel end = server.getLevel(Level.END);
        if (end == null) { phase = Phase.IDLE; pending.clear(); return; }
        try {
            switch (phase) {
                case LOADING -> {
                    if (--ticks > 0) return;
                    clearEntities(server, end);
                    generate(end);
                    phase = Phase.COPYING;
                    ticks = GENERATE_LIMIT;
                }
                case COPYING -> {
                    int n = 0;
                    while (!pending.isEmpty() && n < CHUNKS_PER_TICK) {
                        Pending p = pending.peek();
                        if (!p.fresh().isDone()) break;
                        pending.poll();
                        copy(end, p);
                        n++;
                    }
                    if (!pending.isEmpty() && --ticks > 0) return;
                    if (!pending.isEmpty()) {
                        WorldRegen.LOG.warn("[WorldRegen] {} End chunks were not generated in time; they keep their old blocks", pending.size());
                        pending.clear();
                    }
                    finish(end);
                    phase = Phase.HOLDING;
                    ticks = HOLD_TICKS;
                }
                case HOLDING -> {
                    if (--ticks > 0) return;
                    force(end, false);
                    startWipe(end);
                    phase = Phase.WIPING;
                    ticks = WIPE_LIMIT;
                }
                case WIPING -> {
                    wipeSome(end);
                    if (!wipe.isEmpty() && --ticks > 0) return;
                    WorldRegen.LOG.info("[WorldRegen] outer End reset for round {}: {} chunks deleted (they generate fresh){}",
                            round, wiped, wipe.isEmpty() ? "" : ", " + wipe.size() + " still in use kept theirs");
                    wipe.clear();
                    phase = Phase.IDLE;
                }
                default -> { }
            }
        } catch (RuntimeException e) {
            WorldRegen.LOG.error("[WorldRegen] End reset failed; the End keeps what it had", e);
            pending.clear();
            wipe.clear();
            force(end, false);
            phase = Phase.IDLE;
        }
    }

    /** Same packing as ChunkPos.asLong (kept here so it can be tested without starting Minecraft). */
    static long pack(int cx, int cz) { return (cx & 0xFFFFFFFFL) | ((cz & 0xFFFFFFFFL) << 32); }
    static int x(long c) { return (int) c; }
    static int z(long c) { return (int) (c >>> 32); }

    static boolean inArena(int cx, int cz) { return Math.abs(cx) <= ARENA_CHUNKS && Math.abs(cz) <= ARENA_CHUNKS; }

    /** Every outer End chunk that is saved or in memory now; each is deleted from the save once it is unloaded. */
    private static void startWipe(ServerLevel end) {
        wipe.clear();
        wiped = 0;
        Path root = DimensionType.getStorageFolder(Level.END, end.getServer().getWorldPath(LevelResource.ROOT));
        for (String folder : new String[] {"region", "entities"}) {
            for (long c : savedChunks(root.resolve(folder))) {
                if (!inArena(x(c), z(c))) wipe.add(c);
            }
        }
        ChunkMapAccessor map = (ChunkMapAccessor) end.getChunkSource().chunkMap;
        for (var keys : List.of(map.worldregen$updating().keySet(), map.worldregen$visible().keySet(), map.worldregen$pendingUnloads().keySet())) {
            for (long c : keys) if (!inArena(x(c), z(c))) wipe.add(c);
        }
    }

    private static boolean inUse(ServerLevel end, long c) {
        ChunkMapAccessor map = (ChunkMapAccessor) end.getChunkSource().chunkMap;
        if (map.worldregen$updating().containsKey(c) || map.worldregen$visible().containsKey(c) || map.worldregen$pendingUnloads().containsKey(c)) return true;
        return ((EntityManagerAccessor) ((ServerLevelAccessor) end).worldregen$entityManager()).worldregen$loadStatuses().containsKey(c);
    }

    /**
     * Deletes unloaded outer chunks (blocks and entities). The delete is queued behind the chunk's own unload save on
     * the same storage worker, so it always wins; a chunk read later finds nothing and is generated from scratch.
     */
    private static void wipeSome(ServerLevel end) {
        ChunkMap chunks = end.getChunkSource().chunkMap;
        var entities = ((EntityManagerAccessor) ((ServerLevelAccessor) end).worldregen$entityManager()).worldregen$storage();
        int n = 0;
        for (LongIterator it = wipe.iterator(); it.hasNext() && n < WIPES_PER_TICK; ) {
            long c = it.nextLong();
            if (inUse(end, c)) continue;
            ChunkPos pos = new ChunkPos(c);
            chunks.write(pos, () -> null);
            if (entities instanceof EntityStorage es) ((EntityStorageAccessor) es).worldregen$regions().write(pos, null);
            it.remove();
            wiped++;
            n++;
        }
    }

    /** Chunk positions present in the region files (.mca) of a folder: a non-zero entry in each file's location table. */
    static List<Long> savedChunks(Path folder) {
        List<Long> out = new ArrayList<>();
        if (!Files.isDirectory(folder)) return out;
        try (DirectoryStream<Path> files = Files.newDirectoryStream(folder, "r.*.*.mca")) {
            for (Path file : files) {
                String[] parts = file.getFileName().toString().split("\\.");
                int rx, rz;
                try { rx = Integer.parseInt(parts[1]); rz = Integer.parseInt(parts[2]); } catch (RuntimeException e) { continue; }
                byte[] head = new byte[4096];
                int read = 0;
                try (InputStream in = Files.newInputStream(file)) {
                    for (int r; read < head.length && (r = in.read(head, read, head.length - read)) > 0; ) read += r;
                } catch (IOException e) { continue; }
                for (int i = 0; i + 4 <= read; i += 4) {
                    if (head[i] == 0 && head[i + 1] == 0 && head[i + 2] == 0 && head[i + 3] == 0) continue;
                    int index = i / 4;
                    out.add(pack(rx * 32 + (index & 31), rz * 32 + (index >> 5)));
                }
            }
        } catch (IOException e) {
            WorldRegen.LOG.warn("[WorldRegen] could not list the End's saved chunks in {}", folder, e);
        }
        return out;
    }

    private static void force(ServerLevel end, boolean on) {
        for (int cx = -ARENA_CHUNKS; cx <= ARENA_CHUNKS; cx++) {
            for (int cz = -ARENA_CHUNKS; cz <= ARENA_CHUNKS; cz++) end.setChunkForced(cx, cz, on);
        }
    }

    /** Old dragon(s), crystals, items and mobs go; players still in the End go to the overworld spawn first. */
    private static void clearEntities(MinecraftServer server, ServerLevel end) {
        EndDragonFight old = end.getDragonFight();
        if (old != null) ((EndDragonFightAccessor) old).worldregen$dragonEvent().removeAllPlayers();
        for (ServerPlayer p : new ArrayList<>(end.players())) InstantRegen.sendHome(p, server);
        int r = ARENA_CHUNKS * 16 + 16;
        List<Entity> gone = new ArrayList<>(end.getEntities((Entity) null, new AABB(-r, end.getMinY(), -r, r, end.getMaxY(), r),
                e -> !(e instanceof ServerPlayer)));
        gone.addAll(end.getDragons());
        for (Entity e : gone) if (!e.isRemoved()) e.discard();
    }

    /** Generates every arena chunk again from the End's own generator, off the server thread. */
    private static void generate(ServerLevel end) {
        ChunkGenerator gen = end.getChunkSource().getGenerator();
        RandomState rs = end.getChunkSource().randomState();
        StructureManager sm = end.structureManager();
        PalettedContainerFactory containers = PalettedContainerFactory.create(end.registryAccess());
        for (int cx = -ARENA_CHUNKS; cx <= ARENA_CHUNKS; cx++) {
            for (int cz = -ARENA_CHUNKS; cz <= ARENA_CHUNKS; cz++) {
                ChunkPos pos = new ChunkPos(cx, cz);
                ProtoChunk proto = new ProtoChunk(pos, UpgradeData.EMPTY, end, containers, null);
                CompletableFuture<ChunkAccess> f = gen.createBiomes(rs, Blender.empty(), sm, proto)
                        .thenCompose(c -> gen.fillFromNoise(Blender.empty(), rs, sm, c));
                pending.add(new Pending(pos, f));
            }
        }
        copied = 0;
        changed = 0;
    }

    /** Copies one freshly generated chunk over the live one (only the blocks that differ are set). */
    private static void copy(ServerLevel end, Pending p) {
        ChunkAccess fresh = p.fresh().getNow(null);
        if (fresh == null) return;
        LevelChunk live = end.getChunk(p.pos().x, p.pos().z);
        LevelChunkSection[] liveSections = live.getSections();
        LevelChunkSection[] freshSections = fresh.getSections();
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        int minX = p.pos().getMinBlockX(), minZ = p.pos().getMinBlockZ();
        for (int i = 0; i < liveSections.length && i < freshSections.length; i++) {
            LevelChunkSection a = liveSections[i], b = freshSections[i];
            if (a.hasOnlyAir() && b.hasOnlyAir()) continue;
            int baseY = end.getSectionYFromSectionIndex(i) << 4;
            for (int y = 0; y < 16; y++) {
                for (int z = 0; z < 16; z++) {
                    for (int x = 0; x < 16; x++) {
                        BlockState want = b.getBlockState(x, y, z);
                        if (a.getBlockState(x, y, z) == want) continue;
                        pos.set(minX + x, baseY + y, minZ + z);
                        end.setBlock(pos, want, FLAGS);
                        changed++;
                    }
                }
            }
        }
        copied++;
    }

    /** New pillars with crystals, then a fight that has never been won. */
    private static void finish(ServerLevel end) {
        RandomSource random = RandomSource.create(mix(end.getSeed(), round));
        List<SpikeFeature.EndSpike> spikes = newSpikes(random);
        for (SpikeFeature.EndSpike spike : spikes) {
            Feature.END_SPIKE.place(new SpikeConfiguration(false, List.of(spike), null), end,
                    end.getChunkSource().getGenerator(), random, new BlockPos(spike.getCenterX(), 45, spike.getCenterZ()));
        }
        end.setDragonFight(new EndDragonFight(end, end.getSeed(), EndDragonFight.Data.DEFAULT));
        WorldRegen.LOG.info("[WorldRegen] the End is brand new for round {}: island regenerated ({} chunks, {} blocks), new pillars, new dragon fight",
                round, copied, changed);
    }

    /** SplitMix64 of seed and round: back-to-back rounds get unrelated pillar layouts (a plain XOR left some alike). */
    static long mix(long seed, long round) {
        long z = seed + round * 0x9E3779B97F4A7C15L;
        z = (z ^ (z >>> 30)) * 0xBF58476D1CE4E5B9L;
        z = (z ^ (z >>> 27)) * 0x94D049BB133111EBL;
        return z ^ (z >>> 31);
    }

    /**
     * The 10 pillars, vanilla style (same circle of radius 42, so the dragon fight finds its crystals), with heights,
     * widths and iron cages shuffled by this round's random instead of the world seed.
     */
    static List<SpikeFeature.EndSpike> newSpikes(RandomSource random) {
        List<Integer> sizes = new ArrayList<>();
        for (int i = 0; i < 10; i++) sizes.add(i);
        for (int i = sizes.size() - 1; i > 0; i--) {
            int j = random.nextInt(i + 1);
            int t = sizes.get(i); sizes.set(i, sizes.get(j)); sizes.set(j, t);
        }
        List<SpikeFeature.EndSpike> out = new ArrayList<>();
        for (int i = 0; i < 10; i++) {
            int x = (int) Math.floor(42.0 * Math.cos(2.0 * (-Math.PI + (Math.PI / 10) * i)));
            int z = (int) Math.floor(42.0 * Math.sin(2.0 * (-Math.PI + (Math.PI / 10) * i)));
            int size = sizes.get(i);
            int radius = 2 + size / 3;
            int height = 76 + size * 3;
            boolean guarded = size == 1 || size == 2;
            out.add(new SpikeFeature.EndSpike(x, z, radius, height, guarded));
        }
        return out;
    }
}
