package dev.blackhole.fabric;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.class_2540;
import net.minecraft.class_2960;
import net.minecraft.class_8710;
import net.minecraft.class_9139;
import net.minecraft.class_8710.class_9154;

public record SyncPayload(boolean pull, float pullSpeed, boolean damage, List<SyncPayload.Hole> holes) implements class_8710 {
   public static final class_9154<SyncPayload> TYPE = new class_9154<>(class_2960.method_60655("blackhole", "sync2"));
   public static final class_9139<class_2540, SyncPayload> CODEC = class_8710.method_56484(SyncPayload::write, SyncPayload::read);

   private void write(class_2540 buf) {
      buf.method_52964(this.pull);
      buf.method_52941(this.pullSpeed);
      buf.method_52964(this.damage);
      buf.method_10804(this.holes.size());

      for (SyncPayload.Hole h : this.holes) {
         buf.method_10804(h.id());
         buf.method_52940(h.x());
         buf.method_52940(h.y());
         buf.method_52940(h.z());
         buf.method_52941(h.size());
         buf.method_10804(h.countdown());
         buf.method_52964(h.dormant());
         buf.method_52941(h.pullBase());
         buf.method_52941(h.pullRadius());
      }
   }

   private static SyncPayload read(class_2540 buf) {
      boolean pull = buf.readBoolean();
      float pullSpeed = buf.readFloat();
      boolean damage = buf.readBoolean();
      int n = buf.method_10816();
      List<SyncPayload.Hole> holes = new ArrayList<>(n);

      for (int i = 0; i < n; i++) {
         holes.add(
            new SyncPayload.Hole(
               buf.method_10816(),
               buf.readDouble(),
               buf.readDouble(),
               buf.readDouble(),
               buf.readFloat(),
               buf.method_10816(),
               buf.readBoolean(),
               buf.readFloat(),
               buf.readFloat()
            )
         );
      }

      return new SyncPayload(pull, pullSpeed, damage, holes);
   }

   @Override
   public class_9154<? extends class_8710> method_56479() {
      return TYPE;
   }

   public record Hole(int id, double x, double y, double z, float size, int countdown, boolean dormant, float pullBase, float pullRadius) {
   }
}
