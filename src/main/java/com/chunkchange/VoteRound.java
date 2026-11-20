package com.chunkchange;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Pure (Minecraft-free) vote round state machine, driven by server ticks (20 per second).
 *
 * Lifecycle:  IDLE --start--> VOTING --timer/skip--> (result) --> INTERMISSION --> VOTING ...
 *             any --stop--> IDLE
 *
 * Guarantees:
 *  - only one round exists at a time (start() is refused while running -> no overlapping rounds)
 *  - each voter key counts once per round (duplicate votes are rejected, case-insensitive)
 *  - the timer always counts down and always resolves, so a round can never get stuck
 *  - ties go to the option that reached the top count first (stable, deterministic)
 *
 * @param <K> the thing being voted for (a Block in the mod, Strings in tests)
 */
public final class VoteRound<K> {

    public enum Phase { IDLE, VOTING, INTERMISSION }

    public enum VoteOutcome { ACCEPTED, NOT_VOTING, DUPLICATE, INVALID }

    /** Result of a finished round. winner is null when nobody voted. */
    public record Result<K>(int round, K winner, int winnerVotes, int totalVoters) {}

    public record Tally<K>(K key, int count) {}

    public static final int TICKS_PER_SECOND = 20;

    private Phase phase = Phase.IDLE;
    private boolean paused = false;
    private int ticksLeft = 0;
    private int roundNumber = 0;
    private int voteSeconds = ConfigData.DEFAULT_VOTE_SECONDS;
    private int intermissionSeconds = 0;

    private final Map<K, Integer> tallies = new LinkedHashMap<>();
    private final Set<String> voters = new HashSet<>();

    /** Durations are clamped and applied from the next round that starts. */
    public void setDurations(int voteSeconds, int intermissionSeconds) {
        this.voteSeconds = ConfigData.clampVoteSeconds(voteSeconds);
        this.intermissionSeconds = ConfigData.clampIntermission(intermissionSeconds);
    }

    /** @return false if a round is already running (prevents overlapping rounds). */
    public boolean start(int voteSeconds, int intermissionSeconds) {
        if (phase != Phase.IDLE) return false;
        setDurations(voteSeconds, intermissionSeconds);
        roundNumber = 0;
        beginRound();
        return true;
    }

    public void stop() {
        phase = Phase.IDLE;
        paused = false;
        ticksLeft = 0;
        tallies.clear();
        voters.clear();
    }

    /** Discards the current votes and restarts this round's timer. @return false if not voting. */
    public boolean cancelRound() {
        if (phase != Phase.VOTING) return false;
        tallies.clear();
        voters.clear();
        ticksLeft = voteSeconds * TICKS_PER_SECOND;
        return true;
    }

    public VoteOutcome vote(String voter, K key, int weight) {
        if (phase != Phase.VOTING) return VoteOutcome.NOT_VOTING;
        if (voter == null || voter.isBlank() || key == null || weight < 1) return VoteOutcome.INVALID;
        String id = voter.trim().toLowerCase(Locale.ROOT);
        if (!voters.add(id)) return VoteOutcome.DUPLICATE;
        tallies.merge(key, weight, Integer::sum);
        return VoteOutcome.ACCEPTED;
    }

    /** Has this voter already voted in the current round? */
    public boolean hasVoted(String voter) {
        return voter != null && voters.contains(voter.trim().toLowerCase(Locale.ROOT));
    }

    /** Advance one tick. @return the result when a voting round ends on this tick, else null. */
    /** Freeze the timer (votes are still accepted while paused). @return false if not running. */
    public boolean pause() {
        if (phase == Phase.IDLE || paused) return false;
        paused = true;
        return true;
    }

    public boolean resume() {
        if (!paused) return false;
        paused = false;
        return true;
    }

    public boolean isPaused() { return paused; }

    public Result<K> tick() {
        if (paused) return null;
        switch (phase) {
            case IDLE:
                return null;
            case INTERMISSION:
                if (--ticksLeft <= 0) beginRound();
                return null;
            case VOTING:
            default:
                if (--ticksLeft <= 0) return finishRound();
                return null;
        }
    }

    /** End the current voting round immediately. @return the result, or null if not voting. */
    public Result<K> endNow() {
        if (phase != Phase.VOTING) return null;
        return finishRound();
    }

    private void beginRound() {
        roundNumber++;
        phase = Phase.VOTING;
        ticksLeft = voteSeconds * TICKS_PER_SECOND;
        tallies.clear();
        voters.clear();
    }

    private Result<K> finishRound() {
        K winner = leader();
        int winnerVotes = winner == null ? 0 : tallies.get(winner);
        Result<K> result = new Result<>(roundNumber, winner, winnerVotes, voters.size());
        tallies.clear();
        voters.clear();
        if (intermissionSeconds > 0) {
            phase = Phase.INTERMISSION;
            ticksLeft = intermissionSeconds * TICKS_PER_SECOND;
        } else {
            beginRound();
        }
        return result;
    }

    public K leader() {
        K best = null;
        int bestCount = 0;
        for (Map.Entry<K, Integer> e : tallies.entrySet()) {
            if (e.getValue() > bestCount) { best = e.getKey(); bestCount = e.getValue(); }
        }
        return best;
    }

    public List<Tally<K>> top(int n) {
        List<Map.Entry<K, Integer>> sorted = new ArrayList<>(tallies.entrySet());
        sorted.sort((a, b) -> b.getValue() - a.getValue()); // List.sort is stable -> ties keep insertion order
        List<Tally<K>> out = new ArrayList<>();
        for (int i = 0; i < Math.min(n, sorted.size()); i++) {
            out.add(new Tally<>(sorted.get(i).getKey(), sorted.get(i).getValue()));
        }
        return out;
    }

    public Phase phase() { return phase; }
    public boolean isRunning() { return phase != Phase.IDLE; }
    public boolean isVoting() { return phase == Phase.VOTING; }
    public int ticksLeft() { return Math.max(0, ticksLeft); }
    public int roundNumber() { return roundNumber; }
    public int voterCount() { return voters.size(); }
    public int voteSeconds() { return voteSeconds; }
    public int intermissionSeconds() { return intermissionSeconds; }
}
