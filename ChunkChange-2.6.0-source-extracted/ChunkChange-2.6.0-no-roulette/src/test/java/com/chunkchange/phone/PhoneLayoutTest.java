package com.chunkchange.phone;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class PhoneLayoutTest {

    /** GUI sizes: 1080p@2, 1080p@3, 720p@2, 1440p@3, 854x480@1, 1366x768@2, 3440x1440@2 ultrawide. */
    private static final int[][] SIZES = {{960, 540}, {640, 360}, {640, 360}, {853, 480}, {683, 384}, {1720, 720}};

    @Test
    void raisedPhoneFitsTheVerticalCropBelowCrosshairAboveHud() {
        for (int side : new int[]{1, -1}) for (int[] sz : SIZES) {
            int gw = sz[0], gh = sz[1];
            float[] p = PhoneLayout.pose(gw, gh, 1f, 1f, 0.03f, 0f, 1f, -3f, side);
            float[] c = PhoneLayout.corners(p);
            float cropW = gh * 9f / 16f, cropL = gw / 2f - cropW / 2f, cropR = gw / 2f + cropW / 2f;
            for (int i = 0; i < 4; i++) {
                float x = c[i * 2], y = c[i * 2 + 1];
                String at = gw + "x" + gh + " corner " + i + " (" + x + "," + y + ")";
                assertTrue(x >= cropL && x <= cropR, "inside 9:16 crop: " + at);
                assertTrue(y >= gh / 2f + 8, "below crosshair: " + at);
                assertTrue(y <= gh - 50, "above hearts/hunger/hotbar: " + at);
            }
            assertTrue(p[2] * PhoneLayout.LH >= gh * 0.30f, "phone too small at " + gw + "x" + gh);
        }
    }

    @Test
    void loweredAndHiddenPoses() {
        float[] up = PhoneLayout.pose(960, 540, 1f, 1f, 0f, 0f, 1f, -3f);
        float[] low = PhoneLayout.pose(960, 540, 0f, 1f, 0f, 0f, 1f, -3f);
        float[] gone = PhoneLayout.pose(960, 540, 0f, 0f, 0f, 0f, 1f, -3f);
        assertTrue(low[2] < up[2]);
        assertTrue(gone[1] - gone[2] * PhoneLayout.LH / 2f > 540, "put away = fully below the screen");
    }

    @Test
    void sameCommentIsShownOnce() {
        long t = 1_000_000L;
        assertTrue(PhoneChat.firstTime("m1", "alice", "hello", t));
        assertFalse(PhoneChat.firstTime("m1", "alice", "hello", t + 10));        // socket repeat
        assertFalse(PhoneChat.firstTime("", "Alice", "hello", t + 500));         // same comment via TikFinity command
        assertTrue(PhoneChat.firstTime("", "alice", "hello", t + 10_000));       // genuinely repeated later
        assertTrue(PhoneChat.firstTime("m2", "bob", "hello", t + 20));
    }

    @Test
    void upAndDownArrowsMoveTheWholePhoneVertically() {   // the offset is applied after the fit, so it always moves
        float[] mid = PhoneLayout.pose(960, 540, 1f, 1f, 0.03f, 0f, 1f, -1.5f, -1);
        float[] up = PhoneLayout.pose(960, 540, 1f, 1f, 0.03f, -0.2f, 1f, -1.5f, -1);
        float[] down = PhoneLayout.pose(960, 540, 1f, 1f, 0.03f, 0.2f, 1f, -1.5f, -1);
        assertEquals(mid[1] - 0.2f * 540, up[1], 0.01f);
        assertEquals(mid[1] + 0.2f * 540, down[1], 0.01f);
        assertEquals(mid[0], up[0], 0.001f);
        assertEquals(mid[2], up[2], 0.0001f);
    }
}
