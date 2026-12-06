package com.chunkchange.rng;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;

/**
 * LEGENDARY RNG settings (config/chunkchange-rng.json), fully editable from the dashboard.
 * Pure Java: no Minecraft classes, unit-tested. {@link #validate} clamps every value.
 */
public final class RngConfig {

    public enum Kind { DANGER, HELPFUL, RARE }

    /** One possible outcome on the reel. */
    public static final class Outcome {
        public boolean enabled = true;
        public String id = "";             // unique key, e.g. "warden"
        public String name = "";           // text on the reel
        public Kind kind = Kind.DANGER;    // colour: red / green / gold
        public boolean helpful = false;    // counts towards the helpful % (RARE can be either)
        public String icon = "minecraft:tnt";   // any item id
        public String event = "lightning";      // ChunkChange event id (see EventCatalog)
        public Map<String, String> params = new LinkedHashMap<>();
        public double weight = 1;          // relative chance
        public String color = "";          // optional "#RRGGBB" override

        public Outcome() {}

        public Outcome(String id, String name, Kind kind, boolean helpful, String icon, String event, double weight, String... kv) {
            this.id = id; this.name = name; this.kind = kind; this.helpful = helpful;
            this.icon = icon; this.event = event; this.weight = weight;
            for (int i = 0; i + 1 < kv.length; i += 2) params.put(kv[i], kv[i + 1]);
        }
    }

    /** Everything about how the overlay looks and moves. Sent to clients with each spin. */
    public static final class Style {
        public String title = "LEGENDARY RNG";
        public boolean showViewer = true;
        public boolean showChance = true;        // "4.0% chance" under the winner
        public String anchor = "TOP_CENTER";     // TOP_CENTER, CENTER, BOTTOM_CENTER, TOP_LEFT, TOP_RIGHT, BOTTOM_LEFT, BOTTOM_RIGHT
        public int offsetX = 0;
        public int offsetY = 8;
        public double scale = 1.0;               // 0.4 - 3
        public double opacity = 0.92;            // background opacity 0.1 - 1
        public boolean verticalSafeArea = true;  // keep inside the centre 9:16 strip (TikTok crop)
        public int visibleCells = 5;             // odd number 3 - 9
        public int cellSize = 46;                // GUI pixels
        public String easing = "QUINT";          // CUBIC, QUART, QUINT, EXPO
        public double speed = 1.0;               // reel speed multiplier (more cells passed)
        public String dangerColor = "#E5484D";
        public String helpfulColor = "#2FBF71";
        public String rareColor = "#F5B942";
        public String accentColor = "#F5B942";
        public boolean particles = true;
        public int particleCount = 70;
        public boolean flash = true;
        public double flashStrength = 0.55;
        public boolean shake = true;
        public double shakeStrength = 6;
        public boolean sounds = true;
        public double volume = 1.0;
        public boolean tickSound = true;
        public String tickSoundId = "minecraft:ui.button.click";
        public String startSoundId = "minecraft:block.note_block.chime";
        public String dangerSoundId = "minecraft:entity.wither.spawn";
        public String helpfulSoundId = "minecraft:entity.player.levelup";
        public String rareSoundId = "minecraft:ui.toast.challenge_complete";
        public boolean showWhenHudHidden = true; // still show while F1 hides the HUD
        public boolean avoidVotePanel = true;    // move away from the vote HUD if they overlap
    }

    // ---------------- settings ----------------
    public boolean enabled = true;
    /** Who sees the overlay: EVERYONE (with the mod) or STREAMERS (panel viewers). */
    public String viewers = "EVERYONE";
    public double spinSeconds = 5.0;          // 2 - 15 (4-6 recommended)
    public double revealSeconds = 2.5;        // 1 - 10, winner stays on screen
    public double fireDelaySeconds = 0.6;     // effect fires this long into the reveal (0 - reveal)
    public int queueCapacity = 10;            // waiting spins (extra gifts are counted and dropped)
    public double cooldownSeconds = 0;        // minimum gap between spin starts
    public double perViewerCooldownSeconds = 0;
    public int reelLength = 48;               // cells in one spin (more = faster looking)
    public Style style = new Style();
    public List<Outcome> outcomes = defaultOutcomes();

