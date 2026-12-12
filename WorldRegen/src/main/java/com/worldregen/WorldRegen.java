package com.worldregen;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.loader.api.FabricLoader;
import com.mojang.brigadier.context.CommandContext;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import net.minecraft.server.MinecraftServer;

public class WorldRegen implements ModInitializer {
    public static final Logger LOG = LoggerFactory.getLogger("worldregen");
    /** What every player sees when a server restart (restart keep / restart hard) kicks them. */
    static final Component KICK = Component.literal("You lost ya freakin chudd.. rejoin in 15 seconds");
    private static final long STOP_DELAY_MS = 1000;
    private static Path gameDir;

    /**
     * Gives everyone a fresh world now, without restarting the server: the entry point for /worldregen restart, the
     * streamer dashboard and other mods. If the next area is still being prepared it starts as soon as it is ready
     * (a few seconds); if it never gets ready the server restarts with a new seed instead. Call on the server thread.
     *
     * @return true when the fresh round started right away
     */
    public static boolean freshWorld(MinecraftServer server, String by) {
        // INSTANT, NO SERVER RESTART (owner, 2026-12-10 and again 2026-12-12). Do not turn this back into a restart:
        // every fresh round already gives a new spawn, cleared players, no black holes and a brand-new End island,
        // pillars and dragon (EndReset). A restart only happens if the next area is never ready (fallback below).
        return InstantRegen.request(server, by, () -> classicRestart(server, by, true));
    }

    /** Restarts the server. reset=true: new seed, old world deleted; reset=false: the world is kept. */
    static boolean classicRestart(MinecraftServer server, String by, boolean reset) {
        try {
            if (reset) {
                ResetCore.schedule(gameDir, by);
            } else {
                // "keep": the next start keeps the world (every other start begins on a fresh world).
                Path keep = ResetCore.keepMarkerPath(gameDir);
                Files.createDirectories(keep.getParent());
                Files.writeString(keep, "keep " + LocalDateTime.now() + "\n");
            }
            // The launcher (and START_SERVER_LOOP.bat) only starts the server again when this file exists.
            Files.writeString(gameDir.resolve("restart.flag"), "restart " + LocalDateTime.now() + "\n");
        } catch (Exception e) {
            LOG.error("[WorldRegen] restart not started", e);
            return false;
        }
        LOG.warn("[WorldRegen] server restart requested by {} ({})", by, reset ? "new seed" : "world kept");
        server.execute(() -> {
            // Kick everyone first so they see a clear message instead of a dropped connection.
            for (ServerPlayer p : server.getPlayerList().getPlayers()) p.connection.disconnect(KICK);
            // Stop a moment later: stopping in the same tick can close a connection before its kick message is
            // written (a busy server), and the player sees "Connection Lost" without the message.
            Thread stopper = new Thread(() -> {
                try { Thread.sleep(STOP_DELAY_MS); } catch (InterruptedException ignored) { Thread.currentThread().interrupt(); }
                server.execute(() -> {
                    for (ServerPlayer p : server.getPlayerList().getPlayers()) p.connection.disconnect(KICK);
                    server.halt(false);
                });
            }, "worldregen-restart");
            stopper.setDaemon(true);
            stopper.start();
        });
        return true;
    }

    private static int instant(CommandContext<CommandSourceStack> ctx) {
        String by = ctx.getSource().getTextName();
        boolean now = freshWorld(ctx.getSource().getServer(), by);
        ctx.getSource().sendSuccess(() -> Component.literal(now
                ? "RUN #" + InstantRegen.runNumber() + "! Everyone starts over."
                : "RUN #" + (InstantRegen.runNumber() + 1) + " starts in a few seconds."), true);
        return 1;
    }

    private static int restart(CommandContext<CommandSourceStack> ctx, boolean reset) {
        if (!classicRestart(ctx.getSource().getServer(), ctx.getSource().getTextName(), reset)) {
            ctx.getSource().sendFailure(Component.literal("Restart not started; see the server log."));
            return 0;
        }
        ctx.getSource().sendSuccess(() -> Component.literal(reset
                ? "Restarting the server with a brand-new seed. Back in about 15 seconds."
                : "Restarting with the world kept. Back in about 15 seconds."), true);
        return 1;
    }

