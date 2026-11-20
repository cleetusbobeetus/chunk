package com.chunkchange.alert;

import com.chunkchange.game.Chaos;
import com.chunkchange.game.EventCatalog;
import com.chunkchange.game.TriggerEngine;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AlertCoreTest {

    // ------------------------------------------------------------- sanitizing / attribution
    @Test
    void sanitizeStripsDangerousCharacters() {
        assertEquals("Noah", Attribution.sanitize("§cNoah"));                        // § colour code
        assertEquals("Emma", Attribution.sanitize("Em​ma"));                         // zero-width space
        assertEquals("evil", Attribution.sanitize("‮evil"));                          // RTL override
        assertEquals("a b", Attribution.sanitize("  a \n\t b  "));                         // control + whitespace
        assertEquals("jake", Attribution.sanitize("@jake"));                               // leading @
        assertEquals("", Attribution.sanitize(null));
        assertEquals("", Attribution.sanitize("\u0000\u0007"));
        assertEquals("Zoë", Attribution.sanitize("Zoë"));                            // normalized accents kept
        assertEquals("游戏玩家", Attribution.sanitize("游戏玩家"));                            // non-Latin names kept
        assertTrue(Attribution.sanitize("x".repeat(500)).length() <= 64);
    }

    @Test
    void longNamesAreClippedOnCodePoints() {
        String clipped = Attribution.clip("averyveryverylongtiktokusername_2026", 24);
        assertEquals(24, clipped.codePointCount(0, clipped.length()));
        assertTrue(clipped.endsWith("…"));
        assertEquals("short", Attribution.clip("short", 24));
        String emoji = Attribution.clip("🔥".repeat(30), 5);                      // never splits a surrogate pair
        assertEquals(5, emoji.codePointCount(0, emoji.length()));
    }

    @Test
    void missingSenderUsesNeutralFallbackAndIsFlagged() {
        Attribution a = Attribution.of("", null, "Rose", 1, 1, "tiktok:gift", true, "m1");
        assertTrue(a.senderMissing());
        assertEquals("VIEWER", a.user());
        Attribution b = Attribution.of(null, "Emma ✨", "", 0, 0, "tiktok:gift", true, "");
        assertFalse(b.senderMissing(), "a display name alone is real sender data");
        assertEquals("Emma ✨", b.user());
        Attribution c = Attribution.of("noah", "Noah!", "Galaxy", 2, 2000, "tiktok:gift", true, "id<script>");
        assertEquals("noah", c.shown(false));
        assertEquals("Noah!", c.shown(true));
        assertEquals("idscript", c.msgId());
        assertTrue(c.id() != a.id() && a.id() != b.id(), "ids unique");
    }

    @Test
    void inheritanceCarriesTheOriginalSender() {
        Map<String, String> parent = new HashMap<>(Map.of(Attribution.PARAM, "42", "by", "noah"));
        Map<String, String> child = new HashMap<>();
        Attribution.inherit(parent, child);
        assertEquals("42", child.get(Attribution.PARAM));
        Map<String, String> own = new HashMap<>(Map.of(Attribution.PARAM, "7"));
        Attribution.inherit(parent, own);
        assertEquals("7", own.get(Attribution.PARAM), "never overwrites an event's own sender");
    }

    // ------------------------------------------------------------- text
    @Test
    void templatesFormatNamesAmountsAndPlurals() {
        assertEquals("NOAH JUST NUKED YOU!", AlertText.format("{USER} JUST NUKED YOU!", "noah", "Nuke", 1, "", 1));
        assertEquals("ALEX SPAWNED 5 WARDENS!", AlertText.format("{USER} SPAWNED {AMOUNT} WARDEN{S}!", "Alex", "", 5, "", 1));
        assertEquals("ALEX SPAWNED 1 WARDEN!", AlertText.format("{USER} SPAWNED {AMOUNT} WARDEN{S}!", "Alex", "", 1, "", 1));
        assertEquals("mike: LEGENDARY RNG SPIN", AlertText.format("{user}: {EVENT}", "mike", "Legendary RNG Spin", 1, "", 1));
        assertEquals("sent Galaxy x5 • 5000 ◆", AlertText.giftLine("Galaxy", 5, 5000));
        assertEquals("", AlertText.giftLine("", 5, 0));
        assertEquals("NOAH'S NUKE COULD NOT RUN", AlertText.failed("noah", "Nuke"));
        assertFalse(AlertText.format("§c{USER}", "x", "", 1, "", 1).contains("§"));
    }

    @Test
    void everyEventHasATemplateOrFallbackAndDefaultsAreValid() {
        AlertConfig c = new AlertConfig();
        assertTrue(c.validate(EventCatalog::exists).isEmpty(), "defaults valid: " + c.validate(EventCatalog::exists));
        for (EventCatalog.Def d : EventCatalog.all()) {
            AlertConfig.Template t = c.templateFor(d.id());
            assertNotNull(t);
            assertTrue(t.text.contains("{USER}") || t.text.contains("{user}"), d.id() + " names the sender");
        }
        assertEquals(c.fallback, c.templateFor("some_future_event"));
        assertTrue(c.paidAlerts, "paid alerts on by default");
        assertFalse(c.freeAlerts, "likes/follows/chat alerts off by default");
        assertEquals("NUCLEAR", c.templateFor("nuke").style);
        assertEquals("LEGENDARY", c.templateFor("god_kit").style);
        assertEquals("GLITCH", c.templateFor("clear_inventory").style);
        assertEquals("CRACK", c.templateFor("clear_chunk").style);
        assertEquals("FIRE", c.templateFor("lava_chunk").style);
        assertEquals("PORTAL", c.templateFor("tp_end").style);
        assertEquals("SONIC", c.templateFor("spawn_wardens").style);
    }

    @Test
    void validationRepairsBadTemplates() {
        AlertConfig c = new AlertConfig();
        c.templates.get("nuke").style = "disco";
        c.templates.get("nuke").color = "red";
        c.templates.get("nuke").text = "§k{USER}";
        c.templates.put("not_an_event", new AlertConfig.Template());
        c.maxVisible = 99;
        c.anchor = "middle";
        List<String> fixes = c.validate(EventCatalog::exists);
        assertFalse(fixes.isEmpty());
        assertEquals("NUCLEAR", c.templates.get("nuke").style);
        assertEquals("#FF3B3B", c.templates.get("nuke").color);
        assertFalse(c.templates.get("nuke").text.contains("§"));
        assertFalse(c.templates.containsKey("not_an_event"));
        assertEquals(5, c.maxVisible);
        assertEquals("TOP_CENTER", c.anchor);
    }

    // ------------------------------------------------------------- queue
    static AlertQueue.Alert alert(String sender, String event, int prio) {
        AlertQueue.Alert a = new AlertQueue.Alert();
        a.sender = sender;
        a.eventId = event;
        a.text = sender.toUpperCase() + " -> " + event;
        a.priority = prio;
        return a;
    }

    @Test
    void singleGiftShowsThenLeaves() {
        AlertQueue q = new AlertQueue();
        q.add(alert("noah", "nuke", 3), 0);
        q.tick(0);
        assertEquals(1, q.visible().size());
        assertEquals("noah", q.visible().get(0).sender);
        q.tick(4000);
        assertEquals(0, q.visible().size());
        assertEquals(1, q.exiting().size(), "exit animation");
        q.tick(5000);
        assertEquals(0, q.exiting().size());
    }

    @Test
    void simultaneousGiftsAreSequentialAndEachKeepsItsSender() {
        AlertQueue q = new AlertQueue();
        q.maxVisible = 1;
        String[] senders = {"emma", "jake", "sarah", "alex", "mike"};
        for (String s : senders) q.add(alert(s, "lightning", 1), 0);
        List<String> shown = new java.util.ArrayList<>();
        for (long t = 0; t < 60_000; t += 50) {
            q.tick(t);
            for (AlertQueue.Alert a : q.visible()) if (!shown.contains(a.sender)) shown.add(a.sender);
        }
        assertEquals(List.of(senders), shown, "FIFO, nobody skipped, nobody credited twice");
        assertEquals(5, q.feed(10).size());
    }

    @Test
    void repeatedGiftsFromOneSenderGroupButDifferentSendersNever() {
        AlertQueue q = new AlertQueue();
        for (int i = 0; i < 5; i++) q.add(alert("alex", "spawn_wardens", 2), i * 300);
        q.add(alert("mike", "spawn_wardens", 2), 1600);
        q.tick(1600);
        assertEquals(2, q.visible().size());
        AlertQueue.Alert alex = q.visible().get(0);
        assertEquals("alex", alex.sender);
        assertEquals(5, alex.multiplier, "5 gifts from alex -> one alert x5");
        assertEquals(1, q.visible().get(1).multiplier, "mike is never merged into alex");
        assertEquals("mike", q.visible().get(1).sender);
        assertEquals(5, q.feed(10).get(1).multiplier(), "feed shows x5 for alex");
        // after the window, a new gift from alex is a new alert
        q.add(alert("alex", "spawn_wardens", 2), 9000);
        assertTrue(q.pendingCount() + q.visible().size() >= 1);
    }

    @Test
    void groupingNeverCreditsANewerDonorForAnOlderEvent() {
        AlertQueue q = new AlertQueue();
        q.maxVisible = 1;
        q.add(alert("noah", "nuke", 3), 0);
        q.add(alert("lucas", "nuke", 3), 100);
        q.tick(100);
        assertEquals("noah", q.visible().get(0).sender);
        assertEquals(1, q.visible().get(0).multiplier);
        q.tick(5000);
        assertEquals("lucas", q.visible().get(0).sender);
    }

    @Test
    void highValueGiftsJumpTheQueue() {
        AlertQueue q = new AlertQueue();
        q.maxVisible = 1;
        q.add(alert("a", "lightning", 1), 0);
        q.tick(0);                                   // a is visible
        q.add(alert("b", "lightning", 1), 10);
        q.add(alert("c", "launch", 1), 20);
        q.add(alert("whale", "nuke", 5), 30);
        q.tick(5000);
        assertEquals("whale", q.visible().get(0).sender, "priority first");
        q.tick(10_000);
        assertEquals("b", q.visible().get(0).sender, "then FIFO");
    }

    @Test
    void highVolumeNeverLosesANameAndStaysBounded() {
        AlertQueue q = new AlertQueue();
        q.maxPending = 40;
        q.feedMax = 5000;
        Set<String> senders = new HashSet<>();
        for (int i = 0; i < 1000; i++) {
            String s = "viewer" + i;
            senders.add(s);
            q.add(alert(s, "lightning", 1), i);
        }
        assertTrue(q.pendingCount() <= 40);
        assertEquals(1000 - 40, q.overflowed());
        Set<String> inFeed = new HashSet<>();
        for (AlertQueue.FeedItem f : q.feed(5000)) inFeed.add(f.sender());
        assertEquals(senders, inFeed, "every sender is recorded in the feed even when the screen is overloaded");
        assertTrue(q.effectiveDisplayMs() < q.displayMs, "busy queue shortens display time");
        assertEquals(q.minDisplayMs, q.effectiveDisplayMs());
    }

    @Test
    void failedAndSuccessfulAreNeverMerged() {
        AlertQueue q = new AlertQueue();
        AlertQueue.Alert ok = alert("noah", "nuke", 3);
        AlertQueue.Alert bad = alert("noah", "nuke", 3);
        bad.failed = true;
        q.add(ok, 0);
        q.add(bad, 10);
        q.tick(10);
        assertEquals(2, q.visible().size());
        assertTrue(q.visible().stream().anyMatch(a -> a.failed));
    }

    // ------------------------------------------------------------- TikFinity
    @Test
    void tikfinityUsernameNicknameAndValue() {
        TriggerEngine.LiveEvent e = TriggerEngine.fromTikFinityJson("{\"event\":\"gift\",\"data\":{\"uniqueId\":\"noah.mc\",\"nickname\":\"Noah ☢\",\"giftName\":\"Galaxy\",\"repeatCount\":2,\"diamondCount\":1000,\"repeatEnd\":true,\"giftType\":1,\"msgId\":\"77\"}}");
        assertEquals("noah.mc", e.user());
        assertEquals("Noah ☢", e.nickname());
        assertEquals(2000, e.diamonds());
        assertTrue(e.paid());
        TriggerEngine.LiveEvent noSender = TriggerEngine.fromTikFinityJson("{\"event\":\"gift\",\"data\":{\"giftName\":\"Rose\"}}");
        assertEquals("", noSender.user(), "missing sender is NOT invented");
        assertFalse(TriggerEngine.fromTikFinityJson("{\"event\":\"like\",\"data\":{\"uniqueId\":\"x\"}}").paid());
    }

    @Test
    void duplicateDeliveryCountsOnce() {
        TriggerEngine te = new TriggerEngine();
        String json = "{\"event\":\"gift\",\"data\":{\"uniqueId\":\"emma\",\"giftName\":\"Rose\",\"repeatCount\":1,\"repeatEnd\":true,\"msgId\":\"dup-1\"}}";
        List<TriggerEngine.Mapping> maps = List.of(new TriggerEngine.Mapping("gift", "rose", "god_kit"));
        assertEquals(1, te.handle(TriggerEngine.fromTikFinityJson(json), maps, 0).size());
        assertEquals(0, te.handle(TriggerEngine.fromTikFinityJson(json), maps, 50).size());
        assertEquals(0, te.handle(TriggerEngine.fromTikFinityJson(json), maps, 900).size());
    }

    // ------------------------------------------------------------- combo loop regression
    @Test
    void sequenceAndComboEventsNeverTriggerCombos() {
        assertFalse(Chaos.countsForCombos("sequence:apocalypse"));
        assertFalse(Chaos.countsForCombos("combo:Doomsday"));
        assertFalse(Chaos.countsForCombos("combo"));
        assertTrue(Chaos.countsForCombos("tiktok:gift"));
        assertTrue(Chaos.countsForCombos("command"));
        // simulate the apocalypse: only viewer-sourced events are recorded -> Doomsday cannot fire from inside it
        Chaos.ComboDetector d = new Chaos.ComboDetector();
        List<Chaos.ComboRule> rules = Chaos.defaultCombos();
        int fired = 0;
        String[][] steps = {{"meteor_shower", "sequence:apocalypse"}, {"tnt_rain", "sequence:apocalypse"}};
        for (int round = 0; round < 10; round++) {
            for (String[] s : steps) if (Chaos.countsForCombos(s[1])) fired += d.record(s[0], round * 1000L, rules).size();
        }
        assertEquals(0, fired);
        // and a real viewer combo fires once, then respects its cooldown
        assertEquals(0, d.record("meteor_shower", 100_000, rules).size());
        assertEquals(1, d.record("tnt_rain", 101_000, rules).size());
        d.record("meteor_shower", 102_000, rules);
        assertEquals(0, d.record("tnt_rain", 103_000, rules).size(), "combo cooldown");
    }
}
