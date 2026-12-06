package com.chunkchange.effects.nuke;

import com.chunkchange.effects.TickBudget;
import com.chunkchange.effects.terrain.TerrainEditor;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * NukeStrike's crater, carved over many ticks centre-outward: bowl down to the world floor, scorched lining,
 * optional lava core, then a scorched/burning rim. All changes go through {@link TerrainEditor}.
 */
final class CraterCarver {
    private enum Phase { CRATER, RIM, DONE }

    private static final BlockState[] INNER = weighted(
            Blocks.BLACKSTONE, 30, Blocks.BASALT, 25, Blocks.MAGMA_BLOCK, 20,
            Blocks.COAL_BLOCK, 10, Blocks.OBSIDIAN, 8, Blocks.NETHERRACK, 7);
    private static final BlockState[] OUTER = weighted(
            Blocks.COARSE_DIRT, 30, Blocks.BLACKSTONE, 20, Blocks.BASALT, 15,
            Blocks.GRAVEL, 15, Blocks.NETHERRACK, 10, Blocks.MAGMA_BLOCK, 10);
    private static final BlockState AIR = Blocks.AIR.defaultBlockState();
    private static final BlockState FIRE = Blocks.FIRE.defaultBlockState();
    private static final BlockState LAVA = Blocks.LAVA.defaultBlockState();

    private final TerrainEditor ed;
    private final ServerLevel w;
    private final NukeSettings s;
    private final int cx, cy, cz, bottom, maxY;
    private final Random rnd;
    private final CraterPlan plan;
    private final BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();

    private Phase phase = Phase.CRATER;
    private int colIndex, rimIndex;
    private CraterPlan.Column cur;
    private int curX, curZ, curY, curFloor;
    int skippedColumns;

    CraterCarver(TerrainEditor ed, int cx, int cy, int cz, NukeSettings s, Random rnd) {
        this.ed = ed;
        this.w = ed.level();
        this.s = s;
        this.cx = cx;
        this.cy = cy;
        this.cz = cz;
        this.rnd = rnd;
        this.bottom = w.getMinY();
        this.maxY = w.getMaxY();
        this.plan = CraterPlan.of(s.radius(), rnd);
    }

    boolean done() { return phase == Phase.DONE || ed.isStopped(); }

    String progress() {
        int total = plan.crater.size() + plan.rim.size();
        int at = Math.min(total, colIndex + rimIndex);
        return phase == Phase.DONE ? "crater done" : "crater " + (100 * at / Math.max(1, total)) + "%";
    }

    /** Work until this tick's budget (shared with other effects) or this nuke's own speed limit is used. */
    void tick(TickBudget budget) {
        int ownCap = s.blocksPerTick();
        int start = ed.changed;
        int iterations = 0, maxIterations = ownCap * 6;
        while (phase != Phase.DONE && !ed.isStopped() && ed.changed - start < ownCap && iterations++ < maxIterations) {
            if (budget.exhausted()) break;
            if (phase == Phase.CRATER) {
                if (cur == null) {
                    if (colIndex >= plan.crater.size()) { phase = Phase.RIM; continue; }
                    if (!startColumn(plan.crater.get(colIndex++))) continue;
                }
                if (curY >= curFloor) {
                    BlockState b = w.getBlockState(m.set(curX, curY, curZ));
                    if (!b.isAir() && breakable(b)) {
                        if (ed.set(curX, curY, curZ, AIR, budget, TerrainEditor.CARVE) == TerrainEditor.Result.NO_BUDGET) break;
                    }
                    curY--;
                } else {
                    finishColumn(budget);
                    cur = null;
                }
            } else {
                if (rimIndex >= plan.rim.size() || (!s.scorch() && !s.fire())) { phase = Phase.DONE; continue; }
                scorchRim(plan.rim.get(rimIndex++), budget);
            }
        }
        ed.endTick();
    }

    /** @return false to skip the column (unloaded chunk / protected area). */
    private boolean startColumn(CraterPlan.Column col) {
        int x = cx + col.dx(), z = cz + col.dz();
        if (ed.peek(x, cy, z) == null) { skippedColumns++; return false; }
        cur = col;
        curX = x;
        curZ = z;
        curFloor = CraterPlan.floorY(col.t(), cy, bottom, rnd.nextInt(3) - 1);
        curY = CraterPlan.topY(col.t(), cy, s.radius(), maxY);
        return true;
    }

    private boolean breakable(BlockState b) {
        return !b.is(Blocks.BEDROCK) && b.getDestroySpeed(w, m) >= 0;   // never bedrock, barriers, portals...
    }

    private void finishColumn(TickBudget budget) {
        if (s.lavaCore() && cur.t() < 0.12) {
            for (int y = bottom; y <= bottom + 4; y++) {
                if (w.getBlockState(m.set(curX, y, curZ)).isAir()) ed.set(curX, y, curZ, LAVA, budget, TerrainEditor.CARVE_STATIC);
            }
            return;
        }
        if (s.scorch() && curFloor - 1 >= bottom) {
            BlockState lining = w.getBlockState(m.set(curX, curFloor - 1, curZ));
            if (!lining.isAir() && breakable(lining)) {
                ed.set(curX, curFloor - 1, curZ, INNER[rnd.nextInt(INNER.length)], budget, TerrainEditor.CARVE);
                if (s.fire() && rnd.nextDouble() < 0.06 && w.getBlockState(m.set(curX, curFloor, curZ)).isAir()) {
                    ed.set(curX, curFloor, curZ, FIRE, budget, TerrainEditor.DECORATE);
                }
            }
        }
    }

    private void scorchRim(CraterPlan.Column col, TickBudget budget) {
        int x = cx + col.dx(), z = cz + col.dz();
        if (ed.peek(x, cy, z) == null) return;
        double p = Math.max(0, 1 - col.t());            // strongest right at the crater edge
        int y = w.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z) - 1;
        if (y < bottom) return;
        BlockState top = w.getBlockState(m.set(x, y, z));
        if (top.is(BlockTags.LEAVES)) {
            if (rnd.nextDouble() < p) ed.set(x, y, z, rnd.nextDouble() < 0.3 && s.fire() ? FIRE : AIR, budget, TerrainEditor.DECORATE);
            return;
        }
        if (!top.blocksMotion() || !top.getFluidState().isEmpty() || !breakable(top)) return;
        if (s.scorch() && rnd.nextDouble() < p * 0.85) ed.set(x, y, z, OUTER[rnd.nextInt(OUTER.length)], budget, TerrainEditor.CARVE);
        if (s.fire() && rnd.nextDouble() < p * 0.3) {
            BlockState above = w.getBlockState(m.set(x, y + 1, z));
            if (above.isAir() || (!above.blocksMotion() && above.getFluidState().isEmpty() && above.canBeReplaced())) {
                ed.set(x, y + 1, z, FIRE, budget, TerrainEditor.DECORATE);
            }
        }
    }

    private static BlockState[] weighted(Object... pairs) {
        List<BlockState> out = new ArrayList<>();
        for (int i = 0; i < pairs.length; i += 2) {
            BlockState st = ((Block) pairs[i]).defaultBlockState();
            for (int j = 0; j < (Integer) pairs[i + 1]; j++) out.add(st);
        }
        return out.toArray(new BlockState[0]);
    }
}
