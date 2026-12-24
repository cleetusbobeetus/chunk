package com.legendcinema.mixin;

import com.legendcinema.client.CineClient;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.render.state.GuiRenderState;
import net.minecraft.client.renderer.GameRenderer;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GameRenderer.class)
abstract class GameRendererMixin {
    @Shadow @Final private GuiRenderState guiRenderState;

    /** The movie goes over everything the game drew, just before the screen is put together. */
    @Inject(method = "render", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/render/GuiRenderer;render(Lcom/mojang/blaze3d/buffers/GpuBufferSlice;)V"))
    private void legendcinema$picture(DeltaTracker d, boolean level, CallbackInfo ci) { CineClient.overlay(guiRenderState); }

    @Inject(method = "render", at = @At("HEAD"))
    private void legendcinema$frame(DeltaTracker d, boolean level, CallbackInfo ci) { CineClient.frame(); com.legendcinema.client.Hush.frame(); }

    /** Our explosion stands in the world, with the world's depth: after the level, before the hand. */
    @ModifyArg(method = "renderLevel", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/LevelRenderer;renderLevel(Lcom/mojang/blaze3d/resource/GraphicsResourceAllocator;Lnet/minecraft/client/DeltaTracker;ZLnet/minecraft/client/Camera;Lorg/joml/Matrix4f;Lorg/joml/Matrix4f;Lorg/joml/Matrix4f;Lcom/mojang/blaze3d/buffers/GpuBufferSlice;Lorg/joml/Vector4f;Z)V"), index = 4)
    private Matrix4f legendcinema$view(Matrix4f m) { CineClient.worldView = new Matrix4f(m); return m; }
    @ModifyArg(method = "renderLevel", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/LevelRenderer;renderLevel(Lcom/mojang/blaze3d/resource/GraphicsResourceAllocator;Lnet/minecraft/client/DeltaTracker;ZLnet/minecraft/client/Camera;Lorg/joml/Matrix4f;Lorg/joml/Matrix4f;Lorg/joml/Matrix4f;Lcom/mojang/blaze3d/buffers/GpuBufferSlice;Lorg/joml/Vector4f;Z)V"), index = 5)
    private Matrix4f legendcinema$proj(Matrix4f m) { CineClient.worldProj = new Matrix4f(m); return m; }
    @Inject(method = "renderLevel", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/systems/CommandEncoder;clearDepthTexture(Lcom/mojang/blaze3d/textures/GpuTexture;D)V"))
    private void legendcinema$world(DeltaTracker d, CallbackInfo ci) { CineClient.world(); }

    @Inject(method = "renderLevel", at = @At("HEAD"), cancellable = true)
    private void legendcinema$covered(DeltaTracker d, CallbackInfo ci) { if (CineClient.covered()) ci.cancel(); }
    @Inject(method = "renderItemInHand", at = @At("HEAD"), cancellable = true)
    private void legendcinema$hand(float f, boolean b, Matrix4f m, CallbackInfo ci) { if (CineClient.playing()) ci.cancel(); }
    @Inject(method = "getFov", at = @At("HEAD"), cancellable = true)
    private void legendcinema$fov(net.minecraft.client.Camera c, float f, boolean b, org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable<Float> ci) { float v = CineClient.worldFov(); if (v > 0) ci.setReturnValue(v); }
}
