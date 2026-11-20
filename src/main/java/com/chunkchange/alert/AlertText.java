package com.chunkchange.alert;

import java.util.Locale;

/** Formats alert templates. Pure Java. */
public final class AlertText {
    private AlertText() {}

    /**
     * Placeholders: {USER} (upper case), {user} (as written), {EVENT} (event label, upper case), {AMOUNT} (event amount,
     * e.g. how many wardens), {S} ("S" when AMOUNT != 1), {GIFT} (gift name), {GIFTCOUNT}.
     */
    public static String format(String template, String user, String eventLabel, int amount, String gift, int giftCount) {
        String t = template == null ? "{USER} TRIGGERED {EVENT}!" : template;
        String u = user == null ? Attribution.FALLBACK_NAME : user;
        return t.replace("{USER}", u.toUpperCase(Locale.ROOT))
                .replace("{user}", u)
                .replace("{EVENT}", eventLabel == null ? "AN EVENT" : eventLabel.toUpperCase(Locale.ROOT))
                .replace("{AMOUNT}", Integer.toString(Math.max(1, amount)))
                .replace("{S}", amount == 1 || amount <= 0 ? "" : "S")
                .replace("{GIFT}", gift == null ? "" : gift)
                .replace("{GIFTCOUNT}", Integer.toString(Math.max(1, giftCount)))
                .replace('§', ' ');
    }

    /** "sent Galaxy x5" or "" when there is no gift info. */
    public static String giftLine(String gift, int count, long diamonds) {
        if (gift == null || gift.isBlank()) return "";
        String s = "sent " + gift + (count > 1 ? " x" + count : "");
        if (diamonds > 0) s += " • " + diamonds + " ◆";
        return s;
    }

    /** Failure text: "NOAH'S NUKE COULD NOT RUN". */
    public static String failed(String user, String eventLabel) {
        String u = (user == null ? Attribution.FALLBACK_NAME : user).toUpperCase(Locale.ROOT);
        return u + "'S " + (eventLabel == null ? "EVENT" : eventLabel.toUpperCase(Locale.ROOT)) + " COULD NOT RUN";
    }
}
