package com.chunkchange.mixin.jail;

import com.chunkchange.game.Jails;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.block.state.BlockBehaviour;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.function.BiConsumer;

/** An explosion passes a standing jail by: no hole and no iron on the ground. */
@Mixin(BlockBehaviour.BlockStateBase.class)
public abstract class JailBlastMixin {
    @Inject(method = "onExplosionHit", at = @At("HEAD"), cancellable = true)
    private void chunkchange$jailHolds(ServerLevel level, BlockPos pos, Explosion blast, BiConsumer<ItemStack, BlockPos> drops, CallbackInfo ci) {
        if (Jails.guards(level, pos)) ci.cancel();
    }
}
