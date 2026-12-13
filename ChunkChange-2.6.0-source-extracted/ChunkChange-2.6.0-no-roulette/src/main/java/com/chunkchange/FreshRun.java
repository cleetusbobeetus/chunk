package com.chunkchange;

import net.minecraft.server.MinecraftServer;

import java.util.function.Consumer;

/**
 * WorldRegen's "worldregen_fresh_run" entrypoint (fabric.mod.json): WorldRegen calls it on the server thread when /l
 * starts a new run, before players are moved. No compile dependency on WorldRegen: it only needs this Consumer.
 */
public final class FreshRun implements Consumer<MinecraftServer> {
    @Override
    public void accept(MinecraftServer server) {
        com.chunkchange.game.GameManager.onFreshRun("WorldRegen");
    }
}
