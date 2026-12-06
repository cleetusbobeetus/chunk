package com.chunkchange.effects;

/**
 * Work allowance shared by every effect during one server tick: a block-change count plus a wall-clock
 * deadline. Effects call {@link #take()} before each block change and stop for this tick when it says no.
 * Pure Java, unit-tested.
 */
public final class TickBudget {
    private int blocksLeft;
    private final long deadlineNanos;
    private final NanoClock clock;
    private int sinceCheck;
    private boolean timeUp;
    private int used;

    public interface NanoClock { long now(); }

    public TickBudget(int maxBlocks, double maxMillis, NanoClock clock) {
        this.blocksLeft = Math.max(0, maxBlocks);
        this.clock = clock;
        this.deadlineNanos = clock.now() + (long) (maxMillis * 1_000_000L);
    }

    public static TickBudget forTick(int maxBlocks, double maxMillis) {
        return new TickBudget(maxBlocks, maxMillis, System::nanoTime);
    }

    /** Reserve one block change. @return false when this tick's allowance is used up. */
    public boolean take() {
        if (timeUp || blocksLeft <= 0) return false;
        if (++sinceCheck >= 64) {
            sinceCheck = 0;
            if (clock.now() >= deadlineNanos) {
                timeUp = true;
                return false;
            }
        }
        blocksLeft--;
        used++;
        return true;
    }

    /** Cheap read-only probe (no reservation). */
    public boolean exhausted() {
        return timeUp || blocksLeft <= 0 || clock.now() >= deadlineNanos;
    }

    /** Block changes reserved so far this tick. */
    public int used() { return used; }

    public int blocksLeft() { return blocksLeft; }
}
