package dev.blackhole.fabric;

import com.mojang.brigadier.context.CommandContext;
import java.lang.reflect.Method;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.commands.CommandSourceStack;

final class ChunkChangeAlerts {
   private ChunkChangeAlerts() {
   }

   static void announce(CommandContext<CommandSourceStack> c, String viewer, int seconds) {
      if (FabricLoader.getInstance().isModLoaded("chunkchange")) {
         ClassLoader cl = ChunkChangeAlerts.class.getClassLoader();

         try {
            Class<?> argsC = Class.forName("com.chunkchange.alert.CommandArgs", true, cl);
            Object args = argsC.getMethod("parse", String.class).invoke(null, viewer);
            Class<?> cmdC = Class.forName("com.chunkchange.ChunkChangeCommand", true, cl);
            Method att = cmdC.getDeclaredMethod("attribution", CommandContext.class, argsC, String.class);
            att.setAccessible(true);
            Object attribution = att.invoke(null, c, args, "command:black_hole");
            Map<String, String> params = new LinkedHashMap<>((Map<? extends String, ? extends String>)argsC.getField("params").get(args));
            if (attribution != null) {
               Class<?> amC = Class.forName("com.chunkchange.alert.AlertManager", true, cl);
               Object cfg = amC.getMethod("config").invoke(null);
               boolean display = cfg.getClass().getField("useDisplayName").getBoolean(cfg);
               params.put("_att", Long.toString((Long)attribution.getClass().getMethod("id").invoke(attribution)));
               params.put("by", (String)attribution.getClass().getMethod("shown", boolean.class).invoke(attribution, display));
               amC.getMethod("onExecuted", String.class, Map.class, boolean.class, String.class, String.class)
                  .invoke(null, "black_hole", params, true, "", "command");
            }
         } catch (Throwable var15) {
            BlackHoleMod.LOGGER.warn("[BlackHole] could not show ChunkChange's popup: " + var15);
         }

         try {
            Class<?> gm = Class.forName("com.chunkchange.game.GameManager", true, cl);
            String label = "Black Hole";

            try {
               Object def = Class.forName("com.chunkchange.game.EventCatalog", true, cl).getMethod("get", String.class).invoke(null, "black_hole");
               if (def != null) {
                  label = (String)def.getClass().getMethod("label").invoke(def);
               }
            } catch (Throwable var13) {
            }

            Method warn = gm.getDeclaredMethod("warnAll", String.class, String.class);
            warn.setAccessible(true);
            warn.invoke(null, label.toUpperCase(Locale.ROOT), seconds + " seconds");
         } catch (Throwable var14) {
            BlackHoleMod.LOGGER.warn("[BlackHole] could not show ChunkChange's title: " + var14);
         }
      }
   }
}
