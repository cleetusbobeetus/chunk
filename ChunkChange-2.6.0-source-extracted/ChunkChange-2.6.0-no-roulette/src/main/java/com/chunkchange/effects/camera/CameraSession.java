package com.chunkchange.effects.camera;

import com.chunkchange.effects.EffectsConfig;
import com.chunkchange.effects.camera.CameraMath.Pose;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Display;
import net.minecraft.world.phys.Vec3;

import java.util.UUID;

/**
 * One player's cinematic (NukeStrike 1.2.0 behaviour): a chase view that follows the falling nuke from a fixed
 * angle; about one block above the player's head the normal first-person view comes back, so the explosion
 * is seen through their own eyes.
 * <p>
 * Spectator mode always shows the spectated entity's own eyes, so the offset chase view comes from an
 * invisible camera entity moved to the offset and rotated to look at the missile.
 */
public final class CameraSession {

    enum Phase { FOLLOW, ENDED }

    static final int ATTACH_DELAY_TICKS = 3;     // let the client receive the camera entity first
    static final int FOLLOW_TIMEOUT_TICKS = 60;  // missile vanished without release/cancel -> give the view back
    static final int MAX_SESSION_TICKS = 20 * 180;

    private final CameraDirector director;
    final UUID playerId;
    final ServerLevel level;
    private final EffectsConfig.Camera s;
    private final double[] side;
    final Display.ItemDisplay cam;

    Phase phase = Phase.FOLLOW;
    int age;
    boolean attached;
    private int lastFollowAge;
    private double lift;

    CameraSession(CameraDirector director, UUID playerId, ServerLevel level, EffectsConfig.Camera s, double[] side,
                  Display.ItemDisplay cam) {
        this.director = director;
        this.playerId = playerId;
        this.level = level;
        this.s = s;
        this.side = side;
        this.cam = cam;
    }

    /** Each flight tick, in the same tick the missile moves, so both interpolate identically on the client. */
    public void follow(Vec3 missileCenter, double modelLength) {
        if (phase != Phase.FOLLOW) return;
        lastFollowAge = age;
        double dist = CameraMath.safeDistance(s.distance, modelLength);
        Pose p = CameraMath.chase(missileCenter.x, missileCenter.y, missileCenter.z, side, dist, s.height + lift);
        int guard = 0;
        while (guard++ < 40 && blocked(p.x(), p.y(), p.z())) {   // never inside terrain: lift only upward
            lift += 1.0;
            p = CameraMath.chase(missileCenter.x, missileCenter.y, missileCenter.z, side, dist, s.height + lift);
        }
        cam.snapTo(p.x(), p.y(), p.z(), p.yaw(), p.pitch());
    }

    /** The missile is about a block above the player's head: hand the normal view back. */
    public void release() { director.end(this, CameraDirector.EndMode.FULL); }

    /** Emergency stop (nuke cancelled). */
    public void cancel() { director.end(this, CameraDirector.EndMode.FULL); }

    boolean followTimedOut() { return age - lastFollowAge > FOLLOW_TIMEOUT_TICKS; }

    private boolean blocked(double x, double y, double z) {
        BlockPos b = BlockPos.containing(x, y, z);
        if (b.getY() < level.getMinY() || b.getY() >= level.getMaxY() - 1) return false;
        if (!level.hasChunk(b.getX() >> 4, b.getZ() >> 4)) return false;
        for (int dy = -1; dy <= 1; dy++) if (level.getBlockState(b.offset(0, dy, 0)).blocksMotion()) return true;
        return false;
    }
}
