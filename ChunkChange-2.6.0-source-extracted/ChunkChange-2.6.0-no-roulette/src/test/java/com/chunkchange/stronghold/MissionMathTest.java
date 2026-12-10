package com.chunkchange.stronghold;

import org.junit.jupiter.api.Test;

import static com.chunkchange.stronghold.MissionMath.*;
import static org.junit.jupiter.api.Assertions.*;

class MissionMathTest {
    @Test
    void formatting() {
        assertEquals("1,038m", meters(1038));
        assertEquals("0m", meters(-5));
        assertEquals("+250m", delta(248));
        assertEquals("-100m", delta(-101));
        assertEquals("5:09", duration(309));
        assertEquals("2:05:09", duration(2 * 3600 + 309));
    }

    @Test
    void colourGradient() {
        assertEquals(0xFFFFFF, color(5000));
        assertEquals(0xFFE155, color(300));
        assertEquals(0x55FF6E, color(10));
        int mid = color(900);
        assertNotEquals(0xFFFFFF, mid);
        assertNotEquals(0xFFE155, mid);
    }

    @Test
    void overworldStagesFollowRealState() {
        assertEquals(LOCATE, overworldStage(false, false, -1));
        assertEquals(PORTAL_ROOM, overworldStage(true, false, -1));
        assertEquals(PORTAL_ROOM, overworldStage(true, true, -1));   // room not loaded -> no fake eye count
        assertEquals(ACTIVATE, overworldStage(true, true, 4));
        assertEquals(ENTER_END, overworldStage(true, true, 12));
    }

    @Test
    void endStages() {
        assertEquals(CRYSTALS, endStage(false, 3, HIDE));
        assertEquals(DRAGON, endStage(false, 0, CRYSTALS));
        assertEquals(VICTORY, endStage(true, 0, DRAGON));
        assertEquals(HIDE, endStage(true, 0, HIDE));                 // already-dead dragon: no fake victory
    }

    @Test
    void within5MetresOfTheStrongholdGoesToThePortalRoomStep() {
        assertFalse(MissionMath.reached(6, false));     // STRONGHOLD NEARBY
        assertTrue(MissionMath.reached(5, false));      // 5 m: FIND THE PORTAL ROOM
        assertTrue(MissionMath.reached(0.5, false));
        assertTrue(MissionMath.reached(30, true));      // walking around above it keeps the step
        assertFalse(MissionMath.reached(41, true));     // walked away: back to the arrow
        assertEquals(MissionMath.PORTAL_ROOM, MissionMath.overworldStage(MissionMath.reached(4, false), false, -1));
    }
}
