package dev.blackhole.fabric;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.BoolArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import java.util.Arrays;
import java.util.List;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents.BeforeSave;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents.ServerStarted;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.class_124;
import net.minecraft.class_2168;
import net.minecraft.class_2170;
import net.minecraft.class_2186;
import net.minecraft.class_243;
import net.minecraft.class_2561;
import net.minecraft.class_3218;
import net.minecraft.class_3222;
import net.minecraft.class_4208;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class BlackHoleMod implements ModInitializer {
   public static final Logger LOGGER = LoggerFactory.getLogger("blackhole");

   public void onInitialize() {
      Config.load();
      PayloadTypeRegistry.playS2C().register(SyncPayload.TYPE, SyncPayload.CODEC);
      PayloadTypeRegistry.playS2C().register(BitsPayload.TYPE, BitsPayload.CODEC);
      CommandRegistrationCallback.EVENT.register((CommandRegistrationCallback)(d, ctx, env) -> register(d));
      ServerTickEvents.END_SERVER_TICK.register(BlackHoleManager::tick);
      ServerLifecycleEvents.SERVER_STARTED.register((ServerStarted)s -> {
         BlackHoleManager.load(s);
         checkChunkChangeHook();
      });
      ServerLifecycleEvents.BEFORE_SAVE.register((BeforeSave)(s, flush, force) -> BlackHoleManager.save(s));
      ServerLifecycleEvents.SERVER_STOPPING.register(BlackHoleManager::save);
   }

   private static void checkChunkChangeHook() {
      if (FabricLoader.getInstance().isModLoaded("chunkchange")) {
         try {
            Class<?> c = Class.forName("com.chunkchange.game.GameManager$BlackHole", true, BlackHoleMod.class.getClassLoader());
            boolean hooked = Arrays.stream(c.getDeclaredMethods()).anyMatch(m -> m.getName().contains("blackhole$spawn"))
               && Arrays.stream(c.getDeclaredMethods()).anyMatch(m -> m.getName().contains("blackhole$skipBuiltIn"));
            if (hooked) {
               LOGGER.info("[BlackHole] ChunkChange black_hole wheel outcome now spawns this mod's black hole.");
            } else {
               LOGGER.warn("[BlackHole] ChunkChange found but the GameManager$BlackHole hook was NOT applied; the wheel uses ChunkChange's own black hole.");
            }
         } catch (Throwable var2) {
            LOGGER.warn("[BlackHole] Could not check the ChunkChange hook: " + var2);
         }
      }
   }

   private static void register(CommandDispatcher<class_2168> d) {
      d.register(
         (LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)class_2170.method_9247(
                                       "blackhole"
                                    )
                                    .then(
                                       ((LiteralArgumentBuilder)((LiteralArgumentBuilder)class_2170.method_9247("spawn").requires(class_2170.method_71774(2)))
                                             .executes(c -> spawn(c, ((class_2168)c.getSource()).method_9207(), null)))
                                          .then(
                                             ((RequiredArgumentBuilder)class_2170.method_9244("player", class_2186.method_9305())
                                                   .executes(c -> spawn(c, class_2186.method_9315(c, "player"), null)))
                                                .then(
                                                   class_2170.method_9244("username", StringArgumentType.greedyString())
                                                      .executes(c -> spawn(c, class_2186.method_9315(c, "player"), StringArgumentType.getString(c, "username")))
                                                )
                                          )
                                    ))
                                 .then(
                                    ((LiteralArgumentBuilder)class_2170.method_9247("kill").requires(class_2170.method_71774(2))).executes(BlackHoleMod::kill)
                                 ))
                              .then(
                                 ((LiteralArgumentBuilder)class_2170.method_9247("size").requires(class_2170.method_71774(2)))
                                    .then(
                                       class_2170.method_9244("blocks", IntegerArgumentType.integer(1, 100000))
                                          .executes(
                                             c -> {
                                                List<BlackHole> list = BlackHoleManager.get(((class_2168)c.getSource()).method_9225());
                                                if (list.isEmpty()) {
                                                   return say(
                                                      c,
                                                      class_2561.method_48321("text.command.blackhole.kill.failure", "There are no black holes in this world"),
                                                      false
                                                   );
                                                } else {
                                                   int size = IntegerArgumentType.getInteger(c, "blocks");

                                                   for (BlackHole h : list) {
                                                      h.size = size;
                                                   }

                                                   BlackHoleManager.sync(((class_2168)c.getSource()).method_9225());
                                                   return say(
                                                      c,
                                                      class_2561.method_43470(
                                                         "Set "
                                                            + (list.size() == 1 ? "the black hole" : "all " + list.size() + " black holes")
                                                            + " to size "
                                                            + size
                                                            + " (it keeps growing from there)"
                                                      ),
                                                      true
                                                   );
                                                }
                                             }
                                          )
                                    )
                              ))
                           .then(
                              ((LiteralArgumentBuilder)class_2170.method_9247("pull").requires(class_2170.method_71774(2)))
                                 .then(
                                    class_2170.method_9244("pullSpeed", IntegerArgumentType.integer())
                                       .executes(
                                          c -> {
                                             float old = Config.cache.pullSpeed;
                                             Config.cache.pullSpeed = 0.125F * IntegerArgumentType.getInteger(c, "pullSpeed");
                                             Config.save();
                                             return say(
                                                c,
                                                class_2561.method_48322(
                                                   "text.command.blackhole.pullSpeed", "Changed pull speed from %s to %s", old, Config.cache.pullSpeed
                                                ),
                                                true
                                             );
                                          }
                                       )
                                 )
                           ))
                        .then(
                           ((LiteralArgumentBuilder)class_2170.method_9247("grow").requires(class_2170.method_71774(2)))
                              .then(
                                 class_2170.method_9244("growSpeed", IntegerArgumentType.integer())
                                    .executes(
                                       c -> {
                                          float old = Config.cache.growSpeed;
                                          Config.cache.growSpeed = 5.78E-4F * IntegerArgumentType.getInteger(c, "growSpeed");
                                          Config.save();
                                          return say(
                                             c,
                                             class_2561.method_48322(
                                                "text.command.blackhole.growSpeed", "Changed grow speed from %s to %s", old, Config.cache.growSpeed
                                             ),
                                             true
                                          );
                                       }
                                    )
                              )
                        ))
                     .then(
                        ((LiteralArgumentBuilder)class_2170.method_9247("follow").requires(class_2170.method_71774(2)))
                           .then(
                              class_2170.method_9244("followSpeed", IntegerArgumentType.integer())
                                 .executes(
                                    c -> {
                                       float old = Config.cache.followSpeed;
                                       Config.cache.followSpeed = 0.05F * IntegerArgumentType.getInteger(c, "followSpeed");
                                       Config.save();
                                       return say(
                                          c,
                                          class_2561.method_48322(
                                             "text.command.blackhole.followSpeed", "Changed following speed from %s to %s", old, Config.cache.followSpeed
                                          ),
                                          true
                                       );
                                    }
                                 )
                           )
                     ))
                  .then(
                     ((LiteralArgumentBuilder)class_2170.method_9247("damage").requires(class_2170.method_71774(2)))
                        .then(
                           class_2170.method_9244("damage", BoolArgumentType.bool())
                              .executes(
                                 c -> {
                                    Config.cache.damage = BoolArgumentType.getBool(c, "damage");
                                    Config.save();
                                    return say(
                                       c,
                                       Config.cache.damage
                                          ? class_2561.method_48321("text.command.blackhole.damage.enable", "Enabled damage")
                                          : class_2561.method_48321("text.command.blackhole.damage.disable", "Disabled damage"),
                                       true
                                    );
                                 }
                              )
                        )
                  ))
               .then(((LiteralArgumentBuilder)class_2170.method_9247("pause").requires(class_2170.method_71774(2))).executes(c -> setActive(c, false))))
            .then(((LiteralArgumentBuilder)class_2170.method_9247("resume").requires(class_2170.method_71774(2))).executes(c -> setActive(c, true)))
      );
   }

   private static int say(CommandContext<class_2168> c, class_2561 text, boolean ok) {
      ((class_2168)c.getSource()).method_45068(text.method_27661().method_27692(ok ? class_124.field_1060 : class_124.field_1061));
      return ok ? 1 : 0;
   }

   private static int spawn(CommandContext<class_2168> c, class_3222 player, String username) {
      String viewer = username == null ? "" : username.trim().replaceAll("\\s+", "_").replace("=", "");
      if (viewer.isEmpty()) {
         viewer = player.method_5477().getString();
      }

      class_3218 level = player.method_51469();
      class_243 at = player.method_73189();
      boolean dead = !player.method_5805();
      if (!dead && FabricLoader.getInstance().isModLoaded("chunkchange")) {
         try {
            class_2168 src = player.method_64396().method_9206(4);
            int r = ((class_2168)c.getSource()).method_9211().method_3734().method_9235().execute("chunkchange run black_hole " + viewer, src);
            if (r > 0) {
               return say(c, class_2561.method_43470("Ran ChunkChange black_hole on " + player.method_5477().getString()), true);
            }
         } catch (Exception var9) {
            LOGGER.warn("[BlackHole] chunkchange run black_hole failed, spawning directly: " + var9.getMessage());
         }

         at = class_243.method_24953(player.method_24515().method_10086(6));
      }

      if (dead && player.method_43122().isPresent()) {
         class_4208 gp = player.method_43122().get();
         class_3218 deathLevel = ((class_2168)c.getSource()).method_9211().method_3847(gp.comp_2207());
         if (deathLevel != null) {
            level = deathLevel;
            at = class_243.method_24953(gp.comp_2208());
         }
      }

      BlackHole h = BlackHoleManager.create(level, at);
      h.huntTarget = player.method_5667();
      h.awaitRespawn = dead;
      if (dead) {
         ChunkChangeAlerts.announce(c, viewer, Config.cache.killWithinSeconds);
      }

      return say(
         c, class_2561.method_43470(dead ? "Created new black hole where " + player.method_5477().getString() + " died" : "Created new black hole"), true
      );
   }

   private static int kill(CommandContext<class_2168> c) {
      List<BlackHole> list = BlackHoleManager.get(((class_2168)c.getSource()).method_9225());
      if (list.isEmpty()) {
         return say(c, class_2561.method_48321("text.command.blackhole.kill.failure", "There are no black holes in this world"), false);
      } else {
         int n = list.size();
         list.clear();
         BlackHoleManager.sync(((class_2168)c.getSource()).method_9225());
         return say(c, class_2561.method_43470(n == 1 ? "Eliminated the black hole in this world" : "Eliminated all " + n + " black holes in this world"), true);
      }
   }

   private static int setActive(CommandContext<class_2168> c, boolean on) {
      Config cf = Config.cache;
      cf.pull = cf.grow = cf.follow = cf.damage = on;
      Config.save();
      return say(
         c,
         on
            ? class_2561.method_48321("text.command.blackhole.resume", "Resumed the black hole")
            : class_2561.method_48321("text.command.blackhole.pause", "Paused the black hole"),
         true
      );
   }
}
