package dev.blackhole.fabric;

import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.class_1923;
import net.minecraft.class_2246;
import net.minecraft.class_2248;
import net.minecraft.class_2338;
import net.minecraft.class_2404;
import net.minecraft.class_2680;
import net.minecraft.class_2818;
import net.minecraft.class_3218;
import net.minecraft.class_3222;
import net.minecraft.class_5819;
import net.minecraft.class_2338.class_2339;
import net.minecraft.server.MinecraftServer;

public final class BlackHoleBits {
   public static int tornTotal;
   public static int tornFar;
   public static long worstBiteNanos;
   public static long worstTearTickNanos;
   public static long worstSetBlockNanos;
   private static final int BITS_PER_TICK = 8;
   private static final int MAX_BITS_PER_TICK = 128;
   private static final long TICK_TIME_BUDGET_NANOS = 8000000L;
   private static final class_5819 RANDOM = class_5819.method_43047();
   private static final double MIN_RAY = 8.0;
   private static final int TOP_CHECK_TICKS = 20;
   private static final int TOP_PROBES = 16;
   private static final double SIDE_MAX_Y = 0.15;

   private BlackHoleBits() {
   }

   static void tick(MinecraftServer server) {
      if (Config.cache.damage) {
         int holes = 0;

         for (class_3218 level : server.method_3738()) {
            for (BlackHole h : BlackHoleManager.get(level)) {
               if (h.countdown <= 0) {
                  holes++;
               }
            }
         }

         if (holes != 0) {
            int holeCount = holes;
            double view = server.method_3760().method_14568() * 16.0;
            long tickStart = System.nanoTime();
            long deadline = tickStart + 8000000L;

            for (class_3218 level : server.method_3738()) {
               List<class_3222> players = level.method_18456();
               if (!players.isEmpty()) {
                  List<BitsPayload.Bit> out = new ArrayList<>();

                  for (BlackHole hx : BlackHoleManager.get(level)) {
                     if (hx.countdown <= 0) {
                        int perHole = Math.max(1, (int)Math.min(128.0, 8.0 + hx.size * 0.5) / holeCount);
                        tear(level, hx, players, perHole, view, out, deadline);
                     }
                  }

                  if (!out.isEmpty()) {
                     BitsPayload payload = new BitsPayload(out);

                     for (class_3222 p : players) {
                        if (ServerPlayNetworking.canSend(p, BitsPayload.TYPE)) {
                           ServerPlayNetworking.send(p, payload);
                        }
                     }
                  }
               }
            }

            worstTearTickNanos = Math.max(worstTearTickNanos, System.nanoTime() - tickStart);
         }
      }
   }

   private static void tear(class_3218 level, BlackHole h, List<class_3222> players, int count, double view, List<BitsPayload.Bit> out, long deadline) {
      double from = BlackHoleDestroyer.clearRadius(h);
      double to = from + Math.max(8.0, (double)h.size);
      long now = level.method_8510();
      if (now >= h.nextTopCheck) {
         h.nextTopCheck = now + 20L;
         h.topBlocked = anythingAbove(level, h, from, to);
      }

      double maxY = h.topBlocked ? 1.0 : 0.15;
      List<double[]> aims = new ArrayList<>();

      for (class_3222 p : players) {
         if (!p.method_7325()) {
            double ax = p.method_23317() - h.pos.field_1352;
            double ay = p.method_23318() - h.pos.field_1351;
            double az = p.method_23321() - h.pos.field_1350;
            double dist = Math.sqrt(ax * ax + ay * ay + az * az);
            if (!(dist > to + view)) {
               double cosMax;
               if (dist < 0.001) {
                  ax = 0.0;
                  ay = 1.0;
                  az = 0.0;
                  dist = 1.0;
                  cosMax = -1.0;
               } else {
                  cosMax = dist <= view ? -1.0 : Math.sqrt(1.0 - view / dist * (view / dist));
               }

               aims.add(new double[]{ax / dist, ay / dist, az / dist, cosMax, dist});
            }
         }
      }

      if (!aims.isEmpty()) {
         int torn = 0;
         int rays = 0;

         while (System.nanoTime() < deadline && torn < count && rays < Math.min(count, 128) * 4) {
            rays++;
            double[] a = aims.get(RANDOM.method_43048(aims.size()));
            double cosT = 1.0 - RANDOM.method_43058() * (1.0 - a[3]);
            double sinT = Math.sqrt(Math.max(0.0, 1.0 - cosT * cosT));
            double phi = RANDOM.method_43058() * Math.PI * 2.0;
            double ux;
            double uy;
            double uz;
            if (Math.abs(a[1]) < 0.9) {
               ux = -a[2];
               uy = 0.0;
               uz = a[0];
            } else {
               ux = 0.0;
               uy = a[2];
               uz = -a[1];
            }

            double ul = Math.sqrt(ux * ux + uy * uy + uz * uz);
            ux /= ul;
            uy /= ul;
            uz /= ul;
            double vx = a[1] * uz - a[2] * uy;
            double vy = a[2] * ux - a[0] * uz;
            double vz = a[0] * uy - a[1] * ux;
            double c = Math.cos(phi) * sinT;
            double s = Math.sin(phi) * sinT;
            double dx = a[0] * cosT + ux * c + vx * s;
            double y = a[1] * cosT + uy * c + vy * s;
            double dz = a[2] * cosT + uz * c + vz * s;
            if (!(y > maxY)) {
               class_2339 bp = new class_2339();
               long lastPos = Long.MIN_VALUE;
               class_2818 chunk = null;
               long chunkKey = Long.MIN_VALUE;
               double end = Math.min(to, a[4] + view + 16.0);

               for (double d = from; d <= end; d += 0.5) {
                  bp.method_10102(h.pos.field_1352 + dx * d, h.pos.field_1351 + y * d, h.pos.field_1350 + dz * d);
                  if (bp.method_10063() != lastPos) {
                     lastPos = bp.method_10063();
                     if (bp.method_10264() < level.method_31607() || bp.method_10264() > level.method_31600()) {
                        break;
                     }

                     long key = class_1923.method_8331(bp.method_10263() >> 4, bp.method_10260() >> 4);
                     if (key != chunkKey) {
                        chunkKey = key;
                        chunk = level.method_14178().method_21730(bp.method_10263() >> 4, bp.method_10260() >> 4);
                     }

                     if (chunk == null) {
                        d += 3.5;
                     } else {
                        class_2680 st = chunk.method_8320(bp);
                        if (!st.method_26215() && (!(st.method_26204() instanceof class_2404) || st.method_26227().method_15771())) {
                           if (!(st.method_26214(level, bp) < 0.0F) && seen(players, bp.method_10263(), bp.method_10260(), view)) {
                              boolean far = d - from > 96.0;
                              tearOne(level, h, bp.method_10062(), st, far, out);
                              torn++;
                           }
                           break;
                        }
                     }
                  }
               }
            }
         }
      }
   }