    // ---------------- defaults (~70% chaos / 30% helpful) ----------------
    public static List<Outcome> defaultOutcomes() {
        List<Outcome> l = new ArrayList<>();
        // chaos = 70
        l.add(new Outcome("tnt_rain", "TNT RAIN", Kind.DANGER, false, "minecraft:tnt", "tnt_rain", 8));
        l.add(new Outcome("anvil_rain", "ANVIL RAIN", Kind.DANGER, false, "minecraft:anvil", "anvil_rain", 8));
        l.add(new Outcome("sky_launch", "SKY LAUNCH", Kind.DANGER, false, "minecraft:firework_rocket", "launch", 8, "power", "3"));
        l.add(new Outcome("lightning", "LIGHTNING x3", Kind.DANGER, false, "minecraft:lightning_rod", "lightning", 8, "count", "3"));
        l.add(new Outcome("chunk_delete", "CHUNK DELETED", Kind.DANGER, false, "minecraft:structure_void", "clear_chunk", 7));
        l.add(new Outcome("blindness", "BLINDNESS", Kind.DANGER, false, "minecraft:ink_sac", "blindness", 7, "seconds", "10"));
        l.add(new Outcome("inventory_wipe", "INVENTORY WIPED", Kind.DANGER, false, "minecraft:lava_bucket", "clear_inventory", 6));
        l.add(new Outcome("warden", "WARDEN", Kind.DANGER, false, "minecraft:warden_spawn_egg", "spawn_wardens", 6));
        l.add(new Outcome("mob_swarm", "MOB SWARM", Kind.DANGER, false, "minecraft:zombie_head", "spawn_hostiles", 5, "count", "8"));
        l.add(new Outcome("wither", "WITHER BOSS", Kind.RARE, false, "minecraft:wither_skeleton_skull", "spawn_withers", 4));
        l.add(new Outcome("nuke", "NUKE", Kind.RARE, false, "minecraft:end_crystal", "nuke", 3));
        l.add(new Outcome("wither_storm", "WITHER STORM", Kind.RARE, false, "minecraft:command_block", "wither_storm", 1));
        l.add(new Outcome("goku", "GOKU", Kind.RARE, false, "minecraft:blaze_rod", "goku", 1));
        l.add(new Outcome("black_hole", "BLACK HOLE", Kind.DANGER, false, "minecraft:ender_eye", "black_hole", 12));
        l.add(new Outcome("tornado", "TORNADO", Kind.DANGER, false, "minecraft:breeze_rod", "tornado", 14));
        l.add(new Outcome("ender_dragon", "ENDER DRAGON", Kind.RARE, false, "minecraft:dragon_head", "ender_dragon", 6));
        l.add(new Outcome("floor_is_lava", "FLOOR IS LAVA", Kind.DANGER, false, "minecraft:magma_block", "floor_is_lava", 16));
        l.add(new Outcome("reverse_gravity", "REVERSE GRAVITY", Kind.DANGER, false, "minecraft:phantom_membrane", "reverse_gravity", 18, "seconds", "6", "level", "2"));
        l.add(new Outcome("god_mode", "GOD MODE", Kind.RARE, true, "minecraft:beacon", "god_mode", 15, "seconds", "20"));
        l.add(new Outcome("time_rewind", "TIME REWIND", Kind.HELPFUL, true, "minecraft:clock", "time_rewind", 15, "seconds", "10"));
        // helpful = 30
        l.add(new Outcome("diamond_gear", "DIAMOND GEAR", Kind.HELPFUL, true, "minecraft:diamond_chestplate", "diamond_gear", 6));
        l.add(new Outcome("full_heal", "FULL HEAL", Kind.HELPFUL, true, "minecraft:glistering_melon_slice", "heal", 5));
        l.add(new Outcome("golden_apples", "GOLDEN APPLES x8", Kind.HELPFUL, true, "minecraft:golden_apple", "give_item", 4, "item", "minecraft:golden_apple", "count", "8"));
        l.add(new Outcome("totem", "TOTEM", Kind.HELPFUL, true, "minecraft:totem_of_undying", "give_item", 3, "item", "minecraft:totem_of_undying", "count", "1"));
        l.add(new Outcome("clear_mobs", "MOBS CLEARED", Kind.HELPFUL, true, "minecraft:diamond_sword", "clear_mobs", 3, "radius", "48"));
        l.add(new Outcome("regeneration", "REGENERATION", Kind.HELPFUL, true, "minecraft:ghast_tear", "regeneration", 2, "seconds", "20", "level", "1"));
        l.add(new Outcome("protection", "PROTECTION", Kind.HELPFUL, true, "minecraft:shield", "protection", 2, "seconds", "30"));
        l.add(new Outcome("chunk_restore", "CHUNK RESTORED", Kind.HELPFUL, true, "minecraft:grass_block", "chunk_restore", 2));
        l.add(new Outcome("netherite_kit", "NETHERITE KIT", Kind.RARE, true, "minecraft:netherite_chestplate", "god_kit", 2));
        l.add(new Outcome("invincible", "INVINCIBLE 20s", Kind.RARE, true, "minecraft:enchanted_golden_apple", "invincibility", 1, "seconds", "20"));
        return l;
    }

