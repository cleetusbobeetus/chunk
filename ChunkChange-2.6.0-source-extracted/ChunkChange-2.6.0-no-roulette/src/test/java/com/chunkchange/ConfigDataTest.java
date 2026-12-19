package com.chunkchange;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ConfigDataTest {

    @Test
    void defaultsAreValidAndPrivate() {
        ConfigData d = new ConfigData();
        assertTrue(d.validate().isEmpty(), "defaults need no correction");
        assertEquals(ConfigData.PanelMode.STREAMER_ONLY, d.panelModeEnum());
        assertEquals(PanelAnchor.LEFT_CENTER, d.panelAnchorEnum());
        assertFalse(d.announceWinner, "no public result overlay by default");
        assertEquals(4, d.voteDuration, "chunk votes every 4 seconds");
        assertFalse(d.hudEnabled, "in-game vote HUD is off unless the streamer enables it");
    }

    @Test
    void oldFifteenSecondDefaultMovesToFourOnce() {
        ConfigData old = new ConfigData();
        old.configVersion = 2; old.voteDuration = 15;
        assertFalse(old.validate().isEmpty());
        assertEquals(4, old.voteDuration);
        assertEquals(6, old.configVersion);
        old.voteDuration = 15;   // chosen again after the move: kept
        old.validate();
        assertEquals(15, old.voteDuration);
        ConfigData chosen = new ConfigData();
        chosen.configVersion = 2; chosen.voteDuration = 10;
        chosen.validate();
        assertEquals(10, chosen.voteDuration, "a length the streamer picked is kept");
    }

    @Test
    void ownerBlacklistReachesOldConfigsOnce() {
        ConfigData old = new ConfigData();
        old.configVersion = 3;
        old.blacklist = new java.util.ArrayList<>(List.of("minecraft:lava", "minecraft:magma_block"));
        old.validate();
        assertTrue(old.blacklist.containsAll(ConfigData.DEFAULT_BLACKLIST), "every owner block merged in");
        assertTrue(old.blacklist.contains("minecraft:magma_block"), "streamer's own entry kept");
        assertTrue(ConfigData.DEFAULT_BLACKLIST.size() >= 72);
        old.blacklist.remove("minecraft:tnt");   // removed after the merge: stays removed
        old.validate();
        assertFalse(old.blacklist.contains("minecraft:tnt"));
    }

    @Test
    void fireflyBushReachesV4ConfigsOnce() {
        ConfigData old = new ConfigData();
        old.configVersion = 4;
        old.blacklist = new java.util.ArrayList<>(List.of("minecraft:lava"));
        old.validate();
        assertTrue(old.blacklist.contains("minecraft:firefly_bush"));
        assertFalse(old.blacklist.contains("minecraft:tnt"), "v4 configs keep their own choices");
        assertEquals(6, old.configVersion);
    }

    /** resin_clump crashes servers like firefly_bush did: every older config gets it once (owner, 2026-12-19). */
    @Test
    void resinClumpReachesV5ConfigsOnce() {
        ConfigData old = new ConfigData();
        old.configVersion = 5;
        old.blacklist = new java.util.ArrayList<>(List.of("minecraft:lava"));
        old.validate();
        assertTrue(old.blacklist.contains("minecraft:resin_clump"));
        assertEquals(6, old.configVersion);
        old.blacklist.remove("minecraft:resin_clump");
        old.validate();
        assertFalse(old.blacklist.contains("minecraft:resin_clump"), "a v6 config keeps a removal");
    }

    @Test
    void voteDurationClamped() {
        for (int[] c : new int[][]{{-5, 4}, {0, 4}, {3, 4}, {4, 4}, {10, 10}, {20, 20}, {30, 30}, {31, 30}, {3600, 30}}) {
            ConfigData d = new ConfigData();
            d.voteDuration = c[0];
            d.validate();
            assertEquals(c[1], d.voteDuration, "voteDuration " + c[0]);
        }
    }

    @Test
    void originalConfigFileStillLoads() {
        // values from the 26.2 kit's server/config/chunkchange.json
        ConfigData d = new ConfigData();
        d.voteDuration = 5;
        d.jailDuration = 10;
        d.hudX = 6;
        d.hudY = 6;
        assertTrue(d.validate().isEmpty());
        assertEquals(5, d.voteDuration);
    }

    @Test
    void nullsAndGarbageRepaired() {
        ConfigData d = new ConfigData();
        d.target = null;
        d.streamers = null;
        d.events = null;
        d.cooldowns = null;
        d.blacklist = null;
        d.allowedDimensions = null;
        d.protectedZones = null;
        d.panelMode = "nonsense";
        d.panelAnchor = "bottom-left";
        d.hudScale = Float.NaN;
        d.maxQueuedJobs = 100000;
        d.jobBudgetMs = 0;
        d.dashboardPort = 80;
        List<String> fixes = d.validate();
        assertFalse(fixes.isEmpty());
        assertEquals("", d.target);
        assertEquals(ConfigData.PanelMode.STREAMER_ONLY, d.panelModeEnum());
        assertEquals(PanelAnchor.BOTTOM_LEFT, d.panelAnchorEnum(), "dash/lowercase accepted");
        assertEquals(1.0f, d.hudScale);
        assertEquals(ConfigData.MAX_QUEUED_JOBS, d.maxQueuedJobs);
        assertEquals(1, d.jobBudgetMs);
        assertEquals(1024, d.dashboardPort);
        assertEquals(ConfigData.DEFAULT_BLACKLIST, d.blacklist);
        for (String e : ConfigData.EVENTS) assertTrue(d.isEventEnabled(e));
        assertEquals(30, d.cooldownSeconds(ConfigData.EVENT_CLEAR9));
    }

    @Test
    void negativeCooldownsClamped() {
        ConfigData d = new ConfigData();
        d.cooldowns.put("jail", -10);
        d.cooldowns.put("manual", 999999);
        d.validate();
        assertEquals(0, d.cooldownSeconds("jail"));
        assertEquals(ConfigData.MAX_COOLDOWN_SECONDS, d.cooldownSeconds("manual"));
    }

    @Test
    void jailDurationCappedByMax() {
        ConfigData d = new ConfigData();
        d.maxJailSeconds = 30;
        d.jailDuration = 100;
        d.validate();
        assertEquals(30, d.jailDuration);
    }

    @Test
    void blacklistNormalized() {
        ConfigData d = new ConfigData();
        d.blacklist = new ArrayList<>(List.of("TNT", "minecraft:tnt", " minecraft:Sand ", ""));
        d.validate();
        assertEquals(List.of("minecraft:tnt", "minecraft:sand"), d.blacklist);
    }

    @Test
    void streamerListCaseInsensitive() {
        ConfigData d = new ConfigData();
        d.streamers.add("LegendaryUps");
        assertTrue(d.isStreamer("legendaryups"));
        assertFalse(d.isStreamer("viewer123"));
    }

    @Test
    void protectedZones() {
        ConfigData.Zone z = ConfigData.Zone.parse("minecraft:overworld,0,0,20");
        assertEquals("minecraft:overworld,0,0,20", z.serialize());
        assertTrue(z.touchesChunk("minecraft:overworld", 0, 0));
        assertTrue(z.touchesChunk("minecraft:overworld", -1, -1));
        assertTrue(z.touchesChunk("minecraft:overworld", 1, 0));    // x 16..31, 16 <= 20
        assertFalse(z.touchesChunk("minecraft:overworld", 2, 0));   // x 32..47
        assertFalse(z.touchesChunk("minecraft:the_nether", 0, 0));
        assertNull(ConfigData.Zone.parse("bad"));
        assertNull(ConfigData.Zone.parse("minecraft:overworld,a,0,5"));
        assertNull(ConfigData.Zone.parse("minecraft:overworld,0,0,-1"));

        ConfigData d = new ConfigData();
        d.protectedZones.add("garbage");
        d.protectedZones.add("minecraft:overworld,100,-50,8");
        d.validate();
        assertEquals(1, d.zones().size());
    }

    @Test
    void panelAnchorPlacement() {
        // screen 400x300, panel 100x50, offset 6,0
        assertArrayEquals(new int[]{6, 125}, PanelAnchor.LEFT_CENTER.place(400, 300, 100, 50, 6, 0));
        assertArrayEquals(new int[]{6, 0}, PanelAnchor.TOP_LEFT.place(400, 300, 100, 50, 6, 0));
        assertArrayEquals(new int[]{6, 244}, PanelAnchor.BOTTOM_LEFT.place(400, 300, 100, 50, 6, 6));
        assertArrayEquals(new int[]{294, 0}, PanelAnchor.TOP_RIGHT.place(400, 300, 100, 50, 6, 0));
        assertArrayEquals(new int[]{294, 244}, PanelAnchor.BOTTOM_RIGHT.place(400, 300, 100, 50, 6, 6));
    }

    @Test
    void cooldowns() {
        Cooldowns c = new Cooldowns();
        assertEquals(0, c.remaining("jail", 0));
        c.use("jail", 100, 5);
        assertEquals(100, c.remaining("jail", 100));
        assertEquals(1, c.remaining("jail", 199));
        assertEquals(0, c.remaining("jail", 200));
        assertEquals(0, c.remaining("manual", 150), "cooldowns are per event");
        c.use("manual", 0, 0);
        assertEquals(0, c.remaining("manual", 0), "0s cooldown = none");
        c.clear();
        assertEquals(0, c.remaining("jail", 101));
    }
}
