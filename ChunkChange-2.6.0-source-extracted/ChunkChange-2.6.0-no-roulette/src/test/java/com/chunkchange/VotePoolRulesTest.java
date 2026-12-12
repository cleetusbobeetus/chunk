package com.chunkchange;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** Glass panes and fences are never votable (owner, 2026-12-12); the "bad" picks stay magma, water and sponge. */
class VotePoolRulesTest {
    @Test
    void panesAndFencesAreOut() {
        for (String p : new String[]{"glass_pane", "red_stained_glass_pane", "oak_fence", "nether_brick_fence",
                "crimson_fence_gate", "bamboo_fence"}) {
            assertTrue(BlockVoteMatcher.isPaneOrFence(p), p);
        }
    }

    @Test
    void badButAllowedBlocksStayIn() {
        for (String p : new String[]{"magma_block", "water", "sponge", "wet_sponge", "glass", "oak_planks", "iron_bars"}) {
            assertFalse(BlockVoteMatcher.isPaneOrFence(p), p);
        }
    }
}
