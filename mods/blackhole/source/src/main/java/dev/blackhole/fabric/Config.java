package dev.blackhole.fabric;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import java.nio.file.Files;
import java.nio.file.Path;
import net.fabricmc.loader.api.FabricLoader;

public class Config {
   public static final float DEFAULT_FOLLOW = 0.05F;
   public static final float DEFAULT_GROW = 5.78E-4F;
   public static final float DEFAULT_PULL = 0.125F;
   private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
   private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("blackhole.json");
   public static Config cache = new Config();
   public int limit = 0;
   public boolean follow = true;
   public float followSpeed = 0.05F;
   public boolean grow = true;
   public float growSpeed = 5.78E-4F;
   public boolean pull = true;
   public float pullSpeed = 0.125F;
   public boolean damage = true;
   public int killWithinSeconds = 15;
   public int huntFastSeconds = 0;
   public float huntGrowSpeed = 0.00696F;
   public double huntSpeed = 0.15;
   public double nearDistance = 48.0;
   public double pullMinRadius = 0.0;
   public float huntPullMax = 0.0F;
   public double huntPullStart = 0.35;
   public double huntPullRamp = 1.6;
   public double huntPullMaxSpeed = 3.0;

   public static void load() {
      try {
         if (Files.exists(FILE)) {
            cache = (Config)GSON.fromJson(Files.readString(FILE), Config.class);
         }

         if (cache == null) {
            cache = new Config();
         }
      } catch (Exception var1) {
         cache = new Config();
      }

      save();
   }

   public static void save() {
      try {
         Files.writeString(FILE, GSON.toJson(cache));
      } catch (Exception var1) {
      }
   }
}
