package dev.blackhole.fabric;

import it.unimi.dsi.fastutil.longs.Long2FloatOpenHashMap;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.class_1297;
import net.minecraft.class_1657;
import net.minecraft.class_1937;
import net.minecraft.class_2246;
import net.minecraft.class_2338;
import net.minecraft.class_238;
import net.minecraft.class_243;
import net.minecraft.class_2680;
import net.minecraft.class_3218;
import net.minecraft.class_3222;
import net.minecraft.class_3468;
import net.minecraft.class_3532;

public class BlackHole {
   public class_243 pos = new class_243(0.0, 64.0, 0.0);
   public float size = 1.0F;
   public int countdown = 100;
   public int id;
   public boolean fed;
   public int huntAge;
   private boolean active;
   private class_1657 target;
   public UUID huntTarget;
   public boolean waiting;
   public boolean rearmed;
   public boolean awaitRespawn;
   public int dormantAge;
   public double clearRadius;
   public final Long2FloatOpenHashMap eatenTo = new Long2FloatOpenHashMap();
   public boolean topBlocked;
   public long nextTopCheck;
   private int deathsAtStart;
   public static final double MAX_PULL_SPEED = Math.sqrt(3.0);

   public BlackHole(int id) {
      this.eatenTo.defaultReturnValue(-1.0F);
      this.topBlocked = true;
      this.deathsAtStart = -1;
      this.id = id;
   }

   /** True once a fed (or orphaned) hole has outlived Config.dormantSeconds: BlackHoleManager removes it. */
   public boolean expired() {
      int secs = Config.cache.dormantSeconds;
      return secs > 0 && this.dormantAge >= secs * 20;
   }

   public void clampSize() {
      int cap = Config.cache.sizeCap();
      if (cap > 0 && !(this.size <= cap)) {
         this.size = cap;
      }
   }

   public void tick(class_3218 level) {
      Config c = Config.cache;
      if (this.fed || this.awaitRespawn) {
         this.dormantAge++;
      }

      if (this.countdown > 0) {
         this.countdown--;
         if (!this.fed && c.pull) {
            this.tickHuntClock(level, c);
         }

         this.tickSize(level, c);
         this.active = false;
      } else {
         this.active = this.playerNear(level, this.size + c.nearDistance);
         if (!this.fed && c.pull) {
            this.tickHuntClock(level, c);
         }

         this.tickSize(level, c);
         this.tickDestruction(level);
         boolean killed = this.tickPlayerPull(level);
         this.tickEntityPull(level);
         if (this.active) {
            this.tickTarget(level, c);
         }

         if (killed) {
            this.fed = true;
            this.target = null;
         }
      }
   }

   private void tickSize(class_3218 level, Config c) {
      this.clampSize();
      if (c.grow) {
         int deadline = c.killWithinSeconds * 20;
         boolean hunting = !this.fed && !this.waiting && !this.rearmed && !this.awaitRespawn && this.huntAge < deadline;
         double speed = hunting ? c.huntGrowSpeed : c.growSpeed;
         if (hunting && c.pull && c.huntFastSeconds > 0 && this.huntAge >= c.huntFastSeconds * 20 && this.size > 0.0F) {
            int ticksLeft = Math.max(1, deadline - this.huntAge);
            double reach = 0.0;

            for (class_3222 p : this.huntedPlayers(level, c)) {
               if (p.method_51469() == level) {
                  reach = Math.max(reach, this.edgeDistance(p));
               }
            }

            if (reach > this.size) {
               speed = Math.max(speed, Math.pow(reach / this.size, 1.0 / ticksLeft) - 1.0);
            }
         }

         this.size = (float)(this.size * (1.0 + speed));
         this.clampSize();
      }
   }

   private double edgeDistance(class_1657 p) {
      class_238 b = p.method_5829();
      double dx = Math.max(b.field_1323, Math.min(this.pos.field_1352, b.field_1320)) - this.pos.field_1352;
      double dy = Math.max(b.field_1322, Math.min(this.pos.field_1351, b.field_1325)) - this.pos.field_1351;
      double dz = Math.max(b.field_1321, Math.min(this.pos.field_1350, b.field_1324)) - this.pos.field_1350;
      return Math.sqrt(dx * dx + dy * dy + dz * dz);
   }

   private void tickDestruction(class_3218 level) {
      if (Config.cache.damage) {
         BlackHoleDestroyer.destroy(this, level);
      }
   }

