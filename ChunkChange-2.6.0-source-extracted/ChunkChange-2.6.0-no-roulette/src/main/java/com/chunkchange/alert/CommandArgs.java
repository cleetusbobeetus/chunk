package com.chunkchange.alert;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Parses command arguments such as  {@code noah gift=Galaxy count=5 value=5000 radius=40}.
 * Free words form the viewer's username; attribution keys (gift, count, value, nick, msgid) describe the paid
 * event; every other key=value is an effect parameter. Pure / testable.
 */
public final class CommandArgs {
    public static final java.util.Set<String> ATTRIBUTION_KEYS = java.util.Set.of("gift", "giftcount", "value", "diamonds", "nick", "msgid");

    public final String user;                                  // "" when no free text was given
    public final Map<String, String> params = new LinkedHashMap<>();
    public String gift = "";
    public int giftCount = 0;
    public long value = 0;
    public String nick = "";
    public String msgId = "";

    private CommandArgs(String user) { this.user = user; }

    public static CommandArgs parse(String args) {
        StringBuilder free = new StringBuilder();
        Map<String, String> kv = new LinkedHashMap<>();
        if (args != null) {
            for (String part : args.trim().split("\\s+")) {
                if (part.isEmpty()) continue;
                int eq = part.indexOf('=');
                if (eq > 0) kv.put(part.substring(0, eq).toLowerCase(Locale.ROOT), part.substring(eq + 1));
                else { if (free.length() > 0) free.append(' '); free.append(part); }
            }
        }
        CommandArgs a = new CommandArgs(free.toString().trim());
        for (Map.Entry<String, String> e : kv.entrySet()) {
            String k = e.getKey(), v = e.getValue();
            switch (k) {
                case "gift" -> a.gift = v.replace('_', ' ');
                case "giftcount" -> a.giftCount = (int) num(v);
                case "value", "diamonds" -> a.value = num(v);
                case "nick" -> a.nick = v.replace('_', ' ');
                case "msgid" -> a.msgId = v;
                case "_att", "_rngspin" -> { }                     // internal keys can't be injected from commands
                default -> a.params.put(k, v);
            }
        }
        // "count" is both an effect amount and the usual gift count: a gift name makes it the gift count too
        if (!a.gift.isEmpty() && a.giftCount == 0 && a.params.containsKey("count")) a.giftCount = (int) num(a.params.get("count"));
        if (!a.gift.isEmpty() && a.giftCount == 0) a.giftCount = 1;
        return a;
    }

    private static long num(String v) {
        try { return Math.max(0, Math.min(1_000_000_000L, Long.parseLong(v.trim()))); } catch (Exception e) { return 0; }
    }
}