   private static boolean anythingAbove(class_3218 level, BlackHole h, double from, double to) {
      class_2339 bp = new class_2339();

      for (int i = 0; i < 16; i++) {
         double y = i == 0 ? 1.0 : 0.15 + RANDOM.method_43058() * 0.85;
         double ang = RANDOM.method_43058() * Math.PI * 2.0;
         double xz = Math.sqrt(1.0 - y * y);
         double dx = xz * Math.cos(ang);
         double dz = xz * Math.sin(ang);

         for (double d = from; d <= to; d++) {
            bp.method_10102(h.pos.field_1352 + dx * d, h.pos.field_1351 + y * d, h.pos.field_1350 + dz * d);
            if (bp.method_10264() > level.method_31600()) {
               break;
            }

            class_2818 chunk = level.method_14178().method_21730(bp.method_10263() >> 4, bp.method_10260() >> 4);
            if (chunk == null) {
               d += 3.0;
            } else {
               class_2680 st = chunk.method_8320(bp);
               if (!st.method_26215() && !(st.method_26204() instanceof class_2404)) {
                  if (!(st.method_26214(level, bp) < 0.0F)) {
                     return true;
                  }
                  break;
               }
            }
         }
      }

      return false;
   }

   private static void tearOne(class_3218 level, BlackHole h, class_2338 pos, class_2680 st, boolean far, List<BitsPayload.Bit> out) {
      for (int ox = -2; ox <= 2; ox += 2) {
         for (int oz = -2; oz <= 2; oz += 2) {
            if (level.method_14178().method_21730(pos.method_10263() + ox >> 4, pos.method_10260() + oz >> 4) == null) {
               return;
            }
         }
      }

      long t0 = System.nanoTime();
      level.method_8652(pos, class_2246.field_10124.method_9564(), 3);
      long took = System.nanoTime() - t0;
      worstSetBlockNanos = Math.max(worstSetBlockNanos, took);
      if (took > 100000000L) {
         BlackHoleMod.LOGGER.warn("[BlackHole] removing {} at {} took {} ms", new Object[]{st, pos, took / 1000000L});
      }

      out.add(new BitsPayload.Bit(h.id, pos.method_10263(), pos.method_10264(), pos.method_10260(), class_2248.method_9507(st)));
      tornTotal++;
      if (far) {
         tornFar++;
      }
   }

   private static boolean seen(List<class_3222> players, int x, int z, double view) {
      for (class_3222 p : players) {
         double dx = p.method_23317() - x;
         double dz = p.method_23321() - z;
         if (dx * dx + dz * dz <= view * view) {
            return true;
         }
      }

      return false;
   }
}
