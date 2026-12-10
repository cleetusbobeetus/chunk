package com.worldregen;

import com.worldregen.mixin.EndDragonFightAccessor;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.boss.enderdragon.EndCrystal;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.TheEndPortalBlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.dimension.end.EndDragonFight;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.SpikeFeature;
import net.minecraft.world.level.levelgen.feature.configurations.SpikeConfiguration;
import net.minecraft.world.phys.AABB;

import java.util.ArrayList;
import java.util.List;

/**
 * Gives the End a brand-new dragon fight without restarting the server: the arena is loaded, the old dragon, crystals,
 * exit portal and egg are removed, the obsidian pillars and their crystals are rebuilt, and a fresh fight replaces the old
 * one (a new dragon appears when the first player arrives, exactly like a new world).
 *
 * Runs on the server thread, a few seconds after the overworld round starts, while everyone is in the overworld.
 */
public final class EndReset {
    /** Chunks around (0, 0) kept loaded while the arena is rebuilt: the same -8..8 area vanilla scans for portals. */
    static final int ARENA_CHUNKS = 8;
    /** Ticks to let the forced chunks and their entities load before the arena is changed. */
    static final int LOAD_TICKS = 100;
    /** Ticks the arena stays loaded afterwards, so the rebuilt pillars and crystals are saved. */
    static final int HOLD_TICKS = 200;

    private static int phase;   // 0 idle, 1 loading, 2 holding
    private static int ticks;

    private EndReset() {}

    /** Starts a reset (or restarts the countdown if one is already running). */
    public static void begin(MinecraftServer server) {
        ServerLevel end = server.getLevel(Level.END);
        if (end == null) return;
        force(end, true);
        phase = 1;
        ticks = LOAD_TICKS;
    }

    public static boolean busy() { return phase != 0; }

    public static void tick(MinecraftServer server) {
        if (phase == 0 || --ticks > 0) return;
        ServerLevel end = server.getLevel(Level.END);
        if (end == null) { phase = 0; return; }
        if (phase == 1) {
            try {
                rebuild(end);
                WorldRegen.LOG.info("[WorldRegen] the End has a fresh dragon fight");
            } catch (RuntimeException e) {
                WorldRegen.LOG.error("[WorldRegen] End reset failed; the End was left as it was", e);
            }
            phase = 2;
            ticks = HOLD_TICKS;
        } else {
            force(end, false);
            phase = 0;
        }
    }

    private static void force(ServerLevel end, boolean on) {
        for (int cx = -ARENA_CHUNKS; cx <= ARENA_CHUNKS; cx++) {
            for (int cz = -ARENA_CHUNKS; cz <= ARENA_CHUNKS; cz++) end.setChunkForced(cx, cz, on);
        }
    }

    static void rebuild(ServerLevel end) {
        // Take the old fight's boss bar off every screen; the old fight stops ticking once it is replaced.
        EndDragonFight old = end.getDragonFight();
        if (old != null) ((EndDragonFightAccessor) old).worldregen$dragonEvent().removeAllPlayers();

        // Old dragon(s) and crystals go; the pillars get new crystals below.
        List<Entity> gone = new ArrayList<>(end.getDragons());
        gone.addAll(end.getEntitiesOfClass(EndCrystal.class, new AABB(-130, end.getMinY(), -130, 130, end.getMaxY(), 130)));
        for (Entity e : gone) e.discard();

        // The new fight decides "already beaten" if ANY end portal or end gateway block exists in chunks -8..8
        // (vanilla's hasActiveExitPortal), and gateways stay behind after every kill. So the lit exit portal and every
        // gateway in that area go (the exit portal keeps its unlit bedrock frame), and so does the egg.
        List<BlockPos> portals = new ArrayList<>();
        for (int cx = -ARENA_CHUNKS; cx <= ARENA_CHUNKS; cx++) {
            for (int cz = -ARENA_CHUNKS; cz <= ARENA_CHUNKS; cz++) {
                LevelChunk chunk = end.getChunk(cx, cz);
                for (BlockEntity be : chunk.getBlockEntities().values()) {
                    if (be instanceof TheEndPortalBlockEntity) portals.add(be.getBlockPos());
                }
            }
        }
        for (BlockPos p : portals) end.setBlock(p, Blocks.AIR.defaultBlockState(), 3);
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int x = -4; x <= 4; x++) {
            for (int z = -4; z <= 4; z++) {
                for (int y = end.getMinY(); y < end.getMaxY(); y++) {
                    pos.set(x, y, z);
                    BlockState s = end.getBlockState(pos);
                    if (s.is(Blocks.DRAGON_EGG)) end.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
                }
            }
        }

        // Rebuild every obsidian pillar with its crystal (and cage), exactly as world generation places them.
        RandomSource random = RandomSource.create();
        for (SpikeFeature.EndSpike spike : SpikeFeature.getSpikesForLevel(end)) {
            Feature.END_SPIKE.place(new SpikeConfiguration(false, List.of(spike), null), end,
                    end.getChunkSource().getGenerator(), random, new BlockPos(spike.getCenterX(), 45, spike.getCenterZ()));
        }

        // A fight that has never been won: it finds the unlit portal and spawns a new dragon when a player arrives.
        end.setDragonFight(new EndDragonFight(end, end.getSeed(), EndDragonFight.Data.DEFAULT));
    }
}
