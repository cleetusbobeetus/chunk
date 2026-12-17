package dev.blackhole.fabric.client;

import dev.blackhole.fabric.BlackHole;
import dev.blackhole.fabric.BlackHoleBits;
import dev.blackhole.fabric.BlackHoleDestroyer;
import dev.blackhole.fabric.BlackHoleManager;
import dev.blackhole.fabric.Config;
import java.lang.management.ManagementFactory;
import java.util.Arrays;
import java.util.Map;
import java.util.TreeMap;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents.EndTick;
import net.minecraft.class_1132;
import net.minecraft.class_1934;
import net.minecraft.class_2246;
import net.minecraft.class_2338;
import net.minecraft.class_243;
import net.minecraft.class_310;
import net.minecraft.class_318;
import net.minecraft.class_3218;
import net.minecraft.class_3222;
import net.minecraft.class_2902.class_2903;
import net.minecraft.server.MinecraftServer;

@Environment(EnvType.CLIENT)
final class SelfTest {
   private static volatile boolean holeMade;
   private static int ticks = -1;
   private static class_243 hole;
   private static final Map<String, Integer> refilled = new TreeMap<>();
   private static final Map<String, Integer> where = new TreeMap<>();
   private static class_2338 pillar;

   static void register() {
      Thread watch = new Thread(() -> {
         int lastTick = -1;
         int dumps = 0;
         long since = System.nanoTime();

         while (dumps < 3) {
            try {
               Thread.sleep(50L);
            } catch (InterruptedException var11) {
               return;
            }

            class_1132 server = class_310.method_1551().method_1576();
            if (server != null) {
               int t = server.method_3780();
               if (t != lastTick) {
                  lastTick = t;
                  since = System.nanoTime();
               } else if (System.nanoTime() - since >= 300000000L && holeMade) {
                  StringBuilder sb = new StringBuilder("[BlackHole selftest] STALL at tick " + t + ":\n");

                  for (StackTraceElement e : server.method_3777().getStackTrace()) {
                     sb.append("    at ").append(e).append("\n");
                  }

                  System.out.print(sb);
                  dumps++;
                  since = System.nanoTime() + 10000000000L;
               }
            }
         }
      }, "bh-stall-watch");
      watch.setDaemon(true);
      watch.start();
      int bigSize = Integer.getInteger("blackhole.selftest.size", 0);
      boolean big = bigSize > 20;
      ClientTickEvents.END_CLIENT_TICK
         .register(
            (EndTick)mc -> {
               if (mc.field_1724 != null && mc.method_1576() != null) {
                  ticks++;
                  class_1132 server = mc.method_1576();
                  if (ticks == 20 && mc.field_1724.method_29504()) {
                     mc.field_1724.method_7331();
                  }

                  if (Boolean.getBoolean("blackhole.selftest.move")) {
                     moveTest(mc, server);
                  } else {
                     if (ticks == 40) {
                        server.execute(
                           () -> {
                              class_3222 p = server.method_3760().method_14571().get(0);
                              class_3218 level = p.method_51469();
                              level.method_29199(6000L);
                              BlackHoleManager.get(level).clear();
                              class_2338 spawn = big
                                 ? level.method_74854().method_74897().method_10069(-10200, 0, -10200)
                                 : level.method_74854().method_74897().method_10069(600, 0, 0);
                              level.method_8497(spawn.method_10263() >> 4, spawn.method_10260() >> 4);
                              level.method_8497(spawn.method_10263() >> 4, spawn.method_10260() + 14 >> 4);
                              class_2338 top = level.method_8598(class_2903.field_13203, spawn);
                              if (big) {
                                 p.method_7336(class_1934.field_9215);
                                 p.method_31549().field_7480 = true;
                                 Config.cache.pull = false;
                                 double back = bigSize + Integer.getInteger("blackhole.selftest.back", 20);
                                 p.field_13987.method_14363(top.method_10263() + 0.5, top.method_10264() + 30, top.method_10260() + 0.5 - back, 0.0F, 20.0F);
                                 p.method_31549().field_7479 = true;
                                 p.method_31549().field_7478 = true;
                                 p.method_7355();
                                 hole = new class_243(top.method_10263() + 0.5, top.method_10264(), top.method_10260() + 0.5);
                                 if (!Boolean.getBoolean("blackhole.selftest.nohole")) {
                                    BlackHole hxx = BlackHoleManager.create(level, hole);
                                    hxx.size = bigSize;
                                    hxx.fed = true;
                                    hxx.countdown = 0;
                                    holeMade = true;
                                 }
                              } else {
                                 p.method_7336(class_1934.field_9215);
                                 p.method_31549().field_7478 = true;
                                 p.method_31549().field_7479 = true;
                                 p.method_7355();
                                 Config.cache.pullSpeed = 1.0E-4F;
                                 p.field_13987.method_14363(top.method_10263() + 0.5, top.method_10264() + 1, top.method_10260() + 0.5, 0.0F, 10.0F);
                                 hole = new class_243(top.method_10263() + 0.5, top.method_10264() + 3, top.method_10260() + 14.5);
                                 BlackHole hx = BlackHoleManager.create(level, hole);
                                 hx.size = 4.0F;
                                 hx.fed = true;
                              }
                           }
                        );
                     }

                     if (big && ticks > 40 && ticks % 40 == 0) {
                        System.out
                           .printf(
                              "[BlackHole selftest] t=%d fps=%d mspt=%.1f worstTick=%.1f slowTicks=%d sections=%d clearLine=%.0f worstTear=%.1f worstSetBlock=%.1f gcMs=%d far=%d torn=%d size=%.1f%n",
                              ticks,
                              mc.method_47599(),
                              server.method_54834() / 1000000.0,
                              Arrays.stream(server.method_54835()).max().orElse(0L) / 1000000.0,
                              Arrays.stream(server.method_54835()).filter(n -> n > 50000000L).count(),
                              BlackHoleDestroyer.sectionsEaten,
                              BlackHoleManager.get(server.method_30002()).isEmpty()
                                 ? 0.0
                                 : BlackHoleDestroyer.clearRadius(BlackHoleManager.get(server.method_30002()).get(0)),
                              BlackHoleBits.worstTearTickNanos / 1000000.0,
                              BlackHoleBits.worstSetBlockNanos / 1000000.0,
                              ManagementFactory.getGarbageCollectorMXBeans().stream().mapToLong(g -> g.getCollectionTime()).sum(),
                              BlackHoleBits.tornFar,
                              BlackHoleBits.tornTotal,
                              BlackHoleManager.get(server.method_30002()).isEmpty() ? 0.0F : BlackHoleManager.get(server.method_30002()).get(0).size
                           );
                     }

                     if (!big && ticks == 200) {
                        server.execute(
                           () -> {
                              server.method_3734().method_44252(server.method_3739(), "blackhole size 30");
                              System.out
                                 .printf(
                                    "[BlackHole selftest] after /blackhole size 30: size=%.1f config growSpeed=%s%n",
                                    BlackHoleManager.get(server.method_30002()).get(0).size,
                                    Config.cache.growSpeed
                                 );
                           }
                        );
                     }

                     if (!big && ticks == 240) {
                        System.out
                           .printf(
                              "[BlackHole selftest] t=240 client size=%.1f server size=%.1f serverTick=%d paused=%s%n",
                              BlackHoleClient.HOLES.values().stream().findFirst().map(hx -> (double)hx.size).orElse(-1.0),
                              BlackHoleManager.get(server.method_30002()).get(0).size,
                              server.method_3780(),
                              mc.method_1493()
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

                     if (ticks == 590) {
                        shot(mc, "bh_4_end.png");
                     }

                     if (!big && ticks > 100 && ticks % 20 == 0) {
                        int flying = 0;
                        int stillThereClient = 0;
                        int stillThereServer = 0;
                        class_3218 sl = server.method_30002();

                        for (BlackHoleClient.Hole h : BlackHoleClient.HOLES.values()) {
                           for (BlackHoleClient.Bit b : h.particles) {
                              flying++;
                              double dy = b.from.method_10264() + 0.5 - h.pos.field_1351;
                              double flat = Math.hypot(b.from.method_10263() + 0.5 - h.pos.field_1352, b.from.method_10260() + 0.5 - h.pos.field_1350);
                              where.merge(dy > flat ? "above" : (-dy > flat ? "below" : "beside"), 1, Integer::sum);
                              class_2338 bp = b.from;
                              if (!mc.field_1687.method_8320(bp).method_26215()) {
                                 stillThereClient++;
                              }

                              if (!sl.method_8320(bp).method_26215()) {
                                 stillThereServer++;
                                 if (ticks == 300) {
                                    refilled.merge(
                                       sl.method_8320(bp).method_26204().method_9518().getString()
                                          + " (was "
                                          + b.state.method_26204().method_9518().getString()
                                          + ")",
                                       1,
                                       Integer::sum
                                    );
                                 }
                              }
                           }
                        }

                        if (ticks == 300) {
                           System.out.println("[BlackHole selftest] t=300 refilled spots: " + refilled + " torn from: " + where);
                        }

                        System.out
                           .printf(
                              "[BlackHole selftest] t=%d torn=%d received=%d flying=%d stillInWorld client=%d server=%d alive=%s%n",
                              ticks,
                              BlackHoleBits.tornTotal,
                              BlackHoleClient.bitsReceived,
                              flying,
                              stillThereClient,
                              stillThereServer,
                              mc.field_1724.method_5805()
                           );
                     }

                     if (ticks == (big ? 600 : 320)) {
                        mc.method_1592();
                     }
                  }
               }
            }
         );
   }

   private static void moveTest(class_310 mc, MinecraftServer server) {
      int at = ticks;
      if (at == 40 || at == 160) {
         server.execute(() -> {
            class_3222 p = server.method_3760().method_14571().get(0);
            class_3218 level = p.method_51469();
            level.method_29199(6000L);
            BlackHoleManager.get(level).clear();
            p.method_7336(class_1934.field_9215);
            p.method_31549().field_7479 = false;
            p.method_31549().field_7478 = false;
            p.method_7355();
            class_2338 base = level.method_74854().method_74897().method_10069(at == 40 ? 3000 : 3200, 0, -3000);
            level.method_8497(base.method_10263() >> 4, base.method_10260() >> 4);
            int y = level.method_8598(class_2903.field_13197, base).method_10264() + 60;
            if (at == 40) {
               pillar = new class_2338(base.method_10263(), y, base.method_10260());
               level.method_8501(pillar, class_2246.field_10340.method_9564());
               p.field_13987.method_14363(pillar.method_10263() + 0.5, y + 1, pillar.method_10260() + 0.5, 0.0F, 0.0F);
               BlackHole hxx = BlackHoleManager.create(level, new class_243(pillar.method_10263() + 0.5, y + 1.5, pillar.method_10260() + 6.5));
               hxx.size = 3.0F;
               hxx.fed = true;
               hxx.countdown = 0;
            } else {
               p.field_13987.method_14363(base.method_10263() + 0.5, y + 40, base.method_10260() + 0.5 - 18.0, 0.0F, 0.0F);
               BlackHole hx = BlackHoleManager.create(level, new class_243(base.method_10263() + 0.5, y, base.method_10260() + 0.5));
               hx.size = 10.0F;
               hx.fed = true;
               hx.countdown = 0;
            }
         });
      }

      if (ticks >= 45 && ticks < 150) {
         mc.field_1690.field_1832.method_23481(true);
      }

      if (ticks == 150) {
         mc.field_1690.field_1832.method_23481(false);
      }

      if (ticks == 152 && !mc.field_1724.method_5805()) {
         mc.field_1724.method_7331();
      }

      if (ticks == 300) {
         mc.method_1592();
      }

      if (ticks > 40 && ticks % 10 == 0) {
         BlackHoleClient.Hole h = BlackHoleClient.HOLES.values().stream().findFirst().orElse(null);
         class_243 pp = mc.field_1724.method_73189();
         double side = h == null ? -1.0 : Math.hypot(h.pos.field_1352 - pp.field_1352, h.pos.field_1350 - pp.field_1350);
         System.out
            .printf(
               "[BlackHole selftest] move t=%d %s crouching=%s y=%.1f sideways-to-hole=%.1f fallSpeed=%.2f alive=%s%n",
               ticks,
               ticks < 160 ? "CROUCH" : "FALL",
               mc.field_1724.method_5715(),
               pp.field_1351,
               side,
               -mc.field_1724.method_18798().field_1351,
               mc.field_1724.method_5805()
            );
      }
   }

   private static void shot(class_310 mc, String name) {
      class_318.method_22690(mc.field_1697, name, mc.method_1522(), 1, c -> System.out.println("[BlackHole selftest] " + c.getString()));
   }
}
