package com.chunkchange;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** Chat text that is not a block vote stays out (perf audit 2026-12-19, simulated LIVE chat). */
class VoteMatcherTextTest {
    @Test
    void aWordInsideAnotherWordIsNotAMatch() {
        assertEquals(0.0, BlockVoteMatcher.tokenSim("rain", "brain", false));   // "make it rain" -> Brain Coral Block
        assertEquals(0.0, BlockVoteMatcher.tokenSim("rain", "brain", true));
        assertEquals(0.7, BlockVoteMatcher.tokenSim("stone", "cobblestone", false));   // compounds still match
        assertEquals(0.7, BlockVoteMatcher.tokenSim("stone", "blackstone", false));
        assertEquals(0.8, BlockVoteMatcher.tokenSim("glow", "glowstone", false));
        assertEquals(0.95, BlockVoteMatcher.tokenSim("planks", "plank", false));
        assertEquals(0.6, BlockVoteMatcher.tokenSim("diamnod", "diamond", true));      // typos still match
    }

    @Test
    void onlyBlockIsNotAVote() {
        assertTrue(BlockVoteMatcher.contentWords(List.of("blocks")).isEmpty());
        assertTrue(BlockVoteMatcher.contentWords(List.of("vote", "block")).isEmpty());
        assertEquals(List.of("gold", "block"), BlockVoteMatcher.contentWords(List.of("gold", "block")));
        assertEquals(List.of("stone"), BlockVoteMatcher.contentWords(List.of("vote", "for", "stone")));
    }

    @Test
    void chatCommandsAreCommands() {
        assertTrue(BlockVoteMatcher.isCommand("/pearl"));
        assertTrue(BlockVoteMatcher.isCommand("  !lava"));
        assertFalse(BlockVoteMatcher.isCommand("pearl"));
        assertFalse(BlockVoteMatcher.isCommand("diamond block"));
    }
}
