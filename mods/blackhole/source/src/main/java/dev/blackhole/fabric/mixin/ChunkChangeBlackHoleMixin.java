package dev.blackhole.fabric.mixin;

import dev.blackhole.fabric.BlackHole;
import dev.blackhole.fabric.BlackHoleManager;
import java.util.Map;
import net.minecraft.class_243;
import net.minecraft.class_3218;
import net.minecraft.class_3222;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(
   targets = {"com/chunkchange/game/GameManager$BlackHole"},
   remap = false
)
public class ChunkChangeBlackHoleMixin {
   @Inject(
      method = {"<init>"},
      at = {@At("RETURN")},
      remap = false
   )
   private void blackhole$spawn(class_3222 player, Map<String, String> params, CallbackInfo ci) {
      class_3218 level = player.method_51469();
      BlackHole h = BlackHoleManager.create(level, class_243.method_24953(player.method_24515().method_10086(6)));
      h.huntTarget = player.method_5667();
      h.awaitRespawn = !player.method_5805();
   }

   @Inject(
      method = {"step"},
      at = {@At("HEAD")},
      cancellable = true,
      remap = false
   )
   private void blackhole$skipBuiltIn(CallbackInfo ci) {
      ci.cancel();
   }
}
