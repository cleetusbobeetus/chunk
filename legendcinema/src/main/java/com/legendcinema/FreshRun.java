package com.legendcinema;

/** WorldRegen's /l: movies end before the players move. Movies that carry a gift start again in the new run. */
public final class FreshRun implements Runnable {
    @Override public void run() { LegendCinema.freshRun(); }
}