    // ---------------- helpers ----------------
    private static double clampD(double v, double lo, double hi) { return Double.isNaN(v) ? lo : Math.max(lo, Math.min(hi, v)); }
    private static int clamp(int v, int lo, int hi) { return Math.max(lo, Math.min(hi, v)); }

    public List<Outcome> enabledOutcomes() {
        List<Outcome> l = new ArrayList<>();
        for (Outcome o : outcomes) if (o.enabled && o.weight > 0) l.add(o);
        return l;
    }

    public double totalWeight() {
        double t = 0;
        for (Outcome o : enabledOutcomes()) t += o.weight;
        return t;
    }

    /** Exact probability (0..1) of an outcome, as used by the picker. */
    public double probability(Outcome o) {
        double t = totalWeight();
        return !o.enabled || o.weight <= 0 || t <= 0 ? 0 : o.weight / t;
    }

    public double helpfulShare() {
        double t = totalWeight(), h = 0;
        for (Outcome o : enabledOutcomes()) if (o.helpful) h += o.weight;
        return t <= 0 ? 0 : h / t;
    }

    public Outcome find(String id) {
        for (Outcome o : outcomes) if (o.id.equalsIgnoreCase(id)) return o;
        return null;
    }

    /** @param eventExists checks that an event id is real (EventCatalog::exists) */
    public List<String> validate(Predicate<String> eventExists) {
        List<String> fixes = new ArrayList<>();
        if (viewers == null || !(viewers.equalsIgnoreCase("EVERYONE") || viewers.equalsIgnoreCase("STREAMERS"))) {
            fixes.add("viewers -> EVERYONE");
            viewers = "EVERYONE";
        }
        viewers = viewers.toUpperCase(Locale.ROOT);
        spinSeconds = clampD(spinSeconds, 2, 15);
        revealSeconds = clampD(revealSeconds, 1, 10);
        fireDelaySeconds = clampD(fireDelaySeconds, 0, revealSeconds);
        queueCapacity = clamp(queueCapacity, 1, 100);
        cooldownSeconds = clampD(cooldownSeconds, 0, 3600);
        perViewerCooldownSeconds = clampD(perViewerCooldownSeconds, 0, 3600);
        reelLength = clamp(reelLength, 20, 200);
        if (style == null) style = new Style();
        Style s = style;
        if (s.title == null) s.title = "LEGENDARY RNG";
        if (s.title.length() > 40) s.title = s.title.substring(0, 40);
        Set<String> anchors = Set.of("TOP_CENTER", "CENTER", "BOTTOM_CENTER", "TOP_LEFT", "TOP_RIGHT", "BOTTOM_LEFT", "BOTTOM_RIGHT");
        s.anchor = s.anchor == null ? "TOP_CENTER" : s.anchor.toUpperCase(Locale.ROOT);
        if (!anchors.contains(s.anchor)) { fixes.add("style.anchor -> TOP_CENTER"); s.anchor = "TOP_CENTER"; }
        s.offsetX = clamp(s.offsetX, -4000, 4000);
        s.offsetY = clamp(s.offsetY, -4000, 4000);
        s.scale = clampD(s.scale, 0.4, 3);
        s.opacity = clampD(s.opacity, 0.1, 1);
        s.visibleCells = clamp(s.visibleCells, 3, 9);
        if (s.visibleCells % 2 == 0) s.visibleCells++;
        s.cellSize = clamp(s.cellSize, 24, 96);
        s.easing = s.easing == null ? "QUINT" : s.easing.toUpperCase(Locale.ROOT);
        if (!Set.of("CUBIC", "QUART", "QUINT", "EXPO").contains(s.easing)) { fixes.add("style.easing -> QUINT"); s.easing = "QUINT"; }
        s.speed = clampD(s.speed, 0.3, 3);
        s.dangerColor = color(s.dangerColor, "#E5484D", fixes, "dangerColor");
        s.helpfulColor = color(s.helpfulColor, "#2FBF71", fixes, "helpfulColor");
        s.rareColor = color(s.rareColor, "#F5B942", fixes, "rareColor");
        s.accentColor = color(s.accentColor, "#F5B942", fixes, "accentColor");
        s.particleCount = clamp(s.particleCount, 0, 300);
        s.flashStrength = clampD(s.flashStrength, 0, 1);
        s.shakeStrength = clampD(s.shakeStrength, 0, 30);
        s.volume = clampD(s.volume, 0, 2);
        s.tickSoundId = soundId(s.tickSoundId, "minecraft:ui.button.click");
        s.startSoundId = soundId(s.startSoundId, "minecraft:block.note_block.chime");
        s.dangerSoundId = soundId(s.dangerSoundId, "minecraft:entity.wither.spawn");
        s.helpfulSoundId = soundId(s.helpfulSoundId, "minecraft:entity.player.levelup");
        s.rareSoundId = soundId(s.rareSoundId, "minecraft:ui.toast.challenge_complete");

        if (outcomes == null) outcomes = new ArrayList<>();
        if (outcomes.size() > 100) { outcomes = new ArrayList<>(outcomes.subList(0, 100)); fixes.add("outcomes capped at 100"); }
        Set<String> ids = new LinkedHashSet<>();
        List<Outcome> clean = new ArrayList<>();
        for (Outcome o : outcomes) {
            if (o == null) continue;
            if (o.event == null || !eventExists.test(o.event) || "rng_spin".equals(o.event)) {
                fixes.add("removed outcome '" + (o == null ? "?" : o.name) + "': unknown event " + o.event);
                continue;
            }
            if (o.id == null || o.id.isBlank()) o.id = o.event;
            o.id = o.id.trim().toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9_\\-]", "_");
            String base = o.id;
            for (int n = 2; !ids.add(o.id); n++) o.id = base + "_" + n;
            if (o.name == null || o.name.isBlank()) o.name = o.id.toUpperCase(Locale.ROOT);
            if (o.name.length() > 28) o.name = o.name.substring(0, 28);
            if (o.kind == null) o.kind = Kind.DANGER;
            if (o.icon == null || !o.icon.matches("[a-z0-9_.\\-]+:[a-z0-9_./\\-]+")) o.icon = "minecraft:barrier";
            if (o.params == null) o.params = new LinkedHashMap<>();
            o.weight = clampD(o.weight, 0, 1_000_000);
            if (o.color == null || (!o.color.isEmpty() && !o.color.matches("#[0-9a-fA-F]{6}"))) o.color = "";
            clean.add(o);
        }
        outcomes = clean;
        if (totalWeight() <= 0) fixes.add("no enabled outcome has a weight > 0 - spins will be refused");
        return fixes;
    }

    private static String color(String c, String def, List<String> fixes, String name) {
        if (c != null && c.matches("#[0-9a-fA-F]{6}")) return c;
        fixes.add("style." + name + " -> " + def);
        return def;
    }

    private static String soundId(String s, String def) {
        return s != null && s.matches("[a-z0-9_.\\-]+:[a-z0-9_./\\-]+") ? s : def;
    }
}
