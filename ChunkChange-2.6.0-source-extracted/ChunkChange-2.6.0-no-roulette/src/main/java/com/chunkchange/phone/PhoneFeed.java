package com.chunkchange.phone;

import com.chunkchange.ChunkChangeConfig;
import com.chunkchange.ChunkChangeManager;
import com.chunkchange.ConfigData;
import com.chunkchange.alert.RecentIds;
import com.chunkchange.game.TriggerEngine;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Server side of the LIVE chat phone, the same feed as the FREEFALL dropper phone (ShooterKit PhoneFeed): every chat,
 * finished gift and follow becomes a line, the last 200 are kept, a player gets the whole history when they join and
 * every new line after that. Clients from before 2.6.15 only know {@link PhoneChatPayload}: they get the chat lines.
 * Server thread only.
 */
public final class PhoneFeed {
    public static final int HISTORY = 200;
    private static final Deque<PhoneLinesPayload.Line> LINES = new ArrayDeque<>();
    private static final Map<String, Long> RECENT = new HashMap<>();
    private static final RecentIds GIFTS = new RecentIds(2000, 10 * 60_000L);
    private static final RecentIds FOLLOWS = new RecentIds(2000, 10 * 60_000L);

    private PhoneFeed() {}

    private static String name(TriggerEngine.LiveEvent ev) {
        String n = ev.nickname() != null && !ev.nickname().isBlank() ? ev.nickname() : ev.user();
        String user = PhoneText.clean(n, PhoneText.MAX_NAME);
        return user.isEmpty() ? "viewer" : user;
    }

    /** A chat line that already passed {@link PhoneChat#firstTime}. */
    static void chat(MinecraftServer server, String user, String text) {
        // Same viewer + same text again within 15 s is spam (the dropper phone's duplicate window).
        long now = System.currentTimeMillis();
        RECENT.values().removeIf(t -> now - t > 15_000);
        if (RECENT.putIfAbsent(user.toLowerCase(Locale.ROOT) + "\n" + text.toLowerCase(Locale.ROOT), now) != null) return;
        add(server, new PhoneLinesPayload.Line(PhoneLinesPayload.CHAT, user, text, 0));
    }

    /** A finished gift (a running streak waits for its last event, like the gift card). */
    public static void gift(MinecraftServer server, TriggerEngine.LiveEvent ev) {
        if (!enabled() || ev == null || !"gift".equals(ev.type())) return;
        if (ev.streakable() && !ev.streakEnd()) return;
        String id = ev.msgId();
        if (id == null || id.isBlank()) id = ev.user() + "|" + ev.giftName() + "|" + ev.count() + "|" + (System.currentTimeMillis() / 2000);
        if (!GIFTS.firstTime(id, System.currentTimeMillis())) return;
        int count = Math.max(1, ev.count());
        String gift = PhoneText.clean(ev.giftName(), 40) + (count > 1 ? " x" + count : "");
        add(server, new PhoneLinesPayload.Line(PhoneLinesPayload.GIFT, name(ev), gift, (int) Math.min(Integer.MAX_VALUE, Math.max(0, ev.diamonds()))));
    }

    public static void follow(MinecraftServer server, TriggerEngine.LiveEvent ev) {
        if (!enabled() || ev == null || !"follow".equals(ev.type())) return;
        if (!FOLLOWS.firstTime((ev.user() == null ? "" : ev.user().toLowerCase(Locale.ROOT)), System.currentTimeMillis())) return;
        add(server, new PhoneLinesPayload.Line(PhoneLinesPayload.FOLLOW, name(ev), "", 0));
    }

    /** On join: the whole history, so the phone is full straight away. */
    public static void join(ServerPlayer p) {
        if (!enabled() || !allowed(p) || !ServerPlayNetworking.canSend(p, PhoneLinesPayload.TYPE)) return;
        ServerPlayNetworking.send(p, new PhoneLinesPayload(PhoneLinesPayload.FULL, List.copyOf(LINES)));
    }

    public static void clear(MinecraftServer server) {
        LINES.clear();
        if (server == null) return;
        PhoneLinesPayload payload = new PhoneLinesPayload(PhoneLinesPayload.CLEAR, List.of());
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            if (allowed(p) && ServerPlayNetworking.canSend(p, PhoneLinesPayload.TYPE)) ServerPlayNetworking.send(p, payload);
        }
    }

    static List<PhoneLinesPayload.Line> history() { return List.copyOf(LINES); }

    private static boolean enabled() {
        ConfigData cfg = ChunkChangeConfig.get();
        return cfg != null && cfg.phoneChatEnabled;
    }

    private static boolean allowed(ServerPlayer p) {
        ConfigData cfg = ChunkChangeConfig.get();
        return cfg != null && (cfg.phoneChatBroadcast || ChunkChangeManager.isStreamer(p));
    }

    static void remember(PhoneLinesPayload.Line line) {
        LINES.addLast(line);
        while (LINES.size() > HISTORY) LINES.removeFirst();
    }

    private static void add(MinecraftServer server, PhoneLinesPayload.Line line) {
        if (line.user().isEmpty() && line.text().isEmpty()) return;
        remember(line);
        if (server == null) return;
        PhoneLinesPayload payload = new PhoneLinesPayload(PhoneLinesPayload.APPEND, List.of(line));
        PhoneChatPayload old = line.kind() == PhoneLinesPayload.CHAT ? new PhoneChatPayload(line.user(), line.text()) : null;
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            if (!allowed(p)) continue;
            if (ServerPlayNetworking.canSend(p, PhoneLinesPayload.TYPE)) ServerPlayNetworking.send(p, payload);
            else if (old != null && ServerPlayNetworking.canSend(p, PhoneChatPayload.TYPE)) ServerPlayNetworking.send(p, old);
        }
    }
}
