package com.chunkchange.mixin.server;

import net.minecraft.server.dedicated.DedicatedServer;
import net.minecraft.server.rcon.RconConsoleSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Each RCON command gets its own reply. Vanilla shares one RconConsoleSource between every RCON connection and clears
 * it from the connection's own thread, so with several connections at once (the launcher sends up to 8 chat votes in
 * parallel) a reply lost its text or carried another command's output: at 50 LIVE events/s 13% of replies named the
 * wrong viewer, and a gift whose reply picked up another command's "No player was found" was held and sent again by
 * the launcher (perf audit 2026-12-19). The command, its source name ("Rcon"), permissions and op broadcast are the same.
 */
@Mixin(DedicatedServer.class)
public abstract class DedicatedServerRconMixin {
    @Inject(method = "runCommand", at = @At("HEAD"), cancellable = true)
    private void chunkchange$ownReply(String command, CallbackInfoReturnable<String> cir) {
        DedicatedServer self = (DedicatedServer) (Object) this;
        RconConsoleSource source = new RconConsoleSource(self);
        self.executeBlocking(() -> self.getCommands().performPrefixedCommand(source.createCommandSourceStack(), command));
        cir.setReturnValue(source.getCommandResponse());
    }
}
