package com.chunkchange.alert;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** TikFinity command formats: the username and gift data must survive the command line intact. */
class CommandArgsTest {

    @Test
    void usernameOnly() {
        CommandArgs a = CommandArgs.parse("noah");
        assertEquals("noah", a.user);
        assertTrue(a.params.isEmpty());
        assertEquals("", a.gift);
    }

    @Test
    void usernameWithGiftData() {
        CommandArgs a = CommandArgs.parse("emma gift=Galaxy count=5 value=5000 nick=Emma_Rose msgid=abc-1");
        assertEquals("emma", a.user);
        assertEquals("Galaxy", a.gift);
        assertEquals(5, a.giftCount);
        assertEquals(5000, a.value);
        assertEquals("Emma Rose", a.nick);
        assertEquals("abc-1", a.msgId);
        assertEquals("5", a.params.get("count"), "count also stays an effect amount");
    }

    @Test
    void effectParamsAreKeptAndUnderscoreGiftNames() {
        CommandArgs a = CommandArgs.parse("jake gift=Rose_Bud radius=40");
        assertEquals("Rose Bud", a.gift);
        assertEquals(1, a.giftCount);
        assertEquals("40", a.params.get("radius"));
    }

    @Test
    void emptyUsernameStaysEmptyNeverInvented() {
        CommandArgs a = CommandArgs.parse("   ");
        assertEquals("", a.user);
        Attribution att = Attribution.of(a.user, a.nick, a.gift, a.giftCount, a.value, "command", true, a.msgId);
        assertTrue(att.senderMissing());
        assertEquals(Attribution.FALLBACK_NAME, att.user());
    }

    @Test
    void internalKeysCannotBeInjected() {
        CommandArgs a = CommandArgs.parse("mallory _att=1 _rngSpin=9 by=someone_else");
        assertFalse(a.params.containsKey("_att"));
        assertFalse(a.params.containsKey("_rngspin"));
        assertEquals("mallory", a.user);
    }

    @Test
    void badNumbersAreZeroNotCrashes() {
        CommandArgs a = CommandArgs.parse("sam gift=Lion value=lots count=-3");
        assertEquals(0, a.value);
        assertEquals(1, a.giftCount);
    }
}
