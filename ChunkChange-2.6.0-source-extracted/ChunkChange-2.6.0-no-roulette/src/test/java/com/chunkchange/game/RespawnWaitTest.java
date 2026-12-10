package com.chunkchange.game;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Which events wait for a dead target to respawn (classification only; the live gate needs a server). */
class RespawnWaitTest {

    @Test
    void targetedEventsAndNukeWaitForRespawn() {
        assertTrue(GameManager.needsLivingTarget("nuke"));
        assertTrue(GameManager.needsLivingTarget("god_kit"));
        assertTrue(GameManager.needsLivingTarget("cheap_kit"));
        assertTrue(GameManager.needsLivingTarget("tp_end"));
        assertTrue(GameManager.needsLivingTarget("tp_nether"));
        assertTrue(GameManager.needsLivingTarget("clear_inventory"));
    }

    @Test
    void disastersWaitForRespawn() {
        // A disaster needs a living target to run (run() fails "no living target player"): a gift during death waits.
        assertTrue(GameManager.needsLivingTarget("black_hole"));
        assertTrue(GameManager.needsLivingTarget("wither_storm"));
        assertTrue(GameManager.needsLivingTarget("gravity_chaos"));
        assertTrue(GameManager.needsLivingTarget("meteor_shower"));
    }

    @Test
    void killAndUnknownEventsDoNotWait() {
        assertFalse(GameManager.needsLivingTarget("kill_player"));
        assertFalse(GameManager.needsLivingTarget("does_not_exist"));
        assertFalse(GameManager.needsLivingTarget(null));
    }
}
