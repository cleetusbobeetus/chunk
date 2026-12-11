package com.chunkchange;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import com.chunkchange.game.GameManager;
import com.chunkchange.rng.RngCommand;
import com.chunkchange.rng.RngManager;
import com.chunkchange.rng.RngPayload;
import net.minecraft.server.level.ServerPlayer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class ChunkChange implements ModInitializer {
    public static final String MOD_ID = "chunkchange";
    public static final Logger LOG = LoggerFactory.getLogger("ChunkChange");

    @Override
    public void onInitialize() {
        ChunkChangeConfig.load();
        GameManager.loadConfig();
        RngManager.load();
        com.chunkchange.alert.AlertManager.load();
        // Native effects engine (cinematic disasters). Future: register MeteorType, BlackHoleType, TornadoType...
        com.chunkchange.effects.EffectEngine.loadConfig();
        com.chunkchange.effects.EffectEngine.register(new com.chunkchange.effects.nuke.NukeType());

        // Server -> client packets (HUD state + TTS). Registered on both sides.
        PayloadTypeRegistry.playS2C().register(HudStatePayload.TYPE, HudStatePayload.CODEC);
        PayloadTypeRegistry.playS2C().register(AnnouncePayload.TYPE, AnnouncePayload.CODEC);
        PayloadTypeRegistry.playS2C().register(RngPayload.TYPE, RngPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(com.chunkchange.alert.AlertPayload.TYPE, com.chunkchange.alert.AlertPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(com.chunkchange.phone.PhoneChatPayload.TYPE, com.chunkchange.phone.PhoneChatPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(com.chunkchange.phone.PhoneLinesPayload.TYPE, com.chunkchange.phone.PhoneLinesPayload.CODEC);
        ServerPlayConnectionEvents.JOIN.register((h, sender, s) -> com.chunkchange.phone.PhoneFeed.join(h.getPlayer()));
        PayloadTypeRegistry.playS2C().register(com.chunkchange.phone.PhoneCallPayload.TYPE, com.chunkchange.phone.PhoneCallPayload.CODEC);
        com.chunkchange.phone.PhoneItem.register();
        PayloadTypeRegistry.playS2C().register(com.chunkchange.stronghold.StrongholdPayload.TYPE, com.chunkchange.stronghold.StrongholdPayload.CODEC);
        ServerTickEvents.END_SERVER_TICK.register(com.chunkchange.stronghold.StrongholdTracker::tick);
        ServerTickEvents.END_SERVER_TICK.register(DayLock::tick);
        ServerPlayConnectionEvents.DISCONNECT.register((h, s) -> com.chunkchange.stronghold.StrongholdTracker.forget(h.getPlayer().getUUID()));
        PayloadTypeRegistry.playC2S().register(com.chunkchange.phone.PhoneEquipPayload.TYPE, com.chunkchange.phone.PhoneEquipPayload.CODEC);
        net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.registerGlobalReceiver(com.chunkchange.phone.PhoneEquipPayload.TYPE,
                (payload, context) -> com.chunkchange.phone.PhoneEquipPayload.handle(context.player(), payload.out()));

        CommandRegistrationCallback.EVENT.register(ChunkChangeCommand::register);
        CommandRegistrationCallback.EVENT.register(RngCommand::register);
        CommandRegistrationCallback.EVENT.register((d, r, e) -> com.chunkchange.game.AdminSword.register(d));
        net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents.AFTER_RESPAWN.register(
                (oldPlayer, newPlayer, alive) -> com.chunkchange.game.GameManager.onRespawn(newPlayer));
        CommandRegistrationCallback.EVENT.register(com.chunkchange.effects.nuke.NukeCommand::register);

        ServerLifecycleEvents.SERVER_STARTING.register(ChunkChangeManager::resetAll);
        ServerLifecycleEvents.SERVER_STARTED.register(server -> {
            BlockVoteMatcher.init();
            GameManager.onServerStarted(server);
            com.chunkchange.effects.EffectEngine.onServerStarted(server);
            RngManager.onServerStarted(server);
            com.chunkchange.alert.AlertManager.onServerStarted(server);
            try {
                PrivateDashboard.start(server);
            } catch (Throwable t) { // e.g. a Java runtime without the jdk.httpserver module
                LOG.warn("[ChunkChange] Private dashboard unavailable: {}", t.toString());
            }
            LOG.info("[ChunkChange] Ready. Votes {}s, panel {} at {}", ChunkChangeConfig.get().voteDuration,
                    ChunkChangeConfig.get().panelModeEnum(), ChunkChangeConfig.get().panelAnchorEnum());
        });
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            ChunkChangeManager.tick(server);
            GameManager.tick(server);
            RngManager.tick(server);
            com.chunkchange.effects.EffectEngine.tick(server);
        });
        ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
            try {
                PrivateDashboard.stop();
            } catch (Throwable ignored) {
            }
            com.chunkchange.effects.EffectEngine.onServerStopping(server);   // missiles removed, cameras restored
            RngManager.onServerStopping(server);
            com.chunkchange.alert.AlertManager.onServerStopping(server);
            GameManager.onServerStopping(server);
            ChunkChangeManager.shutdown(server);
        });

        // Jailed players cannot break blocks, and nobody can break a jail cage (false = cancel)
        PlayerBlockBreakEvents.BEFORE.register((level, player, pos, state, blockEntity) ->
                ChunkChangeManager.canBreak(player, pos));

        // A jailed player who dies is released right away (cage restored)
        ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
            if (entity instanceof ServerPlayer sp) {
                ChunkChangeManager.onPlayerDeath(sp);
                GameManager.onPlayerDeath(sp);
                com.chunkchange.effects.EffectEngine.cameras().onDeath(sp);
            }
        });

        // Push fresh HUD state to anyone who joins
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
            ChunkChangeManager.markDirty();
            GameManager.onPlayerJoin(handler.getPlayer());
            com.chunkchange.alert.AlertManager.onJoin(handler.getPlayer());
            RngManager.onJoin(handler.getPlayer());
            com.chunkchange.effects.EffectEngine.cameras().onJoin(handler.getPlayer());   // finish an interrupted cinematic
            // Joining starts chunk voting right away (the streamer never has to type /chunkchange start).
            if (ChunkChangeConfig.get().autoStartOnJoin && !ChunkChangeManager.isVotingRunning())
                LOG.info("[ChunkChange] {}", ChunkChangeManager.start(handler.getPlayer().getScoreboardName()).message());
        });
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) ->
                com.chunkchange.effects.EffectEngine.cameras().onDisconnect(handler.getPlayer()));
        net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents.AFTER_RESPAWN.register((oldPlayer, newPlayer, alive) ->
                com.chunkchange.effects.EffectEngine.cameras().onRespawn(newPlayer));
        // Effect entities a crash left behind are removed when their chunk loads again
        net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents.ENTITY_LOAD.register((entity, level) ->
                com.chunkchange.effects.EffectEngine.onEntityLoad(entity));
    }
}
