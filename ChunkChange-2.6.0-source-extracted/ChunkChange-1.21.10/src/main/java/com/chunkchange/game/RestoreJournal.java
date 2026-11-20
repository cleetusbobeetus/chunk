package com.chunkchange.game;

import com.chunkchange.ChunkChange;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

/**
 * Crash recovery for temporary structures (jail cages, chunk prisons).
 * Every structure's original blocks are written to config/chunkchange-restore.json BEFORE it is built
 * and removed after it is taken down. If the server crashes in between, the next start restores them.
 */
public final class RestoreJournal {
    private static final Gson GSON = new GsonBuilder().create();
    private static final Map<String, JsonObject> open = new LinkedHashMap<>();

    private RestoreJournal() {}

    private static Path path() {
        return FabricLoader.getInstance().getConfigDir().resolve("chunkchange-restore.json");
    }

    /** Record the original blocks of a structure about to be built. */
    public static synchronized void begin(String id, ServerLevel level, Map<BlockPos, BlockState> saved) {
        JsonObject o = new JsonObject();
        o.addProperty("dimension", level.dimension().location().toString());
        JsonArray blocks = new JsonArray();
        for (Map.Entry<BlockPos, BlockState> e : saved.entrySet()) {
            Optional<JsonElement> st = BlockState.CODEC.encodeStart(JsonOps.INSTANCE, e.getValue()).result();
            if (st.isEmpty()) continue;
            JsonObject b = new JsonObject();
            b.addProperty("p", e.getKey().asLong());
            b.add("s", st.get());
            blocks.add(b);
        }
        o.add("blocks", blocks);
        open.put(id, o);
        flush();
    }

    public static synchronized void end(String id) {
        if (open.remove(id) != null) flush();
    }

    private static void flush() {
        try {
            Path p = path();
            if (open.isEmpty()) {
                Files.deleteIfExists(p);
                return;
            }
            JsonObject root = new JsonObject();
            for (Map.Entry<String, JsonObject> e : open.entrySet()) root.add(e.getKey(), e.getValue());
            Files.createDirectories(p.getParent());
            Path tmp = p.resolveSibling("chunkchange-restore.json.tmp");
            Files.writeString(tmp, GSON.toJson(root), StandardCharsets.UTF_8);
            Files.move(tmp, p, StandardCopyOption.REPLACE_EXISTING);
        } catch (Exception e) {
            ChunkChange.LOG.error("[ChunkChange] Could not write restore journal: {}", e.toString());
        }
    }

    /** Called on server start: restore anything left over from a crash. */
    public static synchronized void recover(MinecraftServer server) {
        open.clear();
        Path p = path();
        if (!Files.exists(p)) return;
        int restored = 0, structures = 0;
        try {
            JsonObject root = JsonParser.parseString(Files.readString(p, StandardCharsets.UTF_8)).getAsJsonObject();
            for (Map.Entry<String, JsonElement> s : root.entrySet()) {
                JsonObject o = s.getValue().getAsJsonObject();
                ResourceKey<Level> key = ResourceKey.create(Registries.DIMENSION,
                        ResourceLocation.parse(o.get("dimension").getAsString()));
                ServerLevel level = server.getLevel(key);
                if (level == null) continue;
                structures++;
                for (JsonElement el : o.getAsJsonArray("blocks")) {
                    JsonObject b = el.getAsJsonObject();
                    Optional<BlockState> st = BlockState.CODEC.parse(JsonOps.INSTANCE, b.get("s")).result();
                    if (st.isEmpty()) continue;
                    level.setBlock(BlockPos.of(b.get("p").getAsLong()), st.get(), 2);
                    restored++;
                }
            }
            ChunkChange.LOG.warn("[ChunkChange] Crash recovery: restored {} blocks from {} temporary structures", restored, structures);
            Files.move(p, p.resolveSibling("chunkchange-restore.json.recovered"), StandardCopyOption.REPLACE_EXISTING);
        } catch (Exception e) {
            ChunkChange.LOG.error("[ChunkChange] Crash recovery failed ({}); the journal was kept for inspection", e.toString());
        }
    }
}
