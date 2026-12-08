package com.chunkchange.phone;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;

/** Pure helpers for the LIVE chat phone: display-text sanitizing, stable name colours, bounded history. */
public final class PhoneText {
    public static final int MAX_MESSAGES = 50;
    public static final int MAX_NAME = 32;
    public static final int MAX_TEXT = 200;

    private static final int[] PALETTE = {
            0xFF5C8A, 0x5CE1FF, 0xFFD35C, 0x7CFF6B, 0xC48BFF, 0xFF9F4A,
            0x4AFFC3, 0xFF6BE6, 0x8FB8FF, 0xE6FF5C, 0xFF7070, 0x5CFFA0
    };

    private PhoneText() {}

    /** Display-only text: strips § formatting codes and control/bidi characters, collapses whitespace, caps length. */
    public static String clean(String s, int max) {
        if (s == null) return "";
        StringBuilder b = new StringBuilder(Math.min(s.length(), max + 8));
        boolean space = false;
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '\u00A7') { i++; continue; }                       // formatting code + its argument
            if (Character.isWhitespace(c)) { space = b.length() > 0; continue; }
            if (Character.isISOControl(c) || (c >= '\u200B' && c <= '\u200F')
                    || (c >= '\u202A' && c <= '\u202E') || (c >= '\u2066' && c <= '\u2069') || c == '\uFEFF') continue;
            if (space) { b.append(' '); space = false; }
            b.append(c);
            if (b.length() > max) break;
        }
        if (b.length() > max) {
            int cut = Math.max(0, max - 1);
            if (cut > 0 && Character.isHighSurrogate(b.charAt(cut - 1))) cut--;
            b.setLength(cut);
            b.append('\u2026');
        }
        return b.toString();
    }

    /** Stable RGB colour for a username (same name -> same colour every time). */
    public static int colorFor(String user) {
        int h = user == null ? 0 : user.toLowerCase(java.util.Locale.ROOT).hashCode();
        h ^= (h >>> 16);
        return PALETTE[Math.floorMod(h, PALETTE.length)];
    }

    /** Bounded newest-last history. Not thread-safe: confine to one thread (the client render thread). */
    public static final class Ring<T> {
        private final int cap;
        private final ArrayDeque<T> items;

        public Ring(int cap) { this.cap = cap; this.items = new ArrayDeque<>(cap); }

        public void add(T t) {
            if (items.size() >= cap) items.removeFirst();
            items.addLast(t);
        }

        public int size() { return items.size(); }
        public boolean isEmpty() { return items.isEmpty(); }
        public void clear() { items.clear(); }
        /** Iterate newest first. */
        public java.util.Iterator<T> newestFirst() { return items.descendingIterator(); }
        public List<T> snapshot() { return new ArrayList<>(items); }
    }

    /** Chat feed with pause: while paused the shown list is frozen, new lines still enter the bounded history and count as unread. */
    public static final class Feed<T> {
        private final Ring<T> all;
        private List<T> frozen;      // snapshot while paused, null when live
        private int unread;

        public Feed(int cap) { this.all = new Ring<>(cap); }

        public void add(T t) { all.add(t); if (frozen != null) unread++; }
        public boolean paused() { return frozen != null; }
        public int unread() { return unread; }
        public boolean isEmpty() { return all.isEmpty(); }
        public int size() { return all.size(); }
        public void clear() { all.clear(); frozen = null; unread = 0; }

        public void setPaused(boolean p) {
            if (p == paused()) return;
            frozen = p ? all.snapshot() : null;
            unread = 0;
        }

        /** Up to {@code n} lines that should be on screen, newest first. */
        public List<T> shown(int n) {
            List<T> src = frozen != null ? frozen : all.snapshot();
            List<T> out = new ArrayList<>(Math.min(n, src.size()));
            for (int i = src.size() - 1; i >= 0 && out.size() < n; i--) out.add(src.get(i));
            return out;
        }
    }
}
