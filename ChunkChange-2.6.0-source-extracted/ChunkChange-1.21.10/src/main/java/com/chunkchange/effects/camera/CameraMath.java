package com.chunkchange.effects.camera;

/**
 * Pure camera geometry (no server calls; unit-tested). Ported unchanged from NukeStrike 1.1/1.2. Minecraft conventions: yaw 0 looks toward +Z and
 * increases clockwise (90 = -X); positive pitch looks down.
 */
public final class CameraMath {

    private CameraMath() {}

    /** A camera position plus the rotation that looks from it at a target. */
    public record Pose(double x, double y, double z, float yaw, float pitch) {}

    public static Pose lookAt(double x, double y, double z, double tx, double ty, double tz) {
        double dx = tx - x, dy = ty - y, dz = tz - z;
        double horiz = Math.sqrt(dx * dx + dz * dz);
        float yaw = (float) Math.toDegrees(Math.atan2(-dx, dz));
        float pitch = (float) -Math.toDegrees(Math.atan2(dy, Math.max(1e-6, horiz)));
        return new Pose(x, y, z, yaw, pitch);
    }

    /** Unit vector pointing where the camera looks for a given yaw/pitch. */
    public static double[] forward(float yaw, float pitch) {
        double y = Math.toRadians(yaw), p = Math.toRadians(pitch);
        return new double[]{-Math.sin(y) * Math.cos(p), -Math.sin(p), Math.cos(y) * Math.cos(p)};
    }

    /**
     * Horizontal unit direction from the missile's ground point toward where the camera should sit. Uses the
     * player's own side of the target so the view feels like "their" angle; falls back to behind their facing.
     */
    public static double[] sideOf(double targetX, double targetZ, double playerX, double playerZ, float playerYaw) {
        double dx = playerX - targetX, dz = playerZ - targetZ;
        double len = Math.sqrt(dx * dx + dz * dz);
        if (len < 2) {
            double y = Math.toRadians(playerYaw);
            dx = Math.sin(y); // opposite of forward (-sin, cos) -> behind the player
            dz = -Math.cos(y);
            len = 1;
        }
        return new double[]{dx / len, dz / len};
    }

    /** Never sit closer than the missile model allows (prevents near-plane clipping into it). */
    public static double safeDistance(double configured, double modelLength) {
        return Math.max(configured, modelLength * 0.8 + 3);
    }

    /** Chase pose: a fixed world-space offset from the missile's centre, so the view angle never changes. */
    public static Pose chase(double cx, double cy, double cz, double[] side, double distance, double height) {
        return lookAt(cx + side[0] * distance, cy + height, cz + side[1] * distance, cx, cy, cz);
    }

    /** Mirrors MushroomCloud's cap height so the explosion view can tilt up with the rising cloud. */
    public static double cloudCapHeight(int tick, int radius) {
        double height = Math.max(60, radius * 1.8);
        double p = Math.min(1.0, tick / 90.0);
        double e = 1 - Math.pow(1 - p, 3);
        return 8 + height * e;
    }

    /** Distance for the explosion view: far enough to frame the crater and the mushroom cloud. */
    public static double explosionDistance(double configured, int radius) {
        return Math.max(configured, radius * 1.5 + 20);
    }

    /**
     * NukeStrike 1.2.0 hands the first-person view back when the missile's nose is {@code releaseHeight} blocks
     * above the target's feet (2.8 = about one block over the head), looking one tick ahead so the switch
     * happens before the impact frame.
     */
    public static boolean shouldRelease(double noseY, double nextStep, double targetFeetY, double releaseHeight) {
        return noseY - nextStep - targetFeetY <= releaseHeight;
    }
}
