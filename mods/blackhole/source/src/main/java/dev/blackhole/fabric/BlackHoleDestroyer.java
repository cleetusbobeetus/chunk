package dev.blackhole.fabric;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.network.protocol.game.ClientboundLevelChunkWithLightPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.levelgen.Heightmap.Types;

public final class BlackHoleDestroyer {
   private static final BlockState AIR = Blocks.AIR.defaultBlockState();
   private static final int SECTION_BUDGET = 16;
   private static final int MAX_CHUNK_RADIUS = 40;

   public static void destroy(BlackHole hole, ServerLevel level, int x, int y, int z, int size) {
      int r = Math.max(1, (int)(size * 1.5F));
      long r2 = (long)r * r;
      int ccx = x >> 4;
      int ccz = z >> 4;
      int chunks = Math.min(40, (r >> 4) + 1);
      List<BlackHoleDestroyer.Section> candidates = new ArrayList<>();

      for (int cx = ccx - chunks; cx <= ccx + chunks; cx++) {
         for (int cz = ccz - chunks; cz <= ccz + chunks; cz++) {
            LevelChunk chunk = level.getChunkSource().getChunkNow(cx, cz);
            if (chunk != null) {
               boolean near = Math.abs(cx - ccx) <= 1 && Math.abs(cz - ccz) <= 1;
               long dxMin = axisGap(x, cx * 16);
               long dzMin = axisGap(z, cz * 16);
               if (near || dxMin * dxMin + dzMin * dzMin <= r2) {
                  LevelChunkSection[] sections = chunk.getSections();

                  for (int si = 0; si < sections.length; si++) {
                     LevelChunkSection section = sections[si];
                     if (section != null && !section.hasOnlyAir()) {
                        int sy = chunk.getSectionYFromSectionIndex(si);
                        long dyMin = axisGap(y, sy * 16);
                        boolean inside = near && sy == y >> 4;
                        if (inside || dxMin * dxMin + dzMin * dzMin + dyMin * dyMin <= r2) {
                           candidates.add(new BlackHoleDestroyer.Section(chunk, si, sy));
                        }
                     }
                  }
               }
            }
         }
      }

      if (!candidates.isEmpty()) {
         Set<LevelChunk> changed = new LinkedHashSet<>();
         int n = candidates.size();
         int start = Math.floorMod(hole.eatCursor, n);
         int count = Math.min(16, n);

         for (int c = 0; c < count; c++) {
            BlackHoleDestroyer.Section s = candidates.get((start + c) % n);
            LevelChunkSection section = s.chunk().getSections()[s.index()];
            int cx = s.chunk().getPos().x;
            int czx = s.chunk().getPos().z;

            for (int i = 0; i < 16; i++) {
               for (int j = 0; j < 16; j++) {
                  for (int k = 0; k < 16; k++) {
                     int bx = cx * 16 + i;
                     int by = s.sy() * 16 + j;
                     int bz = czx * 16 + k;
                     long d = (long)(bx - x) * (bx - x) + (long)(by - y) * (by - y) + (long)(bz - z) * (bz - z);
                     if (d <= r2) {
                        BlockState old = section.getBlockState(i, j, k);
                        if (!old.isAir()) {
                           section.setBlockState(i, j, k, AIR);
                           if (old.hasBlockEntity()) {
                              s.chunk().removeBlockEntity(new BlockPos(bx, by, bz));
                           }

                           changed.add(s.chunk());
                        }
                     }
                  }
               }
            }
         }

         hole.eatCursor = start + count;

         for (LevelChunk chunk : changed) {
            chunk.markUnsaved();
            ClientboundLevelChunkWithLightPacket pkt = new ClientboundLevelChunkWithLightPacket(chunk, level.getLightEngine(), null, null);

            for (ServerPlayer p : level.getChunkSource().chunkMap.getPlayers(chunk.getPos(), false)) {
               p.connection.send(pkt);
            }
         }
      }
   }

   /** Surface blocks pulled per tick, shared by every hole in the level (the client used to fake 8 per tick). */
   private static final int PULL_PER_TICK = 8;

   /**
    * Pulls surface blocks toward the hole: each picked block is removed from the world NOW and sent to the players'
    * games, which fly that exact block into the hole. (2.0.0 flew client-side copies while the real block stayed.)
    */
   public static List<BitsPayload.Bit> pullSurface(BlackHole hole, ServerLevel level, int holes) {
      int perTick = Math.max(1, PULL_PER_TICK / Math.max(1, holes));
      double reach = Math.max(6.0, hole.size * 2.5);
      List<BitsPayload.Bit> bits = new ArrayList<>();
      for (int attempt = 0; attempt < perTick * 4 && bits.size() < perTick; attempt++) {
         double ang = level.random.nextDouble() * Math.PI * 2.0;
         double r = reach * Math.sqrt(level.random.nextDouble());
         int bx = (int)Math.floor(hole.pos.x + Math.cos(ang) * r);
         int bz = (int)Math.floor(hole.pos.z + Math.sin(ang) * r);
         LevelChunk chunk = level.getChunkSource().getChunkNow(bx >> 4, bz >> 4);
         if (chunk == null) continue;
         int topY = chunk.getHeight(Types.MOTION_BLOCKING, bx & 15, bz & 15);
         // a bowl under the hole (it floats ~6 blocks up), never an endless shaft
         if (topY < level.getMinY() || Math.abs(topY + 0.5 - hole.pos.y) > reach + 6.0) continue;
         BlockPos top = new BlockPos(bx, topY, bz);
         BlockState st = chunk.getBlockState(top);
         if (st.isAir() || st.getBlock() instanceof LiquidBlock || st.getDestroySpeed(level, top) < 0.0F) continue;
         level.setBlock(top, AIR, 3);
         bits.add(new BitsPayload.Bit(bx, topY, bz, Block.getId(st)));
      }
      return bits;
   }

   private static long axisGap(int v, int lo) {
      if (v < lo) {
         return lo - v;
      } else {
         return v > lo + 15 ? v - (lo + 15) : 0L;
      }
   }

   private record Section(LevelChunk chunk, int index, int sy) {
   }
}
