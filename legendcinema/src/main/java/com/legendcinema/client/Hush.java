package com.legendcinema.client;

import com.legendcinema.LegendCinema;
import com.legendcinema.mixin.SoundManagerAccess;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundSource;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;

/**
 * Only our own sound while a movie plays, and only the song while the player twerks (owner, 2026-12-24): the place the player stood in is not heard under it.
 * The game's sounds are turned down to nothing, never stopped or left out, so a loop (a cave, a record) is there again when the world comes back.
 */
public final class Hush {
    private static final double BACK = .5;      // seconds until the world is as loud as before
    private static MethodHandle twerk; private static double level = 1, last; private static boolean hushed;

    /** The Twerk Wheel mod is not ours to build: it tells whether the player is held in its scene. */
    static void find() {
        try { twerk = MethodHandles.publicLookup().findStatic(Class.forName("dev.twerkwheel.client.TwerkClient"), "locked", MethodType.methodType(boolean.class)); }
        catch (ClassNotFoundException e) { twerk = null; }
        catch (ReflectiveOperationException e) { twerk = null; LegendCinema.LOG.warn("[LegendCinema] this Twerk Wheel does not say when it plays: the game stays loud under it"); }
    }
    static boolean twerking() { if (twerk == null) return false; try { return (boolean) twerk.invokeExact(); } catch (Throwable e) { twerk = null; return false; } }

    /** Every frame and every tick (a minimised window draws nothing). */
    public static void frame() {
        double n = System.nanoTime() / 1e9, dt = Math.max(0, Math.min(.1, n - last)); last = n; boolean on = CineClient.playing() || twerking(); double was = level;
        level = on ? 0 : Math.min(1, level + dt / BACK); if (level == was && on == hushed) return;
        hushed = on; ((SoundManagerAccess) Minecraft.getInstance().getSoundManager()).legendcinema$engine().updateCategoryVolume(SoundSource.BLOCKS);      // it sets every sound again, whatever its source
    }
    /** How much of this sound is heard: 0 nothing .. 1 all of it. */
    public static float of(SoundInstance s) {
        if (level >= 1 && !CineClient.playing() && !twerking()) return 1;
        // a menu that is open still clicks; the chimes of our alerts are menu sounds too, and are quiet
        String mod = s.getLocation().getNamespace();
        if (mod.equals(LegendCinema.ID) || s.getSource() == SoundSource.UI && Minecraft.getInstance().screen != null || mod.equals("twerkwheel") && !CineClient.playing()) return 1;
        return CineClient.playing() || twerking() ? 0 : (float) level;
    }
}
