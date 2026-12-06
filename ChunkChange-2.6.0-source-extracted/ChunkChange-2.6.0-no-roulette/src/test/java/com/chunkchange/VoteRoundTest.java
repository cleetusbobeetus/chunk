package com.chunkchange;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class VoteRoundTest {

    /** Ticks until the round resolves (or -1 if it never does within 10 minutes of ticks). */
    private static int ticksUntilResult(VoteRound<String> r, VoteRound.Result<String>[] out) {
        for (int t = 1; t <= 12_000; t++) {
            VoteRound.Result<String> res = r.tick();
            if (res != null) { out[0] = res; return t; }
        }
        return -1;
    }

    private static void roundResolvesOnTime(int seconds) {
        VoteRound<String> r = new VoteRound<>();
        assertTrue(r.start(seconds, 0));
        assertEquals(VoteRound.VoteOutcome.ACCEPTED, r.vote("a", "stone", 1));
        assertEquals(VoteRound.VoteOutcome.ACCEPTED, r.vote("b", "dirt", 1));
        assertEquals(VoteRound.VoteOutcome.ACCEPTED, r.vote("c", "dirt", 1));
        @SuppressWarnings("unchecked") VoteRound.Result<String>[] out = new VoteRound.Result[1];
        int ticks = ticksUntilResult(r, out);
        assertEquals(seconds * 20, ticks, "round of " + seconds + "s must end after exactly " + seconds * 20 + " ticks");
        assertEquals("dirt", out[0].winner());
        assertEquals(2, out[0].winnerVotes());
        assertEquals(3, out[0].totalVoters());
        assertEquals(1, out[0].round());
        // next round starts immediately (no intermission), with clean votes
        assertTrue(r.isVoting());
        assertEquals(2, r.roundNumber());
        assertEquals(0, r.voterCount());
        assertEquals(seconds * 20, r.ticksLeft());
    }

    @Test void round4s() { roundResolvesOnTime(4); }
    @Test void round10s() { roundResolvesOnTime(10); }
    @Test void round20s() { roundResolvesOnTime(20); }
    @Test void round30s() { roundResolvesOnTime(30); }

    @Test
    void durationsAreClampedTo4To30() {
        VoteRound<String> r = new VoteRound<>();
        r.start(1, 0);
        assertEquals(4, r.voteSeconds());
        r.stop();
        r.start(500, 0);
        assertEquals(30, r.voteSeconds());
    }

    @Test
    void noOverlappingRounds() {
        VoteRound<String> r = new VoteRound<>();
        assertTrue(r.start(10, 0));
        assertFalse(r.start(10, 0), "second start must be refused while running");
        r.stop();
        assertTrue(r.start(10, 0), "start works again after stop");
    }

    @Test
    void duplicateVotesRejectedCaseInsensitive() {
        VoteRound<String> r = new VoteRound<>();
        r.start(10, 0);
        assertEquals(VoteRound.VoteOutcome.ACCEPTED, r.vote("Zane", "stone", 1));
        assertEquals(VoteRound.VoteOutcome.DUPLICATE, r.vote("zane", "dirt", 1));
        assertEquals(VoteRound.VoteOutcome.DUPLICATE, r.vote(" ZANE ", "dirt", 5));
        assertEquals(1, r.voterCount());
        assertEquals("stone", r.leader());
    }

    @Test
    void votesOutsideRoundIgnored() {
        VoteRound<String> r = new VoteRound<>();
        assertEquals(VoteRound.VoteOutcome.NOT_VOTING, r.vote("a", "stone", 1));
        r.start(4, 3);
        for (int i = 0; i < 80; i++) r.tick();          // round 1 ends -> intermission
        assertEquals(VoteRound.Phase.INTERMISSION, r.phase());
        assertEquals(VoteRound.VoteOutcome.NOT_VOTING, r.vote("a", "stone", 1));
    }

    @Test
    void invalidVotesRejected() {
        VoteRound<String> r = new VoteRound<>();
        r.start(10, 0);
        assertEquals(VoteRound.VoteOutcome.INVALID, r.vote("", "stone", 1));
        assertEquals(VoteRound.VoteOutcome.INVALID, r.vote("a", null, 1));
        assertEquals(VoteRound.VoteOutcome.INVALID, r.vote("a", "stone", 0));
        assertEquals(0, r.voterCount());
    }

    @Test
    void weightedVotesCount() {
        VoteRound<String> r = new VoteRound<>();
        r.start(10, 0);
        r.vote("a", "stone", 1);
        r.vote("b", "stone", 1);
        r.vote("gifter", "gold", 5);
        assertEquals("gold", r.leader());
    }

    @Test
    void tieGoesToFirstOptionVoted() {
        VoteRound<String> r = new VoteRound<>();
        r.start(4, 0);
        r.vote("a", "stone", 1);
        r.vote("b", "dirt", 1);
        assertEquals("stone", r.leader());
        assertEquals("stone", r.endNow().winner());
    }

    @Test
    void emptyRoundHasNoWinnerAndContinues() {
        VoteRound<String> r = new VoteRound<>();
        r.start(4, 0);
        @SuppressWarnings("unchecked") VoteRound.Result<String>[] out = new VoteRound.Result[1];
        assertEquals(80, ticksUntilResult(r, out));
        assertNull(out[0].winner());
        assertTrue(r.isVoting());
    }

    @Test
    void intermissionThenNextRound() {
        VoteRound<String> r = new VoteRound<>();
        r.start(4, 2);
        for (int i = 0; i < 79; i++) assertNull(r.tick());
        assertNotNull(r.tick());                                   // tick 80: round 1 result
        assertEquals(VoteRound.Phase.INTERMISSION, r.phase());
        for (int i = 0; i < 39; i++) { r.tick(); assertEquals(VoteRound.Phase.INTERMISSION, r.phase()); }
        r.tick();                                                  // tick 40 of break
        assertEquals(VoteRound.Phase.VOTING, r.phase());
        assertEquals(2, r.roundNumber());
    }

    @Test
    void cancelDiscardsVotesAndRestartsTimer() {
        VoteRound<String> r = new VoteRound<>();
        r.start(10, 0);
        r.vote("a", "stone", 1);
        for (int i = 0; i < 100; i++) r.tick();
        assertTrue(r.cancelRound());
        assertEquals(0, r.voterCount());
        assertNull(r.leader());
        assertEquals(200, r.ticksLeft());
        assertEquals(VoteRound.VoteOutcome.ACCEPTED, r.vote("a", "dirt", 1), "voter can vote again after cancel");
    }

    @Test
    void stopAlwaysReturnsToIdleAndTickIsInert() {
        VoteRound<String> r = new VoteRound<>();
        r.start(4, 5);
        r.vote("a", "stone", 1);
        r.stop();
        assertEquals(VoteRound.Phase.IDLE, r.phase());
        for (int i = 0; i < 1000; i++) assertNull(r.tick(), "an idle round never produces results (no stale timers)");
        assertNull(r.endNow());
        assertFalse(r.cancelRound());
    }

    @Test
    void durationChangeAppliesFromNextRound() {
        VoteRound<String> r = new VoteRound<>();
        r.start(4, 0);
        r.setDurations(30, 0);
        @SuppressWarnings("unchecked") VoteRound.Result<String>[] out = new VoteRound.Result[1];
        assertEquals(80, ticksUntilResult(r, out), "current round keeps its 4s");
        assertEquals(600, r.ticksLeft(), "next round uses 30s");
    }

    @Test
    void longSessionNeverGetsStuck() {
        VoteRound<String> r = new VoteRound<>();
        r.start(4, 1);
        int results = 0;
        for (int t = 0; t < 20 * 60 * 60; t++) {               // one hour of ticks
            if (t % 7 == 0) r.vote("u" + (t % 50), (t % 3 == 0) ? "stone" : "dirt", 1);
            if (r.tick() != null) results++;
        }
        assertEquals(3600 / 5, results, "one result every 5s (4s vote + 1s break)");
    }

    @Test
    void pauseFreezesTimerButKeepsVotes() {
        VoteRound<String> r = new VoteRound<>();
        r.start(4, 0);
        for (int i = 0; i < 40; i++) r.tick();
        assertTrue(r.pause());
        assertFalse(r.pause());
        assertEquals(VoteRound.VoteOutcome.ACCEPTED, r.vote("a", "stone", 1));
        for (int i = 0; i < 1000; i++) assertNull(r.tick(), "paused round never resolves");
        assertEquals(40, r.ticksLeft());
        assertTrue(r.resume());
        VoteRound.Result<String> res = null;
        int t = 0;
        while (res == null) { res = r.tick(); t++; }
        assertEquals(40, t);
        assertEquals("stone", res.winner());
        r.pause();
        r.stop();
        assertFalse(r.isPaused(), "stop clears pause");
    }

    /** Minimum interval: 4 s rounds back to back for 10 minutes. */
    @Test
    void repeatedFourSecondRounds() {
        VoteRound<String> r = new VoteRound<>();
        r.start(4, 0);
        int results = 0;
        for (int t = 1; t <= 20 * 600; t++) {
            r.vote("viewer" + (t % 97), t % 2 == 0 ? "stone" : "dirt", 1);
            VoteRound.Result<String> res = r.tick();
            if (res != null) {
                results++;
                assertEquals(0, t % 80, "result only on 80-tick boundaries");
                assertNotNull(res.winner());
            }
        }
        assertEquals(150, results);
    }
}
