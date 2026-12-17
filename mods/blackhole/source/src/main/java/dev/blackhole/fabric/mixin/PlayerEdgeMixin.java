package dev.blackhole.fabric.mixin;

import dev.blackhole.fabric.PullState;
import net.minecraft.class_1313;
import net.minecraft.class_1657;
import net.minecraft.class_243;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin({class_1657.class})
public abstract class PlayerEdgeMixin {
   @Inject(
      method = {"method_18796"},
      at = {@At("HEAD")},
      cancellable = true,
      require = 1
   )
   private void blackhole$pullBeatsCrouch(class_243 movement, class_1313 type, CallbackInfoReturnable<class_243> cir) {
      if (PullState.isPulled((class_1657)(Object)this)) {
         cir.setReturnValue(movement);
      }
   }
}
