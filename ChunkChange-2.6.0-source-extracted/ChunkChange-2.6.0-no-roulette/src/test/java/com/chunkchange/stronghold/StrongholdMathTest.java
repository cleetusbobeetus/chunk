package com.chunkchange.stronghold;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class StrongholdMathTest {
    @Test
    void distanceRounds() {
        assertEquals(1243, Math.round(StrongholdMath.distance(0, 0, 1243, 0)));
        assertEquals(5, StrongholdMath.distance(1, 1, 4, 5), 1e-9);
    }

    @Test
    void arrowPointsRelativeToYaw() {
        // facing south (yaw 0): target south = ahead, east (+X) = left, west (-X) = right, north = behind
        assertEquals(0, StrongholdMath.relative(0, 0, 0, 0, 100), 1e-6);
        assertEquals(-90, StrongholdMath.relative(0, 0, 0, 100, 0), 1e-6);
        assertEquals(90, StrongholdMath.relative(0, 0, 0, -100, 0), 1e-6);
        assertEquals(180, Math.abs(StrongholdMath.relative(0, 0, 0, 0, -100)), 1e-6);
        // facing east (yaw -90): target east = ahead
        assertEquals(0, StrongholdMath.relative(0, 0, -90, 100, 0), 1e-6);
        // yaw values past 360 still wrap
        assertEquals(0, StrongholdMath.relative(0, 0, 720, 0, 100), 1e-6);
    }
}
