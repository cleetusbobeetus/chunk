package com.legendcinema;

import net.minecraft.server.MinecraftServer;

import java.util.function.Consumer;

/**
 * WorldRegen's "worldregen_fresh_run" entrypoint, a Consumer of the server: /l ends the movies before the players move. Movies that
 * carry a gift start again in the new run (after the End is rebuilt, which sends home whoever is in it).
 */
public final class FreshRun implements Consumer<MinecraftServer> {
    @Override public void accept(MinecraftServer server) { LegendCinema.freshRun(); }
}
