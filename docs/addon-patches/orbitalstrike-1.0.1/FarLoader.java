package dev.orbitalstrike;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.class_1923;
import net.minecraft.class_2378;
import net.minecraft.class_2960;
import net.minecraft.class_3218;
import net.minecraft.class_3230;
import net.minecraft.class_7923;

/**
 * Loads the chunks the wipe reaches beyond the view distance (LeveL Up Legends patch, 1.0.1).
 *
 * The original added every ticket at once (~21 tickets of 17x17 = ~6,000 FULL chunks). Those outrank every other chunk
 * request, so any mod or vanilla code that loads a chunk on the server thread (a stronghold lookup, an Eye of Ender,
 * a spawn search) waited behind all of them: 60+ s and the server watchdog crashed the server. Now one 17x17 batch is
 * loaded at a time, nearest first; the next one starts as soon as it is loaded. The wipe only uses chunks once they are
 * loaded (getChunkNow), so it erases the same land in about the same time.
 */
final class FarLoader {
   private static final int CELL = 8;
   private static final int STEP = 17;
   /** A batch that is not loaded after this long (10 s) no longer holds the next one back. */
   private static final int MAX_WAIT_TICKS = 200;
   static class_3230 TYPE;
   private static final Set<FarLoader> ACTIVE = new LinkedHashSet<>();
   private final class_3218 level;
   /** Centres whose ticket is in place (released together). */
   private final List<class_1923> centres = new ArrayList<>();
   private final ArrayDeque<class_1923> pending = new ArrayDeque<>();
   private class_1923 current;
   private int waited;

   static void init() {
      TYPE = (class_3230)class_2378.method_10230(class_7923.field_55881, class_2960.method_60655("orbitalstrike", "far_wipe"), new class_3230(0L, 2));
      ServerTickEvents.END_SERVER_TICK.register(server -> {
         if (!ACTIVE.isEmpty()) {
            for (FarLoader f : new ArrayList<>(ACTIVE)) {
               f.pump();
            }
         }
      });
   }

   FarLoader(class_3218 level) {
      this.level = level;
   }

   void load(class_1923 centre, int radius) {
      int cells = (radius + CELL) / STEP;
      List<int[]> cellList = new ArrayList<>();

      for (int i = -cells; i <= cells; i++) {
         for (int j = -cells; j <= cells; j++) {
            double nx = Math.max(0, Math.abs(i) * STEP - CELL);
            double nz = Math.max(0, Math.abs(j) * STEP - CELL);
            if (!(Math.sqrt(nx * nx + nz * nz) > radius)) {
               cellList.add(new int[]{i, j});
            }
         }
      }

      cellList.sort(Comparator.comparingInt(c -> c[0] * c[0] + c[1] * c[1]));
      // A new centre (the player moved before lock-on) replaces the batches not started yet; tickets in place stay.
      this.pending.clear();

      for (int[] c : cellList) {
         this.pending.add(new class_1923(centre.field_9181 + c[0] * STEP, centre.field_9180 + c[1] * STEP));
      }

      ACTIVE.add(this);
      this.pump();
   }

   private void pump() {
      if (this.current != null && (this.loaded(this.current) || ++this.waited > MAX_WAIT_TICKS)) {
         this.current = null;
      }

      while (this.current == null && !this.pending.isEmpty()) {
         class_1923 c = this.pending.poll();
         if (!this.centres.contains(c)) {
            this.level.method_14178().method_66009(TYPE, c, CELL);
            this.centres.add(c);
            this.current = c;
            this.waited = 0;
         }
      }

      if (this.current == null && this.pending.isEmpty()) {
         ACTIVE.remove(this);
      }
   }

   private boolean loaded(class_1923 c) {
      for (int dx = -CELL; dx <= CELL; dx++) {
         for (int dz = -CELL; dz <= CELL; dz++) {
            if (this.level.method_14178().method_21730(c.field_9181 + dx, c.field_9180 + dz) == null) {
               return false;
            }
         }
      }

      return true;
   }

   void release() {
      ACTIVE.remove(this);
      this.pending.clear();
      this.current = null;

      for (class_1923 c : this.centres) {
         this.level.method_14178().method_66010(TYPE, c, CELL);
      }

      this.centres.clear();
   }
}
