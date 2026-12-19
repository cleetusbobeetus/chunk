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
        for (String p : new String[]{"magma_block", "water", "sponge", "wet_sponge", "glass", "oak_planks", "oak_trapdoor", "oak_slab", "stone_stairs"}) {
            assertFalse(BlockVoteMatcher.isNeverSpawnable(p), p);
        }
    }

    /** Owner's blacklist (2026-12-13): nobody can type these into a chunk, whatever the server config says. */
    @Test
    void ownerBlacklistIsNeverSpawnable() {
        for (String id : ConfigData.DEFAULT_BLACKLIST) {
            assertTrue(BlockVoteMatcher.isNeverSpawnable(id.substring("minecraft:".length())), id);
        }
        for (String p : new String[]{"tuff_wall", "mud_brick_wall", "blackstone_wall", "waxed_oxidized_copper_bars",
                "weathered_lightning_rod", "lime_stained_glass_pane", "resin_clump"}) {
            assertTrue(BlockVoteMatcher.isNeverSpawnable(p), p);
        }
    }
}
