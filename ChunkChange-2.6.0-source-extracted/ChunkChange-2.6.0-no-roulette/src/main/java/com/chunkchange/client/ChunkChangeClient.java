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
        // GUI scale 2 once on the first join on this PC, so the phone is readable at once (GuiScaleOnce).
        net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> GuiScaleOnce.onJoin());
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
        ClientPlayNetworking.registerGlobalReceiver(com.chunkchange.phone.PhoneChatPayload.TYPE,
                (payload, context) -> PhoneOverlay.accept(payload));
        ClientPlayNetworking.registerGlobalReceiver(com.chunkchange.phone.PhoneLinesPayload.TYPE,
                (payload, context) -> PhoneOverlay.accept(payload));
        ClientPlayNetworking.registerGlobalReceiver(com.chunkchange.phone.PhoneCallPayload.TYPE,
                (payload, context) -> PhoneOverlay.ring(payload));
        PhoneOverlay.init();
        ClientPlayNetworking.registerGlobalReceiver(com.chunkchange.stronghold.StrongholdPayload.TYPE,
                (payload, context) -> StrongholdHud.accept(payload));
        HudElementRegistry.addLast(ResourceLocation.fromNamespaceAndPath(ChunkChange.MOD_ID, "stronghold"), StrongholdHud::render);
        net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents.START_CLIENT_TICK.register(PhoneOverlay::tick);
        // LIVE chat phone on top of everything else
        HudElementRegistry.addLast(ResourceLocation.fromNamespaceAndPath(ChunkChange.MOD_ID, "phone"), PhoneOverlay::render);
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

        ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> {
            ChunkChange.LOG.info("[ChunkChange] Client mod active on this connection: RNG wheel + username alerts will be drawn");
            PhoneOverlay.raiseWhenJoined();
        });
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
            ChunkChangeHud.clear();
            RngOverlay.clear();
            AlertOverlay.clear();
            PhoneOverlay.clear();
            StrongholdHud.clear();
        });

        // Local-only commands: they never reach the server and never appear in chat history.
        ClientCommandRegistrationCallback.EVENT.register((dispatcher, registryAccess) -> {
            // TEMPORARY DEBUG: local sample comments for checking the phone layout without going live
            dispatcher.register(literal("ccphone_debug_call").executes(c -> {   // TEMPORARY DEBUG: local fake big-gift call
                PhoneOverlay.debugGift();
                c.getSource().sendFeedback(Component.literal("[ChunkChange] DEBUG: fake incoming call (local only)"));
                return 1;
            }));
            dispatcher.register(literal("ccphone_debug").executes(c -> {
                        PhoneOverlay.debugSamples(8);
                        c.getSource().sendFeedback(Component.literal("[ChunkChange] DEBUG: 8 sample comments added to the phone (local only)"));
                        return 1;
                    })
                    .then(net.fabricmc.fabric.api.client.command.v2.ClientCommandManager.argument("count",
                            com.mojang.brigadier.arguments.IntegerArgumentType.integer(1, 50)).executes(c -> {
                        int n = PhoneOverlay.debugSamples(com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(c, "count"));
                        c.getSource().sendFeedback(Component.literal("[ChunkChange] DEBUG: " + n + " sample comments added to the phone (local only)"));
                        return 1;
                    })));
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
