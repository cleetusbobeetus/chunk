package dev.blackhole.fabric;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.Map.Entry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.Vec3;

public class BlackHoleManager {
   private static final Map<ResourceKey<Level>, List<BlackHole>> HOLES = new HashMap<>();
   private static final Map<ResourceKey<Level>, Integer> LAST_ID = new HashMap<>();
   private static final Set<ResourceKey<Level>> SYNCED_NON_EMPTY = new HashSet<>();
   private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

   public static List<BlackHole> get(ServerLevel level) {
      return HOLES.computeIfAbsent(level.dimension(), k -> new ArrayList<>());
   }

   public static BlackHole create(ServerLevel level, Vec3 pos) {
      int id = LAST_ID.merge(level.dimension(), 1, Integer::sum);
      BlackHole h = new BlackHole(id);
      h.pos = pos;
      get(level).add(h);
      return h;
   }

   public static void tick(MinecraftServer server) {
      for (ServerLevel level : server.getAllLevels()) {
         List<BlackHole> list = HOLES.get(level.dimension());
         if (list != null) {
            for (BlackHole h : new ArrayList<>(list)) {
               h.tick(level);
            }

            list.removeIf(BlackHole::expired);
         }

         sync(level);
      }
   }

   public static void sync(ServerLevel level) {
      List<BlackHole> list = HOLES.get(level.dimension());
      boolean any = list != null && !list.isEmpty();
      if (any || SYNCED_NON_EMPTY.remove(level.dimension())) {
         if (any) {
            SYNCED_NON_EMPTY.add(level.dimension());
         }

         Config c = Config.cache;
         List<SyncPayload.Hole> data = new ArrayList<>();
         if (any) {
            for (BlackHole h : list) {
               data.add(h.toSync());
            }
         }

         SyncPayload payload = new SyncPayload(c.pull, c.pullSpeed, c.damage, data);

         for (ServerPlayer p : level.players()) {
            if (ServerPlayNetworking.canSend(p, SyncPayload.TYPE)) {
               ServerPlayNetworking.send(p, payload);
            }
         }
      }
   }

   private static Path file(MinecraftServer server) {
      return server.getWorldPath(LevelResource.ROOT).resolve("data").resolve("blackhole.json");
   }

   public static void save(MinecraftServer server) {
      try {
         JsonObject root = new JsonObject();

         for (Entry<ResourceKey<Level>, List<BlackHole>> e : HOLES.entrySet()) {
            JsonObject w = new JsonObject();
            JsonArray arr = new JsonArray();

            for (BlackHole h : e.getValue()) {
               JsonObject o = new JsonObject();
               o.addProperty("X", h.pos.x);
               o.addProperty("Y", h.pos.y);
               o.addProperty("Z", h.pos.z);
               o.addProperty("Size", h.size);
               o.addProperty("Countdown", h.countdown);
               o.addProperty("Id", h.id);
               o.addProperty("Dormant", h.fed);
               o.addProperty("HuntAge", h.huntAge);
               if (h.huntTarget != null) {
                  o.addProperty("Target", h.huntTarget.toString());
               }

               o.addProperty("Waiting", h.waiting);
               o.addProperty("Rearmed", h.rearmed);
               o.addProperty("AwaitRespawn", h.awaitRespawn);
               o.addProperty("DormantAge", h.dormantAge);
               arr.add(o);
            }

            w.add("BlackHoles", arr);
            w.addProperty("LastId", LAST_ID.getOrDefault(e.getKey(), 0));
            root.add(e.getKey().location().toString(), w);
         }

         Files.createDirectories(file(server).getParent());
         Files.writeString(file(server), GSON.toJson(root));
      } catch (Exception var9) {
         BlackHoleMod.LOGGER.warn("[BlackHole] could not save black holes: " + var9);
      }
   }

   public static void load(MinecraftServer server) {
      HOLES.clear();
      LAST_ID.clear();
      SYNCED_NON_EMPTY.clear();

      try {
         if (!Files.exists(file(server))) {
            return;
         }

         JsonObject root = (JsonObject)GSON.fromJson(Files.readString(file(server)), JsonObject.class);

         for (String dim : root.keySet()) {
            ResourceKey<Level> key = ResourceKey.create(Registries.DIMENSION, ResourceLocation.parse(dim));
            JsonObject w = root.getAsJsonObject(dim);
            LAST_ID.put(key, w.get("LastId").getAsInt());
            List<BlackHole> list = HOLES.computeIfAbsent(key, k -> new ArrayList<>());

            for (JsonElement el : w.getAsJsonArray("BlackHoles")) {
               JsonObject o = el.getAsJsonObject();
               BlackHole h = new BlackHole(o.get("Id").getAsInt());
               h.pos = new Vec3(o.get("X").getAsDouble(), o.get("Y").getAsDouble(), o.get("Z").getAsDouble());
               h.size = o.get("Size").getAsFloat();
               h.countdown = o.get("Countdown").getAsInt();
               h.fed = o.has("Dormant") && o.get("Dormant").getAsBoolean();
               h.huntAge = o.has("HuntAge") ? o.get("HuntAge").getAsInt() : 0;
               if (o.has("Target")) {
                  h.huntTarget = UUID.fromString(o.get("Target").getAsString());
               }

               h.waiting = o.has("Waiting") && o.get("Waiting").getAsBoolean();
               h.rearmed = o.has("Rearmed") && o.get("Rearmed").getAsBoolean();
               h.awaitRespawn = o.has("AwaitRespawn") && o.get("AwaitRespawn").getAsBoolean();
               h.dormantAge = o.has("DormantAge") ? o.get("DormantAge").getAsInt() : 0;
               h.clampSize();
               list.add(h);
            }
         }
      } catch (Exception var11) {
         BlackHoleMod.LOGGER.warn("[BlackHole] could not load black holes: " + var11);
      }
   }
}
