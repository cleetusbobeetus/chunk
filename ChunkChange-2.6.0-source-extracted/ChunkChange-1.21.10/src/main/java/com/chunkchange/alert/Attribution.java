package com.chunkchange.alert;

import java.text.Normalizer;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Who caused an in-game action. Created from a REAL TikTok event (TikFinity socket, TikFinity/RCON command
 * carrying {username}, or an RNG spin requested with a username); never invented.
 * Travels with the event through the queue (params key {@link #PARAM}) so the right sender is credited
 * even when events are delayed, queued, grouped or spawned by sequences/combos/roulette.
 */
public record Attribution(long id, String user, String displayName, String giftName, int giftCount, long giftValue,
                          String source, boolean paid, String msgId, boolean senderMissing, long createdMs) {

    /** Reserved event parameter holding the attribution id. */
    public static final String PARAM = "_att";
    public static final String FALLBACK_NAME = "VIEWER";
    public static final int MAX_NAME = 24;

    private static final AtomicLong IDS = new AtomicLong(System.currentTimeMillis() % 1_000_000 * 1000);

    public static long nextId() { return IDS.incrementAndGet(); }

    /**
     * Make a sender name safe to show and log: strips control and formatting characters (incl. Minecraft §
     * codes, zero-width and bidi-override characters), collapses whitespace, caps the length.
     * @return "" if nothing usable is left
     */
    public static String sanitize(String raw) {
        if (raw == null) return "";
        String s = Normalizer.normalize(raw, Normalizer.Form.NFC);
        StringBuilder b = new StringBuilder(Math.min(s.length(), 64));
        int cps = 0;
        for (int i = 0; i < s.length() && cps < 64; ) {
            int cp = s.codePointAt(i);
            i += Character.charCount(cp);
            int type = Character.getType(cp);
            if (cp == 0x00A7) {                                               // Minecraft formatting code: drop § and its code char
                if (i < s.length()) i += Character.charCount(s.codePointAt(i));
                continue;
            }
            if (type == Character.CONTROL || type == Character.FORMAT) continue;  // incl. zero-width, bidi overrides
            if (type == Character.UNASSIGNED || type == Character.PRIVATE_USE || type == Character.SURROGATE) continue;
            if (Character.isWhitespace(cp) || type == Character.SPACE_SEPARATOR) {
                if (b.length() > 0 && b.charAt(b.length() - 1) != ' ') b.append(' ');
                continue;
            }
            b.appendCodePoint(cp);
            cps++;
        }
        String out = b.toString().trim();
        if (out.startsWith("@")) out = out.substring(1);
        return out;
    }

    /** Shorten for display (keeps whole code points), adding an ellipsis. */
    public static String clip(String name, int max) {
        if (name == null) return "";
        if (name.codePointCount(0, name.length()) <= max) return name;
        int end = name.offsetByCodePoints(0, Math.max(1, max - 1));
        return name.substring(0, end) + "…";
    }

    /** Build from raw event data. A missing sender becomes the neutral fallback and is flagged (and logged by the caller). */
    public static Attribution of(String user, String displayName, String giftName, int giftCount, long giftValue,
                                 String source, boolean paid, String msgId) {
        String u = sanitize(user);
        String d = sanitize(displayName);
        boolean missing = u.isEmpty() && d.isEmpty();
        if (u.isEmpty()) u = d.isEmpty() ? FALLBACK_NAME : d;
        if (d.isEmpty()) d = u;
        String g = sanitize(giftName);
        if (g.length() > 40) g = g.substring(0, 40);
        String m = msgId == null ? "" : msgId.replaceAll("[^A-Za-z0-9_:\\-.]", "");
        if (m.length() > 80) m = m.substring(0, 80);
        return new Attribution(nextId(), clip(u, 40), clip(d, 40), g, Math.max(0, Math.min(giftCount, 100_000)),
                Math.max(0, Math.min(giftValue, 100_000_000L)), source == null ? "?" : source, paid, m, missing,
                System.currentTimeMillis());
    }

    /** Name shown on screen. */
    public String shown(boolean useDisplayName) {
        return clip(useDisplayName ? displayName : user, MAX_NAME);
    }

    /** Copy the attribution reference from a parent event's params to an event it spawns (sequence step, combo, roulette). */
    public static void inherit(Map<String, String> parent, Map<String, String> child) {
        if (parent == null || child == null) return;
        String a = parent.get(PARAM);
        if (a != null && !child.containsKey(PARAM)) child.put(PARAM, a);
    }

    public String key() { return user.toLowerCase(Locale.ROOT); }
}
