package com.legendcinema.mixin;

import com.legendcinema.client.Hush;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.SoundEngine;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(SoundEngine.class)
abstract class SoundEngineMixin {
    /** A sound that is already there. */
    @Inject(method = "calculateVolume(Lnet/minecraft/client/resources/sounds/SoundInstance;)F", at = @At("RETURN"), cancellable = true)
    private void legendcinema$hush(SoundInstance s, CallbackInfoReturnable<Float> ci) { float k = Hush.of(s); if (k < 1) ci.setReturnValue(ci.getReturnValueF() * k); }

    /** A sound that starts now. After the game's own "too quiet to start" check: a loop must start, or it never comes back. */
    @ModifyVariable(method = "play", index = 8, at = @At(value = "INVOKE", target = "Lnet/minecraft/client/sounds/ChannelAccess;createHandle(Lcom/mojang/blaze3d/audio/Library$Pool;)Ljava/util/concurrent/CompletableFuture;"))
    private float legendcinema$hushNew(float volume, SoundInstance s) { return volume * Hush.of(s); }
}
