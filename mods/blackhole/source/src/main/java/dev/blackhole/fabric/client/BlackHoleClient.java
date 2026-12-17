package dev.blackhole.fabric.client;

import dev.blackhole.fabric.BitsPayload;
import dev.blackhole.fabric.BlackHole;
import dev.blackhole.fabric.PullState;
import dev.blackhole.fabric.SyncPayload;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents.Disconnect;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents;
import net.minecraft.class_1657;
import net.minecraft.class_1802;
import net.minecraft.class_1921;
import net.minecraft.class_2246;
import net.minecraft.class_2248;
import net.minecraft.class_2338;
import net.minecraft.class_2404;
import net.minecraft.class_243;
import net.minecraft.class_2680;
import net.minecraft.class_2960;
import net.minecraft.class_310;
import net.minecraft.class_332;
import net.minecraft.class_3486;
import net.minecraft.class_4587;
import net.minecraft.class_4588;
import net.minecraft.class_4597;
import net.minecraft.class_4608;
import net.minecraft.class_638;
import net.minecraft.class_9779;
import net.minecraft.class_9799;
import net.minecraft.class_4597.class_4598;

@Environment(EnvType.CLIENT)
public class BlackHoleClient implements ClientModInitializer {
   static final Map<Integer, BlackHoleClient.Hole> HOLES = new HashMap<>();
   static class_638 syncedLevel;
   static boolean pull = true;
   static boolean damage = true;
   static float pullSpeed = 0.125F;
   static SphereModel sphere;
   static long lastFrameNanoTime = -1L;
   static final class_4598 OWN_BUFFERS = class_4597.method_22991(new class_9799(2097152));
   private static final int MAX_BITS = 8192;
   private static final int MAX_DRAWN = 1536;
   static int bitsReceived;

   public void onInitializeClient() {
      sphere = SphereModel.load();
      ClientPlayNetworking.registerGlobalReceiver(SyncPayload.TYPE, (payload, ctx) -> ctx.client().execute(() -> apply(payload)));
      ClientPlayNetworking.registerGlobalReceiver(BitsPayload.TYPE, (payload, ctx) -> ctx.client().execute(() -> addBits(payload)));
      ClientPlayConnectionEvents.DISCONNECT.register((Disconnect)(h, c) -> HOLES.clear());
      ClientTickEvents.END_CLIENT_TICK.register(BlackHoleClient::tick);
      WorldRenderEvents.AFTER_ENTITIES.register(BlackHoleClient::render);
      HudElementRegistry.addLast(class_2960.method_60655("blackhole", "blackout"), BlackHoleClient::blackout);
      if (Boolean.getBoolean("blackhole.selftest")) {
         SelfTest.register();
      }
   }

   private static void apply(SyncPayload p) {
      class_310 mc = class_310.method_1551();
      if (mc.field_1687 != syncedLevel) {
         HOLES.clear();
         syncedLevel = mc.field_1687;
      }

      pull = p.pull();
      pullSpeed = p.pullSpeed();
      damage = p.damage();
      Set<Integer> seen = new HashSet<>();

      for (SyncPayload.Hole s : p.holes()) {
         seen.add(s.id());
         BlackHoleClient.Hole h = HOLES.computeIfAbsent(s.id(), k -> new BlackHoleClient.Hole());
         h.pos = new class_243(s.x(), s.y(), s.z());
         h.size = s.size();
         h.countdown = s.countdown();
         h.dormant = s.dormant();
         h.pullBase = s.pullBase();
         h.pullRadius = s.pullRadius();
      }

      HOLES.keySet().retainAll(seen);
   }

   private static boolean active(class_310 mc) {
      if (mc.field_1687 != null && mc.field_1687 == syncedLevel) {
         return !HOLES.isEmpty();
      } else {
         HOLES.clear();
         return false;
      }
   }

   private static void tick(class_310 mc) {
      if (active(mc) && mc.field_1724 != null) {
         class_638 level = mc.field_1687;

         for (BlackHoleClient.Hole h : HOLES.values()) {
            if (h.countdown <= 0 && pull) {
               for (class_1657 p : level.method_18456()) {
                  if (!p.method_7325() && !p.method_68878()) {
                     class_243 to = h.pos.method_1020(BlackHole.middle(p));
                     double dist = to.method_1033();
                     if (dist < 0.001) {
                        p.method_18799(class_243.field_1353);
                     } else if (dist > h.size) {
                        class_243 dir = to.method_1029();
                        double strength = BlackHole.pullStrength(dist, h.pullBase, h.pullRadius);
                        class_243 v = dir.method_1021(strength);
                        if (strength >= 0.02) {
                           PullState.mark(p);
                        }

                        if (BlackHole.speedToward(p.method_18798(), dir) < BlackHole.MAX_PULL_SPEED) {
                           p.method_5762(clamp(v.field_1352), clamp(v.field_1351), clamp(v.field_1350));
                           p.field_6037 = true;
                        }
                     } else {
                        p.method_18799(to.method_1021(Math.min(0.5, 1.0 / dist)));
                        PullState.mark(p);
                        p.field_6017 = 0.0;
                     }
                  }
               }
            }
         }
      }
   }

