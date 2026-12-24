package com.chunkchange.mixin.jail;

import com.chunkchange.game.Jails;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Nothing changes a block of a standing jail, whoever asks (see Jails). */
@Mixin(Level.class)
public abstract class JailLevelMixin {
    @Inject(method = "setBlock(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;II)Z", at = @At("HEAD"), cancellable = true)
    private void chunkchange$jailStands(BlockPos pos, BlockState state, int flags, int depth, CallbackInfoReturnable<Boolean> cir) {
        if (Jails.guards((Level) (Object) this, pos)) cir.setReturnValue(false);
    }
    /** This one drops the block's item before it asks for the change. */
    @Inject(method = "destroyBlock(Lnet/minecraft/core/BlockPos;ZLnet/minecraft/world/entity/Entity;I)Z", at = @At("HEAD"), cancellable = true)
    private void chunkchange$jailDropsNothing(BlockPos pos, boolean drop, Entity by, int depth, CallbackInfoReturnable<Boolean> cir) {
        if (Jails.guards((Level) (Object) this, pos)) cir.setReturnValue(false);
    }
}
