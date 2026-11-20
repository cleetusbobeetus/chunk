package com.chunkchange.effects;

import java.util.ArrayList;
import java.util.List;

/**
 * config/chunkchange-effects.json. Plain Gson object (no Minecraft classes) so it is unit-testable.
 * {@link #validate()} clamps every value into a safe range and reports what it changed.
 */
public final class EffectsConfig {

    /** Engine-wide limits shared by every cinematic effect (nuke, and later meteor, black hole...). */
    public Global global = new Global();
    public Nuke nuke = new Nuke();

    public static final class Global {
        public boolean enabled = true;
        /** Cinematic effects running at the same time (missiles in the air + craters being dug). */
        public int maxActiveEffects = 2;
        /** Hard cap on block changes per server tick across ALL effects. */
        public int maxBlocksPerTick = 6000;
        /** Max milliseconds per tick the engine may spend changing blocks (protects TPS). */
        public double tickBudgetMs = 18.0;
        /** Never load chunks for an effect; columns in unloaded chunks are skipped. */
        public boolean skipUnloadedChunks = true;
        /** Respect ChunkChange's protected zones / border / dimension rules for every block change. */
        public boolean respectChunkChangeProtection = true;
        /** Record every changed block to config/chunkchange-effects/backups so it can be undone. */
        public boolean backupBeforeDestroy = true;
        /** Keep at most this many backups on disk (oldest deleted first). */
        public int keepBackups = 10;
        /** Refuse to start a destructive effect when backups already use more than this many MB. */
        public int maxBackupFolderMb = 512;
        /** Op level needed for /nuke (2 = same as /chunkchange). Console and command blocks always pass. */
        public int permissionLevel = 2;
        /** Op level needed for /nuke undo, /nuke reload and /nuke cancel. */
        public int adminPermissionLevel = 3;
        /** Multiplies every particle count (0.25 = lighter for weak PCs/clients, 1.0 = full). */
        public double particleDensity = 1.0;
    }

    public static final class Nuke {
        public boolean enabled = true;
        public int radius = 40;
        public int maxRadius = 150;
        /** Per-nuke dig speed (also limited by global.maxBlocksPerTick). */
        public int blocksPerTick = 5000;
        public int cooldownSeconds = 30;
        /** false = full cinematic and blast effects, but the terrain is left alone. */
        public boolean destroyBlocks = true;
        /** Leave chests, furnaces, signs... (anything with a block entity) untouched so contents can't be lost. */
        public boolean preserveBlockEntities = true;

        // missile
        public double missileScale = 1.6;
        public double fallHeight = 130;
        public double startSpeed = 0.6;
        public double acceleration = 0.09;
        public double maxSpeed = 5.0;

        // blast
        public boolean damageEntities = true;
        public double maxDamage = 400.0;
        public int debrisCount = 70;
        public boolean scorch = true;
        public boolean fire = true;
        public boolean lavaCore = true;
        public int cloudDurationTicks = 300;
        public double announceRadius = 400;
        public boolean bossBar = true;
        public float soundVolume = 1.0f;

        public Camera camera = new Camera();
    }

    public static final class Camera {
        public boolean enabled = true;
        /** Console / TikFinity / RNG triggers lock the TARGET player's camera. */
        public boolean consoleFollowsTarget = true;
        public double distance = 22;
        public double height = 6;
        /** First-person view returns when the nose is this many blocks above the target's feet (2.8 ~ 1 block over the head). */
        public double releaseHeight = 2.8;
        /** Let the player sneak to leave the cinematic early. */
        public boolean allowExit = false;
        /** If the blast removed the ground where the player stood, put them on solid ground nearby. */
        public boolean safeRestore = true;
    }

    public List<String> validate() {
        List<String> f = new ArrayList<>();
        if (global == null) { global = new Global(); f.add("global section missing - defaults used"); }
        if (nuke == null) { nuke = new Nuke(); f.add("nuke section missing - defaults used"); }
        if (nuke.camera == null) { nuke.camera = new Camera(); f.add("nuke.camera missing - defaults used"); }
        Global g = global;
        g.maxActiveEffects = clamp(f, "global.maxActiveEffects", g.maxActiveEffects, 1, 8);
        g.maxBlocksPerTick = clamp(f, "global.maxBlocksPerTick", g.maxBlocksPerTick, 100, 50000);
        g.tickBudgetMs = clamp(f, "global.tickBudgetMs", g.tickBudgetMs, 1, 40);
        g.keepBackups = clamp(f, "global.keepBackups", g.keepBackups, 1, 200);
        g.maxBackupFolderMb = clamp(f, "global.maxBackupFolderMb", g.maxBackupFolderMb, 16, 100000);
        g.permissionLevel = clamp(f, "global.permissionLevel", g.permissionLevel, 0, 4);
        g.adminPermissionLevel = clamp(f, "global.adminPermissionLevel", g.adminPermissionLevel, 0, 4);
        g.particleDensity = clamp(f, "global.particleDensity", g.particleDensity, 0.05, 2.0);

        Nuke n = nuke;
        n.maxRadius = clamp(f, "nuke.maxRadius", n.maxRadius, 5, 200);
        n.radius = clamp(f, "nuke.radius", n.radius, 5, n.maxRadius);
        n.blocksPerTick = clamp(f, "nuke.blocksPerTick", n.blocksPerTick, 100, 50000);
        n.cooldownSeconds = clamp(f, "nuke.cooldownSeconds", n.cooldownSeconds, 0, 3600);
        n.missileScale = clamp(f, "nuke.missileScale", n.missileScale, 0.3, 5.0);
        n.fallHeight = clamp(f, "nuke.fallHeight", n.fallHeight, 30, 300);
        n.startSpeed = clamp(f, "nuke.startSpeed", n.startSpeed, 0.05, 5);
        n.acceleration = clamp(f, "nuke.acceleration", n.acceleration, 0, 2);
        n.maxSpeed = clamp(f, "nuke.maxSpeed", n.maxSpeed, 0.2, 10);
        n.maxDamage = clamp(f, "nuke.maxDamage", n.maxDamage, 0, 10000);
        n.debrisCount = clamp(f, "nuke.debrisCount", n.debrisCount, 0, 300);
        n.cloudDurationTicks = clamp(f, "nuke.cloudDurationTicks", n.cloudDurationTicks, 40, 1200);
        n.announceRadius = clamp(f, "nuke.announceRadius", n.announceRadius, 16, 4000);
        n.soundVolume = (float) clamp(f, "nuke.soundVolume", n.soundVolume, 0, 4);

        Camera c = n.camera;
        c.distance = clamp(f, "nuke.camera.distance", c.distance, 4, 100);
        c.height = clamp(f, "nuke.camera.height", c.height, -20, 60);
        c.releaseHeight = clamp(f, "nuke.camera.releaseHeight", c.releaseHeight, 0, 60);
        return f;
    }

    static int clamp(List<String> f, String k, int v, int lo, int hi) {
        int r = Math.max(lo, Math.min(hi, v));
        if (r != v) f.add(k + " " + v + " -> " + r);
        return r;
    }

    static double clamp(List<String> f, String k, double v, double lo, double hi) {
        double r = Double.isNaN(v) ? lo : Math.max(lo, Math.min(hi, v));
        if (r != v) f.add(k + " " + v + " -> " + r);
        return r;
    }
}
