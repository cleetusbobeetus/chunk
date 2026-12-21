package com.worldregen;

import java.lang.reflect.Method;

/**
 * Ends the cutscenes of the add-on gift mods that have no "worldregen_fresh_run" entrypoint and no command that ends
 * them at any moment (owner, 2026-12-21):
 * <ul>
 *   <li>Twerk Wheel (twerkwheel): {@code TwerkWheel.stopAll(why)} ends every twerk, its song and its waiting line.</li>
 *   <li>Orbital Strike (orbitalstrike): {@code /orbitalstrike cancel} only works during the countdown, so a strike that has
 *       locked on is aborted through {@code Strike.abort(why, true)}: the player gets gravity, their camera and the
 *       normal screen back, and the strike stops erasing chunks before anyone moves to the new spawn.</li>
 * </ul>
 * Reflection, so WorldRegen does not depend on either mod; a mod that is not installed is skipped.
 */
final class AddonMods {
    private AddonMods() {}

    static final String TWERK = "dev.twerkwheel.TwerkWheel";
    static final String ORBITAL = "dev.orbitalstrike.OrbitalStrike";

    /** Ends both mods' cutscenes for a new run. @return how many of the two mods were told (installed ones). */
    static int endForNewRun(String why) {
        int told = 0;
        Class<?> twerk = find(TWERK);
        if (twerk != null) {
            told++;
            try {
                twerk.getMethod("stopAll", String.class).invoke(null, why);
            } catch (Throwable t) {
                WorldRegen.LOG.warn("[WorldRegen] Twerk Wheel could not be stopped for the new run", t);
            }
        }
        Class<?> orbital = find(ORBITAL);
        if (orbital != null) {
            told++;
            try {
                Object strike = orbital.getMethod("active").invoke(null);
                if (strike != null) {
                    Method abort = strike.getClass().getDeclaredMethod("abort", String.class, boolean.class);
                    abort.setAccessible(true);
                    abort.invoke(strike, why, true);
                    WorldRegen.LOG.info("[WorldRegen] the orbital strike in progress was ended for the new run");
                }
            } catch (Throwable t) {
                WorldRegen.LOG.warn("[WorldRegen] Orbital Strike could not be ended for the new run", t);
            }
        }
        return told;
    }

    private static Class<?> find(String name) {
        try {
            return Class.forName(name, true, AddonMods.class.getClassLoader());
        } catch (Throwable t) {
            return null;
        }
    }
}
