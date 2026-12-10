package dev.blackhole.fabric;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** Server → client: surface blocks the server just removed for a hole; the client flies exactly these into it. */
public record BitsPayload(int hole, List<BitsPayload.Bit> bits) implements CustomPacketPayload {
   public static final Type<BitsPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath("blackhole", "bits"));
   public static final StreamCodec<FriendlyByteBuf, BitsPayload> CODEC = CustomPacketPayload.codec(BitsPayload::write, BitsPayload::read);

   private void write(FriendlyByteBuf buf) {
      buf.writeVarInt(this.hole);
      buf.writeVarInt(this.bits.size());
      for (Bit b : this.bits) {
         buf.writeInt(b.x());
         buf.writeInt(b.y());
         buf.writeInt(b.z());
         buf.writeVarInt(b.state());
      }
   }

   private static BitsPayload read(FriendlyByteBuf buf) {
      int hole = buf.readVarInt();
      int n = buf.readVarInt();
      if (n < 0 || n > 256) throw new IllegalArgumentException("blackhole:bits with " + n + " blocks");
      List<Bit> bits = new ArrayList<>(n);
      for (int i = 0; i < n; i++) bits.add(new Bit(buf.readInt(), buf.readInt(), buf.readInt(), buf.readVarInt()));
      return new BitsPayload(hole, bits);
   }

   @Override
   public Type<? extends CustomPacketPayload> type() {
      return TYPE;
   }

   public record Bit(int x, int y, int z, int state) {}
}
