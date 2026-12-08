package com.chunkchange.phone;

import com.chunkchange.ChunkChangeConfig;
import com.chunkchange.ChunkChangeManager;
import com.chunkchange.ConfigData;
import com.chunkchange.alert.RecentIds;
import com.chunkchange.game.TriggerEngine;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

/** Server side of the LIVE chat phone. Call on the server thread only. */
public final class PhoneChat {
    /** Same TikTok message id = same comment (socket retries). */
    private static final RecentIds IDS = new RecentIds(2000, 10 * 60_000L);
    /** Same user + same text within 3 s = one comment arriving through two routes (socket + TikFinity command). */
    private static final RecentIds LINES = new RecentIds(500, 3_000L);

    private PhoneChat() {}

    /** @return true if this comment has not been shown yet (exactly-once display). */
    public static boolean firstTime(String msgId, String user, String text, long now) {
        if (msgId != null && !msgId.isBlank() && !IDS.firstTime(msgId, now)) return false;
        return LINES.firstTime((user == null ? "" : user.toLowerCase(java.util.Locale.ROOT)) + "\n" + text, now);
    }

    /** Forward one chat event to the streamer(s) (or everyone if phoneChatBroadcast). Never executed or parsed. */
    public static void forward(MinecraftServer server, TriggerEngine.LiveEvent ev) {
        ConfigData cfg = ChunkChangeConfig.get();
        if (server == null || ev == null || cfg == null || !cfg.phoneChatEnabled) return;
        String name = ev.nickname() != null && !ev.nickname().isBlank() ? ev.nickname() : ev.user();
        String user = PhoneText.clean(name, PhoneText.MAX_NAME);
        String text = PhoneText.clean(ev.text(), PhoneText.MAX_TEXT);
        if (text.isEmpty()) return;
        if (!firstTime(ev.msgId(), ev.user(), text, System.currentTimeMillis())) return;
        PhoneChatPayload payload = new PhoneChatPayload(user.isEmpty() ? "viewer" : user, text);
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            if (!ServerPlayNetworking.canSend(p, PhoneChatPayload.TYPE)) continue;
            if (!cfg.phoneChatBroadcast && !ChunkChangeManager.isStreamer(p)) continue;
            ServerPlayNetworking.send(p, payload);
        }
    }
}
