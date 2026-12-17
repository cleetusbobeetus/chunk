package dev.blackhole.fabric.client;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.class_4588;
import net.minecraft.class_4587.class_4665;

@Environment(EnvType.CLIENT)
public final class SphereModel {
   private static final int STACKS = 96;
   private static final int SLICES = 192;
   private final float[] quads;

   private SphereModel(float[] quads) {
      this.quads = quads;
   }

   public static SphereModel load() {
      float[] a = new float[221184];
      int k = 0;

      for (int i = 0; i < 96; i++) {
         double t0 = Math.PI * i / 96.0;
         double t1 = Math.PI * (i + 1) / 96.0;

         for (int j = 0; j < 192; j++) {
            double p0 = (Math.PI * 2) * j / 192.0;
            double p1 = (Math.PI * 2) * (j + 1) / 192.0;
            k = put(a, k, t0, p0);
            k = put(a, k, t1, p0);
            k = put(a, k, t1, p1);
            k = put(a, k, t0, p1);
         }
      }

      return new SphereModel(a);
   }

   private static int put(float[] a, int k, double theta, double phi) {
      a[k++] = (float)(Math.sin(theta) * Math.cos(phi));
      a[k++] = (float)Math.cos(theta);
      a[k++] = (float)(Math.sin(theta) * Math.sin(phi));
      return k;
   }

   public int quadCount() {
      return this.quads.length / 12;
   }

   public void emit(class_4665 pose, class_4588 vc) {
      for (int i = 0; i < this.quads.length; i += 3) {
         vc.method_56824(pose, this.quads[i], this.quads[i + 1], this.quads[i + 2]).method_1336(0, 0, 0, 255);
      }
   }
}
