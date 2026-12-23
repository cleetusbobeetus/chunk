package com.legendcinema.mixin;

import com.legendcinema.client.CineClient;
import net.minecraft.client.Camera;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.BlockGetter;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Camera.class)
abstract class CameraMixin {
    @Shadow private boolean detached;
    @Shadow protected abstract void setPosition(double x, double y, double z);
    @Shadow protected abstract void setRotation(float yaw, float pitch);
    @Shadow private float yRot; @Shadow private float xRot; @Shadow public abstract net.minecraft.world.phys.Vec3 getPosition();

    @Inject(method = "setup", at = @At("TAIL"))
    private void legendcinema$film(BlockGetter l, Entity e, boolean third, boolean mirrored, float f, CallbackInfo ci) {
        double[] v = CineClient.worldCamera(f); if (v != null) { detached = true; setPosition(v[0], v[1], v[2]); setRotation((float) v[3], (float) v[4]); return; }
        double[] s = CineClient.quake(); if (s != null) setRotation(yRot + (float) s[0], xRot + (float) s[1]);
    }
}
