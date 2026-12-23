package com.legendcinema.mixin;

import com.legendcinema.client.CineClient;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Minecraft.class)
abstract class MinecraftMixin {
    @Shadow @Final public net.minecraft.client.Options options;
    /** While a movie plays the keys do nothing (Escape still opens the menu); clicks made meanwhile are forgotten. */
    @Inject(method = "handleKeybinds", at = @At("HEAD"), cancellable = true)
    private void legendcinema$still(CallbackInfo ci) { if (CineClient.playing()) { for (KeyMapping k : options.keyMappings) while (k.consumeClick()) { } ci.cancel(); } }
}
