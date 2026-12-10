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
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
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

   private static void register(CommandDispatcher<CommandSourceStack> d) {
      d.register(
         (LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)Commands.literal(
                                    "blackhole"
                                 )
                                 .then(
                                    ((LiteralArgumentBuilder)((LiteralArgumentBuilder)Commands.literal("spawn").requires(Commands.hasPermission(2)))
                                          .executes(c -> spawn(c, ((CommandSourceStack)c.getSource()).getPlayerOrException(), null)))
                                       .then(
                                          ((RequiredArgumentBuilder)Commands.argument("player", EntityArgument.player())
                                                .executes(c -> spawn(c, EntityArgument.getPlayer(c, "player"), null)))
                                             .then(
                                                Commands.argument("username", StringArgumentType.greedyString())
                                                   .executes(c -> spawn(c, EntityArgument.getPlayer(c, "player"), StringArgumentType.getString(c, "username")))
                                             )
                                       )
                                 ))
                              .then(((LiteralArgumentBuilder)Commands.literal("kill").requires(Commands.hasPermission(2))).executes(BlackHoleMod::kill)))
                           .then(
                              ((LiteralArgumentBuilder)Commands.literal("pull").requires(Commands.hasPermission(2)))
                                 .then(
                                    Commands.argument("pullSpeed", IntegerArgumentType.integer())
                                       .executes(
                                          c -> {
                                             float old = Config.cache.pullSpeed;
                                             Config.cache.pullSpeed = 0.125F * IntegerArgumentType.getInteger(c, "pullSpeed");
                                             Config.save();
                                             return say(
                                                c,
                                                Component.translatableWithFallback(
                                                   "text.command.blackhole.pullSpeed",
                                                   "Changed pull speed from %s to %s",
                                                   new Object[]{old, Config.cache.pullSpeed}
                                                ),
                                                true
                                             );
                                          }
                                       )
                                 )
                           ))
                        .then(
                           ((LiteralArgumentBuilder)Commands.literal("grow").requires(Commands.hasPermission(2)))
                              .then(
                                 Commands.argument("growSpeed", IntegerArgumentType.integer())
                                    .executes(
                                       c -> {
                                          float old = Config.cache.growSpeed;
                                          Config.cache.growSpeed = 5.78E-4F * IntegerArgumentType.getInteger(c, "growSpeed");
                                          Config.save();
                                          return say(
                                             c,
                                             Component.translatableWithFallback(
                                                "text.command.blackhole.growSpeed",
                                                "Changed grow speed from %s to %s",
                                                new Object[]{old, Config.cache.growSpeed}
                                             ),
                                             true
                                          );
                                       }
                                    )
                              )
                        ))
                     .then(
                        ((LiteralArgumentBuilder)Commands.literal("follow").requires(Commands.hasPermission(2)))
                           .then(
                              Commands.argument("followSpeed", IntegerArgumentType.integer())
                                 .executes(
                                    c -> {
                                       float old = Config.cache.followSpeed;
                                       Config.cache.followSpeed = 0.05F * IntegerArgumentType.getInteger(c, "followSpeed");
                                       Config.save();
                                       return say(
                                          c,
                                          Component.translatableWithFallback(
                                             "text.command.blackhole.followSpeed",
                                             "Changed following speed from %s to %s",
                                             new Object[]{old, Config.cache.followSpeed}
                                          ),
                                          true
                                       );
                                    }
                                 )
                           )
                     ))
                  .then(
                     ((LiteralArgumentBuilder)Commands.literal("damage").requires(Commands.hasPermission(2)))
                        .then(
                           Commands.argument("damage", BoolArgumentType.bool())
                              .executes(
                                 c -> {
                                    Config.cache.damage = BoolArgumentType.getBool(c, "damage");
                                    Config.save();
                                    return say(
                                       c,
                                       Config.cache.damage
                                          ? Component.translatableWithFallback("text.command.blackhole.damage.enable", "Enabled damage")
                                          : Component.translatableWithFallback("text.command.blackhole.damage.disable", "Disabled damage"),
                                       true
                                    );
                                 }
                              )
                        )
                  ))
               .then(((LiteralArgumentBuilder)Commands.literal("pause").requires(Commands.hasPermission(2))).executes(c -> setActive(c, false))))
            .then(((LiteralArgumentBuilder)Commands.literal("resume").requires(Commands.hasPermission(2))).executes(c -> setActive(c, true)))
      );
   }

   private static int say(CommandContext<CommandSourceStack> c, Component text, boolean ok) {
      ((CommandSourceStack)c.getSource()).sendSystemMessage(text.copy().withStyle(ok ? ChatFormatting.GREEN : ChatFormatting.RED));
      return ok ? 1 : 0;
   }

   private static int spawn(CommandContext<CommandSourceStack> c, ServerPlayer player, String username) {
      String viewer = username == null ? "" : username.trim().replaceAll("\\s+", "_").replace("=", "");
      if (viewer.isEmpty()) {
         viewer = player.getName().getString();
      }

      ServerLevel level = player.level();
      Vec3 at = player.position();
      boolean dead = !player.isAlive();
      if (!dead && FabricLoader.getInstance().isModLoaded("chunkchange")) {
         try {
            CommandSourceStack src = player.createCommandSourceStack().withPermission(4);
            int r = ((CommandSourceStack)c.getSource()).getServer().getCommands().getDispatcher().execute("chunkchange run black_hole " + viewer, src);
            if (r > 0) {
               return say(c, Component.literal("Ran ChunkChange black_hole on " + player.getName().getString()), true);
            }
         } catch (Exception var9) {
            LOGGER.warn("[BlackHole] chunkchange run black_hole failed, spawning directly: " + var9.getMessage());
         }

         at = Vec3.atCenterOf(player.blockPosition().above(6));
      }

      if (dead && player.getLastDeathLocation().isPresent()) {
         GlobalPos gp = (GlobalPos)player.getLastDeathLocation().get();
         ServerLevel deathLevel = ((CommandSourceStack)c.getSource()).getServer().getLevel(gp.dimension());
         if (deathLevel != null) {
            level = deathLevel;
            at = Vec3.atCenterOf(gp.pos());
         }
      }

      BlackHole h = BlackHoleManager.create(level, at);
      h.huntTarget = player.getUUID();
      h.awaitRespawn = dead;
      if (dead) {
         ChunkChangeAlerts.announce(c, viewer, Config.cache.killWithinSeconds);
      }

      return say(c, Component.literal(dead ? "Created new black hole where " + player.getName().getString() + " died" : "Created new black hole"), true);
   }

   private static int kill(CommandContext<CommandSourceStack> c) {
      List<BlackHole> list = BlackHoleManager.get(((CommandSourceStack)c.getSource()).getLevel());
      if (list.isEmpty()) {
         return say(c, Component.translatableWithFallback("text.command.blackhole.kill.failure", "There are no black holes in this world"), false);
      } else {
         int n = list.size();
         list.clear();
         BlackHoleManager.sync(((CommandSourceStack)c.getSource()).getLevel());
         return say(c, Component.literal(n == 1 ? "Eliminated the black hole in this world" : "Eliminated all " + n + " black holes in this world"), true);
      }
   }

   private static int setActive(CommandContext<CommandSourceStack> c, boolean on) {
      Config cf = Config.cache;
      cf.pull = cf.grow = cf.follow = cf.damage = on;
      Config.save();
      return say(
         c,
         on
            ? Component.translatableWithFallback("text.command.blackhole.resume", "Resumed the black hole")
            : Component.translatableWithFallback("text.command.blackhole.pause", "Paused the black hole"),
         true
      );
   }
}
