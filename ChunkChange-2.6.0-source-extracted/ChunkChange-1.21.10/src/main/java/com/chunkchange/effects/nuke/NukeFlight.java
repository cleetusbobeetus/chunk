package com.chunkchange.effects.nuke;

/**
 * Missile descent maths (pure Java, unit-tested). NukeStrike 1.2.0: the nuke always falls straight down,
 * accelerating from {@code startSpeed} by {@code acceleration} per tick up to {@code maxSpeed}.
 */
public final class NukeFlight {
    private final double total;
    private final double accel, max;
    private double speed;
    private double traveled;

    public NukeFlight(double total, double startSpeed, double acceleration, double maxSpeed) {
        this.total = total;
        this.speed = startSpeed;
        this.accel = acceleration;
        this.max = maxSpeed;
    }

    /** Speed for this tick (call once per tick, before {@link #advance}). */
    public double accelerate() {
        speed = Math.min(max, speed + accel);
        return speed;
    }

    /** True if moving {@code d} more blocks reaches (or passes) the target. */
    public boolean reaches(double d) { return traveled + d >= total; }

    public void advance() { traveled += speed; }

    public double speed() { return speed; }

    public double traveled() { return traveled; }

    /** 0 at launch, 1 at impact (boss bar, whistle pitch). */
    public double progress() { return Math.min(1.0, traveled / total); }

    /** Ticks until impact with no obstruction (for tests and the status line). */
    public static int ticksToImpact(double total, double startSpeed, double acceleration, double maxSpeed) {
        NukeFlight f = new NukeFlight(total, startSpeed, acceleration, maxSpeed);
        for (int t = 1; t < 100_000; t++) {
            if (f.reaches(f.accelerate())) return t;
            f.advance();
        }
        return -1;
    }
}
