package dev.blackhole.fabric;

import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.shorts.ShortOpenHashSet;
import it.unimi.dsi.fastutil.shorts.ShortSet;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.class_1923;
import net.minecraft.class_2246;
import net.minecraft.class_2248;
import net.minecraft.class_2338;
import net.minecraft.class_2404;
import net.minecraft.class_243;
import net.minecraft.class_2637;
import net.minecraft.class_2680;
import net.minecraft.class_2818;
import net.minecraft.class_2826;
import net.minecraft.class_3218;
import net.minecraft.class_3222;
import net.minecraft.class_3227;
import net.minecraft.class_4076;
import net.minecraft.class_2338.class_2339;

public final class BlackHoleDestroyer {
   private static final class_2680 AIR = class_2246.field_10124.method_9564();
   public static final double MARGIN = 0.75;
   private static final long TICK_TIME_BUDGET_NANOS = 9000000L;
   private static final int MAX_SECTIONS_PER_TICK = 12;
   private static final int MAX_FLYING_PER_TICK = 512;
   private static final int MAX_CHUNK_RADIUS = 40;
   private static long deadline;
   private static int sectionsLeft;
   private static int flyingLeft;
   public static int sectionsEaten;

   private BlackHoleDestroyer() {
   }

   public static void startTick() {
      deadline = System.nanoTime() + 9000000L;
      sectionsLeft = 12;
      flyingLeft = 512;
   }

   public static double clearRadius(BlackHole h) {
      return Math.max((double)h.size, h.clearRadius);
   }

   public static void destroy(BlackHole hole, class_3218 level) {
      if (sectionsLeft > 0 && System.nanoTime() <= deadline) {
         double size = hole.size;
         double step = Math.max(1L, Math.min(12L, Math.round(size / 50.0)));
         double line = Math.floor(size * 1.75 / step) * step;
         if (line > hole.clearRadius) {
            hole.clearRadius = line;
         }

         double f = clearRadius(hole);
         double f2 = f * f;
         double s2 = size * size;
         class_243 c = hole.pos;
         LongOpenHashSet chunks = new LongOpenHashSet();
         int view = level.method_8503().method_3760().method_14568() + 1;

         for (class_3222 p : level.method_18456()) {
            for (int dx = -view; dx <= view; dx++) {
               for (int dz = -view; dz <= view; dz++) {
                  chunks.add(class_1923.method_8331((p.method_31477() >> 4) + dx, (p.method_31479() >> 4) + dz));
               }
            }
         }

         int around = Math.min(40, (int)(f / 16.0) + 1);
         int ccx = (int)Math.floor(c.field_1352) >> 4;
         int ccz = (int)Math.floor(c.field_1350) >> 4;

         for (int dx = -around; dx <= around; dx++) {
            for (int dz = -around; dz <= around; dz++) {
               chunks.add(class_1923.method_8331(ccx + dx, ccz + dz));
            }
         }

         List<BlackHoleDestroyer.Section> todo = new ArrayList<>();
         it.unimi.dsi.fastutil.longs.LongIterator keys = chunks.iterator();

         while (keys.hasNext()) {
            long key = keys.nextLong();
            int cx = class_1923.method_8325(key);
            int cz = class_1923.method_8332(key);
            double gx = gap(c.field_1352, cx * 16);
            double gz = gap(c.field_1350, cz * 16);
            if (!(gx * gx + gz * gz > f2)) {
               class_2818 chunk = level.method_14178().method_21730(cx, cz);
               if (chunk != null) {
                  class_2826[] sections = chunk.method_12006();

                  for (int si = 0; si < sections.length; si++) {
                     class_2826 section = sections[si];
                     if (section != null && !section.method_38292()) {
                        int sy = chunk.method_31604(si);
                        double gy = gap(c.field_1351, sy * 16);
                        double d2 = gx * gx + gy * gy + gz * gz;
                        if (!(d2 > f2) && !(hole.eatenTo.get(class_4076.method_18685(cx, sy, cz)) >= f)) {
                           todo.add(new BlackHoleDestroyer.Section(chunk, si, sy, d2));
                        }
                     }
                  }
               }
            }
         }

         if (!todo.isEmpty()) {
            todo.sort(Comparator.comparingDouble(BlackHoleDestroyer.Section::near));
            List<BitsPayload.Bit> out = new ArrayList<>();

            for (BlackHoleDestroyer.Section s : todo) {
               if (sectionsLeft <= 0 || System.nanoTime() > deadline) {
                  break;
               }

               if (eat(hole, level, s, f2, s2, out)) {
                  sectionsLeft--;
                  sectionsEaten++;
               }

               hole.eatenTo
                  .put(
                     class_4076.method_18685(s.chunk().method_12004().field_9181, s.sy(), s.chunk().method_12004().field_9180),
                     wholeInside(c, s, f2) ? Float.MAX_VALUE : (float)f
                  );
            }

            if (!out.isEmpty()) {
               BitsPayload payload = new BitsPayload(out);

               for (class_3222 p : level.method_18456()) {
                  if (ServerPlayNetworking.canSend(p, BitsPayload.TYPE)) {
                     ServerPlayNetworking.send(p, payload);
                  }
               }
            }
         }
      }
   }

