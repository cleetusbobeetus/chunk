package com.chunkchange.game;

import com.chunkchange.ChunkChange;
import com.chunkchange.alert.AlertManager;
import com.chunkchange.alert.Attribution;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.server.level.ServerPlayer;

import java.util.Map;

/** The Jenny Companion add-on (jennycompanion), by reflection: a server without it has no "jenny" event. */
final class JennyHook {
    private static final String CLASS = "com.jennycompanion.JennyCompanion";

    private JennyHook() {}

    static boolean installed() {
        try {
            return FabricLoader.getInstance().isModLoaded("jennycompanion");
        } catch (Throwable t) {
            return false;   // unit tests run without the loader
        }
    }

    /** She follows this player and throws helpful potions; every call is one more Jenny with her own three minutes. @return null when it worked */
    static String start(ServerPlayer target, Map<String, String> p, String by) {
        Attribution a = AlertManager.get(p.get(Attribution.PARAM));
        String viewer = a != null ? a.shown(AlertManager.config().useDisplayName) : by == null ? "" : by;
        try {
            Object why = Class.forName(CLASS).getMethod("start", ServerPlayer.class, String.class).invoke(null, target, viewer);
            return why == null ? null : why.toString();
        } catch (Throwable t) {
            ChunkChange.LOG.error("[ChunkChange] Jenny hook failed", t);
            return "Jenny failed: " + t;
        }
    }

    static void stopAll(String why) {
        if (!installed()) return;
        try {
            Class.forName(CLASS).getMethod("stopAll", String.class).invoke(null, why);
        } catch (Throwable t) {
            ChunkChange.LOG.warn("[ChunkChange] Jenny stop failed", t);
        }
    }
}
