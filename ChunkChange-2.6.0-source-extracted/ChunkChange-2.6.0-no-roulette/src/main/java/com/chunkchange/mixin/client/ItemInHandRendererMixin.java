package com.chunkchange.mixin.client;

import com.chunkchange.client.PhoneOverlay;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * While the LIVE chat phone is out, the left (offhand) hand draws nothing: the phone overlay is the left hand. The right
 * (main) hand moves up and down with the phone (up / down arrows).
 */
@Mixin(ItemInHandRenderer.class)
public class ItemInHandRendererMixin {
    private float chunkchange$lift;

    @Inject(method = "renderArmWithItem", at = @At("HEAD"), cancellable = true)
    private void chunkchange$hideOffhand(AbstractClientPlayer player, float partialTick, float pitch, InteractionHand hand,
                                         float swing, ItemStack stack, float equip, PoseStack pose,
                                         SubmitNodeCollector collector, int light, CallbackInfo ci) {
        if (hand == InteractionHand.OFF_HAND && PhoneOverlay.visible()) { ci.cancel(); return; }
        if (hand == InteractionHand.MAIN_HAND) { chunkchange$lift = PhoneOverlay.mainHandLift(); pose.translate(0f, chunkchange$lift, 0f); }
    }

    @Inject(method = "renderArmWithItem", at = @At("RETURN"))
    private void chunkchange$mainHandBack(AbstractClientPlayer player, float partialTick, float pitch, InteractionHand hand,
                                          float swing, ItemStack stack, float equip, PoseStack pose,
                                          SubmitNodeCollector collector, int light, CallbackInfo ci) {
        if (hand == InteractionHand.MAIN_HAND) { pose.translate(0f, -chunkchange$lift, 0f); chunkchange$lift = 0f; }
    }
}
