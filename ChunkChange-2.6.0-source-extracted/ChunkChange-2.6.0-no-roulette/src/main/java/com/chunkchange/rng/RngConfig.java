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

    /** CS:GO-style rarity tiers, lowest to highest. */
    public static final List<String> RARITIES = List.of("COMMON", "UNCOMMON", "RARE", "LEGENDARY", "MYTHIC");
    public static final int CONFIG_VERSION = 6;   // 6: weights are percent (see WheelPercents)

    /** The four big events (owner, 2026-12-09): 4% of spins together, exactly 1% each. */
    public static final List<String> BIG_FOUR = List.of("nuke", "wither_storm", "black_hole", "goku");
    public static final double BIG_FOUR_CHANCE = 0.01;

    /**
     * Old files only (relative weights): turns the BIG_FOUR on and sets their weights so each one has exactly
     * BIG_FOUR_CHANCE of the enabled total and the ADMIN SWORD 0.1%, whatever the other outcomes weigh.
     */
    static void pinBigFour(List<Outcome> list) {
        double others = 0;
        boolean sword = false;
        for (Outcome o : list) {
            if (o == null) continue;
            if (ADMIN_SWORD.equals(o.id)) sword = true;
            else if (o.enabled && !BIG_FOUR.contains(o.id)) others += o.weight;
        }
        double total = others / (1 - BIG_FOUR.size() * BIG_FOUR_CHANCE - (sword ? ADMIN_SWORD_CHANCE : 0));
        for (Outcome o : list) {
            if (o == null) continue;
            if (BIG_FOUR.contains(o.id)) { o.enabled = true; o.weight = total * BIG_FOUR_CHANCE; }
            if (ADMIN_SWORD.equals(o.id)) { o.enabled = true; o.weight = total * ADMIN_SWORD_CHANCE; }
        }
    }

    /** The ADMIN SWORD (Sharpness 1000) on the wheel: exactly 0.1% of spins (owner, 2026-12-10). */
    public static final String ADMIN_SWORD = "admin_sword";
    public static final double ADMIN_SWORD_CHANCE = 0.001;

    /**
     * The add-on mods' wheel slots, only on a server that has the mod: TWERK 6% (owner, 2026-12-21), ORBITAL STRIKE 0.5%
     * (was 0.1%) and JENNY 3% (owner, 2026-12-24).
     */
    public static final String TWERK = "twerk", ORBITAL_STRIKE = "orbital_strike", JENNY = "jenny";
    public static final double TWERK_CHANCE = 0.06, ORBITAL_STRIKE_CHANCE = 0.005, JENNY_CHANCE = 0.03;

    /** The outcomes with a chance of their own on the default wheel, in percent; the others share the rest. */
    static final Map<String, Double> FIXED = fixed();

    private static Map<String, Double> fixed() {
        Map<String, Double> m = new LinkedHashMap<>();
        for (String id : BIG_FOUR) m.put(id, 1.0);
        m.put(ADMIN_SWORD, 0.1);
        m.put(TWERK, 6.0);
        m.put(ORBITAL_STRIKE, 0.5);
        m.put(JENNY, 3.0);
        return m;
    }

    /**
     * Adds the add-on slots once each: the first time the server has the mod (its event exists) and the wheel lacks the
     * slot. {@code done} records each slot once added or found, so a slot the streamer deletes stays deleted.
     * @return the slots that were added; the caller gives them their chance
     */
    static List<Outcome> addAddonSlots(List<Outcome> list, Predicate<String> eventExists, List<String> done) {
        List<Outcome> added = new ArrayList<>();
        for (String id : List.of(TWERK, ORBITAL_STRIKE, JENNY)) {
            if (done.contains(id)) continue;
            boolean have = false;
            for (Outcome o : list) if (o != null && (id.equals(o.id) || id.equals(o.event))) have = true;
            if (have) { done.add(id); continue; }
            if (!eventExists.test(id)) continue;
            Outcome o = switch (id) {
                case TWERK -> new Outcome(TWERK, "TWERK", Kind.DANGER, false, "minecraft:music_disc_pigstep", TWERK, 0).r("", "{USER} MADE YOU TWERK!");
                case ORBITAL_STRIKE -> new Outcome(ORBITAL_STRIKE, "ORBITAL STRIKE", Kind.RARE, false, "minecraft:end_crystal", ORBITAL_STRIKE, 0).r("MYTHIC", "{USER} CALLED IN AN ORBITAL STRIKE!");
                default -> new Outcome(JENNY, "JENNY", Kind.HELPFUL, true, "minecraft:splash_potion", JENNY, 0).r("RARE", "{USER} SENT YOU JENNY!");
            };
            if (TWERK.equals(id)) o.color = "#FF3BD4";
            list.add(o);
            done.add(id);
            added.add(o);
        }
        return added;
    }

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
        public double weight = 1;          // chance in percent; the switched-on outcomes add up to 100
        public String color = "";          // optional "#RRGGBB" override
        public String rarity = "";         // COMMON, UNCOMMON, RARE, LEGENDARY, MYTHIC ("" = automatic from chance)
        public String message = "";        // reveal line, e.g. "{USER} UNLEASHED A WARDEN!" ("" = generic)
        public String revealSound = "";    // optional sound id override for this outcome's reveal

        public Outcome() {}

        /** Builder for defaults: rarity ("" = automatic) and reveal message. */
        public Outcome r(String rarity, String message) { this.rarity = rarity; this.message = message; return this; }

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
        public int offsetY = 75;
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
        public String tickStyle = "CASE";        // CASE = crisp case-opening tick at steady pitch; RISING = pitch climbs as it slows
        public String tickSoundId = "minecraft:block.tripwire.click_on";
        public double tickPitch = 1.8;
        public boolean tickLayer = true;          // quiet XP "ding" layered on every tick
        public String tickLayerSoundId = "minecraft:entity.experience_orb.pickup";
        public double tickLayerVolume = 0.25;
        public String startSoundId = "minecraft:block.note_block.chime";
        public String dangerSoundId = "minecraft:entity.wither.spawn";
        public String helpfulSoundId = "minecraft:entity.player.levelup";
        public String rareSoundId = "minecraft:ui.toast.challenge_complete";
        // v2.5 premium sound design (each with its own volume, all multiplied by the master volume)
        public double tickVolume = 0.55;
        public boolean suspense = true;           // rising pitch on the last items before the stop
        public int suspenseCells = 5;
        public String suspenseSoundId = "minecraft:block.note_block.pling";
        public double suspenseVolume = 0.35;
        public String lockSoundId = "minecraft:block.iron_trapdoor.close";
        public double lockVolume = 0.6;
        public double revealVolume = 0.9;
        public String legendarySoundId = "minecraft:item.totem.use";
        public String mythicSoundId = "minecraft:entity.ender_dragon.growl";
        public boolean rareEffects = true;        // big icon + border + extra flash for LEGENDARY / MYTHIC results
        public boolean announceViewer = true;     // "@user UNLEASHED A WARDEN!" under the result
        public String commonColor = "#B0C3D9";
        public String uncommonColor = "#4B69FF";
        public String rareTierColor = "#8847FF";
        public String legendaryColor = "#FFD24A";
        public String mythicColor = "#FF3BD4";
        public boolean showWhenHudHidden = true; // still show while F1 hides the HUD
        public boolean avoidVotePanel = true;    // move away from the vote HUD if they overlap
    }

    // ---------------- settings ----------------
    public int configVersion = 0;   // 0 = not written by v2.5+ (older file or fresh); set to 2 by validate()
    public boolean enabled = true;
    /** Who sees the overlay: EVERYONE (with the mod) or STREAMERS (panel viewers). */
    public String viewers = "EVERYONE";
    public double spinSeconds = 5.0;          // 2 - 15 (4-6 recommended)
    public double revealSeconds = 2.2;        // 1 - 10, winner stays on screen (normal results)
    public double rareRevealExtraSeconds = 1.5; // extra reveal time for LEGENDARY / MYTHIC results (0 - 5)
    public double fireDelaySeconds = 0.6;     // effect fires this long into the reveal (0 - reveal)
    public int queueCapacity = 50;            // waiting spins; beyond this a spin is refused and reported (never silent)
    public double cooldownSeconds = 0;        // minimum gap between spin starts
    public double perViewerCooldownSeconds = 0;
    public int reelLength = 48;               // cells in one spin (more = faster looking)
    public Style style = new Style();
    public List<Outcome> outcomes = defaultOutcomes();
    /** Add-on slots (TWERK, ORBITAL STRIKE) already added once; see addAddonSlots. */
    public List<String> addonSlots = new ArrayList<>();

    // ---------------- defaults (~70% chaos / 30% helpful) ----------------
    /** The default wheel in percent, exactly 100 together. */
    public static List<Outcome> defaultOutcomes() { return defaultOutcomes(com.chunkchange.game.EventCatalog::exists); }

    static List<Outcome> defaultOutcomes(Predicate<String> eventExists) {
        List<Outcome> l = defaultWeights();
        addAddonSlots(l, eventExists, new ArrayList<>());   // TWERK, ORBITAL STRIKE and JENNY when their mods are installed
        WheelPercents.share(l, FIXED);
        return l;
    }

    /** The default wheel as relative weights: what files older than the percent wheel hold. */
    static List<Outcome> defaultWeights() {
        List<Outcome> l = new ArrayList<>();
        // chaos = 70
        // weights are x10 of v1 (chaos 700 : helpful 300 originally); the 15 v2.5 outcomes add chaos 140 : helpful 60,
        // so the balance stays exactly 70% / 30%.  defaultOutcomes() turns them into percent.
        // ---- chaos (v1) ----
        l.add(new Outcome("tnt_rain", "TNT RAIN", Kind.DANGER, false, "minecraft:tnt", "tnt_rain", 80).r("", "{USER} MADE IT RAIN TNT!"));
        l.add(new Outcome("anvil_rain", "ANVIL RAIN", Kind.DANGER, false, "minecraft:anvil", "anvil_rain", 80).r("", "{USER} DROPPED ANVILS ON YOU!"));
        l.add(new Outcome("sky_launch", "SKY LAUNCH", Kind.DANGER, false, "minecraft:firework_rocket", "launch", 80, "power", "3").r("", "{USER} LAUNCHED YOU INTO THE SKY!"));
        l.add(new Outcome("lightning", "LIGHTNING x3", Kind.DANGER, false, "minecraft:lightning_rod", "lightning", 80, "count", "3").r("", "{USER} CALLED DOWN LIGHTNING!"));
        l.add(new Outcome("chunk_delete", "CHUNK DELETED", Kind.DANGER, false, "minecraft:structure_void", "clear_chunk", 70).r("", "{USER} DELETED YOUR CHUNK!"));
        l.add(new Outcome("blindness", "BLINDNESS", Kind.DANGER, false, "minecraft:ink_sac", "blindness", 70, "seconds", "10").r("", "{USER} BLINDED YOU!"));
        l.add(new Outcome("inventory_wipe", "INVENTORY WIPED", Kind.DANGER, false, "minecraft:lava_bucket", "clear_inventory", 60).r("", "{USER} WIPED YOUR INVENTORY!"));
        l.add(new Outcome("warden", "WARDEN", Kind.DANGER, false, "minecraft:warden_spawn_egg", "spawn_wardens", 60).r("", "{USER} UNLEASHED A WARDEN!"));
        l.add(new Outcome("mob_swarm", "MOB SWARM", Kind.DANGER, false, "minecraft:zombie_head", "spawn_hostiles", 50, "count", "8").r("", "{USER} SENT A MOB SWARM!"));
        l.add(new Outcome("wither", "WITHER BOSS", Kind.RARE, false, "minecraft:wither_skeleton_skull", "spawn_withers", 40).r("LEGENDARY", "{USER} SUMMONED THE WITHER!"));
        l.add(new Outcome("nuke", "NUKE", Kind.RARE, false, "minecraft:end_crystal", "nuke", 30).r("LEGENDARY", "{USER} NUKED YOU!"));
        // ---- helpful (v1) ----
        l.add(new Outcome("diamond_gear", "DIAMOND GEAR", Kind.HELPFUL, true, "minecraft:diamond_chestplate", "diamond_gear", 60).r("", "{USER} GAVE YOU DIAMOND GEAR!"));
        l.add(new Outcome("full_heal", "FULL HEAL", Kind.HELPFUL, true, "minecraft:glistering_melon_slice", "heal", 50).r("", "{USER} HEALED YOU!"));
        l.add(new Outcome("golden_apples", "GOLDEN APPLES x8", Kind.HELPFUL, true, "minecraft:golden_apple", "give_item", 40, "item", "minecraft:golden_apple", "count", "8").r("", "{USER} GAVE YOU 8 GOLDEN APPLES!"));
        l.add(new Outcome("totem", "TOTEM", Kind.HELPFUL, true, "minecraft:totem_of_undying", "give_item", 30, "item", "minecraft:totem_of_undying", "count", "1").r("", "{USER} GAVE YOU A TOTEM!"));
        l.add(new Outcome(ADMIN_SWORD, "ADMIN SWORD", Kind.RARE, true, "minecraft:diamond_sword", "admin_sword", 0.1).r("MYTHIC", "{USER} GAVE YOU THE ADMIN SWORD!"));
        l.add(new Outcome("clear_mobs", "MOBS CLEARED", Kind.HELPFUL, true, "minecraft:diamond_sword", "clear_mobs", 30, "radius", "48").r("", "{USER} CLEARED THE MOBS!"));
        l.add(new Outcome("regeneration", "REGENERATION", Kind.HELPFUL, true, "minecraft:ghast_tear", "regeneration", 20, "seconds", "20", "level", "1").r("", "{USER} GAVE YOU REGENERATION!"));
        l.add(new Outcome("protection", "PROTECTION", Kind.HELPFUL, true, "minecraft:shield", "protection", 20, "seconds", "30").r("", "{USER} PROTECTED YOU!"));
        l.add(new Outcome("chunk_restore", "CHUNK RESTORED", Kind.HELPFUL, true, "minecraft:grass_block", "chunk_restore", 20).r("", "{USER} RESTORED YOUR CHUNK!"));
        l.add(new Outcome("netherite_kit", "NETHERITE KIT", Kind.RARE, true, "minecraft:netherite_chestplate", "god_kit", 20).r("LEGENDARY", "{USER} GAVE YOU NETHERITE!"));
        l.add(new Outcome("invincible", "INVINCIBLE 20s", Kind.RARE, true, "minecraft:enchanted_golden_apple", "invincibility", 10, "seconds", "20").r("LEGENDARY", "{USER} MADE YOU INVINCIBLE!"));
        // ---- chaos (v2.5) : total 140 ----
        l.add(new Outcome("delete_9_chunks", "DELETE 9 CHUNKS", Kind.DANGER, false, "minecraft:tnt_minecart", "clear9", 15).r("RARE", "{USER} DELETED 9 CHUNKS!"));
        l.add(new Outcome("wither_storm", "WITHER STORM", Kind.RARE, false, "minecraft:command_block", "wither_storm", 1).r("MYTHIC", "{USER} UNLEASHED THE WITHER STORM!"));
        l.add(new Outcome("goku", "GOKU", Kind.RARE, false, "minecraft:blaze_rod", "goku", 1).r("MYTHIC", "{USER} SUMMONED GOKU!"));
        l.add(new Outcome("black_hole", "BLACK HOLE", Kind.DANGER, false, "minecraft:ender_eye", "black_hole", 12).r("RARE", "{USER} OPENED A BLACK HOLE!"));
        l.add(new Outcome("meteor_strike", "METEOR STRIKE", Kind.DANGER, false, "minecraft:fire_charge", "meteor_shower", 18).r("", "{USER} CALLED A METEOR STRIKE!"));
        l.add(new Outcome("tornado", "TORNADO", Kind.DANGER, false, "minecraft:breeze_rod", "tornado", 14).r("", "{USER} SENT A TORNADO!"));
        l.add(new Outcome("ender_dragon", "ENDER DRAGON", Kind.RARE, false, "minecraft:dragon_head", "ender_dragon", 6).r("LEGENDARY", "{USER} RELEASED THE ENDER DRAGON!"));
        l.add(new Outcome("floor_is_lava", "FLOOR IS LAVA", Kind.DANGER, false, "minecraft:magma_block", "floor_is_lava", 16).r("", "{USER} SAYS THE FLOOR IS LAVA!"));
        l.add(new Outcome("creepers_100", "100 CREEPERS", Kind.DANGER, false, "minecraft:creeper_head", "creeper_avalanche", 12, "count", "100", "seconds", "10", "radius", "14").r("RARE", "{USER} SENT 100 CREEPERS!"));
        l.add(new Outcome("reverse_gravity", "REVERSE GRAVITY", Kind.DANGER, false, "minecraft:phantom_membrane", "reverse_gravity", 18, "seconds", "6", "level", "2").r("", "{USER} REVERSED GRAVITY!"));
        l.add(new Outcome("random_teleport", "RANDOM TELEPORT", Kind.DANGER, false, "minecraft:ender_pearl", "tp_random", 18, "radius", "64").r("", "{USER} TELEPORTED YOU!"));
        l.add(new Outcome("anvils_50", "50 ANVILS", Kind.DANGER, false, "minecraft:damaged_anvil", "anvil_rain", 9, "count", "50", "seconds", "10", "radius", "10").r("", "{USER} DROPPED 50 ANVILS!"));
        // ---- helpful (v2.5) : total 60 ----
        l.add(new Outcome("super_speed", "SUPER SPEED", Kind.HELPFUL, true, "minecraft:sugar", "effect", 30, "effect", "minecraft:speed", "seconds", "20", "level", "4").r("", "{USER} GAVE YOU SUPER SPEED!"));
        l.add(new Outcome("god_mode", "GOD MODE", Kind.RARE, true, "minecraft:beacon", "god_mode", 15, "seconds", "20").r("LEGENDARY", "{USER} GAVE YOU GOD MODE!"));
        l.add(new Outcome("time_rewind", "TIME REWIND", Kind.HELPFUL, true, "minecraft:clock", "time_rewind", 15, "seconds", "10").r("RARE", "{USER} REWOUND TIME!"));
        pinBigFour(l);   // nuke, wither storm, black hole and goku: 1% each, 4% together (owner, 2026-12-09)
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

    /** Explicit rarity, or automatic from the outcome's real chance (so the colours never lie about odds). */
    public String rarityOf(Outcome o) {
        if (o.rarity != null && RARITIES.contains(o.rarity)) return o.rarity;
        double p = probability(o);
        if (p >= 0.05) return "COMMON";
        if (p >= 0.025) return "UNCOMMON";
        if (p >= 0.01) return "RARE";
        if (p >= 0.003) return "LEGENDARY";
        return "MYTHIC";
    }

    /** Reveal text for a spin, with the (already sanitised) viewer name. */
    public static String revealMessage(Outcome o, String viewer) {
        String v = viewer == null || viewer.isEmpty() ? "VIEWER" : viewer;
        String t = o.message == null || o.message.isEmpty() ? "{USER} ROLLED " + o.name + "!" : o.message;
        return t.replace("{USER}", "@" + v.toUpperCase(Locale.ROOT)).replace("{user}", "@" + v).replace("{NAME}", o.name);
    }

    public Outcome find(String id) {
        for (Outcome o : outcomes) if (o.id.equalsIgnoreCase(id)) return o;
        return null;
    }

    private static boolean known(Outcome o, Predicate<String> eventExists) {
        return o.event != null && eventExists.test(o.event) && !"rng_spin".equals(o.event);
    }

    /**
     * Why a wheel sent by the dashboard cannot be saved, or null. Only a wheel of 100% is saved; the last good one keeps
     * running until then. Call before validate, which would scale it.
     */
    public String saveProblem(Predicate<String> eventExists) {
        if (configVersion > 0 && configVersion < CONFIG_VERSION) return "This page is from before the update. Close it and open the dashboard again.";
        List<Outcome> l = new ArrayList<>();
        if (outcomes != null) for (Outcome o : outcomes) if (o != null && known(o, eventExists)) l.add(o);
        return WheelPercents.problem(WheelPercents.total(l));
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
        rareRevealExtraSeconds = clampD(rareRevealExtraSeconds, 0, 5);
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
        s.tickSoundId = soundId(s.tickSoundId, "minecraft:block.tripwire.click_on");
        s.tickLayerSoundId = soundId(s.tickLayerSoundId, "minecraft:entity.experience_orb.pickup");
        s.tickStyle = "RISING".equalsIgnoreCase(s.tickStyle) ? "RISING" : "CASE";
        s.tickPitch = Math.max(0.5, Math.min(2.0, s.tickPitch));
        s.tickLayerVolume = Math.max(0, Math.min(1.5, s.tickLayerVolume));
        s.startSoundId = soundId(s.startSoundId, "minecraft:block.note_block.chime");
        s.tickVolume = clampD(s.tickVolume, 0, 1.5);
        s.suspenseCells = clamp(s.suspenseCells, 0, 10);
        s.suspenseSoundId = soundId(s.suspenseSoundId, "minecraft:block.note_block.pling");
        s.suspenseVolume = clampD(s.suspenseVolume, 0, 1.5);
        s.lockSoundId = soundId(s.lockSoundId, "minecraft:block.iron_trapdoor.close");
        s.lockVolume = clampD(s.lockVolume, 0, 1.5);
        s.revealVolume = clampD(s.revealVolume, 0, 1.5);
        s.legendarySoundId = soundId(s.legendarySoundId, "minecraft:item.totem.use");
        s.mythicSoundId = soundId(s.mythicSoundId, "minecraft:entity.ender_dragon.growl");
        s.commonColor = color(s.commonColor, "#B0C3D9", fixes, "commonColor");
        s.uncommonColor = color(s.uncommonColor, "#4B69FF", fixes, "uncommonColor");
        s.rareTierColor = color(s.rareTierColor, "#8847FF", fixes, "rareTierColor");
        s.legendaryColor = color(s.legendaryColor, "#FFD24A", fixes, "legendaryColor");
        s.mythicColor = color(s.mythicColor, "#FF3BD4", fixes, "mythicColor");
        s.dangerSoundId = soundId(s.dangerSoundId, "minecraft:entity.wither.spawn");
        s.helpfulSoundId = soundId(s.helpfulSoundId, "minecraft:entity.player.levelup");
        s.rareSoundId = soundId(s.rareSoundId, "minecraft:ui.toast.challenge_complete");

        if (outcomes == null) outcomes = new ArrayList<>();
        boolean hasV25 = false;
        for (Outcome o : outcomes) if (o != null && ("wither_storm".equals(o.id) || "time_rewind".equals(o.id) || "god_mode".equals(o.id))) hasV25 = true;
        if (configVersion < 2 && hasV25) configVersion = CONFIG_VERSION;   // fresh defaults: nothing to migrate
        if (configVersion < 2) {
            // v1 weights summed to 100; v2 defaults use 10x finer weights so the 15 new outcomes fit in while
            // the chaos/helpful balance stays exactly 70/30. Scale old weights, then add the new outcomes.
            for (Outcome o : outcomes) if (o != null) o.weight = o.weight * 10;
            int added = 0;
            for (Outcome d : defaultWeights()) {
                boolean have = false;
                for (Outcome o : outcomes) if (o != null && d.id.equalsIgnoreCase(o.id)) { have = true; break; }
                if (!have) { outcomes.add(d); added++; }
                else for (Outcome o : outcomes) if (o != null && d.id.equalsIgnoreCase(o.id)) {
                    if (o.message == null || o.message.isEmpty()) o.message = d.message;
                    if (o.rarity == null || o.rarity.isEmpty()) o.rarity = d.rarity;
                }
            }
            fixes.add("upgraded RNG config to v2: weights x10, " + added + " new outcomes added (chaos/helpful balance kept)");
            configVersion = 2;
        }
        if (configVersion < 4) {
            // v3/v4: nuke, wither storm, black hole and goku are on the wheel at 1% each, 4% together (owner, 2026-12-09).
            for (String id : BIG_FOUR) {
                boolean have = false;
                for (Outcome o : outcomes) if (o != null && id.equalsIgnoreCase(o.id)) { have = true; break; }
                if (!have) for (Outcome d : defaultWeights()) if (id.equals(d.id)) outcomes.add(d);
            }
            pinBigFour(outcomes);
            fixes.add("upgraded RNG config to v4: nuke, wither storm, black hole and goku at 1% each (4% together)");
            configVersion = 4;
        }
        if (configVersion < 5) {
            // v5: the ADMIN SWORD at 0.1% (owner, 2026-12-10)
            boolean have = false;
            for (Outcome o : outcomes) if (o != null && ADMIN_SWORD.equalsIgnoreCase(o.id)) { have = true; break; }
            if (!have) for (Outcome d : defaultWeights()) if (ADMIN_SWORD.equals(d.id)) outcomes.add(d);
            pinBigFour(outcomes);
            fixes.add("upgraded RNG config to v5: the ADMIN SWORD at 0.1%");
            configVersion = 5;
        }
        if (addonSlots == null) addonSlots = new ArrayList<>();
        for (java.util.Iterator<Outcome> it = outcomes.iterator(); it.hasNext(); ) {
            Outcome o = it.next();
            if (o == null) { it.remove(); continue; }
            if (o.id == null) o.id = o.event;
            if (known(o, eventExists)) continue;
            it.remove();
            addonSlots.remove(o.event);   // an add-on that is gone today gets its slot back when its mod is back
            fixes.add("removed outcome '" + o.name + "': unknown event " + o.event);
        }
        Set<String> untouched = new java.util.HashSet<>();
        boolean tidy = false;
        if (configVersion < CONFIG_VERSION) {
            // the percent wheel (owner, 2026-12-24): every outcome keeps the chance it had, ORBITAL STRIKE goes from 0.1% to
            // 0.5% unless the streamer changed it, and the room for it comes from outcomes nobody changed
            Outcome strike = find(ORBITAL_STRIKE);
            boolean raise = strike != null && WheelPercents.atOldTenth(strike, outcomes);
            untouched = WheelPercents.fromWeights(outcomes, defaultWeights());
            if (raise && strike.enabled) WheelPercents.give(outcomes, strike, FIXED.get(ORBITAL_STRIKE), untouched, FIXED.keySet());
            else if (raise) strike.weight = FIXED.get(ORBITAL_STRIKE);
            fixes.add("upgraded RNG config to v" + CONFIG_VERSION + ": the wheel is in percent" + (raise ? ", ORBITAL STRIKE 0.5%" : ""));
            configVersion = CONFIG_VERSION;
            tidy = true;
        }
        for (Outcome o : addAddonSlots(outcomes, eventExists, addonSlots)) {   // the first start with the add-on mod
            WheelPercents.give(outcomes, o, FIXED.get(o.id), untouched, FIXED.keySet());
            fixes.add("added " + o.name + " to the wheel at " + WheelPercents.fmt(o.weight) + "%");
            tidy = true;
        }
        if (tidy) WheelPercents.tidy(outcomes);
        if (outcomes.size() > 100) { outcomes = new ArrayList<>(outcomes.subList(0, 100)); fixes.add("outcomes capped at 100"); }
        Set<String> ids = new LinkedHashSet<>();
        List<Outcome> clean = new ArrayList<>();
        for (Outcome o : outcomes) {
            if (o.id == null || o.id.isBlank()) o.id = o.event;
            o.id = o.id.trim().toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9_\\-]", "_");
            String base = o.id;
            for (int n = 2; !ids.add(o.id); n++) o.id = base + "_" + n;
            if (o.name == null || o.name.isBlank()) o.name = o.id.toUpperCase(Locale.ROOT);
            if (o.name.length() > 28) o.name = o.name.substring(0, 28);
            if (o.kind == null) o.kind = Kind.DANGER;
            if (o.icon == null || !o.icon.matches("[a-z0-9_.\\-]+:[a-z0-9_./\\-]+")) o.icon = "minecraft:barrier";
            if (o.params == null) o.params = new LinkedHashMap<>();
            o.weight = clampD(o.weight, 0, 100);
            if (o.color == null || (!o.color.isEmpty() && !o.color.matches("#[0-9a-fA-F]{6}"))) o.color = "";
            o.rarity = o.rarity == null ? "" : o.rarity.trim().toUpperCase(Locale.ROOT);
            if (!o.rarity.isEmpty() && !RARITIES.contains(o.rarity)) o.rarity = "";
            if (o.message == null) o.message = "";
            if (o.message.length() > 60) o.message = o.message.substring(0, 60);
            o.revealSound = o.revealSound == null || o.revealSound.isEmpty() ? "" : soundId(o.revealSound, "");
            clean.add(o);
        }
        outcomes = clean;
        if (totalWeight() > 0 && !WheelPercents.full(totalWeight())) {   // a file edited by hand, or an add-on that is gone
            fixes.add("the wheel added up to " + WheelPercents.fmt(totalWeight()) + "%: scaled to 100%");
            WheelPercents.scale(outcomes);
        }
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
