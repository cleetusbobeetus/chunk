package com.worldregen;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class SpawnPlacerTest {

    @Test
    void circlePointsAreExactlyOnTheCircle() {
        List<int[]> pts = SpawnPlacer.exactCirclePoints(SpawnPlacer.DISTANCE);
        assertFalse(pts.isEmpty(), "1000 has integer points on its circle (e.g. 600,800)");
        for (int[] p : pts) {
            assertEquals((long) SpawnPlacer.DISTANCE * SpawnPlacer.DISTANCE, (long) p[0] * p[0] + (long) p[1] * p[1]);
        }
        assertTrue(pts.stream().anyMatch(p -> p[0] == 600 && p[1] == 800));
    }

    @Test
    void exactlyAtChecksHorizontalDistance() {
        assertTrue(SpawnPlacer.exactlyAt(600, 800, 0, 0));
        assertTrue(SpawnPlacer.exactlyAt(1000, 0, 0, 0));
        assertFalse(SpawnPlacer.exactlyAt(1000, 1, 0, 0));
        assertFalse(SpawnPlacer.exactlyAt(10, 10, 0, 0));
    }
}