   private boolean touches(class_1657 p) {
      class_238 b = p.method_5829();
      double cx = Math.max(b.field_1323, Math.min(this.pos.field_1352, b.field_1320));
      double cy = Math.max(b.field_1322, Math.min(this.pos.field_1351, b.field_1325));
      double cz = Math.max(b.field_1321, Math.min(this.pos.field_1350, b.field_1324));
      double dx = cx - this.pos.field_1352;
      double dy = cy - this.pos.field_1351;
      double dz = cz - this.pos.field_1350;
      return dx * dx + dy * dy + dz * dz <= (double)this.size * this.size;
   }

   public static class_243 middle(class_1657 p) {
      return p.method_73189().method_1031(0.0, p.method_17682() / 2.0F, 0.0);
   }

   private boolean tickPlayerPull(class_3218 level) {
      Config c = Config.cache;
      boolean killed = false;
      if (c.pull && this.countdown <= 0) {
         int deadline = c.killWithinSeconds * 20;
         List<class_3222> hunted = this.fed ? List.of() : this.huntedPlayers(level, c);

         for (class_3222 p : new ArrayList<>(level.method_18456())) {
            if (!p.method_7325() && !p.method_68878() && p.method_5805()) {
               class_243 to = this.pos.method_1020(middle(p));
               double dist = to.method_1033();
               if (this.touches(p)) {
                  p.method_5768(level);
                  killed = true;
               } else if (hunted.contains(p) && this.huntAge >= deadline && dist > 0.001) {
                  double secs = (this.huntAge - deadline) / 20.0;
                  double top = Math.min(c.huntPullMaxSpeed, c.huntPullStart * Math.pow(c.huntPullRamp, secs));
                  class_243 v = p.method_18798().method_1021(0.91).method_1019(to.method_1021(top * 0.09 / dist));
                  if (v.method_1033() > c.huntPullMaxSpeed) {
                     v = v.method_1029().method_1021(c.huntPullMaxSpeed);
                  }

                  eatPath(level, p, v);
                  p.method_18799(v);
                  p.field_6037 = true;
                  p.field_6017 = 0.0;
                  PullState.mark(p);
               }
            }
         }

         return killed;
      } else {
         return false;
      }
   }

   private void tickHuntClock(class_3218 level, Config c) {
      if (!this.waiting && !this.rearmed) {
         class_3222 t = this.huntTarget == null ? null : level.method_8503().method_3760().method_14602(this.huntTarget);
         if (this.awaitRespawn) {
            if (t != null && t.method_5805()) {
               this.awaitRespawn = false;
               this.deathsAtStart = t.method_14248().method_15025(class_3468.field_15419.method_14956(class_3468.field_15421));
               this.huntAge = 0;
               if (t.method_51469() != level || this.edgeDistance(t) > c.nearDistance) {
                  this.dropChase();
               }
            }
         } else {
            if (t != null) {
               int deaths = t.method_14248().method_15025(class_3468.field_15419.method_14956(class_3468.field_15421));
               if (this.deathsAtStart < 0) {
                  this.deathsAtStart = deaths;
               }

               boolean diedElsewhere = deaths > this.deathsAtStart || !t.method_5805();
               if (diedElsewhere || inEnd(t) && !inEnd(level)) {
                  this.dropChase();
                  return;
               }
            }

            this.huntAge++;
         }
      } else {
         this.dropChase();
      }
   }

   private void dropChase() {
      this.fed = true;
      this.waiting = false;
      this.rearmed = false;
      this.huntAge = 0;
   }

   private static boolean inEnd(class_3222 p) {
      return inEnd(p.method_51469());
   }

   private static boolean inEnd(class_1937 l) {
      return l.method_27983() == class_1937.field_25181;
   }

   private List<class_3222> huntedPlayers(class_3218 level, Config c) {
      List<class_3222> out = new ArrayList<>();
      class_3222 t = this.huntTarget == null ? null : level.method_8503().method_3760().method_14602(this.huntTarget);
      if (t == null) {
         for (class_3222 p : level.method_18456()) {
            if (p.method_5805() && !p.method_7325() && !p.method_68878() && this.pos.method_1022(middle(p)) <= this.size + c.nearDistance) {
               out.add(p);
            }
         }

         return out;
      } else {
         if (t.method_5805() && !t.method_7325() && !t.method_68878() && (!inEnd(t) || inEnd(level))) {
            out.add(t);
         }

         return out;
      }
   }

