package com.chunkchange.game;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Regression: Rose / like / follow / share must not trigger spawn_hostiles / launch / blindness / levitation. */
class UnwantedEffectsTest {

    private static final List<String> BANNED = List.of("spawn_hostiles", "launch", "blindness", "levitation");

    @Test
    void defaultMappingsHaveNoRoseLikeFollowShareEffects() {
        for (TriggerEngine.Mapping m : EventsConfig.defaultMappings()) {
            assertFalse(BANNED.contains(m.event), "default mapping still fires " + m.event + " from " + m.type);
        }
    }

    @Test
    void freshConfigHasNoUnwantedMappingsAfterValidate() {
        EventsConfig c = new EventsConfig();
        c.validate();
        for (TriggerEngine.Mapping m : c.mappings) {
            assertFalse(BANNED.contains(m.event), "mapping " + m.type + "->" + m.event);
        }
    }

    @Test
    void roseGiftAndShareAndFollowAndLikeDoNotTriggerAnything() {
        EventsConfig c = new EventsConfig();
        c.validate();
        TriggerEngine te = new TriggerEngine();
        assertEquals(0, te.handle(new TriggerEngine.LiveEvent("gift", "a", "Rose", "1", "", 5, true, true, "r1"), c.mappings, 0).stream()
                .filter(f -> BANNED.contains(f.mapping().event)).count());
        assertEquals(0, te.handle(new TriggerEngine.LiveEvent("share", "b", "", "", "", 1, false, true, "s1"), c.mappings, 0).stream()
                .filter(f -> BANNED.contains(f.mapping().event)).count());
        assertEquals(0, te.handle(new TriggerEngine.LiveEvent("follow", "c", "", "", "", 1, false, true, "f1"), c.mappings, 0).stream()
                .filter(f -> BANNED.contains(f.mapping().event)).count());
        assertEquals(0, te.handle(new TriggerEngine.LiveEvent("like", "d", "", "", "", 500, false, true, "l1"), c.mappings, 0).stream()
                .filter(f -> BANNED.contains(f.mapping().event)).count());
        assertTrue(c.mappings.stream().anyMatch(m -> m.event.equals("lava_chunk")), "other mappings kept");
    }

    @Test
    void fingerHeartGiftDoesNotTriggerLightning() {
        EventsConfig c = new EventsConfig();
        c.validate();
        TriggerEngine te = new TriggerEngine();
        assertEquals(0, te.handle(new TriggerEngine.LiveEvent("gift", "a", "Finger Heart", "1", "", 5, true, true, "h1"), c.mappings, 0).stream()
                .filter(f -> f.mapping().event.equals("lightning")).count());
    }
}
