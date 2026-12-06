package com.chunkchange.client;

import com.chunkchange.AnnouncePayload;
import com.chunkchange.ChunkChange;
import com.chunkchange.HudStatePayload;
import com.chunkchange.rng.RngPayload;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

import static net.fabricmc.fabric.api.client.command.v2.ClientCommandManager.literal;

public class ChunkChangeClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        ClientSettings.load();

        ClientPlayNetworking.registerGlobalReceiver(HudStatePayload.TYPE,
                (payload, context) -> ChunkChangeHud.accept(payload));
        ClientPlayNetworking.registerGlobalReceiver(AnnouncePayload.TYPE, (payload, context) -> {
            if (ClientSettings.ttsEnabled()) TtsSpeaker.speak(payload.text());
        });
        ClientPlayNetworking.registerGlobalReceiver(RngPayload.TYPE,
                (payload, context) -> RngOverlay.accept(payload.json()));
        ClientPlayNetworking.registerGlobalReceiver(com.chunkchange.alert.AlertPayload.TYPE,
                (payload, context) -> AlertOverlay.accept(payload.json()));
        HudElementRegistry.addLast(
                ResourceLocation.fromNamespaceAndPath(ChunkChange.MOD_ID, "hud"),
                ChunkChangeHud::render);
        // RNG overlay is drawn after (on top of) the vote panel
        HudElementRegistry.addLast(
                ResourceLocation.fromNamespaceAndPath(ChunkChange.MOD_ID, "rng"),
                RngOverlay::render);
        // username alerts last: they position themselves around the reel and the vote panel
        HudElementRegistry.addLast(
                ResourceLocation.fromNamespaceAndPath(ChunkChange.MOD_ID, "alerts"),
                AlertOverlay::render);

        ClientPlayConnectionEvents.JOIN.register((handler, sender, client) ->
                ChunkChange.LOG.info("[ChunkChange] Client mod active on this connection: RNG wheel + username alerts will be drawn"));
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
            ChunkChangeHud.clear();
            RngOverlay.clear();
            AlertOverlay.clear();
        });

        // Local-only commands: they never reach the server and never appear in chat history.
        ClientCommandRegistrationCallback.EVENT.register((dispatcher, registryAccess) -> {
            dispatcher.register(literal("ccpanel")
                    .then(literal("show").executes(c -> {
                        ClientSettings.setPanelShown(true);
                        c.getSource().sendFeedback(Component.literal("[ChunkChange] Private panel shown on this PC"));
                        return 1;
                    }))
                    .then(literal("hide").executes(c -> {
                        ClientSettings.setPanelShown(false);
                        c.getSource().sendFeedback(Component.literal("[ChunkChange] Private panel hidden on this PC (voting keeps running)"));
                        return 1;
                    }))
                    .then(literal("toggle").executes(c -> {
                        ClientSettings.setPanelShown(!ClientSettings.panelShown());
                        c.getSource().sendFeedback(Component.literal("[ChunkChange] Private panel "
                                + (ClientSettings.panelShown() ? "shown" : "hidden")));
                        return 1;
                    })));
            dispatcher.register(literal("cctts")
                    .then(literal("on").executes(c -> {
                        ClientSettings.setTtsEnabled(true);
                        c.getSource().sendFeedback(Component.literal("[ChunkChange] TTS on for this PC"));
                        return 1;
                    }))
                    .then(literal("off").executes(c -> {
                        ClientSettings.setTtsEnabled(false);
                        c.getSource().sendFeedback(Component.literal("[ChunkChange] TTS off for this PC"));
                        return 1;
                    })));
        });
    }
}