   private static void addBits(BitsPayload p) {
      class_310 mc = class_310.method_1551();
      if (active(mc) && mc.field_1724 != null) {
         int cap = 8192 / Math.max(1, HOLES.size());
         double view = mc.field_1690.method_38521() * 16.0;

         for (BitsPayload.Bit b : p.bits()) {
            BlackHoleClient.Hole h = HOLES.get(b.hole());
            if (h != null) {
               while (h.particles.size() >= cap && !h.particles.isEmpty()) {
                  h.particles.remove(0);
               }

               class_243 at = new class_243(b.x(), b.y(), b.z());
               class_2680 st = class_2248.method_9531(b.stateId());
               class_2338 bp = new class_2338(b.x(), b.y(), b.z());
               if (mc.field_1687.method_8320(bp) == st) {
                  mc.field_1687.method_8652(bp, class_2246.field_10124.method_9564(), 3);
               }

               bitsReceived++;
               if (!(at.method_1022(mc.field_1724.method_73189()) > view)) {
                  h.particles.add(new BlackHoleClient.Bit(at, st));
               }
            }
         }
      }
   }

   private static double clamp(double v) {
      return Math.max(-1.0, Math.min(1.0, v));
   }

   private static void render(WorldRenderContext ctx) {
      class_310 mc = class_310.method_1551();
      if (lastFrameNanoTime == -1L) {
         lastFrameNanoTime = System.nanoTime();
      }

      float delta = Math.min(0.375F, (float)(System.nanoTime() - lastFrameNanoTime) / 4.0E7F);
      float seconds = Math.min(0.1F, (float)(System.nanoTime() - lastFrameNanoTime) / 1.0E9F);
      lastFrameNanoTime = System.nanoTime();
      if (active(mc) && mc.field_1724 != null) {
         class_4587 ms = ctx.matrices();
         class_4598 buffers = OWN_BUFFERS;
         class_243 cam = mc.field_1773.method_19418().method_19326();
         class_4588 vc = buffers.method_73477(class_1921.method_49042());
         double view = mc.field_1690.method_38521() * 16.0;

         for (BlackHoleClient.Hole h : HOLES.values()) {
            if (!(h.pos.method_1022(cam) - h.size > view)) {
               ms.method_22903();
               ms.method_22904(h.pos.field_1352 - cam.field_1352, h.pos.field_1351 - cam.field_1351, h.pos.field_1350 - cam.field_1350);
               ms.method_22905(h.size, h.size, h.size);
               sphere.emit(ms.method_23760(), vc);
               ms.method_22909();
            }
         }

         buffers.method_22993();
         if (pull) {
            class_243 me = mc.field_1724.method_73189();

            for (BlackHoleClient.Hole hx : HOLES.values()) {
               int drawn = 0;
               Iterator<BlackHoleClient.Bit> it = hx.particles.iterator();

               while (it.hasNext()) {
                  BlackHoleClient.Bit b = it.next();
                  if (!(b.pos.method_1022(hx.pos) < hx.size) && !(b.pos.method_1022(me) > view)) {
                     double step = Math.min(b.pos.method_1022(hx.pos), seconds * (10.0 + hx.size * 0.5));
                     b.pos = b.pos.method_1020(b.pos.method_1020(hx.pos).method_1029().method_1021(step));
                     class_2680 draw = b.state;
                     if (draw.method_26204() instanceof class_2404) {
                        draw = draw.method_26227().method_15767(class_3486.field_15518)
                           ? class_2246.field_10092.method_9564()
                           : class_2246.field_10271.method_9564();
                     } else if (draw.method_26204().method_8389() == class_1802.field_8162) {
                        continue;
                     }

                     if (drawn < 1536 && !(b.pos.method_1025(cam) > view * view)) {
                        drawn++;
                        ms.method_22903();
                        ms.method_22904(
                           b.pos.field_1352 - cam.field_1352 - 0.5, b.pos.field_1351 - cam.field_1351 - 0.5, b.pos.field_1350 - cam.field_1350 - 0.5
                        );
                        mc.method_1541().method_3353(draw, ms, buffers, 15728880, class_4608.field_21444);
                        ms.method_22909();
                     }
                  } else {
                     it.remove();
                  }
               }
            }

            buffers.method_22993();
         }
      }
   }

   private static void blackout(class_332 g, class_9779 t) {
      class_310 mc = class_310.method_1551();
      if (mc.field_1724 != null && mc.field_1687 != null && mc.field_1687 == syncedLevel) {
         for (BlackHoleClient.Hole h : HOLES.values()) {
            if (h.pos.method_1023(0.0, 1.75, 0.0).method_1022(mc.field_1724.method_73189()) <= h.size) {
               g.method_25294(0, 0, g.method_51421(), g.method_51443(), -16777216);
               return;
            }
         }
      }
   }

   @Environment(EnvType.CLIENT)
   static final class Bit {
      class_243 pos;
      final class_2680 state;
      final class_2338 from;

      Bit(class_243 pos, class_2680 state) {
         this.pos = pos;
         this.state = state;
         this.from = class_2338.method_49638(pos);
      }
   }

   @Environment(EnvType.CLIENT)
   static final class Hole {
      class_243 pos;
      float size;
      int countdown;
      boolean dormant;
      float pullBase = 0.125F;
      float pullRadius = 1.0F;
      final List<BlackHoleClient.Bit> particles = new ArrayList<>();
   }
}
