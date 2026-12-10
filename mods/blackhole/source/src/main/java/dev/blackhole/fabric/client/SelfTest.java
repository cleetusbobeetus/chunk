package dev.blackhole.fabric.client;

import dev.blackhole.fabric.BlackHole;
import dev.blackhole.fabric.BlackHoleManager;
import dev.blackhole.fabric.Config;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents.EndTick;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.levelgen.Heightmap.Types;
import net.minecraft.world.phys.Vec3;

@Environment(EnvType.CLIENT)
final class SelfTest {
   private static int ticks = -1;
   private static Vec3 hole;

   static void register() {
      int bigSize = Integer.getInteger("blackhole.selftest.size", 0);
      boolean big = bigSize > 20;
      ClientTickEvents.END_CLIENT_TICK
         .register(
            (EndTick)mc -> {
               if (mc.player != null && mc.getSingleplayerServer() != null) {
                  ticks++;
                  IntegratedServer server = mc.getSingleplayerServer();
                  if (ticks == 40) {
                     server.execute(() -> {
                        ServerPlayer p = (ServerPlayer)server.getPlayerList().getPlayers().get(0);
                        ServerLevel level = p.level();
                        level.setDayTime(6000L);
                        BlackHoleManager.get(level).clear();
                        BlockPos spawn = level.getRespawnData().pos();
                        BlockPos top = level.getHeightmapPos(Types.MOTION_BLOCKING_NO_LEAVES, spawn);
                        if (big) {
                           p.setGameMode(GameType.SURVIVAL);
                           p.getAbilities().invulnerable = true;
                           Config.cache.pull = false;
                           double back = bigSize + 20;
                           p.connection.teleport(top.getX() + 0.5, top.getY() + 30, top.getZ() + 0.5 - back, 0.0F, 20.0F);
                           p.getAbilities().flying = true;
                           p.getAbilities().mayfly = true;
                           p.onUpdateAbilities();
                           hole = new Vec3(top.getX() + 0.5, top.getY(), top.getZ() + 0.5);
                           BlackHole h = BlackHoleManager.create(level, hole);
                           h.size = bigSize;
                           h.fed = true;
                           h.countdown = 0;
                        } else {
                           p.setGameMode(GameType.SURVIVAL);
                           p.getAbilities().mayfly = true;
                           p.getAbilities().flying = true;
                           p.onUpdateAbilities();
                           Config.cache.pullSpeed = 1.0E-4F;
                           p.connection.teleport(top.getX() + 0.5, top.getY() + 1, top.getZ() + 0.5, 0.0F, 10.0F);
                           hole = new Vec3(top.getX() + 0.5, top.getY() + 3, top.getZ() + 14.5);
                           BlackHole h = BlackHoleManager.create(level, hole);
                           h.size = 4.0F;
                           h.fed = true;
                        }
                     });
                  }

                  if (big && ticks > 40 && ticks % 40 == 0) {
                     System.out
                        .printf(
                           "[BlackHole selftest] t=%d mspt=%.1f size=%.1f%n",
                           ticks,
                           server.getAverageTickTimeNanos() / 1000000.0,
                           BlackHoleManager.get(server.overworld()).isEmpty() ? 0.0F : BlackHoleManager.get(server.overworld()).get(0).size
                        );
                  }

                  if (ticks == 100) {
                     shot(mc, "bh_1_sphere.png");
                  }

                  if (ticks == 260) {
                     shot(mc, "bh_2_eating.png");
                  }

                  if (ticks == 160) {
                     shot(mc, "bh_1b_bits.png");
                  }

                  if (ticks == 300) {
                     shot(mc, "bh_3_later.png");
                  }

                  if (ticks == (big ? 600 : 320)) {
                     mc.stop();
                  }
               }
            }
         );
   }

   private static void shot(Minecraft mc, String name) {
      Screenshot.grab(mc.gameDirectory, name, mc.getMainRenderTarget(), 1, c -> System.out.println("[BlackHole selftest] " + c.getString()));
   }
}
