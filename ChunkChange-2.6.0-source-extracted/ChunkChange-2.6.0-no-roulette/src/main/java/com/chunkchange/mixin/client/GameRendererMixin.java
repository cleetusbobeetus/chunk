package com.chunkchange.mixin.client;

import com.chunkchange.client.PhoneOverlay;
import net.minecraft.client.renderer.GameRenderer;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** While the LIVE chat phone is out, the phone overlay draws the hand: skip every first-person hand/item pass. */
@Mixin(GameRenderer.class)
public class GameRendererMixin {
    @Inject(method = "renderItemInHand", at = @At("HEAD"), cancellable = true)
    private void chunkchange$phoneHands(float partialTick, boolean sleeping, Matrix4f projection, CallbackInfo ci) {
        // phone no longer occupies the main hand; kept as a no-op for mixin config stability
    }
}
