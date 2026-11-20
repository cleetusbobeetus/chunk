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
    public static boolean ttsEnabled() { return data.ttsEnabled; }
    public static void setTtsEnabled(boolean v) { data.ttsEnabled = v; save(); }
}
