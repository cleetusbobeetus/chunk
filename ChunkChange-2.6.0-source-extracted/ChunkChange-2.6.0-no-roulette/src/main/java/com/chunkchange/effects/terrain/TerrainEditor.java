package com.chunkchange.effects.terrain;

import com.chunkchange.ChunkChange;
import com.chunkchange.ChunkChangeManager;
import com.chunkchange.effects.EffectEngine;
import com.chunkchange.effects.EffectsConfig;
import com.chunkchange.effects.TickBudget;
import it.unimi.dsi.fastutil.longs.Long2BooleanOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.commands.arguments.blocks.BlockStateParser;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import java.io.IOException;

/**
 * The only way effects change blocks. Every change is:
 * <ol>
 *   <li>checked against ChunkChange protection (protected zones, border, dimension rules),</li>
 *   <li>skipped if the chunk isn't loaded (no surprise chunk loading = no lag spikes),</li>
 *   <li>counted against the shared per-tick budget (block count + milliseconds),</li>
 *   <li>backed up (original block written to disk BEFORE it is replaced) so /nuke undo can restore it.</li>
 * </ol>
 * If the backup can't be written, the editor stops changing blocks instead of making unrecoverable damage.
 */
public final class TerrainEditor implements AutoCloseable {

    /** No neighbour/shape updates, no drops, no container spill: fast and lag-free. */
    public static final int CARVE = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS
            | Block.UPDATE_SKIP_BLOCK_ENTITY_SIDEEFFECTS;
    /** Same, and the placed block doesn't run its own placement logic (static lava pool). */
    public static final int CARVE_STATIC = CARVE | Block.UPDATE_SKIP_ON_PLACE;
    /** Normal-ish placement for decoration that should behave naturally (fire burns out). */
    public static final int DECORATE = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;

    public enum Result { CHANGED, SAME, PROTECTED, UNLOADED, BLOCK_ENTITY, NO_BUDGET, STOPPED }

    private final ServerLevel level;
    private final long strikeId;
    private final String effect;
    private final EffectsConfig.Global g;
    private final boolean preserveBlockEntities;
    private final LongOpenHashSet recorded = new LongOpenHashSet();
    private final Long2BooleanOpenHashMap chunkAllowed = new Long2BooleanOpenHashMap();
    private BackupCodec.Writer backup;
    private boolean stopped;
    private final BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();

    public int changed, skippedProtected, skippedUnloaded, skippedBlockEntities;

    public TerrainEditor(ServerLevel level, long strikeId, String effect, EffectsConfig.Global g, boolean preserveBlockEntities) {
        this.level = level;
        this.strikeId = strikeId;
        this.effect = effect;
        this.g = g;
        this.preserveBlockEntities = preserveBlockEntities;
    }

    public ServerLevel level() { return level; }

    public boolean isLoaded(int x, int z) {
        return !g.skipUnloadedChunks || level.hasChunk(x >> 4, z >> 4);
    }

    private boolean allowed(int x, int z) {
        if (!g.respectChunkChangeProtection) return true;
        long key = ((long) (x >> 4) << 32) ^ ((z >> 4) & 0xffffffffL);
        if (chunkAllowed.containsKey(key)) return chunkAllowed.get(key);
        boolean ok = ChunkChangeManager.editableAt(level, cursor.set(x, 64, z));
        chunkAllowed.put(key, ok);
        return ok;
    }

    /** Current block, or null when the column is unloaded/protected (callers then skip it). */
    public BlockState peek(int x, int y, int z) {
        if (!isLoaded(x, z) || !allowed(x, z)) return null;
        return level.getBlockState(cursor.set(x, y, z));
    }

    public Result set(int x, int y, int z, BlockState state, TickBudget budget, int flags) {
        if (stopped) return Result.STOPPED;
        if (!isLoaded(x, z)) { skippedUnloaded++; return Result.UNLOADED; }
        if (!allowed(x, z)) { skippedProtected++; return Result.PROTECTED; }
        BlockPos pos = cursor.set(x, y, z);
        BlockState old = level.getBlockState(pos);
        if (old == state) return Result.SAME;
        // End portal frames and portal blocks are never cleared, by any effect (same rule as the chunk swaps)
        if (old.is(Blocks.END_PORTAL_FRAME) || old.is(Blocks.END_PORTAL)) { skippedProtected++; return Result.PROTECTED; }
        if (preserveBlockEntities && old.hasBlockEntity()) { skippedBlockEntities++; return Result.BLOCK_ENTITY; }
        if (!budget.take()) return Result.NO_BUDGET;
        if (g.backupBeforeDestroy && recorded.add(pos.asLong())) {
            try {
                if (backup == null) {
                    backup = BlockBackup.create(EffectEngine.dataDir().resolve("backups"), new BackupCodec.Header(
                            level.dimension().location().toString(), strikeId, effect, System.currentTimeMillis()));
                }
                backup.write(pos.asLong(), BlockStateParser.serialize(old));
            } catch (IOException e) {
                ChunkChange.LOG.error("[ChunkChange] Backup for {} #{} failed - stopping block changes so nothing unrecoverable happens", effect, strikeId, e);
                stopped = true;
                return Result.STOPPED;
            }
        }
        level.setBlock(pos, state, flags);
        changed++;
        return Result.CHANGED;
    }

    /** Call at the end of every tick that changed blocks: makes this tick's backup crash-safe. */
    public void endTick() {
        if (backup == null) return;
        try {
            backup.flush();
        } catch (IOException e) {
            ChunkChange.LOG.error("[ChunkChange] Backup flush failed for #{}", strikeId, e);
            stopped = true;
        }
    }

    public boolean isStopped() { return stopped; }

    public long backedUp() { return backup == null ? 0 : backup.written(); }

    @Override
    public void close() {
        if (backup == null) return;
        try {
            backup.finish();
            backup.close();
        } catch (IOException e) {
            ChunkChange.LOG.error("[ChunkChange] Could not close backup #{}", strikeId, e);
        }
        backup = null;
    }
}
