package dev.blackhole.fabric.mixin;

import dev.blackhole.fabric.BlackHole;
import dev.blackhole.fabric.BlackHoleManager;
import java.util.Map;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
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
   private void blackhole$spawn(ServerPlayer player, Map<String, String> params, CallbackInfo ci) {
      ServerLevel level = player.level();
      BlackHole h = BlackHoleManager.create(level, Vec3.atCenterOf(player.blockPosition().above(6)));
      h.huntTarget = player.getUUID();
      h.awaitRespawn = !player.isAlive();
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
