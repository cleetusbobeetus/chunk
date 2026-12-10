package dev.blackhole.fabric.client;

import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.PoseStack.Pose;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;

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

   public void emit(Pose pose, VertexConsumer vc) {
      for (int i = 0; i < this.quads.length; i += 3) {
         vc.addVertex(pose, this.quads[i], this.quads[i + 1], this.quads[i + 2]).setColor(0, 0, 0, 255);
      }
   }
}
