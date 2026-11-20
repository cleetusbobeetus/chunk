package com.chunkchange.effects.fx;

import com.chunkchange.effects.EffectEngine;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/** Particles, sounds and titles shared by every effect. Everything is vanilla, so no client mod is needed. */
public final class Fx {
    private Fx() {}

    /** Particle count after the global density setting (never drops a requested particle to 0). */
    public static int scaled(int count) {
        if (count <= 0) return count;
        return Math.max(1, (int) Math.round(count * EffectEngine.config().global.particleDensity));
    }

    /** Long-range particles (visible far away like Bukkit's force=true). */
    public static void particles(ServerLevel level, ParticleOptions p, double x, double y, double z, int count,
                                 double dx, double dy, double dz, double speed) {
        level.sendParticles(p, true, false, x, y, z, scaled(count), dx, dy, dz, speed);
    }

    public static void particles(ServerLevel level, ParticleOptions p, Vec3 at, int count, double dx, double dy, double dz, double speed) {
        particles(level, p, at.x, at.y, at.z, count, dx, dy, dz, speed);
    }

    /** One directional particle: count 0 makes (dx,dy,dz) the velocity and {@code speed} its multiplier. */
    public static void directional(ServerLevel level, ParticleOptions p, Vec3 at, double vx, double vy, double vz, double speed) {
        level.sendParticles(p, true, false, at.x, at.y, at.z, 0, vx, vy, vz, speed);
    }

    public static DustParticleOptions dust(int rgb, float size) {
        return new DustParticleOptions(rgb, Math.max(0.01f, Math.min(4f, size)));
    }

    public static List<ServerPlayer> playersNear(ServerLevel level, Vec3 c, double radius) {
        double r2 = radius * radius;
        List<ServerPlayer> out = new ArrayList<>();
        for (ServerPlayer p : level.players()) if (p.position().distanceToSqr(c) <= r2) out.add(p);
        return out;
    }

    /** Sound played at the listener's own position (always audible, like the Paper plugin). */
    public static void sound(ServerPlayer p, SoundEvent s, float volume, float pitch) {
        float v = volume * EffectEngine.config().nuke.soundVolume;
        if (v > 0) p.playNotifySound(s, SoundSource.MASTER, v, pitch);
    }

    public static void sound(ServerPlayer p, Holder<SoundEvent> s, float volume, float pitch) {
        sound(p, s.value(), volume, pitch);
    }

    public static void title(ServerPlayer p, Component title, Component subtitle, int in, int stay, int out) {
        p.connection.send(new ClientboundSetTitlesAnimationPacket(in, stay, out));
        p.connection.send(new ClientboundSetSubtitleTextPacket(subtitle));
        p.connection.send(new ClientboundSetTitleTextPacket(title));
    }

    public static int rgb(int r, int g, int b) { return (r & 255) << 16 | (g & 255) << 8 | (b & 255); }

    public static int lerpRgb(int a, int b, double k) {
        k = Math.max(0, Math.min(1, k));
        int r = (int) (((a >> 16) & 255) + ((((b >> 16) & 255) - ((a >> 16) & 255)) * k));
        int g = (int) (((a >> 8) & 255) + ((((b >> 8) & 255) - ((a >> 8) & 255)) * k));
        int bl = (int) ((a & 255) + (((b & 255) - (a & 255)) * k));
        return rgb(r, g, bl);
    }
}
