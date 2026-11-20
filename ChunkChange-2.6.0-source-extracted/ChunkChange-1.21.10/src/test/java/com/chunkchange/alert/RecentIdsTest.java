package com.chunkchange.alert;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** Duplicate delivery (TikFinity retry) is ignored; legitimate repeat gifts (new ids) always pass. */
class RecentIdsTest {
    @Test
    void sameIdTwiceIsDuplicate() {
        RecentIds r = new RecentIds(100, 60_000);
        assertTrue(r.firstTime("gift-1", 0));
        assertFalse(r.firstTime("gift-1", 500));
    }

    @Test
    void repeatGiftsWithNewIdsAllPass() {
        RecentIds r = new RecentIds(100, 60_000);
        for (int i = 0; i < 50; i++) assertTrue(r.firstTime("gift-" + i, i));
    }

    @Test
    void blankIdsNeverBlock() {
        RecentIds r = new RecentIds(100, 60_000);
        assertTrue(r.firstTime("", 0));
        assertTrue(r.firstTime("", 1));
        assertTrue(r.firstTime(null, 2));
    }

    @Test
    void boundedAndExpires() {
        RecentIds r = new RecentIds(10, 1000);
        for (int i = 0; i < 1000; i++) r.firstTime("id" + i, i);
        assertTrue(r.size() <= 10);
        assertTrue(r.firstTime("x", 0));
        assertTrue(r.firstTime("x", 5000), "after the window the id may be used again");
    }
}
