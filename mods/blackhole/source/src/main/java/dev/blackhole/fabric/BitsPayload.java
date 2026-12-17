package dev.blackhole.fabric;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.class_2540;
import net.minecraft.class_2960;
import net.minecraft.class_8710;
import net.minecraft.class_9139;
import net.minecraft.class_8710.class_9154;

public record BitsPayload(List<BitsPayload.Bit> bits) implements class_8710 {
   public static final class_9154<BitsPayload> TYPE = new class_9154<>(class_2960.method_60655("blackhole", "bits"));
   public static final class_9139<class_2540, BitsPayload> CODEC = class_8710.method_56484(BitsPayload::write, BitsPayload::read);

   private void write(class_2540 buf) {
      buf.method_10804(this.bits.size());

      for (BitsPayload.Bit b : this.bits) {
         buf.method_10804(b.hole());
         buf.method_10804(b.x());
         buf.method_10804(b.y());
         buf.method_10804(b.z());
         buf.method_10804(b.stateId());
      }
   }

   private static BitsPayload read(class_2540 buf) {
      int n = buf.method_10816();
      List<BitsPayload.Bit> bits = new ArrayList<>(n);

      for (int i = 0; i < n; i++) {
         bits.add(new BitsPayload.Bit(buf.method_10816(), buf.method_10816(), buf.method_10816(), buf.method_10816(), buf.method_10816()));
      }

      return new BitsPayload(bits);
   }

   @Override
   public class_9154<? extends class_8710> method_56479() {
      return TYPE;
   }

   public record Bit(int hole, int x, int y, int z, int stateId) {
   }
}