   private static void eatPath(class_3218 level, class_3222 p, class_243 v) {
      class_238 box = p.method_5829().method_1012(v.field_1352, 0.0, v.field_1350).method_1009(0.6, 0.0, 0.6);
      int minY = class_3532.method_15357(box.field_1322 + 0.01);
      int maxY = class_3532.method_15357(box.field_1325 - 0.01);

      for (class_2338 bp : class_2338.method_10094(
         class_3532.method_15357(box.field_1323),
         minY,
         class_3532.method_15357(box.field_1321),
         class_3532.method_15357(box.field_1320),
         maxY,
         class_3532.method_15357(box.field_1324)
      )) {
         class_2680 st = level.method_8320(bp);
         if (!st.method_26215() && !(st.method_26214(level, bp) < 0.0F)) {
            level.method_8652(bp, class_2246.field_10124.method_9564(), 3);
         }
      }
   }

   public float pullBase() {
      Config c = Config.cache;
      if (!this.fed && !(c.huntPullMax <= c.pullSpeed)) {
         int start = 100;
         int end = Math.max(start + 1, c.killWithinSeconds * 20 - 60);
         float boost = Math.max(0.0F, Math.min(1.0F, (float)(this.huntAge - start) / (end - start)));
         return c.pullSpeed + (c.huntPullMax - c.pullSpeed) * boost;
      } else {
         return c.pullSpeed;
      }
   }

   public float pullRadius() {
      return Math.max(this.size, (float)Config.cache.pullMinRadius);
   }

   public static double speedToward(class_243 velocity, class_243 dir) {
      return velocity.field_1352 * dir.field_1352 + Math.max(0.0, velocity.field_1351) * dir.field_1351 + velocity.field_1350 * dir.field_1350;
   }

   public static double pullStrength(double dist, float base, float radius) {
      return Math.pow(base, dist * 1.5 / (radius * 2.5F));
   }

   private void tickEntityPull(class_3218 level) {
      Config c = Config.cache;
      if (c.pull) {
         float base = this.pullBase();
         float radius = this.pullRadius();
         List<class_1297> all = new ArrayList<>();

         for (class_1297 e : level.method_27909()) {
            all.add(e);
         }

         for (class_1297 e : all) {
            if (!(e instanceof class_1657)) {
               double dist = this.pos.method_1022(e.method_73189());
               class_243 dir = this.pos.method_1020(e.method_73189()).method_1029();
               class_243 v = dir.method_1021(pullStrength(dist, base, radius));
               if (dist > this.size && speedToward(e.method_18798(), dir) < MAX_PULL_SPEED) {
                  e.method_5762(clamp(v.field_1352), clamp(v.field_1351), clamp(v.field_1350));
                  e.field_6037 = true;
               }

               if (this.countdown <= 0 && dist < this.size) {
                  e.method_5768(level);
                  e.method_18799(class_243.field_1353);
               }
            }
         }
      }
   }

   private void tickTarget(class_3218 level, Config c) {
      if (c.follow) {
         if (this.target == null
            || !this.target.method_5805()
            || this.target.method_7325()
            || this.target.method_68878()
            || this.target.method_73183() != level) {
            this.target = level.method_18456()
               .stream()
               .filter(p -> p.method_5805() && !p.method_7325() && !p.method_68878())
               .min((a, b) -> Double.compare(a.method_5707(this.pos), b.method_5707(this.pos)))
               .orElse(null);
            if (this.target == null) {
               return;
            }
         }

         class_243 d = this.target.method_73189().method_1020(this.pos);
         double dist = d.method_1033();
         if (!(dist < 1.0E-4)) {
            double step;
            if (!this.fed) {
               int left = Math.max(1, c.killWithinSeconds * 20 - this.huntAge);
               step = Math.max(c.huntSpeed, (dist - this.size * 0.8) / left);
            } else {
               step = c.followSpeed;
            }

            this.pos = this.pos.method_1019(d.method_1021(Math.min(step, dist) / dist));
         }
      }
   }

   private boolean playerNear(class_3218 level, double range) {
      for (class_3222 p : level.method_18456()) {
         if (p.method_5805() && !p.method_7325() && !p.method_68878() && p.method_73189().method_1022(this.pos) <= range) {
            return true;
         }
      }

      return false;
   }

   private static double clamp(double v) {
      return Math.max(-1.0, Math.min(1.0, v));
   }

   public SyncPayload.Hole toSync() {
      return new SyncPayload.Hole(
         this.id, this.pos.field_1352, this.pos.field_1351, this.pos.field_1350, this.size, this.countdown, !this.active, this.pullBase(), this.pullRadius()
      );
   }
}
