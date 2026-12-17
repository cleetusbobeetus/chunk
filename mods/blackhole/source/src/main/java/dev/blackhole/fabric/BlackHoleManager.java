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
import net.minecraft.class_1937;
import net.minecraft.class_243;
import net.minecraft.class_2960;
import net.minecraft.class_3218;
import net.minecraft.class_3222;
import net.minecraft.class_5218;
import net.minecraft.class_5321;
import net.minecraft.class_7924;
import net.minecraft.server.MinecraftServer;

public class BlackHoleManager {
   private static final Map<class_5321<class_1937>, List<BlackHole>> HOLES = new HashMap<>();
   private static final Map<class_5321<class_1937>, Integer> LAST_ID = new HashMap<>();
   private static final Set<class_5321<class_1937>> SYNCED_NON_EMPTY = new HashSet<>();
   private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

   public static List<BlackHole> get(class_3218 level) {
      return HOLES.computeIfAbsent(level.method_27983(), k -> new ArrayList<>());
   }

   public static BlackHole create(class_3218 level, class_243 pos) {
      int id = LAST_ID.merge(level.method_27983(), 1, Integer::sum);
      BlackHole h = new BlackHole(id);
      h.pos = pos;
      get(level).add(h);
      return h;
   }

   public static void tick(MinecraftServer server) {
      BlackHoleDestroyer.startTick();

      for (class_3218 level : server.method_3738()) {
         List<BlackHole> list = HOLES.get(level.method_27983());
         if (list != null) {
            for (BlackHole h : new ArrayList<>(list)) {
               h.tick(level);
            }

            list.removeIf(BlackHole::expired);
         }

         sync(level);
      }

      BlackHoleBits.tick(server);
   }

   public static void sync(class_3218 level) {
      List<BlackHole> list = HOLES.get(level.method_27983());
      boolean any = list != null && !list.isEmpty();
      if (any || SYNCED_NON_EMPTY.remove(level.method_27983())) {
         if (any) {
            SYNCED_NON_EMPTY.add(level.method_27983());
         }

         Config c = Config.cache;
         List<SyncPayload.Hole> data = new ArrayList<>();
         if (any) {
            for (BlackHole h : list) {
               data.add(h.toSync());
            }
         }

         SyncPayload payload = new SyncPayload(c.pull, c.pullSpeed, c.damage, data);

         for (class_3222 p : level.method_18456()) {
            if (ServerPlayNetworking.canSend(p, SyncPayload.TYPE)) {
               ServerPlayNetworking.send(p, payload);
            }
         }
      }
   }

   private static Path file(MinecraftServer server) {
      return server.method_27050(class_5218.field_24188).resolve("data").resolve("blackhole.json");
   }

   public static void save(MinecraftServer server) {
      try {
         JsonObject root = new JsonObject();

         for (Entry<class_5321<class_1937>, List<BlackHole>> e : HOLES.entrySet()) {
            JsonObject w = new JsonObject();
            JsonArray arr = new JsonArray();

            for (BlackHole h : e.getValue()) {
               JsonObject o = new JsonObject();
               o.addProperty("X", h.pos.field_1352);
               o.addProperty("Y", h.pos.field_1351);
               o.addProperty("Z", h.pos.field_1350);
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
            root.add(e.getKey().method_29177().toString(), w);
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
            class_5321<class_1937> key = class_5321.method_29179(class_7924.field_41223, class_2960.method_60654(dim));
            JsonObject w = root.getAsJsonObject(dim);
            LAST_ID.put(key, w.get("LastId").getAsInt());
            List<BlackHole> list = HOLES.computeIfAbsent(key, k -> new ArrayList<>());

            for (JsonElement el : w.getAsJsonArray("BlackHoles")) {
               JsonObject o = el.getAsJsonObject();
               BlackHole h = new BlackHole(o.get("Id").getAsInt());
               h.pos = new class_243(o.get("X").getAsDouble(), o.get("Y").getAsDouble(), o.get("Z").getAsDouble());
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
