package dev.blackhole.fabric.client;

import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.blackhole.fabric.BlackHole;
import dev.blackhole.fabric.BitsPayload;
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
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.MultiBufferSource.BufferSource;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap.Types;
import net.minecraft.world.phys.Vec3;

@Environment(EnvType.CLIENT)
public class BlackHoleClient implements ClientModInitializer {
   static final Map<Integer, BlackHoleClient.Hole> HOLES = new HashMap<>();
   static ClientLevel syncedLevel;
   static boolean pull = true;
   static boolean damage = true;
   static float pullSpeed = 0.125F;
   static SphereModel sphere;
   static long lastFrameNanoTime = -1L;
   static final BufferSource OWN_BUFFERS = MultiBufferSource.immediate(new ByteBufferBuilder(2097152));
   private static final int BITS_PER_TICK = 8;
   private static final int MAX_BITS = 1024;

   public void onInitializeClient() {
      sphere = SphereModel.load();
      ClientPlayNetworking.registerGlobalReceiver(SyncPayload.TYPE, (payload, ctx) -> ctx.client().execute(() -> apply(payload)));
      ClientPlayNetworking.registerGlobalReceiver(BitsPayload.TYPE, (payload, ctx) -> ctx.client().execute(() -> bits(payload)));
      ClientPlayConnectionEvents.DISCONNECT.register((Disconnect)(h, c) -> HOLES.clear());
      ClientTickEvents.END_CLIENT_TICK.register(BlackHoleClient::tick);
      WorldRenderEvents.AFTER_ENTITIES.register(BlackHoleClient::render);
      HudElementRegistry.addLast(ResourceLocation.fromNamespaceAndPath("blackhole", "blackout"), BlackHoleClient::blackout);
      if (Boolean.getBoolean("blackhole.selftest")) {
         SelfTest.register();
      }
   }

   private static void apply(SyncPayload p) {
      Minecraft mc = Minecraft.getInstance();
      if (mc.level != syncedLevel) {
         HOLES.clear();
         syncedLevel = mc.level;
      }

      pull = p.pull();
      pullSpeed = p.pullSpeed();
      damage = p.damage();
      Set<Integer> seen = new HashSet<>();

      for (SyncPayload.Hole s : p.holes()) {
         seen.add(s.id());
         BlackHoleClient.Hole h = HOLES.computeIfAbsent(s.id(), k -> new BlackHoleClient.Hole());
         h.pos = new Vec3(s.x(), s.y(), s.z());
         h.size = s.size();
         h.countdown = s.countdown();
         h.dormant = s.dormant();
         h.pullBase = s.pullBase();
         h.pullRadius = s.pullRadius();
      }

      HOLES.keySet().retainAll(seen);
   }

   private static boolean active(Minecraft mc) {
      if (mc.level != null && mc.level == syncedLevel) {
         return !HOLES.isEmpty();
      } else {
         HOLES.clear();
         return false;
      }
   }

   private static void tick(Minecraft mc) {
      if (active(mc) && mc.player != null) {
         ClientLevel level = mc.level;

         for (BlackHoleClient.Hole h : HOLES.values()) {
            if (h.countdown <= 0) {
               double view = mc.options.getEffectiveRenderDistance() * 16.0;

               if (pull) {
                  for (Player p : level.players()) {
                     if (!p.isSpectator() && !p.isCreative()) {
                        Vec3 to = h.pos.subtract(BlackHole.middle(p));
                        double dist = to.length();
                        if (dist < 0.001) {
                           p.setDeltaMovement(Vec3.ZERO);
                        } else if (dist > h.size) {
                           Vec3 v = to.normalize().scale(BlackHole.pullStrength(dist, h.pullBase, h.pullRadius));
                           if (p.getDeltaMovement().lengthSqr() < 3.0) {
                              p.push(clamp(v.x), clamp(v.y), clamp(v.z));
                              p.hurtMarked = true;
                           }
                        } else {
                           p.setDeltaMovement(to.scale(Math.min(0.5, 1.0 / dist)));
                           p.fallDistance = 0.0;
                        }
                     }
                  }
               }
            }
         }
      }
   }

