package com.chunkchange.client;

import com.chunkchange.phone.PhoneLinesPayload;

import java.util.ArrayList;
import java.util.List;

/**
 * The phone's chat state, the same as the FREEFALL dropper phone (ShooterClient PhoneChat): LIVE chat history from the
 * server and the scroll position (pixels scrolled up from the newest line, in phone units). Client main thread only.
 */
public final class PhoneChatView {
    private static final List<PhoneLinesPayload.Line> LINES = new ArrayList<>();
    private static double scroll;
    private static int unseen;
    private static int version;

    private PhoneChatView() {}

    public static void accept(byte op, List<PhoneLinesPayload.Line> got) {
        if (op == PhoneLinesPayload.FULL || op == PhoneLinesPayload.CLEAR) { LINES.clear(); scroll = 0; unseen = 0; }
        LINES.addAll(got);
        while (LINES.size() > PhoneLinesPayload.MAX_LINES) LINES.remove(0);
        if (op == PhoneLinesPayload.APPEND && scroll > 0) unseen += got.size();
        version++;
    }

    public static List<PhoneLinesPayload.Line> lines() { return LINES; }

    public static boolean isEmpty() { return LINES.isEmpty(); }

    public static int version() { return version; }

    public static double scroll() { return scroll; }

    public static int unseen() { return unseen; }

    /** Clamped by the renderer, which knows the content height. */
    public static void setScroll(double value, double max) {
        scroll = Math.max(0, Math.min(max, value));
        if (scroll <= 0.5) unseen = 0;
    }

    public static void scrollBy(double delta, double max) { setScroll(scroll + delta, max); }

    public static void reset() {
        LINES.clear();
        scroll = 0;
        unseen = 0;
        version++;
    }
}
