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
    void killAndGroupEventsDoNotWait() {
        assertFalse(GameManager.needsLivingTarget("kill_player"));
        assertFalse(GameManager.needsLivingTarget("gravity_chaos"));   // disaster, who=all
        assertFalse(GameManager.needsLivingTarget("does_not_exist"));
        assertFalse(GameManager.needsLivingTarget(null));
    }
}
