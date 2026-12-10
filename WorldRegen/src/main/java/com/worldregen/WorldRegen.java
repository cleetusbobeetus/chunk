package com.worldregen;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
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
    /** What every player sees when /worldregen restart kicks them. */
    static final Component KICK = Component.literal("You lost ya freakin chudd.. rejoin in 15 seconds");
    private static final long STOP_DELAY_MS = 1000;

    /** Restarts the server. reset=true schedules a fresh world (new seed, old world deleted); keep=false keeps the world. */
    private static int restart(CommandContext<CommandSourceStack> ctx, Path gameDir, boolean reset) {
        try {
            if (reset) {
                ResetCore.schedule(gameDir, ctx.getSource().getTextName());
            } else {
                // "keep": the next start keeps the world (every other start begins on a fresh world).
                Path keep = ResetCore.keepMarkerPath(gameDir);
                Files.createDirectories(keep.getParent());
                Files.writeString(keep, "keep " + LocalDateTime.now() + "\n");
            }
            // The launcher (START_SERVER_LOOP.bat) only starts the server again when this file exists.
            Files.writeString(gameDir.resolve("restart.flag"), "restart " + LocalDateTime.now() + "\n");
        } catch (Exception e) {
            ctx.getSource().sendFailure(Component.literal("Restart not started: " + e.getMessage()));
            return 0;
        }
        LOG.warn("[WorldRegen] restart requested by {} ({})", ctx.getSource().getTextName(), reset ? "fresh world" : "world kept");
        ctx.getSource().sendSuccess(() -> Component.literal(reset
                ? "Restarting with a FRESH world (new overworld, nether, end). Back in about 15 seconds."
                : "Restarting with the world kept. Back in about 15 seconds."), true);
        MinecraftServer server = ctx.getSource().getServer();
        server.execute(() -> {
            // Kick everyone first so they see a clear message instead of a dropped connection.
            for (ServerPlayer p : server.getPlayerList().getPlayers()) {
                p.connection.disconnect(KICK);
            }
            // Stop a moment later: stopping in the same tick can close a connection before its kick message is
            // written (a busy server), and the player sees "Connection Lost" without the message. Anyone who joins in
            // that second gets the same message.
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
        return 1;
    }

    @Override
    public void onInitialize() {
        Path gameDir = FabricLoader.getInstance().getGameDir();

        // Restart requested with /worldregen restart: clear saved player positions before anyone joins.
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

        // Every start: keep the overworld spawn exactly SpawnPlacer.DISTANCE blocks from the stronghold.
        ServerLifecycleEvents.SERVER_STARTED.register(SpawnPlacer::apply);

        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) ->
                dispatcher.register(Commands.literal("worldregen")
                        .requires(src -> src.hasPermission(4))
                        .then(Commands.literal("status").executes(ctx -> {
                            boolean keepNext = Files.exists(ResetCore.keepMarkerPath(gameDir));
                            ctx.getSource().sendSuccess(() -> Component.literal(
                                    "WorldRegen: every server start begins on a fresh world"
                                    + (keepNext ? " (the next start keeps the world: /worldregen restart keep)" : "")),
                                    false);
                            return 1;
                        }))
                        .then(Commands.literal("schedule")
                                .then(Commands.literal("confirm").executes(ctx -> {
                                    try {
                                        ResetCore.schedule(gameDir, ctx.getSource().getTextName());
                                        LOG.warn("[WorldRegen] reset scheduled by {}; it runs at next server start", ctx.getSource().getTextName());
                                        ctx.getSource().sendSuccess(() -> Component.literal(
                                                "WorldRegen scheduled. The world, nether and end will be replaced on the next server start. "
                                                + "The old world is deleted with no backup. Restart the server to apply."), true);
                                        return 1;
                                    } catch (Exception e) {
                                        ctx.getSource().sendFailure(Component.literal("Could not schedule: " + e.getMessage()));
                                        return 0;
                                    }
                                })))
                        .then(Commands.literal("restart").executes(ctx -> restart(ctx, gameDir, true))
                                .then(Commands.literal("keep").executes(ctx -> restart(ctx, gameDir, false))))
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
