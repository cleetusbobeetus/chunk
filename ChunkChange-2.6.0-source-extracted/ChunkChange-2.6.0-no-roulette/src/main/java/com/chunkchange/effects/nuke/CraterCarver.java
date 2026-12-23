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
 * optional lava core, then a scorched/burning rim, then rubble all over the land around it. All changes go through {@link TerrainEditor}.
 */
final class CraterCarver {
    private enum Phase { CRATER, RIM, RUBBLE, DONE }

    private static final BlockState[] INNER = weighted(
            Blocks.BLACKSTONE, 30, Blocks.BASALT, 25, Blocks.MAGMA_BLOCK, 20,
            Blocks.COAL_BLOCK, 10, Blocks.OBSIDIAN, 8, Blocks.NETHERRACK, 7);
    private static final BlockState[] OUTER = weighted(
            Blocks.COARSE_DIRT, 30, Blocks.BLACKSTONE, 20, Blocks.BASALT, 15,
            Blocks.GRAVEL, 15, Blocks.NETHERRACK, 10, Blocks.MAGMA_BLOCK, 10);
    private static final BlockState[] RUBBLE = weighted(
            Blocks.BLACKSTONE, 16, Blocks.COBBLED_DEEPSLATE, 14, Blocks.COBBLESTONE, 10, Blocks.BASALT, 10, Blocks.COARSE_DIRT, 10,
            Blocks.MAGMA_BLOCK, 9, Blocks.TUFF, 7, Blocks.NETHERRACK, 6, Blocks.COAL_BLOCK, 3,
            Blocks.BLACKSTONE_SLAB, 8, Blocks.COBBLED_DEEPSLATE_SLAB, 7, Blocks.COBBLESTONE_SLAB, 6);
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
    /** Pieces of the very ground the bomb tore up: half of the rubble is made of it. */
    private final List<BlockState> torn = new ArrayList<>();
    private int broken;
    private List<long[]> heaps;
    private int colIndex, rimIndex, fieldIndex, heapIndex;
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
        int total = plan.crater.size() + plan.rim.size() + plan.field.size();
        int at = Math.min(total, colIndex + rimIndex + fieldIndex);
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
                        if (++broken % 37 == 0 && torn.size() < 160 && b.isSolidRender() && !b.hasBlockEntity()) torn.add(b);
                        if (ed.set(curX, curY, curZ, AIR, budget, TerrainEditor.CARVE) == TerrainEditor.Result.NO_BUDGET) break;
                    }
                    curY--;
                } else {
                    finishColumn(budget);
                    cur = null;
                }
            } else if (phase == Phase.RIM) {
                if (rimIndex >= plan.rim.size() || (!s.scorch() && !s.fire())) { phase = Phase.RUBBLE; continue; }
                scorchRim(plan.rim.get(rimIndex++), budget);
            } else {
                if (heaps == null) planHeaps();
                if (fieldIndex < plan.field.size()) {          // loose blocks everywhere, thinning out
                    CraterPlan.Column c = plan.field.get(fieldIndex++);
                    if (rnd.nextDouble() < 0.26 * Math.pow(1 - c.t(), 1.4)) drop(cx + c.dx(), cz + c.dz(), budget);
                } else if (heapIndex < heaps.size()) {         // and heaps, the big ones near the edge
                    long[] h = heaps.get(heapIndex++);
                    heap((int) h[0], (int) h[1], h[2] / 10.0, budget);
                } else phase = Phase.DONE;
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

    // ------------------------------------------------------------------ rubble

    private void planHeaps() {
        heaps = new ArrayList<>();
        if (plan.field.isEmpty()) return;
        for (int i = 0, n = Math.max(6, s.radius() * 2); i < n; i++) {
            CraterPlan.Column c = plan.field.get((int) (plan.field.size() * Math.pow(rnd.nextDouble(), 1.7)));
            heaps.add(new long[]{cx + c.dx(), cz + c.dz(), Math.round(10 * (1.2 + 2.6 * (1 - c.t()) * rnd.nextDouble()))});
        }
    }

    /** A chunk of the ground has come down here: it breaks into a small burning heap. */
    void land(int x, int z, TickBudget budget) {
        if (ed.isStopped()) return;
        floats = true;
        heap(x, z, 1.1 + rnd.nextDouble() * 1.1, budget);
        floats = false;
    }
    private boolean floats;

    private void heap(int x, int z, double r, TickBudget budget) {
        int n = (int) Math.ceil(r);
        for (int dx = -n; dx <= n; dx++) for (int dz = -n; dz <= n; dz++) {
            double d = Math.sqrt(dx * dx + dz * dz) + rnd.nextDouble() * 0.7;
            for (int h = (int) Math.ceil((r - d) * 0.8); h > 0; h--) drop(x + dx, z + dz, budget);
        }
        if (s.fire()) burn(x, z, budget);
    }

    /** One block of rubble on top of whatever is there; at sea loose blocks sink to the bottom and the big chunks float. Never on a chest or where a player stands. */
    private void drop(int x, int z, TickBudget budget) {
        int y = surface(x, z);
        if (y == Integer.MIN_VALUE) return;
        BlockState st = !torn.isEmpty() && rnd.nextBoolean() ? torn.get(rnd.nextInt(torn.size())) : RUBBLE[rnd.nextInt(RUBBLE.length)];
        ed.set(x, y, z, st, budget, TerrainEditor.CARVE);
        if (s.fire() && rnd.nextDouble() < 0.07) burn(x, z, budget);
    }

    private void burn(int x, int z, TickBudget budget) {
        int y = surface(x, z);
        if (y != Integer.MIN_VALUE && w.getBlockState(m.set(x, y - 1, z)).isSolidRender() && w.getBlockState(m.set(x, y, z)).getFluidState().isEmpty()) ed.set(x, y, z, FIRE, budget, TerrainEditor.DECORATE);
    }

    /** The first free place on top of the ground (under leaves), or MIN_VALUE when nothing may lie there. */
    private int surface(int x, int z) {
        if (ed.peek(x, cy, z) == null) return Integer.MIN_VALUE;
        int y = w.getHeight(floats ? Heightmap.Types.MOTION_BLOCKING_NO_LEAVES : Heightmap.Types.OCEAN_FLOOR, x, z);
        if (y <= bottom || y >= maxY) return Integer.MIN_VALUE;
        BlockState at = w.getBlockState(m.set(x, y, z)), under = w.getBlockState(m.set(x, y - 1, z));
        if (at.is(Blocks.LAVA) || under.is(Blocks.LAVA) || !(at.isAir() || at.canBeReplaced())
                || !(under.blocksMotion() || floats && !under.getFluidState().isEmpty()) || under.hasBlockEntity() || under.is(BlockTags.LEAVES)) return Integer.MIN_VALUE;
        for (net.minecraft.server.level.ServerPlayer p : w.players())
            if (Math.abs(p.getX() - x - 0.5) < 1.6 && Math.abs(p.getZ() - z - 0.5) < 1.6 && Math.abs(p.getY() - y) < 4) return Integer.MIN_VALUE;
        return y;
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
