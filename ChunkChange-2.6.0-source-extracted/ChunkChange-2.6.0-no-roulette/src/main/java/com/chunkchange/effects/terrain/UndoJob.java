package com.chunkchange.effects.terrain;

import com.chunkchange.ChunkChange;
import com.chunkchange.effects.TickBudget;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import net.minecraft.commands.arguments.blocks.BlockStateParser;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.GZIPInputStream;

/** Puts back every block a strike changed, from its backup file, spread over ticks with the shared budget. */
public final class UndoJob {
    private static final int FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS;

    private final BlockBackup.Info info;
    private final ServerLevel level;
    private final LongArrayList positions;
    private final List<BlockState> states;
    private final boolean complete;
    private int next;
    private int unknownStates;

    private UndoJob(BlockBackup.Info info, ServerLevel level, LongArrayList positions, List<BlockState> states,
                    boolean complete, int unknownStates) {
        this.info = info;
        this.level = level;
        this.positions = positions;
        this.states = states;
        this.complete = complete;
        this.unknownStates = unknownStates;
    }

    public static UndoJob open(MinecraftServer server, BlockBackup.Info info) throws IOException {
        LongArrayList pos = new LongArrayList();
        List<BlockState> st = new ArrayList<>();
        Map<String, BlockState> parsed = new HashMap<>();
        int[] unknown = {0};
        BackupCodec.Read r;
        try (InputStream in = new GZIPInputStream(Files.newInputStream(info.file()), 1 << 16)) {
            r = BackupCodec.read(in, (p, s) -> {
                BlockState state = parsed.computeIfAbsent(s, k -> {
                    try {
                        return BlockStateParser.parseForBlock(server.registryAccess().lookupOrThrow(Registries.BLOCK), k, false).blockState();
                    } catch (CommandSyntaxException e) {
                        return null;
                    }
                });
                if (state == null) { unknown[0]++; return; }
                pos.add(p.longValue());
                st.add(state);
            });
        } catch (java.io.EOFException truncatedHeader) {
            throw new IOException("backup is empty (the strike changed no blocks)");
        }
        ResourceKey<Level> key = ResourceKey.create(Registries.DIMENSION, ResourceLocation.parse(r.header().dimension()));
        ServerLevel level = server.getLevel(key);
        if (level == null) throw new IOException("dimension " + r.header().dimension() + " is not loaded");
        if (!r.complete()) ChunkChange.LOG.warn("[ChunkChange] Backup #{} was cut short (server crash during the strike); restoring the {} blocks it holds", info.strikeId(), r.entries());
        return new UndoJob(info, level, pos, st, r.complete(), unknown[0]);
    }

    public int total() { return positions.size(); }

    public String progress() { return "#" + info.strikeId() + " " + next + "/" + positions.size(); }

    /** @return false when finished. */
    public boolean tick(TickBudget budget) {
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
        while (next < positions.size()) {
            if (!budget.take()) return true;
            m.set(positions.getLong(next));
            BlockState want = states.get(next);
            next++;
            if (level.getBlockState(m) != want) level.setBlock(m, want, FLAGS);
        }
        try {
            BlockBackup.markUndone(info.file());
        } catch (IOException e) {
            ChunkChange.LOG.warn("[ChunkChange] Could not mark backup #{} as undone: {}", info.strikeId(), e.toString());
        }
        return false;
    }

    public String summary() {
        return "Undo of strike #" + info.strikeId() + " done: " + positions.size() + " blocks restored"
                + (complete ? "" : " (backup was cut short by a crash)")
                + (unknownStates > 0 ? ", " + unknownStates + " unknown block types skipped" : "");
    }
}
