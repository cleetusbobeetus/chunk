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

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Keeps the overworld spawn exactly {@link #DISTANCE} blocks (horizontal, X/Z) from the nearest stronghold.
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

    /** True when the column under (x, y, z) is solid for 8 blocks: no air, water or lava that you would fall into. */
    static boolean supported(ServerLevel level, int x, int y, int z) {
        for (int k = 1; k <= 8; k++) {
            BlockState st = level.getBlockState(new BlockPos(x, y - k, z));
            if (st.isAir() || !st.getFluidState().isEmpty()) return false;
        }
        return true;
    }

    public static void apply(MinecraftServer server) {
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
                return;
            }
            BlockPos hold = found.getFirst();
            if (exactlyAt(spawn.getX(), spawn.getZ(), hold.getX(), hold.getZ()) && supported(level, spawn.getX(), spawn.getY(), spawn.getZ())) {
                WorldRegen.LOG.info("[WorldRegen] spawn already exactly {} blocks from the stronghold at {}", DISTANCE, hold);
                return;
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
                // Generate the chunk first, otherwise the heightmap is empty and every candidate looks unusable.
                level.getChunkSource().getChunk(x >> 4, z >> 4, ChunkStatus.FULL, true);
                int y = level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z);
                BlockPos ground = new BlockPos(x, y - 1, z);
                BlockState below = level.getBlockState(ground);
                if (!below.getFluidState().isEmpty() || below.isAir()) continue;
                if (!supported(level, x, y, z)) continue;
                BlockPos target = new BlockPos(x, y, z);
                level.setRespawnData(LevelData.RespawnData.of(Level.OVERWORLD, target, 0.0F, 0.0F));
                WorldRegen.LOG.info("[WorldRegen] spawn set to {} (exactly {} blocks from the stronghold at {})",
                        target, DISTANCE, hold);
                return;
            }
            WorldRegen.LOG.error("[WorldRegen] no land found exactly {} blocks from the stronghold at {}; spawn left at {}",
                    DISTANCE, hold, spawn);
        } catch (RuntimeException e) {
            WorldRegen.LOG.error("[WorldRegen] spawn placement failed; spawn left unchanged", e);
        }
    }
}
