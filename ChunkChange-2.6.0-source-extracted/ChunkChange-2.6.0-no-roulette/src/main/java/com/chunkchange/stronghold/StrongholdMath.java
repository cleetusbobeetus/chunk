package com.chunkchange.stronghold;

/** Pure maths for the stronghold pointer (unit-tested). Minecraft yaw: 0 = +Z (south), 90 = -X (west), clockwise. */
public final class StrongholdMath {
    private StrongholdMath() {}

    public static double distance(double px, double pz, double tx, double tz) {
        double dx = tx - px, dz = tz - pz;
        return Math.sqrt(dx * dx + dz * dz);
    }

    /** Yaw (degrees) a player would face to look straight at the target. */
    public static double targetYaw(double px, double pz, double tx, double tz) {
        return Math.toDegrees(Math.atan2(-(tx - px), tz - pz));
    }

    /** Arrow rotation in degrees, -180..180: 0 = straight ahead, positive = turn right (clockwise on screen). */
    public static double relative(double px, double pz, double playerYaw, double tx, double tz) {
        return wrap(targetYaw(px, pz, tx, tz) - playerYaw);
    }

    public static double wrap(double deg) {
        double d = deg % 360.0;
        if (d >= 180) d -= 360;
        if (d < -180) d += 360;
        return d;
    }
}
