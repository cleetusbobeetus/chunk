package com.worldregen;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class RegenMathTest {
    private static long[] p(long x, long z) { return new long[]{x, z}; }

    @Test
    void picksFirstStrongholdFarFromEveryUsedOne() {
        List<long[]> holds = List.of(p(2000, 0), p(-1000, 1700), p(-1000, -1700), p(5000, 0));
        List<long[]> used = List.of(p(2000, 0));
        // (-1000, 1700) is ~3440 from the used one: far enough, and first in ring order.
        assertEquals(1, RegenMath.pickHold(holds, used, List.of()));
    }

    @Test
    void neverPicksUsedOrSkippedAndFallsBackToTheFarthest() {
        List<long[]> holds = List.of(p(0, 0), p(1000, 0), p(2000, 0));
        List<long[]> used = List.of(p(0, 0));
        // Nothing is 3000 away: take the farthest unused one that is not skipped.
        assertEquals(2, RegenMath.pickHold(holds, used, List.of()));
        assertEquals(1, RegenMath.pickHold(holds, used, List.of(p(2000, 0))));
        assertEquals(-1, RegenMath.pickHold(List.of(p(0, 0)), used, List.of()));
    }

    @Test
    void samplesAreExactlyOnTheCircleAndStartOutward() {
        List<int[]> s = RegenMath.sampleCircle(SpawnPlacer.DISTANCE, 3000, 0);
        assertFalse(s.isEmpty());
        for (int[] c : s) assertEquals((long) SpawnPlacer.DISTANCE * SpawnPlacer.DISTANCE, (long) c[0] * c[0] + (long) c[1] * c[1]);
        // The first sample points away from the world centre (+X for a stronghold at +3000, 0).
        assertTrue(s.get(0)[0] > 990, "first sample should be on the outward side");
        // No duplicates.
        List<String> seen = new ArrayList<>();
        for (int[] c : s) { String k = c[0] + "," + c[1]; assertFalse(seen.contains(k)); seen.add(k); }
    }

    @Test
    void nearestCheckRejectsSpotsCloserToAnotherStronghold() {
        List<long[]> holds = List.of(p(0, 0), p(1500, 0));
        assertTrue(RegenMath.isNearest(holds, p(0, 0), -1000, 0));
        assertFalse(RegenMath.isNearest(holds, p(0, 0), 1000, 0));   // 500 from the other one
    }
}
