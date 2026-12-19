package com.chunkchange;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Plain config object stored as config/chunkchange.json (Gson). Contains NO Minecraft classes so
 * validation can be unit-tested. {@link #validate()} clamps every value into a safe range.
 */
public final class ConfigData {

    // ---- limits ----
    public static final int MIN_VOTE_SECONDS = 4;
    public static final int MAX_VOTE_SECONDS = 30;
    public static final int DEFAULT_VOTE_SECONDS = 4;
    public static final int MAX_INTERMISSION_SECONDS = 30;
    public static final int MIN_JAIL_SECONDS = 1;
    public static final int MAX_JAIL_SECONDS_LIMIT = 600;
    public static final int MAX_COOLDOWN_SECONDS = 3600;
    public static final int MIN_QUEUED_JOBS = 1;
    public static final int MAX_QUEUED_JOBS = 81;
    public static final int MIN_JOB_BUDGET_MS = 1;
    public static final int MAX_JOB_BUDGET_MS = 40;
    public static final int MAX_VOTE_WEIGHT_LIMIT = 1000;

    // ---- event ids (used in commands, cooldowns and the events map) ----
    public static final String EVENT_VOTE = "vote";
    public static final String EVENT_MANUAL = "manual";
    public static final String EVENT_JAIL = "jail";
    public static final String EVENT_CLEAR9 = "clear9";
    public static final List<String> EVENTS = List.of(EVENT_VOTE, EVENT_MANUAL, EVENT_JAIL, EVENT_CLEAR9);

    /** Owner's live blacklist (2026-12-13): every new server and every older config gets all of these. */
    public static final List<String> DEFAULT_BLACKLIST = List.of(
            "minecraft:air", "minecraft:cave_air", "minecraft:firefly_bush", "minecraft:void_air", "minecraft:lava", "minecraft:cobweb",
            "minecraft:barrier", "minecraft:end_portal", "minecraft:nether_portal", "minecraft:powder_snow",
            "minecraft:chorus_flower", "minecraft:chorus_plant", "minecraft:tnt", "minecraft:kelp",
            "minecraft:kelp_plant", "minecraft:vine", "minecraft:glow_lichen", "minecraft:sculk_vein",
            "minecraft:bedrock", "minecraft:oak_fence", "minecraft:oak_fence_gate", "minecraft:birch_fence",
            "minecraft:birch_fence_gate", "minecraft:acacia_fence", "minecraft:acacia_fence_gate",
            "minecraft:dark_oak_fence", "minecraft:dark_oak_fence_gate", "minecraft:jungle_fence",
            "minecraft:jungle_fence_gate", "minecraft:spruce_fence", "minecraft:spruce_fence_gate",
            "minecraft:pale_oak_fence", "minecraft:pale_oak_fence_gate", "minecraft:cherry_fence",
            "minecraft:cherry_fence_gate", "minecraft:bamboo_fence", "minecraft:bamboo_fence_gate",
            "minecraft:warped_fence", "minecraft:warped_fence_gate", "minecraft:crimson_fence",
            "minecraft:crimson_fence_gate", "minecraft:mangrove_fence", "minecraft:mangrove_fence_gate",
            "minecraft:nether_brick_fence", "minecraft:iron_bars", "minecraft:glass_pane", "minecraft:copper_bars",
            "minecraft:waxed_copper_bars", "minecraft:exposed_copper_bars", "minecraft:waxed_exposed_copper_bars",
            "minecraft:weathered_copper_bars", "minecraft:waxed_weathered_copper_bars",
            "minecraft:oxidized_copper_bars", "minecraft:waxed_oxidized_copper_bars", "minecraft:lightning_rod",
            "minecraft:waxed_lightning_rod", "minecraft:exposed_lightning_rod",
            "minecraft:waxed_exposed_lightning_rod", "minecraft:weathered_lightning_rod",
            "minecraft:waxed_weathered_lightning_rod", "minecraft:oxidized_lightning_rod",
            "minecraft:waxed_oxidized_lightning_rod", "minecraft:sandstone_wall", "minecraft:cobblestone_wall",
            "minecraft:brick_wall", "minecraft:deepslate_tile_wall", "minecraft:diorite_wall",
            "minecraft:andesite_wall", "minecraft:polished_blackstone_brick_wall", "minecraft:red_nether_brick_wall",
            "minecraft:nether_brick_wall", "minecraft:polished_blackstone_wall", "minecraft:mossy_stone_brick_wall",
            "minecraft:stone_brick_wall", "minecraft:resin_clump");

    public static final List<String> DEFAULT_DIMENSIONS = List.of(
            "minecraft:overworld", "minecraft:the_nether", "minecraft:the_end");

    public enum PanelMode { STREAMER_ONLY, EVERYONE, OFF }

    // ================= fields (names = JSON keys) =================
    public int configVersion = 6;

    /** Player whose chunk is changed. Empty = first online player. */
    public String target = "";

    // voting
    public int voteDuration = DEFAULT_VOTE_SECONDS;      // 4..30 s
    public int intermissionSeconds = 0;                   // 0..30 s pause between rounds
    public int maxVoteWeight = 10;                        // cap for /chunkchange votew

    // jail
    public int jailDuration = 10;                         // seconds added per jail command
    public int maxJailSeconds = 120;                      // cap on total remaining jail time
    public boolean jailPopupEnabled = true;               // "JAILED BY x" popup for the jailed player

    // streamer panel (HUD)
    public boolean hudEnabled = false;                    // in-game vote panel OFF by default (use the private dashboard)
    public boolean autoStartOnJoin = true;                // chunk voting starts by itself when a player joins (like /chunkchange start)
    public String panelMode = PanelMode.STREAMER_ONLY.name();
    public String panelAnchor = PanelAnchor.LEFT_CENTER.name();
    public int hudX = 6;                                  // offset from the anchor
    public int hudY = 0;
    public int jailHudX = 0;                              // offset from screen centre
    public int jailHudY = 0;
    public float hudScale = 1.0f;
    /** Players allowed to see the private panel. Empty = every operator (permission level 2+). */
    public List<String> streamers = new ArrayList<>();
    // LIVE chat phone: chat lines go only to streamers unless phoneChatBroadcast (display text only, never executed)
    public boolean phoneChatEnabled = true;
    public boolean phoneChatBroadcast = false;
    // premium gift card on the raised phone: gifts worth phoneCallMinCoins coins or more
    public boolean phoneCallsEnabled = true;
    public long phoneCallMinCoins = 1000;
    // top-centre stronghold pointer HUD (nearest stronghold, same lookup as an Eye of Ender)
    public boolean strongholdHudEnabled = true;
    public boolean alwaysDayClear = true;     // overworld locked to day + clear weather (also after WorldRegen)

    // announcements
    public boolean ttsEnabled = true;                     // speak the winning block on clients
    public boolean announceWinner = false;                // action-bar "Chunk -> X" for everyone

    // events + cooldowns
    public Map<String, Boolean> events = defaultEvents();
    public Map<String, Integer> cooldowns = defaultCooldowns();

    // performance + world protection
    public int maxQueuedJobs = 18;                        // pending chunk jobs (clear9 = 9 jobs)
    public int jobBudgetMs = 10;                          // block-editing time per server tick
    public List<String> allowedDimensions = new ArrayList<>(DEFAULT_DIMENSIONS);
    /** "dimension,x,z,radius" — chunks touching this circle are never edited. */
    public List<String> protectedZones = new ArrayList<>();

    // private dashboard (localhost web page)
    public boolean dashboardEnabled = true;
    public int dashboardPort = 8765;
    public String dashboardToken = "";

    public List<String> blacklist = new ArrayList<>(DEFAULT_BLACKLIST);

    // ================= helpers =================
    public static Map<String, Boolean> defaultEvents() {
        Map<String, Boolean> m = new LinkedHashMap<>();
        for (String e : EVENTS) m.put(e, true);
        return m;
    }

    public static Map<String, Integer> defaultCooldowns() {
        Map<String, Integer> m = new LinkedHashMap<>();
        m.put(EVENT_MANUAL, 3);
        m.put(EVENT_JAIL, 5);
        m.put(EVENT_CLEAR9, 30);
        return m;
    }

    public static int clampVoteSeconds(int s) { return clamp(s, MIN_VOTE_SECONDS, MAX_VOTE_SECONDS); }
    public static int clampIntermission(int s) { return clamp(s, 0, MAX_INTERMISSION_SECONDS); }

    public static int clamp(int v, int min, int max) { return Math.max(min, Math.min(max, v)); }

    public boolean isEventEnabled(String event) {
        Boolean b = events.get(event);
        return b == null || b;
    }

    public int cooldownSeconds(String event) {
        Integer s = cooldowns.get(event);
        return s == null ? 0 : s;
    }

    public PanelMode panelModeEnum() {
        return parseEnum(PanelMode.class, panelMode, PanelMode.STREAMER_ONLY);
    }

    public PanelAnchor panelAnchorEnum() {
        return parseEnum(PanelAnchor.class, panelAnchor, PanelAnchor.LEFT_CENTER);
    }

    public static <E extends Enum<E>> E parseEnum(Class<E> type, String value, E fallback) {
        if (value == null) return fallback;
        try {
            return Enum.valueOf(type, value.trim().toUpperCase(Locale.ROOT).replace('-', '_'));
        } catch (IllegalArgumentException e) {
            return fallback;
        }
    }

    public boolean isStreamer(String playerName) {
        for (String s : streamers) if (s.equalsIgnoreCase(playerName)) return true;
        return false;
    }

    /** Parsed protected zone. */
    public record Zone(String dimension, int x, int z, int radius) {
        public static Zone parse(String raw) {
            if (raw == null) return null;
            String[] p = raw.split(",");
            if (p.length != 4) return null;
            try {
                int r = Integer.parseInt(p[3].trim());
                if (r < 0) return null;
                return new Zone(p[0].trim(), Integer.parseInt(p[1].trim()), Integer.parseInt(p[2].trim()), r);
            } catch (NumberFormatException e) {
                return null;
            }
        }

        public String serialize() { return dimension + "," + x + "," + z + "," + radius; }

        /** Does chunk (cx,cz) in this dimension touch the zone? (square chunk vs circle test) */
        public boolean touchesChunk(String dim, int cx, int cz) {
            if (!dimension.equals(dim)) return false;
            int minX = cx * 16, maxX = minX + 15, minZ = cz * 16, maxZ = minZ + 15;
            long nx = Math.max(minX, Math.min(x, maxX)) - (long) x;
            long nz = Math.max(minZ, Math.min(z, maxZ)) - (long) z;
            return nx * nx + nz * nz <= (long) radius * radius;
        }
    }

    public List<Zone> zones() {
        List<Zone> out = new ArrayList<>();
        for (String s : protectedZones) {
            Zone z = Zone.parse(s);
            if (z != null) out.add(z);
        }
        return out;
    }

    /**
     * Repairs nulls and clamps every value into its safe range.
     * @return human-readable list of what was corrected (empty if nothing).
     */
    public List<String> validate() {
        List<String> fixes = new ArrayList<>();
        if (target == null) target = "";

        // v3: rounds are 4 s (was 15). A server still on the old 15 s default moves to 4 once; any other choice is kept.
        if (configVersion < 3 && voteDuration == 15) { voteDuration = DEFAULT_VOTE_SECONDS; fixes.add("voteDuration 15 -> " + DEFAULT_VOTE_SECONDS + " (new default)"); }
        int v = clampVoteSeconds(voteDuration);
        if (v != voteDuration) fixes.add("voteDuration " + voteDuration + " -> " + v + " (allowed 4-30)");
        voteDuration = v;

        int i = clampIntermission(intermissionSeconds);
        if (i != intermissionSeconds) fixes.add("intermissionSeconds " + intermissionSeconds + " -> " + i);
        intermissionSeconds = i;

        maxJailSeconds = fix(fixes, "maxJailSeconds", maxJailSeconds, 10, MAX_JAIL_SECONDS_LIMIT);
        jailDuration = fix(fixes, "jailDuration", jailDuration, MIN_JAIL_SECONDS, maxJailSeconds);
        maxVoteWeight = fix(fixes, "maxVoteWeight", maxVoteWeight, 1, MAX_VOTE_WEIGHT_LIMIT);
        maxQueuedJobs = fix(fixes, "maxQueuedJobs", maxQueuedJobs, MIN_QUEUED_JOBS, MAX_QUEUED_JOBS);
        jobBudgetMs = fix(fixes, "jobBudgetMs", jobBudgetMs, MIN_JOB_BUDGET_MS, MAX_JOB_BUDGET_MS);
        dashboardPort = fix(fixes, "dashboardPort", dashboardPort, 1024, 65535);
        hudX = fix(fixes, "hudX", hudX, -4000, 4000);
        hudY = fix(fixes, "hudY", hudY, -4000, 4000);
        jailHudX = fix(fixes, "jailHudX", jailHudX, -4000, 4000);
        jailHudY = fix(fixes, "jailHudY", jailHudY, -4000, 4000);

        if (Float.isNaN(hudScale) || hudScale < 0.25f || hudScale > 8f) {
            fixes.add("hudScale " + hudScale + " -> 1.0 (allowed 0.25-8)");
            hudScale = 1.0f;
        }

        PanelMode pm = panelModeEnum();
        if (!pm.name().equals(panelMode)) fixes.add("panelMode '" + panelMode + "' -> " + pm);
        panelMode = pm.name();
        PanelAnchor pa = panelAnchorEnum();
        if (!pa.name().equals(panelAnchor)) fixes.add("panelAnchor '" + panelAnchor + "' -> " + pa);
        panelAnchor = pa.name();

        if (streamers == null) streamers = new ArrayList<>();
        streamers.removeIf(s -> s == null || s.isBlank());

        if (events == null) events = defaultEvents();
        for (String e : EVENTS) events.putIfAbsent(e, true);

        if (cooldowns == null) cooldowns = defaultCooldowns();
        for (Map.Entry<String, Integer> e : defaultCooldowns().entrySet()) cooldowns.putIfAbsent(e.getKey(), e.getValue());
        for (Map.Entry<String, Integer> e : cooldowns.entrySet()) {
            int c = e.getValue() == null ? 0 : e.getValue();
            int fixed = clamp(c, 0, MAX_COOLDOWN_SECONDS);
            if (e.getValue() == null || fixed != c) fixes.add("cooldowns." + e.getKey() + " -> " + fixed);
            e.setValue(fixed);
        }

        if (allowedDimensions == null) allowedDimensions = new ArrayList<>(DEFAULT_DIMENSIONS);
        if (protectedZones == null) protectedZones = new ArrayList<>();
        int before = protectedZones.size();
        protectedZones.removeIf(z -> Zone.parse(z) == null);
        if (protectedZones.size() != before) fixes.add("removed " + (before - protectedZones.size()) + " malformed protectedZones");

        if (dashboardToken == null) dashboardToken = "";
        if (blacklist == null) blacklist = new ArrayList<>(DEFAULT_BLACKLIST);
        List<String> normalized = new ArrayList<>();
        for (String b : blacklist) {
            if (b == null || b.isBlank()) continue;
            String id = b.trim().toLowerCase(Locale.ROOT);
            if (!id.contains(":")) id = "minecraft:" + id;
            if (!normalized.contains(id)) normalized.add(id);
        }
        blacklist = normalized;
        // v4: the owner's full blacklist reaches every older config once (anything a streamer added stays).
        if (configVersion < 4) {
            int added = 0;
            for (String id : DEFAULT_BLACKLIST) if (!blacklist.contains(id)) { blacklist.add(id); added++; }
            if (added > 0) fixes.add("blacklist +" + added + " (new default blocks)");
        }
        // v5: firefly_bush crashes servers and clients when a chunk is filled with it (owner, 2026-12-18).
        if (configVersion < 5 && !blacklist.contains("minecraft:firefly_bush")) {
            blacklist.add("minecraft:firefly_bush");
            fixes.add("blacklist +minecraft:firefly_bush (crashes the game)");
        }
        // v6: resin_clump crashes servers and clients like firefly_bush did (owner, 2026-12-19).
        if (configVersion < 6 && !blacklist.contains("minecraft:resin_clump")) {
            blacklist.add("minecraft:resin_clump");
            fixes.add("blacklist +minecraft:resin_clump (crashes the game)");
        }
        configVersion = 6;
        return fixes;
    }

    private static int fix(List<String> fixes, String name, int value, int min, int max) {
        int c = clamp(value, min, max);
        if (c != value) fixes.add(name + " " + value + " -> " + c + " (allowed " + min + "-" + max + ")");
        return c;
    }
}