   private static boolean eat(BlackHole hole, class_3218 level, BlackHoleDestroyer.Section s, double f2, double s2, List<BitsPayload.Bit> out) {
      class_2818 chunk = s.chunk();
      class_2826 section = chunk.method_12006()[s.index()];
      int bx0 = chunk.method_12004().field_9181 * 16;
      int by0 = s.sy() * 16;
      int bz0 = chunk.method_12004().field_9180 * 16;
      class_243 c = hole.pos;
      class_2339 mp = new class_2339();
      List<int[]> gone = new ArrayList<>();
      List<int[]> top = new ArrayList<>();
      List<int[]> side = new ArrayList<>();

      for (int i = 0; i < 16; i++) {
         for (int j = 0; j < 16; j++) {
            for (int k = 0; k < 16; k++) {
               double rx = bx0 + i + 0.5 - c.field_1352;
               double ry = by0 + j + 0.5 - c.field_1351;
               double rz = bz0 + k + 0.5 - c.field_1350;
               double d2 = rx * rx + ry * ry + rz * rz;
               if (!(d2 > f2)) {
                  class_2680 st = section.method_12254(i, j, k);
                  if (!st.method_26215()) {
                     boolean outside = d2 > s2;
                     if (!outside || !(st.method_26214(level, mp.method_10103(bx0 + i, by0 + j, bz0 + k)) < 0.0F)) {
                        int[] b = new int[]{i, j, k};
                        gone.add(b);
                        if (outside) {
                           if (open(level, section, mp, bx0, by0, bz0, i, j + 1, k)) {
                              top.add(b);
                           } else if (open(level, section, mp, bx0, by0, bz0, i + 1, j, k)
                              || open(level, section, mp, bx0, by0, bz0, i - 1, j, k)
                              || open(level, section, mp, bx0, by0, bz0, i, j, k + 1)
                              || open(level, section, mp, bx0, by0, bz0, i, j, k - 1)
                              || open(level, section, mp, bx0, by0, bz0, i, j - 1, k)) {
                              side.add(b);
                           }
                        }
                     }
                  }
               }
            }
         }
      }

      if (gone.isEmpty()) {
         return false;
      } else {
         for (List<int[]> list : List.of(top, side)) {
            for (int[] b : list) {
               if (flyingLeft <= 0) {
                  break;
               }

               class_2680 st = section.method_12254(b[0], b[1], b[2]);
               out.add(new BitsPayload.Bit(hole.id, bx0 + b[0], by0 + b[1], bz0 + b[2], class_2248.method_9507(st)));
               flyingLeft--;
            }
         }

         ShortSet changed = new ShortOpenHashSet();

         for (int[] b : gone) {
            class_2680 old = section.method_12254(b[0], b[1], b[2]);
            if (old.method_31709()) {
               class_2338 bpos = new class_2338(bx0 + b[0], by0 + b[1], bz0 + b[2]);
               chunk.method_8321(bpos);
               chunk.method_12041(bpos);
            }

            section.method_16675(b[0], b[1], b[2], AIR);
            changed.add((short)(b[0] << 8 | b[2] << 4 | b[1]));
         }

         class_3227 light = level.method_14178().method_17293();

         for (List<int[]> list : List.of(top, side)) {
            for (int[] b : list) {
               light.method_15513(new class_2338(bx0 + b[0], by0 + b[1], bz0 + b[2]));
            }
         }

         if (section.method_38292()) {
            light.method_15551(class_4076.method_18676(chunk.method_12004().field_9181, s.sy(), chunk.method_12004().field_9180), true);
         }

         chunk.method_65063();
         class_2637 pkt = new class_2637(class_4076.method_18676(chunk.method_12004().field_9181, s.sy(), chunk.method_12004().field_9180), changed, section);

         for (class_3222 p : level.method_14178().field_17254.method_17210(chunk.method_12004(), false)) {
            p.field_13987.method_14364(pkt);
         }

         return true;
      }
   }

   private static boolean open(class_3218 level, class_2826 section, class_2339 mp, int bx0, int by0, int bz0, int i, int j, int k) {
      if ((i | j | k) >= 0 && i < 16 && j < 16 && k < 16) {
         return isOpen(section.method_12254(i, j, k));
      } else {
         mp.method_10103(bx0 + i, by0 + j, bz0 + k);
         if (mp.method_10264() >= level.method_31607() && mp.method_10264() <= level.method_31600()) {
            class_2818 chunk = level.method_14178().method_21730(mp.method_10263() >> 4, mp.method_10260() >> 4);
            return chunk != null && isOpen(chunk.method_8320(mp));
         } else {
            return true;
         }
      }
   }

   private static boolean isOpen(class_2680 st) {
      return st.method_26215() || st.method_26204() instanceof class_2404;
   }

   private static boolean wholeInside(class_243 c, BlackHoleDestroyer.Section s, double f2) {
      double fx = far(c.field_1352, s.chunk().method_12004().field_9181 * 16);
      double fy = far(c.field_1351, s.sy() * 16);
      double fz = far(c.field_1350, s.chunk().method_12004().field_9180 * 16);
      return fx * fx + fy * fy + fz * fz <= f2;
   }

   private static double gap(double v, int lo) {
      if (v < lo) {
         return lo - v;
      } else {
         return v > lo + 16 ? v - (lo + 16) : 0.0;
      }
   }

   private static double far(double v, int lo) {
      return Math.max(Math.abs(v - lo), Math.abs(v - (lo + 16)));
   }

   private record Section(class_2818 chunk, int index, int sy, double near) {
   }
}
