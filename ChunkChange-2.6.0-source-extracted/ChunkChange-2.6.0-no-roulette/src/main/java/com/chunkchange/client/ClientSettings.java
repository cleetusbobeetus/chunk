package com.chunkchange.client;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/** Per-PC client preferences in config/chunkchange-client.json (never sent to the server). */
public final class ClientSettings {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    private static final class Data {
        boolean panelShown = true;   // local hide switch for the private panel (/ccpanel hide)
        boolean ttsEnabled = true;   // local TTS switch (/cctts off)
        // LIVE chat phone: offsets are fractions of screen height (auto-clamped inside the 9:16 crop), scale 0.5-1, rotation degrees
        float phoneOffsetX = 0.03f;
        float phoneOffsetY = 0f;
        float phoneScale = 1.0f;
        float phoneRotation = -1.5f;
        float phoneAnimIntensity = 1.0f;     // 0 = no sway/bob, 1 = default
        boolean phoneVibration = true;
        boolean phoneUpOnJoin = false;       // the LIVE chat phone starts put away; the toggle key pulls it out (owner, 2026-12-10)
        int phoneJoinFix = 0;               // 1 once phoneUpOnJoin was switched off for an older settings file
        float chatScale = 1.1f;             // comment text size on the phone
        int chatHistory = 50;               // messages kept (10-200)
        // top-centre objective tracker
        float trackerScale = 1.3f;
        int trackerOffsetY = 4;
        boolean trackerProgressBar = true;
        boolean missionsEnabled = true;     // stages after the stronghold (portal, End, dragon, victory)
        boolean milestoneAnimations = true;
        boolean milestoneSounds = true;
        boolean performanceMode = false;    // turns off sway, pulses, vibration and milestone animations
    }

    private static Data data = new Data();

    private ClientSettings() {}

    private static Path path() {
        return FabricLoader.getInstance().getConfigDir().resolve("chunkchange-client.json");
    }

    public static void load() {
        try {
            if (Files.exists(path())) {
                Data d = GSON.fromJson(Files.readString(path(), StandardCharsets.UTF_8), Data.class);
                if (d != null) data = d;
            }
            // Settings saved before 2026-12-10 had the phone out on join: put it away once; a later choice stays.
            if (data.phoneJoinFix < 1) { data.phoneUpOnJoin = false; data.phoneJoinFix = 1; }
        } catch (Exception e) {
            data = new Data();
        }
        save();
    }

    private static void save() {
        try {
            Files.createDirectories(path().getParent());
            Files.writeString(path(), GSON.toJson(data), StandardCharsets.UTF_8);
        } catch (Exception ignored) {
        }
    }

    public static boolean panelShown() { return data.panelShown; }
    public static void setPanelShown(boolean v) { data.panelShown = v; save(); }
    public static float phoneX() { return data.phoneOffsetX; }
    /** Up/down arrows move the arm and phone; -0.45 (high) to 0.45 (low), a share of the screen height. */
    public static float phoneY() { return Math.max(-0.45f, Math.min(0.45f, data.phoneOffsetY)); }
    public static void setPhoneY(float y, boolean persist) {
        data.phoneOffsetY = Math.max(-0.45f, Math.min(0.45f, y));
        if (persist) save();
    }
    public static float phoneScale() { return data.phoneScale <= 0 ? 1f : Math.min(data.phoneScale, 2f); }
    public static float phoneRotation() { return Math.max(-45f, Math.min(45f, data.phoneRotation)); }
    public static float phoneAnim() { return performanceMode() ? 0f : Math.max(0f, Math.min(2f, data.phoneAnimIntensity)); }
    public static boolean phoneUpOnJoin() { return data.phoneUpOnJoin; }
    public static boolean phoneVibration() { return data.phoneVibration && !performanceMode(); }
    public static float chatScale() { return Math.max(0.8f, Math.min(1.6f, data.chatScale)); }
    public static int chatHistory() { return Math.max(10, Math.min(200, data.chatHistory)); }
    public static float trackerScale() { return Math.max(0.6f, Math.min(2.5f, data.trackerScale)); }
    public static int trackerOffsetY() { return Math.max(0, Math.min(200, data.trackerOffsetY)); }
    public static boolean trackerProgressBar() { return data.trackerProgressBar; }
    public static boolean missionsEnabled() { return data.missionsEnabled; }
    public static boolean milestoneAnimations() { return data.milestoneAnimations && !performanceMode(); }
    public static boolean milestoneSounds() { return data.milestoneSounds; }
    public static boolean performanceMode() { return data.performanceMode; }
    public static boolean ttsEnabled() { return data.ttsEnabled; }
    public static void setTtsEnabled(boolean v) { data.ttsEnabled = v; save(); }
}