   /** Blocks the server just removed for hole {@code p.hole()}: fly exactly those into it. */
   private static void bits(BitsPayload p) {
      Minecraft mc = Minecraft.getInstance();
      if (mc.level == null || mc.level != syncedLevel) return;
      BlackHoleClient.Hole h = HOLES.get(p.hole());
      if (h == null) return;
      int cap = MAX_BITS / Math.max(1, HOLES.size());
      for (BitsPayload.Bit b : p.bits()) {
         if (h.particles.size() >= cap) break;
         BlockState st = Block.stateById(b.state());
         if (!st.isAir()) h.particles.add(new BlackHoleClient.Bit(new Vec3(b.x(), b.y(), b.z()), st));
      }
   }

   private static double clamp(double v) {
      return Math.max(-1.0, Math.min(1.0, v));
   }

   private static void render(WorldRenderContext ctx) {
      Minecraft mc = Minecraft.getInstance();
      if (lastFrameNanoTime == -1L) {
         lastFrameNanoTime = System.nanoTime();
      }

      float delta = Math.min(0.375F, (float)(System.nanoTime() - lastFrameNanoTime) / 4.0E7F);
      lastFrameNanoTime = System.nanoTime();
      if (active(mc) && mc.player != null) {
         PoseStack ms = ctx.matrices();
         BufferSource buffers = OWN_BUFFERS;
         Vec3 cam = mc.gameRenderer.getMainCamera().getPosition();
         VertexConsumer vc = buffers.getBuffer(RenderType.debugQuads());
         double view = mc.options.getEffectiveRenderDistance() * 16.0;

         for (BlackHoleClient.Hole h : HOLES.values()) {
            if (!(h.pos.distanceTo(cam) - h.size > view)) {
               ms.pushPose();
               ms.translate(h.pos.x - cam.x, h.pos.y - cam.y, h.pos.z - cam.z);
               ms.scale(h.size, h.size, h.size);
               sphere.emit(ms.last(), vc);
               ms.popPose();
            }
         }

         buffers.endBatch();
         if (pull) {
            Vec3 me = mc.player.position();

            for (BlackHoleClient.Hole hx : HOLES.values()) {
               Iterator<BlackHoleClient.Bit> it = hx.particles.iterator();

               while (it.hasNext()) {
                  BlackHoleClient.Bit b = it.next();
                  if (!(b.pos.distanceTo(hx.pos) < hx.size) && !(b.pos.distanceTo(me) > view)) {
                     b.pos = b.pos.subtract(b.pos.subtract(hx.pos).normalize().scale(delta * 0.5F));
                     if (b.state.getBlock().asItem() != Items.AIR) {
                        ms.pushPose();
                        ms.translate(b.pos.x - cam.x - 0.5, b.pos.y - cam.y - 0.5, b.pos.z - cam.z - 0.5);
                        mc.getBlockRenderer().renderSingleBlock(b.state, ms, buffers, 15728880, OverlayTexture.NO_OVERLAY);
                        ms.popPose();
                     }
                  } else {
                     it.remove();
                  }
               }
            }

            buffers.endBatch();
         }
      }
   }

   private static void blackout(GuiGraphics g, DeltaTracker t) {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player != null && mc.level != null && mc.level == syncedLevel) {
         for (BlackHoleClient.Hole h : HOLES.values()) {
            if (h.pos.subtract(0.0, 1.75, 0.0).distanceTo(mc.player.position()) <= h.size) {
               g.fill(0, 0, g.guiWidth(), g.guiHeight(), -16777216);
               return;
            }
         }
      }
   }

   @Environment(EnvType.CLIENT)
   static final class Bit {
      Vec3 pos;
      final BlockState state;

      Bit(Vec3 pos, BlockState state) {
         this.pos = pos;
         this.state = state;
      }
   }

   @Environment(EnvType.CLIENT)
   static final class Hole {
      Vec3 pos;
      float size;
      int countdown;
      boolean dormant;
      float pullBase = 0.125F;
      float pullRadius = 1.0F;
      final List<BlackHoleClient.Bit> particles = new ArrayList<>();
   }
}
