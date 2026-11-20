package com.chunkchange.game;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Maps TikTok LIVE events (from TikFinity's local WebSocket or from TikFinity/RCON commands) to game events.
 * Rules mirror the Legendary Ups v0.5 connector: dedupe by message id, wait for gift streaks to finish,
 * like milestones every N likes, per-mapping cooldowns. Pure Java (unit-tested).
 */
public final class TriggerEngine {

    public static final List<String> TYPES = List.of("gift", "gift_streak", "like", "follow", "share", "chat",
            "command", "join", "subscribe");

    /** A configured trigger -> event mapping (stored in config/chunkchange-events.json). */
    public static final class Mapping {
        public boolean enabled = true;
        public String type = "gift";       // see TYPES
        public String match = "";          // gift name or id, chat keyword, command name ("" or "*" = any)
        public int minCount = 1;           // gift_streak: minimum streak size
        public int everyN = 1;             // like: fire every N likes
        public boolean repeat = true;      // gift: fire once per gift in the combo (capped by maxRepeat)
        public int maxRepeat = 10;
        public String event = "lightning"; // EventCatalog id
        public Map<String, String> params = new LinkedHashMap<>();
        public int cooldownSeconds = 0;
        public double chaos = 0;           // extra chaos-meter points each time it fires

        public Mapping() {}
        public Mapping(String type, String match, String event) { this.type = type; this.match = match; this.event = event; }
    }

    /**
     * @param user     TikTok uniqueId (the @handle) from the real event; "" if the event had none
     * @param nickname TikTok display name ("" if unknown)
     * @param diamonds total gift value in diamonds (diamondCount x repeatCount), 0 if not provided
     */
    public record LiveEvent(String type, String user, String giftName, String giftId, String text, int count,
                            boolean streakable, boolean streakEnd, String msgId, String nickname, long diamonds) {
        public LiveEvent(String type, String user, String giftName, String giftId, String text, int count,
                         boolean streakable, boolean streakEnd, String msgId) {
            this(type, user, giftName, giftId, text, count, streakable, streakEnd, msgId, "", 0);
        }

        /** Paid = something the viewer spent money on (gifts, subscriptions). */
        public boolean paid() { return type.equals("gift") || type.equals("subscribe"); }
    }

    public record Fired(Mapping mapping, LiveEvent event, int times) {}

    private final Map<String, Long> recentIds = new HashMap<>();
    private final Map<Integer, Long> cooldownUntil = new HashMap<>();
    private long likeTotal = 0;

    private static String norm(String s) { return s == null ? "" : s.trim().toLowerCase(Locale.ROOT); }

    /** Parse one TikFinity WebSocket message ({@code {"event":"gift","data":{...}}}). @return null if unsupported. */
    public static LiveEvent fromTikFinityJson(String json) {
        try {
            JsonElement root = JsonParser.parseString(json);
            if (!root.isJsonObject()) return null;
            JsonObject o = root.getAsJsonObject();
            String raw = norm(str(o, "event", str(o, "type", "")));
            String type = switch (raw) {
                case "gift" -> "gift";
                case "like" -> "like";
                case "follow" -> "follow";
                case "share" -> "share";
                case "chat", "comment" -> "chat";
                case "member", "join" -> "join";
                case "subscribe", "subscription" -> "subscribe";
                default -> null;
            };
            if (type == null) return null;
            JsonObject d = o.has("data") && o.get("data").isJsonObject() ? o.getAsJsonObject("data") : new JsonObject();
            JsonObject gift = d.has("gift") && d.get("gift").isJsonObject() ? d.getAsJsonObject("gift") : new JsonObject();
            JsonObject user = d.has("user") && d.get("user").isJsonObject() ? d.getAsJsonObject("user") : new JsonObject();
            String giftName = cut(str(d, "giftName", str(gift, "name", str(gift, "giftName", ""))), 90);
            String giftId = cut(str(d, "giftId", str(gift, "giftId", "")), 40);
            String text = cut(str(d, "comment", str(d, "text", "")), 300);
            // the sender comes only from the event itself; "" when missing (never invented)
            String who = cut(str(d, "uniqueId", str(user, "uniqueId", str(d, "username", ""))), 60);
            String nick = cut(str(d, "nickname", str(user, "nickname", "")), 60);
            int giftType = (int) num(d, "giftType", num(gift, "giftType", 0));
            int count;
            if (type.equals("like")) count = (int) clamp(num(d, "likeCount", num(d, "count", 1)), 1, 100000);
            else if (type.equals("gift")) count = (int) clamp(num(d, "repeatCount", 1), 1, 1000);
            else count = 1;
            boolean streakEnd = !d.has("repeatEnd") || d.get("repeatEnd").isJsonNull() || d.get("repeatEnd").getAsBoolean();
            String id = cut(str(d, "msgId", str(d, "messageId", str(d, "id", ""))), 120);
            long perGift = (long) clamp(num(d, "diamondCount", num(gift, "diamondCount", 0)), 0, 1_000_000);
            long diamonds = type.equals("gift") ? perGift * count : 0;
            return new LiveEvent(type, who, giftName, giftId, text, count, giftType == 1, streakEnd, id, nick, diamonds);
        } catch (Exception e) {
            return null;
        }
    }

    private static String str(JsonObject o, String k, String def) {
        JsonElement e = o.get(k);
        if (e == null || e.isJsonNull() || !e.isJsonPrimitive()) return def;
        String s = e.getAsString().trim();
        return s.isEmpty() ? def : s;
    }
    private static double num(JsonObject o, String k, double def) {
        try { JsonElement e = o.get(k); return e == null || e.isJsonNull() ? def : e.getAsDouble(); }
        catch (Exception ex) { return def; }
    }
    private static double clamp(double v, double lo, double hi) { return Math.max(lo, Math.min(hi, v)); }
    private static String cut(String s, int n) { return s.length() > n ? s.substring(0, n) : s; }

    /**
     * Process one live event against the mappings.
     * @param nowMs wall clock (injected for tests)
     */
    public List<Fired> handle(LiveEvent ev, List<Mapping> mappings, long nowMs) {
        List<Fired> out = new ArrayList<>();
        if (ev == null) return out;
        // dedupe (TikFinity can resend); ids remembered for 2 minutes
        for (Iterator<Map.Entry<String, Long>> it = recentIds.entrySet().iterator(); it.hasNext(); ) {
            if (it.next().getValue() <= nowMs) it.remove();
        }
        if (!ev.msgId().isEmpty()) {
            String key = ev.type() + ":" + ev.msgId() + ":" + ev.streakEnd() + ":" + ev.count();
            if (recentIds.containsKey(key)) return out;
            if (recentIds.size() < 50_000) recentIds.put(key, nowMs + 120_000);
        }
        // streakable gifts send many "in progress" packets; only the final one counts
        if (ev.type().equals("gift") && ev.streakable() && !ev.streakEnd()) return out;

        long prevLikes = likeTotal;
        if (ev.type().equals("like")) likeTotal += ev.count();

        for (int i = 0; i < mappings.size(); i++) {
            Mapping m = mappings.get(i);
            if (m == null || !m.enabled) continue;
            int times = matchTimes(m, ev, prevLikes, likeTotal);
            if (times <= 0) continue;
            Long cd = cooldownUntil.get(i);
            if (cd != null && cd > nowMs && !uncapped(m)) continue;
            out.add(new Fired(m, ev, times));
            if (m.cooldownSeconds > 0 && !uncapped(m)) cooldownUntil.put(i, nowMs + m.cooldownSeconds * 1000L);
        }
        return out;
    }

    /** Gift / subscribe mappings to nuke: every purchase runs, so they ignore maxRepeat and the mapping cooldown. */
    static boolean uncapped(Mapping m) {
        String t = norm(m.type);
        return "nuke".equals(m.event) && (t.equals("gift") || t.equals("subscribe"));
    }

    static int matchTimes(Mapping m, LiveEvent ev, long prevLikes, long likes) {
        String t = norm(m.type);
        String match = norm(m.match);
        boolean any = match.isEmpty() || match.equals("*");
        switch (t) {
            case "gift": {
                if (!ev.type().equals("gift")) return 0;
                if (!any && !match.equals(norm(ev.giftName())) && !match.equals(norm(ev.giftId()))) return 0;
                if (uncapped(m)) return ev.count();                  // every bought nuke runs
                return m.repeat ? Math.min(ev.count(), Math.max(1, m.maxRepeat)) : 1;
            }
            case "gift_streak": {
                if (!ev.type().equals("gift")) return 0;
                if (!any && !match.equals(norm(ev.giftName())) && !match.equals(norm(ev.giftId()))) return 0;
                return ev.count() >= Math.max(1, m.minCount) ? 1 : 0;
            }
            case "like": {
                if (!ev.type().equals("like")) return 0;
                long n = Math.max(1, m.everyN);
                return (int) Math.min(20, likes / n - prevLikes / n);
            }
            case "chat": {
                if (!ev.type().equals("chat")) return 0;
                return any || norm(ev.text()).contains(match) ? 1 : 0;
            }
            case "command": {
                if (!ev.type().equals("chat")) return 0;
                String text = norm(ev.text());
                if (!text.startsWith("!")) return 0;
                String cmd = text.substring(1).split("\\s+", 2)[0];
                return any || cmd.equals(match.startsWith("!") ? match.substring(1) : match) ? 1 : 0;
            }
            case "follow", "share", "join", "subscribe":
                return ev.type().equals(t) ? 1 : 0;
            default:
                return 0;
        }
    }

    public long likeTotal() { return likeTotal; }
    public void resetSession() { likeTotal = 0; cooldownUntil.clear(); recentIds.clear(); }
}
