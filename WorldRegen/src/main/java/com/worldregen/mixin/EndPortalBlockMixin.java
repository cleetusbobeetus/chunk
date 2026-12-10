package com.worldregen.mixin;

import com.worldregen.InstantRegen;
import com.worldregen.WorldRegen;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.InsideBlockEffectApplier;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.EndPortalBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * The End's exit portal (after the dragon) starts the next fresh world for everyone instead of the credits: no credits
 * screen, no trip back to the old overworld. Other entities and the stronghold portal into the End are unchanged.
 */
@Mixin(EndPortalBlock.class)
public abstract class EndPortalBlockMixin {
    @Inject(method = "entityInside", at = @At("HEAD"), cancellable = true)
    private void worldregen$freshWorldInsteadOfCredits(BlockState state, Level level, BlockPos pos, Entity entity,
                                                       InsideBlockEffectApplier effects, boolean intersects, CallbackInfo ci) {
        if (level.isClientSide() || level.dimension() != Level.END) return;
        if (!(entity instanceof ServerPlayer player) || !player.canUsePortal(false)) return;
        ci.cancel();
        // entityInside runs every tick the player stands in the portal: start one round, not one per tick.
        if (InstantRegen.pending()) return;
        WorldRegen.freshWorld(player.level().getServer(), player.getGameProfile().name() + " (End portal)");
    }
}
