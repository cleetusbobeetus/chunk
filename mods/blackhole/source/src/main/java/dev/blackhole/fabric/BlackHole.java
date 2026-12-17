package dev.blackhole.fabric;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public class BlackHole {
   public Vec3 pos = new Vec3(0.0, 64.0, 0.0);
   public float size = 1.0F;
   public int countdown = 100;
   public int id;
   public boolean fed;
   public int huntAge;
   private boolean active;
   private Player target;
   public UUID huntTarget;
   public boolean waiting;
   public boolean rearmed;
   public boolean awaitRespawn;
   public int eatCursor;
   public int dormantAge;
   private int deathsAtStart = -1;

   public BlackHole(int id) {
      this.id = id;
   }

   /** True once a fed (or orphaned) hole has outlived Config.dormantSeconds: BlackHoleManager removes it. */
   public boolean expired() {
      int secs = Config.cache.dormantSeconds;
      return secs > 0 && this.dormantAge >= secs * 20;
   }

   public void tick(ServerLevel level) {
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

   public void clampSize() {
      int cap = Config.cache.sizeCap();
      if (cap > 0 && !(this.size <= cap)) {
         this.size = cap;
      }
   }

   private void tickSize(ServerLevel level, Config c) {
      this.clampSize();
      if (c.grow) {
         int deadline = c.killWithinSeconds * 20;
         boolean hunting = !this.fed && !this.waiting && !this.rearmed && !this.awaitRespawn && this.huntAge < deadline;
         double speed = hunting ? c.huntGrowSpeed : c.growSpeed;
         if (hunting && c.pull && c.huntFastSeconds > 0 && this.huntAge >= c.huntFastSeconds * 20 && this.size > 0.0F) {
            int ticksLeft = Math.max(1, deadline - this.huntAge);
            double reach = 0.0;

            for (ServerPlayer p : this.huntedPlayers(level, c)) {
               if (p.level() == level) {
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

   private double edgeDistance(Player p) {
      AABB b = p.getBoundingBox();
      double dx = Math.max(b.minX, Math.min(this.pos.x, b.maxX)) - this.pos.x;
      double dy = Math.max(b.minY, Math.min(this.pos.y, b.maxY)) - this.pos.y;
      double dz = Math.max(b.minZ, Math.min(this.pos.z, b.maxZ)) - this.pos.z;
      return Math.sqrt(dx * dx + dy * dy + dz * dz);
   }

   private void tickDestruction(ServerLevel level) {
      if (Config.cache.damage) {
         BlackHoleDestroyer.destroy(this, level, (int)this.pos.x, (int)this.pos.y, (int)this.pos.z, (int)this.size);
         List<BitsPayload.Bit> bits = BlackHoleDestroyer.pullSurface(this, level, BlackHoleManager.get(level).size());
         if (!bits.isEmpty()) {
            BitsPayload payload = new BitsPayload(this.id, bits);
            double view = level.getServer().getPlayerList().getViewDistance() * 16.0;
            for (ServerPlayer p : level.players()) {
               if (p.position().distanceTo(this.pos) - this.size <= view && ServerPlayNetworking.canSend(p, BitsPayload.TYPE)) {
                  ServerPlayNetworking.send(p, payload);
               }
            }
         }
      }
   }

   private boolean touches(Player p) {
      AABB b = p.getBoundingBox();
      double cx = Math.max(b.minX, Math.min(this.pos.x, b.maxX));
      double cy = Math.max(b.minY, Math.min(this.pos.y, b.maxY));
      double cz = Math.max(b.minZ, Math.min(this.pos.z, b.maxZ));
      double dx = cx - this.pos.x;
      double dy = cy - this.pos.y;
      double dz = cz - this.pos.z;
      return dx * dx + dy * dy + dz * dz <= (double)this.size * this.size;
   }

   public static Vec3 middle(Player p) {
      return p.position().add(0.0, p.getBbHeight() / 2.0F, 0.0);
   }

   private boolean tickPlayerPull(ServerLevel level) {
      Config c = Config.cache;
      boolean killed = false;
      if (c.pull && this.countdown <= 0) {
         int deadline = c.killWithinSeconds * 20;
         List<ServerPlayer> hunted = this.fed ? List.of() : this.huntedPlayers(level, c);

         for (ServerPlayer p : new ArrayList<>(level.players())) {
            if (!p.isSpectator() && !p.isCreative() && p.isAlive()) {
               Vec3 to = this.pos.subtract(middle(p));
               double dist = to.length();
               if (this.touches(p)) {
                  p.kill(level);
                  killed = true;
               } else if (hunted.contains(p) && this.huntAge >= deadline && dist > 0.001) {
                  double secs = (this.huntAge - deadline) / 20.0;
                  double speed = Math.min(c.huntPullMaxSpeed, c.huntPullStart * Math.pow(c.huntPullRamp, secs));
                  Vec3 pull = to.scale(Math.min(speed, dist) / dist);
                  Vec3 v = p.getDeltaMovement().scale(Math.max(0.0, 1.0 - speed)).add(pull);
                  eatPath(level, p, v);
                  p.setDeltaMovement(v);
                  p.hurtMarked = true;
                  p.fallDistance = 0.0;
               }
            }
         }

         return killed;
      } else {
         return false;
      }
   }

   private void tickHuntClock(ServerLevel level, Config c) {
      if (!this.waiting && !this.rearmed) {
         ServerPlayer t = this.huntTarget == null ? null : level.getServer().getPlayerList().getPlayer(this.huntTarget);
         if (this.awaitRespawn) {
            if (t != null && t.isAlive()) {
               this.awaitRespawn = false;
               this.deathsAtStart = t.getStats().getValue(Stats.CUSTOM.get(Stats.DEATHS));
               this.huntAge = 0;
               if (t.level() != level || this.edgeDistance(t) > c.nearDistance) {
                  this.dropChase();
               }
            }
         } else {
            if (t != null) {
               int deaths = t.getStats().getValue(Stats.CUSTOM.get(Stats.DEATHS));
               if (this.deathsAtStart < 0) {
                  this.deathsAtStart = deaths;
               }

               boolean diedElsewhere = deaths > this.deathsAtStart || !t.isAlive();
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

   private static boolean inEnd(ServerPlayer p) {
      return inEnd(p.level());
   }

   private static boolean inEnd(Level l) {
      return l.dimension() == Level.END;
   }

   private List<ServerPlayer> huntedPlayers(ServerLevel level, Config c) {
      List<ServerPlayer> out = new ArrayList<>();
      ServerPlayer t = this.huntTarget == null ? null : level.getServer().getPlayerList().getPlayer(this.huntTarget);
      if (t == null) {
         for (ServerPlayer p : level.players()) {
            if (p.isAlive() && !p.isSpectator() && !p.isCreative() && this.pos.distanceTo(middle(p)) <= this.size + c.nearDistance) {
               out.add(p);
            }
         }

         return out;
      } else {
         if (t.isAlive() && !t.isSpectator() && !t.isCreative() && (!inEnd(t) || inEnd(level))) {
            out.add(t);
         }

         return out;
      }
   }

   private static void eatPath(ServerLevel level, ServerPlayer p, Vec3 v) {
      AABB box = p.getBoundingBox().expandTowards(v).inflate(0.6);

      for (BlockPos bp : BlockPos.betweenClosed(
         Mth.floor(box.minX), Mth.floor(box.minY), Mth.floor(box.minZ), Mth.floor(box.maxX), Mth.floor(box.maxY), Mth.floor(box.maxZ)
      )) {
         BlockState st = level.getBlockState(bp);
         if (!st.isAir() && !(st.getDestroySpeed(level, bp) < 0.0F)) {
            level.setBlock(bp, Blocks.AIR.defaultBlockState(), 3);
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

   public static double pullStrength(double dist, float base, float radius) {
      return Math.pow(base, dist * 1.5 / (radius * 2.5F));
   }

   private void tickEntityPull(ServerLevel level) {
      Config c = Config.cache;
      if (c.pull) {
         float base = this.pullBase();
         float radius = this.pullRadius();
         List<Entity> all = new ArrayList<>();

         for (Entity e : level.getAllEntities()) {
            all.add(e);
         }

         for (Entity e : all) {
            if (!(e instanceof Player)) {
               double dist = this.pos.distanceTo(e.position());
               Vec3 v = this.pos.subtract(e.position()).normalize().scale(pullStrength(dist, base, radius));
               if (dist > this.size && e.getDeltaMovement().lengthSqr() < 3.0) {
                  e.push(clamp(v.x), clamp(v.y), clamp(v.z));
                  e.hurtMarked = true;
               }

               if (this.countdown <= 0 && dist < this.size) {
                  e.kill(level);
                  e.setDeltaMovement(Vec3.ZERO);
               }
            }
         }
      }
   }

   private void tickTarget(ServerLevel level, Config c) {
      if (c.follow) {
         if (this.target == null || !this.target.isAlive() || this.target.isSpectator() || this.target.isCreative() || this.target.level() != level) {
            this.target = level.players()
               .stream()
               .filter(p -> p.isAlive() && !p.isSpectator() && !p.isCreative())
               .min((a, b) -> Double.compare(a.distanceToSqr(this.pos), b.distanceToSqr(this.pos)))
               .orElse(null);
            if (this.target == null) {
               return;
            }
         }

         Vec3 d = this.target.position().subtract(this.pos);
         double dist = d.length();
         if (!(dist < 1.0E-4)) {
            double step;
            if (!this.fed) {
               int left = Math.max(1, c.killWithinSeconds * 20 - this.huntAge);
               step = Math.max(c.huntSpeed, (dist - this.size * 0.8) / left);
            } else {
               step = c.followSpeed;
            }

            this.pos = this.pos.add(d.scale(Math.min(step, dist) / dist));
         }
      }
   }

   private boolean playerNear(ServerLevel level, double range) {
      for (ServerPlayer p : level.players()) {
         if (p.isAlive() && !p.isSpectator() && !p.isCreative() && p.position().distanceTo(this.pos) <= range) {
            return true;
         }
      }

      return false;
   }

   private static double clamp(double v) {
      return Math.max(-1.0, Math.min(1.0, v));
   }

   public SyncPayload.Hole toSync() {
      return new SyncPayload.Hole(this.id, this.pos.x, this.pos.y, this.pos.z, this.size, this.countdown, !this.active, this.pullBase(), this.pullRadius());
   }
}
