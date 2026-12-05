package com.chunkchange.game;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Interactive-game settings, stored in config/chunkchange-events.json and editable from the dashboard.
 * Pure Java. {@link #validate()} clamps everything and drops broken entries.
 */
public final class EventsConfig {

    // ---- master switches ----
    public boolean triggersEnabled = true;
    public boolean chaosEnabled = true;
    public boolean rouletteEnabled = true;
    public boolean combosEnabled = true;
    public boolean survivalTracking = true;
    /** Title/action-bar warnings before disasters (not vote data). */
    public boolean publicDisasterWarnings = true;

    // ---- per-event switches, parameter overrides and cooldowns ----
    public Map<String, Boolean> enabled = new LinkedHashMap<>();
    public Map<String, Map<String, String>> params = new LinkedHashMap<>();
    public Map<String, Integer> cooldownSeconds = new LinkedHashMap<>();

    // ---- TikTok trigger mappings ----
    public List<TriggerEngine.Mapping> mappings = defaultMappings();

    // ---- queue / performance limits ----
    public int inboxCapacity = 2000;          // external submissions waiting for the server thread
    public int pendingCapacity = 200;         // events waiting to run
    public int maxEventsPerTick = 4;
    public double maxEventsPerSecond = 8;
    public int maxWaitSeconds = 120;          // pending events older than this are dropped
    public int maxConcurrentDisasters = 1;    // overlapping destructive disasters are prevented
    public int maxTempEntities = 150;         // mobs/projectiles spawned by events (oldest removed first)
    public int tempEntityLifetimeSeconds = 120;
    public int maxWithers = 2;
    public int maxWardens = 3;
    public int restoreSnapshotChunks = 18;    // chunk_restore memory (each chunk up to ~0.8 MB)

    // ---- chaos meter ----
    public double chaosMax = 100;
    public double chaosDecayPerSecond = 0.5;
    public int chaosCooldownSeconds = 30;
    public String chaosEvent = "wither_storm";   // full on the chaos side (tug of war: see Chaos.Meter)
    public String calmEvent = "clear_mobs";      // full on the calm side: ALL CLEAR
    public double calmPerHelpful = 4.0;          // each helpful event run pulls the meter this far toward calm (x times)
    public Map<String, Double> chaosPerTrigger = defaultChaosPerTrigger();

    // ---- roulette / combos / sequences ----
    public Map<String, Integer> roulette = Chaos.defaultRoulette();
    /** 0 = off; otherwise spin the roulette automatically every N seconds while triggers are on */
    public int autoRouletteSeconds = 0;
    public List<Chaos.ComboRule> combos = Chaos.defaultCombos();
    public Map<String, List<Chaos.Step>> sequences = Chaos.defaultSequences();

    // ---- native TikFinity connection (optional, off by default) ----
    public boolean tikfinityEnabled = false;
    public String tikfinityUrl = "ws://127.0.0.1:21213/";

    public static Map<String, Double> defaultChaosPerTrigger() {
        Map<String, Double> m = new LinkedHashMap<>();
        m.put("gift", 4.0);      // per gift (x streak count)
        m.put("like", 0.02);     // per like
        m.put("follow", 2.0);
        m.put("share", 3.0);
        m.put("chat", 0.1);
        m.put("subscribe", 10.0);
        return m;
    }

    public static List<TriggerEngine.Mapping> defaultMappings() {
        List<TriggerEngine.Mapping> l = new ArrayList<>();
        l.add(new TriggerEngine.Mapping("gift", "Rose", "spawn_hostiles"));
        l.add(new TriggerEngine.Mapping("gift", "Finger Heart", "lightning"));
        l.add(new TriggerEngine.Mapping("gift", "Galaxy", "roulette"));
        TriggerEngine.Mapping likes = new TriggerEngine.Mapping("like", "", "launch");
        likes.everyN = 500;
        likes.repeat = false;
        l.add(likes);
        TriggerEngine.Mapping follow = new TriggerEngine.Mapping("follow", "", "blindness");
        follow.cooldownSeconds = 10;
        l.add(follow);
        TriggerEngine.Mapping share = new TriggerEngine.Mapping("share", "", "levitation");
        share.cooldownSeconds = 10;
        l.add(share);
        TriggerEngine.Mapping cmd = new TriggerEngine.Mapping("command", "lava", "lava_chunk");
        cmd.enabled = false;      // example: viewers type !lava
        cmd.cooldownSeconds = 60;
        l.add(cmd);
        return l;
    }

    public boolean isEnabled(String eventId) {
        Boolean b = enabled.get(eventId);
        return b == null || b;
    }

    public Map<String, String> paramsFor(String eventId) {
        Map<String, String> m = params.get(eventId);
        return m == null ? Map.of() : m;
    }

    public int cooldownFor(String eventId) {
        Integer c = cooldownSeconds.get(eventId);
        return c == null ? 0 : c;
    }

    private static int clamp(int v, int lo, int hi) { return Math.max(lo, Math.min(hi, v)); }
    private static double clampD(double v, double lo, double hi) {
        if (Double.isNaN(v)) return lo;
        return Math.max(lo, Math.min(hi, v));
    }

    /** @return list of corrections made */
    public List<String> validate() {
        List<String> fixes = new ArrayList<>();
        if (enabled == null) enabled = new LinkedHashMap<>();
        for (EventCatalog.Def d : EventCatalog.all()) enabled.putIfAbsent(d.id(), true);
        enabled.keySet().removeIf(k -> { boolean bad = !EventCatalog.exists(k); if (bad) fixes.add("unknown event in enabled: " + k); return bad; });
        if (params == null) params = new LinkedHashMap<>();
        params.keySet().removeIf(k -> !EventCatalog.exists(k));
        params.values().removeIf(v -> v == null);
        if (cooldownSeconds == null) cooldownSeconds = new LinkedHashMap<>();
        cooldownSeconds.replaceAll((k, v) -> clamp(v == null ? 0 : v, 0, 3600));

        if (mappings == null) mappings = new ArrayList<>();
        if (mappings.size() > 200) { mappings = new ArrayList<>(mappings.subList(0, 200)); fixes.add("mappings capped at 200"); }
        mappings.removeIf(m -> {
            boolean bad = m == null || m.type == null || !TriggerEngine.TYPES.contains(m.type) || !EventCatalog.exists(m.event);
            if (bad) fixes.add("removed invalid mapping " + (m == null ? "null" : m.type + "->" + m.event));
            return bad;
        });
        for (TriggerEngine.Mapping m : mappings) {
            if (m.match == null) m.match = "";
            if (m.params == null) m.params = new LinkedHashMap<>();
            m.minCount = clamp(m.minCount, 1, 100000);
            m.everyN = clamp(m.everyN, 1, 10_000_000);
            m.maxRepeat = clamp(m.maxRepeat, 1, 100);
            m.cooldownSeconds = clamp(m.cooldownSeconds, 0, 3600);
            m.chaos = clampD(m.chaos, 0, 1000);
        }

        inboxCapacity = clamp(inboxCapacity, 10, 100_000);
        pendingCapacity = clamp(pendingCapacity, 1, 5_000);
        maxEventsPerTick = clamp(maxEventsPerTick, 1, 50);
        maxEventsPerSecond = clampD(maxEventsPerSecond, 0.1, 200);
        maxWaitSeconds = clamp(maxWaitSeconds, 0, 3600);
        maxConcurrentDisasters = clamp(maxConcurrentDisasters, 1, 5);
        maxTempEntities = clamp(maxTempEntities, 0, 2000);
        tempEntityLifetimeSeconds = clamp(tempEntityLifetimeSeconds, 5, 3600);
        maxWithers = clamp(maxWithers, 0, 10);
        maxWardens = clamp(maxWardens, 0, 20);
        restoreSnapshotChunks = clamp(restoreSnapshotChunks, 0, 200);

        chaosMax = clampD(chaosMax, 1, 1_000_000);
        chaosDecayPerSecond = clampD(chaosDecayPerSecond, 0, 1_000_000);
        chaosCooldownSeconds = clamp(chaosCooldownSeconds, 0, 3600);
        if (chaosEvent == null || !EventCatalog.exists(chaosEvent)) { fixes.add("chaosEvent -> roulette"); chaosEvent = "roulette"; }
        if (calmEvent == null || !EventCatalog.exists(calmEvent)) { fixes.add("calmEvent -> clear_mobs"); calmEvent = "clear_mobs"; }
        calmPerHelpful = clampD(calmPerHelpful, 0, 10_000);
        if (chaosPerTrigger == null) chaosPerTrigger = defaultChaosPerTrigger();
        chaosPerTrigger.replaceAll((k, v) -> clampD(v == null ? 0 : v, 0, 10_000));

        if (roulette == null) roulette = Chaos.defaultRoulette();
        roulette.keySet().removeIf(k -> !EventCatalog.exists(k) || "roulette".equals(k));
        roulette.replaceAll((k, v) -> clamp(v == null ? 0 : v, 0, 10_000));
        autoRouletteSeconds = autoRouletteSeconds <= 0 ? 0 : clamp(autoRouletteSeconds, 10, 86_400);

        if (combos == null) combos = new ArrayList<>();
        combos.removeIf(c -> c == null || c.events == null || c.events.isEmpty() || c.then == null
                || !EventCatalog.exists(c.then) || !c.events.stream().allMatch(EventCatalog::exists));
        for (Chaos.ComboRule c : combos) {
            c.withinSeconds = clamp(c.withinSeconds, 1, 600);
            c.cooldownSeconds = clamp(c.cooldownSeconds, 0, 3600);
        }

        if (sequences == null) sequences = new LinkedHashMap<>();
        sequences.entrySet().removeIf(e -> e.getValue() == null);
        for (Map.Entry<String, List<Chaos.Step>> e : sequences.entrySet()) {
            List<Chaos.Step> steps = new ArrayList<>(e.getValue());
            steps.removeIf(s -> s == null || !EventCatalog.exists(s.event) || "apocalypse".equals(s.event));
            for (Chaos.Step s : steps) {
                s.delaySeconds = clampD(s.delaySeconds, 0, 3600);
                if (s.params == null) s.params = new LinkedHashMap<>();
            }
            if (steps.size() > 50) steps = new ArrayList<>(steps.subList(0, 50));
            e.setValue(steps);
        }
        if (tikfinityUrl == null || !(tikfinityUrl.startsWith("ws://127.0.0.1") || tikfinityUrl.startsWith("ws://localhost"))) {
            fixes.add("tikfinityUrl must be a local ws://127.0.0.1 or ws://localhost address");
            tikfinityUrl = "ws://127.0.0.1:21213/";
        }
        return fixes;
    }
}
