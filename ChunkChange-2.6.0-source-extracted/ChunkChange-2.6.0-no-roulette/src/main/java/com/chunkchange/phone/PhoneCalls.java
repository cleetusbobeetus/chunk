package com.chunkchange.phone;

import com.chunkchange.ChunkChangeConfig;
import com.chunkchange.ChunkChangeManager;
import com.chunkchange.ConfigData;
import com.chunkchange.alert.RecentIds;
import com.chunkchange.game.TriggerEngine;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

/**
 * Premium gift card on the phone. Called from the existing gift pipeline (GameManager.drainLive) after the gift's
 * actions fired; it only sends display data and never touches mappings, actions or alerts.
 */
public final class PhoneCalls {
    private static final RecentIds IDS = new RecentIds(2000, 10 * 60_000L);

    private PhoneCalls() {}

    /** A finished gift (not a streak update) worth {@code minCoins} or more. */
    public static boolean qualifies(TriggerEngine.LiveEvent ev, long minCoins) {
        if (ev == null || !"gift".equals(ev.type())) return false;
        if (ev.streakable() && !ev.streakEnd()) return false;   // streak still running: wait for its final event
        return ev.diamonds() >= minCoins;
    }

    /** @return true if this gift has not been shown yet (same msg id = same gift). */
    public static boolean firstTime(TriggerEngine.LiveEvent ev, long now) {
        String id = ev.msgId();
        if (id == null || id.isBlank()) id = ev.user() + "|" + ev.giftName() + "|" + ev.count() + "|" + ev.diamonds() + "|" + (now / 2000);
        return IDS.firstTime(id, now);
    }

    public static void maybeRing(MinecraftServer server, TriggerEngine.LiveEvent ev, String action) {
        ConfigData cfg = ChunkChangeConfig.get();
        if (server == null || cfg == null || !cfg.phoneCallsEnabled || !qualifies(ev, cfg.phoneCallMinCoins)) return;
        if (!firstTime(ev, System.currentTimeMillis())) return;
        String name = ev.nickname() != null && !ev.nickname().isBlank() ? ev.nickname() : ev.user();
        PhoneCallPayload payload = new PhoneCallPayload(PhoneText.clean(name, PhoneText.MAX_NAME),
                PhoneText.clean(ev.giftName(), 40), Math.max(1, ev.count()), ev.diamonds(), PhoneText.clean(action, 40));
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            if (!ServerPlayNetworking.canSend(p, PhoneCallPayload.TYPE)) continue;
            if (!cfg.phoneChatBroadcast && !ChunkChangeManager.isStreamer(p)) continue;
            ServerPlayNetworking.send(p, payload);
        }
    }
}
