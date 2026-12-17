package dev.blackhole.fabric;

import java.util.Collections;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.class_1297;

public final class PullState {
   public static final double MIN_STRENGTH = 0.02;
   private static final Map<class_1297, Integer> PULLED_AT = Collections.synchronizedMap(new WeakHashMap<>());

   private PullState() {
   }

   public static void mark(class_1297 e) {
      PULLED_AT.put(e, e.field_6012);
   }

   public static boolean isPulled(class_1297 e) {
      Integer t = PULLED_AT.get(e);
      return t != null && e.field_6012 - t <= 2;
   }
}
