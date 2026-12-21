package com.worldregen;

import com.mojang.datafixers.util.Pair;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.LevelData;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.BlockGetter;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Keeps the overworld spawn exactly {@link #DISTANCE} blocks (horizontal, X/Z) from the nearest stronghold, on dry land
 * with at most 15% ocean on the surface walk to it.
 * Runs on every server start. If the spawn already sits exactly that far from its nearest stronghold, nothing changes.
 */
public final class SpawnPlacer {
    public static final int DISTANCE = 1000;
    /** Stronghold search radius, in chunks, around the spawn. Strongholds sit in rings out to a few thousand blocks. */
    static final int SEARCH_CHUNKS = 400;
    private static final ResourceKey<Structure> STRONGHOLD =
            ResourceKey.create(Registries.STRUCTURE, ResourceLocation.withDefaultNamespace("stronghold"));

    private SpawnPlacer() {}

    /** Every integer (x, z) offset whose distance from the origin is exactly r. */
    static List<int[]> exactCirclePoints(int r) {
        List<int[]> out = new ArrayList<>();
        long r2 = (long) r * r;
        for (int x = -r; x <= r; x++) {
            long rem = r2 - (long) x * x;
            long y = (long) Math.sqrt((double) rem);
            while (y * y > rem) y--;
            while ((y + 1) * (y + 1) <= rem) y++;
            if (y * y == rem) {
                out.add(new int[]{x, (int) y});
                if (y != 0) out.add(new int[]{x, (int) -y});
            }
        }
        return out;
    }

    /** True when the two X/Z positions are exactly DISTANCE blocks apart. */
    static boolean exactlyAt(int ax, int az, int bx, int bz) {
        long dx = ax - bx, dz = az - bz;
        return dx * dx + dz * dz == (long) DISTANCE * DISTANCE;
    }

    /**
     * True when a player can stand on the block at (x, top, z): it and the 7 blocks under it are solid ground (no air,
     * water, lava, leaves or logs, so not a tree top or a cave roof over a drop), and the 2 blocks above are free.
     */
    static boolean standable(BlockGetter level, int x, int top, int z) {
        for (int k = 0; k < 8; k++) {
            BlockState st = level.getBlockState(new BlockPos(x, top - k, z));
            if (st.isAir() || !st.getFluidState().isEmpty() || st.is(BlockTags.LEAVES) || st.is(BlockTags.LOGS)) return false;
        }
        for (int k = 1; k <= 2; k++) {
            BlockState st = level.getBlockState(new BlockPos(x, top + k, z));
            if (st.blocksMotion() || !st.getFluidState().isEmpty()) return false;
        }
        return true;
    }

    /**
     * True when more than 15% of the surface walk from (x, z) to the stronghold is ocean (sampled every 32 blocks from the
     * biome map: nothing is generated). Digging down to the stronghold is not part of the walk.
     */
    static boolean oceanBetween(ServerLevel level, long x, long z, long holdX, long holdZ) {
        List<long[]> pts = RegenMath.line(x, z, holdX, holdZ, 32);
        int ocean = 0;
        for (long[] p : pts) {
            if (generatedBiome(level, (int) p[0], level.getSeaLevel(), (int) p[1]).is(net.minecraft.tags.BiomeTags.IS_OCEAN)) ocean++;
        }
        return RegenMath.tooMuchOcean(ocean, pts.size());
    }

    /**
     * The biome the world generator puts at a spot, worked out from the seed without loading the chunk (as /locate biome
     * does). level.getBiome loaded each chunk on the server thread: while an orbital strike queued ~5,000 chunks for its
     * wipe, one such load waited over a minute and the watchdog stopped the server (2026-12-21).
     */
    static Holder<net.minecraft.world.level.biome.Biome> generatedBiome(ServerLevel level, int x, int y, int z) {
        var source = level.getChunkSource();
        return source.getGenerator().getBiomeSource().getNoiseBiome(
                net.minecraft.core.QuartPos.fromBlock(x), net.minecraft.core.QuartPos.fromBlock(y), net.minecraft.core.QuartPos.fromBlock(z),
                source.randomState().sampler());
    }

    /** Returns false when the spawn could not be put on good land at the right distance (it was left where it was). */
    public static boolean apply(MinecraftServer server) {
        ServerLevel level = server.overworld();
        try {
            BlockPos spawn = level.getRespawnData().pos();
            Holder<Structure> stronghold = level.registryAccess()
                    .lookupOrThrow(Registries.STRUCTURE)
                    .getOrThrow(STRONGHOLD);
            Pair<BlockPos, Holder<Structure>> found = level.getChunkSource().getGenerator().findNearestMapStructure(
                    level, HolderSet.direct(stronghold), spawn, SEARCH_CHUNKS, false);
            if (found == null) {
                WorldRegen.LOG.error("[WorldRegen] no stronghold found near spawn; spawn left at {}", spawn);
                return false;
            }
            BlockPos hold = found.getFirst();
            if (exactlyAt(spawn.getX(), spawn.getZ(), hold.getX(), hold.getZ()) && standable(level, spawn.getX(), spawn.getY() - 1, spawn.getZ())
                    && !oceanBetween(level, spawn.getX(), spawn.getZ(), hold.getX(), hold.getZ())) {
                WorldRegen.LOG.info("[WorldRegen] spawn already exactly {} blocks from the stronghold at {}", DISTANCE, hold);
                return true;
            }

            // Pick the exact 1000-block point that is solid land and closest to the current spawn.
            List<int[]> candidates = exactCirclePoints(DISTANCE);
            candidates.sort(Comparator.comparingDouble(c -> {
                double x = hold.getX() + c[0] - spawn.getX(), z = hold.getZ() + c[1] - spawn.getZ();
                return x * x + z * z;
            }));
            for (int[] c : candidates) {
                int x = hold.getX() + c[0];
                int z = hold.getZ() + c[1];
                if (oceanBetween(level, x, z, hold.getX(), hold.getZ())) continue;   // no swimming to the portal
                // Generate the chunk first, otherwise the heightmap is empty and every candidate looks unusable.
                level.getChunkSource().getChunk(x >> 4, z >> 4, ChunkStatus.FULL, true);
                int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);   // first free block above the ground
                if (!standable(level, x, y - 1, z)) continue;
                BlockPos target = new BlockPos(x, y, z);
                level.setRespawnData(LevelData.RespawnData.of(Level.OVERWORLD, target, 0.0F, 0.0F));
                WorldRegen.LOG.info("[WorldRegen] spawn set to {} (exactly {} blocks from the stronghold at {})",
                        target, DISTANCE, hold);
                return true;
            }
            WorldRegen.LOG.error("[WorldRegen] no land without an ocean on the way, exactly {} blocks from the stronghold at {}; spawn left at {}",
                    DISTANCE, hold, spawn);
            return false;
        } catch (RuntimeException e) {
            WorldRegen.LOG.error("[WorldRegen] spawn placement failed; spawn left unchanged", e);
            return false;
        }
    }
}
