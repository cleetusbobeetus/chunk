package com.chunkchange;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.Block;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.SecureRandom;
import java.util.HexFormat;
import java.util.List;

/** Loads/saves config/chunkchange.json. All values are validated on load and on every change. */
public final class ChunkChangeConfig {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();

    private static ConfigData data = new ConfigData();

    private ChunkChangeConfig() {}

    public static ConfigData get() { return data; }

    private static Path path() {
        return FabricLoader.getInstance().getConfigDir().resolve("chunkchange.json");
    }

    /** Loads the file (creating it if missing), validates it and writes the repaired version back. */
    public static synchronized void load() {
        Path p = path();
        ConfigData loaded = null;
        if (Files.exists(p)) {
            try {
                loaded = GSON.fromJson(Files.readString(p, StandardCharsets.UTF_8), ConfigData.class);
            } catch (Exception e) {
                ChunkChange.LOG.error("[ChunkChange] config/chunkchange.json is invalid ({}). "
                        + "A backup was saved as chunkchange.json.broken and defaults are used.", e.getMessage());
                try {
                    Files.copy(p, p.resolveSibling("chunkchange.json.broken"), StandardCopyOption.REPLACE_EXISTING);
                } catch (IOException ignored) {
                }
            }
        }
        data = loaded != null ? loaded : new ConfigData();
        List<String> fixes = data.validate();
        for (String f : fixes) ChunkChange.LOG.warn("[ChunkChange] config corrected: {}", f);
        if (data.dashboardToken.isBlank()) {
            byte[] b = new byte[16];
            new SecureRandom().nextBytes(b);
            data.dashboardToken = HexFormat.of().formatHex(b);
        }
        save();
    }

    public static synchronized void save() {
        try {
            data.validate();
            Path p = path();
            Files.createDirectories(p.getParent());
            Path tmp = p.resolveSibling("chunkchange.json.tmp");
            Files.writeString(tmp, GSON.toJson(data), StandardCharsets.UTF_8);
            Files.move(tmp, p, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            ChunkChange.LOG.error("[ChunkChange] Could not save config: {}", e.toString());
        }
    }

    // ---- blacklist helpers ----
    public static String idOf(Block block) {
        return BuiltInRegistries.BLOCK.getKey(block).toString();
    }

    public static boolean isBlacklisted(Block block) {
        return data.blacklist.contains(idOf(block));
    }

    public static boolean blacklistAdd(Block block) {
        String id = idOf(block);
        if (data.blacklist.contains(id)) return false;
        data.blacklist.add(id);
        save();
        return true;
    }

    public static boolean blacklistRemove(Block block) {
        boolean removed = data.blacklist.remove(idOf(block));
        if (removed) save();
        return removed;
    }

    public static void blacklistClear() {
        data.blacklist.clear();
        save();
    }
}