    @Override
    public void onInitialize() {
        gameDir = FabricLoader.getInstance().getGameDir();

        // Older restarts left this marker: clear saved player positions before anyone joins.
        try {
            Path freshMarker = ResetCore.freshSpawnMarker(gameDir);
            if (Files.exists(freshMarker)) {
                String level = ResetCore.property(gameDir.resolve("server.properties"), "level-name", "world");
                int n = ResetCore.clearPlayerData(gameDir, level);
                Files.deleteIfExists(freshMarker);
                LOG.info("[WorldRegen] fresh spawn: cleared {} saved player file(s); players start at world spawn", n);
            }
        } catch (Exception e) {
            LOG.error("[WorldRegen] could not clear saved player data", e);
        }

        // Every server start begins on a brand-new world, with no command needed (players just join and play).
        // The only exception is a start requested by /worldregen restart keep, which keeps the world.
        // Runs during mod loading, which is before the server opens the world folder.
        try {
            String level = ResetCore.property(gameDir.resolve("server.properties"), "level-name", "world");
            Path keep = ResetCore.keepMarkerPath(gameDir);
            if (Files.exists(keep)) {
                Files.deleteIfExists(keep);
                LOG.info("[WorldRegen] start after /worldregen restart keep: the world is kept");
            } else {
                ResetCore.Result r = ResetCore.reset(gameDir, level);
                if (r.ok()) LOG.info("[WorldRegen] fresh world on start: {}", r.message());
                else LOG.error("[WorldRegen] {}", r.message());
            }
        } catch (Exception e) {
            LOG.error("[WorldRegen] startup reset check failed; the world was not changed", e);
        }

        // Every start: spawn exactly SpawnPlacer.DISTANCE blocks from the stronghold, then prepare the next fresh area.
        ServerLifecycleEvents.SERVER_STARTED.register(server -> {
            boolean placed = SpawnPlacer.apply(server);
            try {
                InstantRegen.onServerStarted(server);
                // No good land 1000 blocks from this stronghold: never leave players at the old spawn (it can be
                // 2000+ blocks away). Start a fresh round as soon as the next area is ready; it moves everyone there.
                if (!placed) {
                    LOG.warn("[WorldRegen] start spawn is not 1000 blocks from a stronghold; moving to the next fresh area as soon as it is ready");
                    InstantRegen.request(server, "server start", null);
                }
            } catch (RuntimeException e) {
                LOG.error("[WorldRegen] instant fresh worlds unavailable this session", e);
            }
        });
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            try {
                InstantRegen.tick(server);
            } catch (RuntimeException e) {
                LOG.error("[WorldRegen] background step failed", e);
            }
        });
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
            try {
                InstantRegen.onJoin(handler.player, server);
            } catch (RuntimeException e) {
                LOG.error("[WorldRegen] could not give a joining player the fresh start", e);
            }
        });

        // /l = /worldregen restart (owner, 2026-12-10): one letter for a fresh world, the same on Mob Spawn Legends.
        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) ->
                {   // commands are case-sensitive: /l and /L both work
                    dispatcher.register(Commands.literal("l").requires(src -> src.hasPermission(4)).executes(WorldRegen::instant));
                    dispatcher.register(Commands.literal("L").requires(src -> src.hasPermission(4)).executes(WorldRegen::instant));
                });

        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) ->
                dispatcher.register(Commands.literal("worldregen")
                        .requires(src -> src.hasPermission(4))
                        .then(Commands.literal("status").executes(ctx -> {
                            boolean keepNext = Files.exists(ResetCore.keepMarkerPath(gameDir));
                            ctx.getSource().sendSuccess(() -> Component.literal(
                                    "WorldRegen: /l or /worldregen restart starts the next run instantly (RUN #" + InstantRegen.runNumber() + " now); every server start is a new seed"
                                    + (keepNext ? " (the next start keeps the world: /worldregen restart keep)" : "")),
                                    false);
                            return 1;
                        }))
                        .then(Commands.literal("schedule")
                                .then(Commands.literal("confirm").executes(ctx -> {
                                    try {
                                        ResetCore.schedule(gameDir, ctx.getSource().getTextName());
                                        ctx.getSource().sendSuccess(() -> Component.literal(
                                                "The next server start is a brand-new seed (every start already is)."), true);
                                        return 1;
                                    } catch (Exception e) {
                                        ctx.getSource().sendFailure(Component.literal("Could not schedule: " + e.getMessage()));
                                        return 0;
                                    }
                                })))
                        .then(Commands.literal("restart").executes(WorldRegen::instant)
                                .then(Commands.literal("keep").executes(ctx -> restart(ctx, false)))
                                .then(Commands.literal("hard").executes(ctx -> restart(ctx, true))))
                        .then(Commands.literal("cancel").executes(ctx -> {
                            try {
                                boolean removed = ResetCore.cancel(gameDir);
                                ctx.getSource().sendSuccess(() -> Component.literal(
                                        removed ? "WorldRegen cancelled." : "No reset was scheduled."), true);
                                return 1;
                            } catch (Exception e) {
                                ctx.getSource().sendFailure(Component.literal("Could not cancel: " + e.getMessage()));
                                return 0;
                            }
                        }))
                ));
    }
}
