package com.chunkchange.phone;

import com.chunkchange.game.TriggerEngine;
import org.junit.jupiter.api.Test;

import java.util.Iterator;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class PhoneTextTest {

    @Test
    void ringKeepsLatestFifty() {
        PhoneText.Ring<Integer> r = new PhoneText.Ring<>(PhoneText.MAX_MESSAGES);
        for (int i = 0; i < 120; i++) r.add(i);
        List<Integer> s = r.snapshot();
        assertEquals(50, s.size());
        assertEquals(70, s.get(0));
        assertEquals(119, s.get(49));
        Iterator<Integer> it = r.newestFirst();
        assertEquals(119, it.next());
    }

    @Test
    void cleanStripsFormattingControlsAndCaps() {
        assertEquals("hi there", PhoneText.clean("\u00A7chi\u00A7r \n\t there\u0007", 200));
        assertEquals("/op me", PhoneText.clean("/op me", 200));            // kept as plain text, never executed
        assertEquals("abc", PhoneText.clean("a\u202Eb\u200Bc", 200));
        String capped = PhoneText.clean("x".repeat(500), 200);
        assertEquals(200, capped.length());
        assertTrue(capped.endsWith("\u2026"));
        assertEquals("", PhoneText.clean(null, 10));
    }

    @Test
    void colorIsStablePerUser() {
        assertEquals(PhoneText.colorFor("alice"), PhoneText.colorFor("alice"));
        assertEquals(PhoneText.colorFor("Alice"), PhoneText.colorFor("alice"));
    }

    @Test
    void sampleTikFinityChatBecomesDisplayLine() {
        String json = "{\"event\":\"chat\",\"data\":{\"uniqueId\":\"viewer1\",\"nickname\":\"\u00A7aCool Viewer\","
                + "\"comment\":\"hello \u00A7lstreamer\u00A7r! /kill @a\"}}";
        TriggerEngine.LiveEvent ev = TriggerEngine.fromTikFinityJson(json);
        assertNotNull(ev);
        assertEquals("chat", ev.type());
        assertEquals("Cool Viewer", PhoneText.clean(ev.nickname(), PhoneText.MAX_NAME));
        assertEquals("hello streamer! /kill @a", PhoneText.clean(ev.text(), PhoneText.MAX_TEXT));
    }

    @Test
    void pauseFreezesShownAndCountsUnread() {
        PhoneText.Feed<Integer> f = new PhoneText.Feed<>(50);
        for (int i = 0; i < 10; i++) f.add(i);
        assertEquals(List.of(9, 8, 7), f.shown(3));
        f.setPaused(true);
        for (int i = 10; i < 100; i++) f.add(i);
        assertEquals(List.of(9, 8, 7), f.shown(3));      // frozen
        assertEquals(90, f.unread());
        assertEquals(50, f.size());                        // background queue stays bounded
        f.setPaused(false);
        assertEquals(0, f.unread());
        assertEquals(List.of(99, 98, 97), f.shown(3));   // jumps straight to newest
    }
}
