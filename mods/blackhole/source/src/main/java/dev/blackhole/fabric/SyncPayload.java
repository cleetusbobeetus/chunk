package dev.blackhole.fabric;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload.Type;
import net.minecraft.resources.ResourceLocation;

public record SyncPayload(boolean pull, float pullSpeed, boolean damage, List<SyncPayload.Hole> holes) implements CustomPacketPayload {
   public static final Type<SyncPayload> TYPE = new Type(ResourceLocation.fromNamespaceAndPath("blackhole", "sync2"));
   public static final StreamCodec<FriendlyByteBuf, SyncPayload> CODEC = CustomPacketPayload.codec(SyncPayload::write, SyncPayload::read);

   private void write(FriendlyByteBuf buf) {
      buf.writeBoolean(this.pull);
      buf.writeFloat(this.pullSpeed);
      buf.writeBoolean(this.damage);
      buf.writeVarInt(this.holes.size());

      for (SyncPayload.Hole h : this.holes) {
         buf.writeVarInt(h.id());
         buf.writeDouble(h.x());
         buf.writeDouble(h.y());
         buf.writeDouble(h.z());
         buf.writeFloat(h.size());
         buf.writeVarInt(h.countdown());
         buf.writeBoolean(h.dormant());
         buf.writeFloat(h.pullBase());
         buf.writeFloat(h.pullRadius());
      }
   }

   private static SyncPayload read(FriendlyByteBuf buf) {
      boolean pull = buf.readBoolean();
      float pullSpeed = buf.readFloat();
      boolean damage = buf.readBoolean();
      int n = buf.readVarInt();
      List<SyncPayload.Hole> holes = new ArrayList<>(n);

      for (int i = 0; i < n; i++) {
         holes.add(
            new SyncPayload.Hole(
               buf.readVarInt(),
               buf.readDouble(),
               buf.readDouble(),
               buf.readDouble(),
               buf.readFloat(),
               buf.readVarInt(),
               buf.readBoolean(),
               buf.readFloat(),
               buf.readFloat()
            )
         );
      }

      return new SyncPayload(pull, pullSpeed, damage, holes);
   }

   public Type<? extends CustomPacketPayload> type() {
      return TYPE;
   }

   public record Hole(int id, double x, double y, double z, float size, int countdown, boolean dormant, float pullBase, float pullRadius) {
   }
}
