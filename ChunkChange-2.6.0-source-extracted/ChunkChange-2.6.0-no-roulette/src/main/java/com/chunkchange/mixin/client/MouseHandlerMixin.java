package com.chunkchange.mixin.client;

import com.chunkchange.client.PhoneMouse;
import net.minecraft.client.MouseHandler;
import net.minecraft.client.input.MouseButtonInfo;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** While the phone is out the wheel scrolls the chat; in cursor mode the buttons work the phone instead of the game. */
@Mixin(MouseHandler.class)
public abstract class MouseHandlerMixin {

    @Inject(method = "onScroll", at = @At("HEAD"), cancellable = true)
    private void chunkchange$phoneScroll(long window, double xOffset, double yOffset, CallbackInfo ci) {
        if (PhoneMouse.scroll(yOffset)) ci.cancel();
    }

    @Inject(method = "onButton", at = @At("HEAD"), cancellable = true)
    private void chunkchange$phoneButton(long window, MouseButtonInfo info, int action, CallbackInfo ci) {
        if (PhoneMouse.button(info.button(), action)) ci.cancel();
    }
}
