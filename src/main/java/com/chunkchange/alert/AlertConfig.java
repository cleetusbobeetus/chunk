package com.chunkchange.alert;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;

/**
 * USERNAME ALERTS settings (config/chunkchange-alerts.json), editable in the dashboard. Pure Java.
 * Every event id gets a template; events without one use {@link #fallback}, so new events are covered automatically.
 */
public final class AlertConfig {

    public static final List<String> STYLES = List.of("HOLO", "NUCLEAR", "LEGENDARY", "GLITCH", "CRACK", "FIRE", "PORTAL", "SONIC", "STORM", "HEAL");

    /** How one kind of action is announced. Placeholders: {USER} {user} {EVENT} {AMOUNT} {S} {GIFT} {GIFTCOUNT} */
    public static final class Template {
        public String text = "{USER} TRIGGERED {EVENT}!";
        public String style = "HOLO";
        public String color = "#33E1FF";
        public String icon = "minecraft:nether_star";
        public int priority = 1;          // 0 low .. 3 critical; higher shows first

        public Template() {}
        public Template(String text, String style, String color, String icon, int priority) {
            this.text = text; this.style = style; this.color = color; this.icon = icon; this.priority = priority;
        }
    }

    // ---------------- what is announced ----------------
    public boolean enabled = true;
    public boolean paidAlerts = true;          // gifts / subscriptions -> always on by default
    public boolean freeAlerts = false;         // likes, follows, shares, chat, joins
    public boolean commandEventsArePaid = true;// "chunkchange run <event> {username}" from TikFinity counts as paid
    public boolean showFailed = true;          // "NOAH'S NUKE COULD NOT RUN"
    public boolean announceRngOutcome = false; // the RNG overlay already credits the spinner
    public boolean chaosMeterAlerts = true;    // "CHAOS METER FULL" (crowd, no single sender)
    public boolean useDisplayName = false;     // false = @uniqueId (safe ASCII); true = TikTok nickname
    public String viewers = "EVERYONE";        // EVERYONE (clients with the mod) or STREAMERS

    // ---------------- queue ----------------
    public double displaySeconds = 4.0;
    public double minDisplaySeconds = 1.5;     // when many alerts are waiting, each is shortened down to this
    public int maxVisible = 2;
    public int maxPending = 40;                // beyond this, alerts go straight to the feed (never lost)
    public double groupWindowSeconds = 4.0;    // same sender + same action within this window = "x3"
    public long highValueDiamonds = 100;       // gifts worth at least this jump the queue
    public int resendOnJoinSeconds = 8;        // a reconnecting streamer client gets alerts from the last N s

    // ---------------- look ----------------
    public String anchor = "TOP_CENTER";       // TOP_CENTER/LEFT/RIGHT, BOTTOM_CENTER/LEFT/RIGHT (never over the crosshair)
    public int offsetX = 0;
    public int offsetY = 4;
    public double scale = 1.0;
    public double nameScale = 1.6;
    public double opacity = 0.85;
    public double intensity = 1.0;             // animation / particle intensity 0 - 2
    public boolean particles = true;
    public boolean avoidRng = true;
    public boolean verticalSafeArea = true;
    public double maxScreenHeight = 0.38;      // never extend below this fraction of the screen (crosshair stays clear)
    public String nameColor = "#FFFFFF";
    public boolean showGiftLine = true;        // "sent Galaxy x5"
    public boolean feedVisible = true;
    public int feedSize = 4;
    public boolean sounds = true;
    public double volume = 0.8;
    public Map<String, String> styleSounds = defaultSounds();

    public Template fallback = new Template("{USER} TRIGGERED {EVENT}!", "HOLO", "#33E1FF", "minecraft:nether_star", 1);
    public Map<String, Template> templates = defaultTemplates();

    public static Map<String, String> defaultSounds() {
        Map<String, String> m = new LinkedHashMap<>();
        m.put("HOLO", "minecraft:block.amethyst_block.chime");
        m.put("NUCLEAR", "minecraft:block.beacon.activate");
        m.put("LEGENDARY", "minecraft:ui.toast.challenge_complete");
        m.put("GLITCH", "minecraft:block.sculk_sensor.clicking");
        m.put("CRACK", "minecraft:block.deepslate.break");
        m.put("FIRE", "minecraft:item.firecharge.use");
        m.put("PORTAL", "minecraft:block.portal.trigger");
        m.put("SONIC", "minecraft:entity.warden.sonic_charge");
        m.put("STORM", "minecraft:entity.lightning_bolt.thunder");
        m.put("HEAL", "minecraft:entity.player.levelup");
        return m;
    }

    private static void t(Map<String, Template> m, String id, String text, String style, String color, String icon, int prio) {
        m.put(id, new Template(text, style, color, icon, prio));
    }

    public static Map<String, Template> defaultTemplates() {
        Map<String, Template> m = new LinkedHashMap<>();
        String red = "#FF3B3B", gold = "#FFC83D", purple = "#B45CFF", orange = "#FF7A1A", blue = "#2E6BFF", green = "#2FE08A",
                cyan = "#33E1FF", teal = "#14D6C4";
        // chunk
        t(m, "clear_chunk", "{USER} DELETED YOUR CHUNK!", "CRACK", red, "minecraft:structure_void", 2);
        t(m, "clear9", "{USER} DELETED 9 CHUNKS!", "CRACK", red, "minecraft:structure_void", 2);
        t(m, "lava_chunk", "{USER} TURNED YOUR CHUNK INTO LAVA!", "FIRE", orange, "minecraft:lava_bucket", 2);
        t(m, "water_chunk", "{USER} FLOODED YOUR CHUNK!", "HOLO", "#3B9BFF", "minecraft:water_bucket", 1);
        t(m, "tnt_chunk", "{USER} FILLED YOUR CHUNK WITH TNT!", "NUCLEAR", red, "minecraft:tnt", 2);
        t(m, "cobweb_chunk", "{USER} WEBBED YOUR CHUNK!", "GLITCH", "#D9D9D9", "minecraft:cobweb", 1);
        t(m, "bedrock_chunk", "{USER} TURNED YOUR CHUNK TO BEDROCK!", "CRACK", "#9A9A9A", "minecraft:bedrock", 1);
        t(m, "random_chunk", "{USER} RANDOMIZED YOUR CHUNK!", "HOLO", cyan, "minecraft:grass_block", 1);
        t(m, "swap_chunk", "{USER} SWAPPED YOUR CHUNK!", "HOLO", cyan, "minecraft:diamond_block", 1);
        t(m, "chunk_shuffle", "{USER} SHUFFLED YOUR CHUNK!", "GLITCH", purple, "minecraft:chorus_fruit", 1);
        t(m, "chunk_restore", "{USER} RESTORED YOUR CHUNK!", "HEAL", green, "minecraft:grass_block", 1);
        t(m, "chunk_prison", "{USER} LOCKED YOU IN A CHUNK PRISON!", "CRACK", "#9FD7FF", "minecraft:glass", 2);
        t(m, "jail", "{USER} SENT YOU TO JAIL!", "CRACK", "#C0C0C0", "minecraft:iron_bars", 2);
        // player
        t(m, "clear_inventory", "{USER} CLEARED YOUR INVENTORY!", "GLITCH", red, "minecraft:lava_bucket", 2);
        t(m, "god_kit", "{USER} GAVE YOU A GOD KIT!", "LEGENDARY", gold, "minecraft:netherite_chestplate", 2);
        t(m, "randomize_inventory", "{USER} SCRAMBLED YOUR INVENTORY!", "GLITCH", purple, "minecraft:chest", 1);
        t(m, "drop_held", "{USER} MADE YOU DROP YOUR ITEM!", "GLITCH", orange, "minecraft:dropper", 1);
        t(m, "drop_inventory", "{USER} DROPPED YOUR WHOLE INVENTORY!", "GLITCH", red, "minecraft:hopper", 2);
        t(m, "launch", "{USER} LAUNCHED YOU INTO THE SKY!", "STORM", cyan, "minecraft:firework_rocket", 1);
        t(m, "lightning", "{USER} SMITED YOU WITH LIGHTNING!", "STORM", "#E8F0FF", "minecraft:lightning_rod", 1);
        t(m, "blindness", "{USER} BLINDED YOU!", "GLITCH", "#7A5CFF", "minecraft:ink_sac", 1);
        t(m, "slowness", "{USER} SLOWED YOU DOWN!", "HOLO", "#8FA3B8", "minecraft:cobweb", 1);
        t(m, "levitation", "{USER} MADE YOU FLOAT!", "STORM", "#E9C8FF", "minecraft:shulker_shell", 1);
        t(m, "tp_nether", "{USER} SENT YOU TO THE NETHER!", "FIRE", orange, "minecraft:netherrack", 2);
        t(m, "tp_end", "{USER} SENT YOU TO THE END!", "PORTAL", purple, "minecraft:ender_eye", 2);
        t(m, "tp_random", "{USER} TELEPORTED YOU!", "PORTAL", purple, "minecraft:ender_pearl", 1);
        t(m, "kill_player", "{USER} KILLED YOU!", "NUCLEAR", red, "minecraft:skeleton_skull", 2);
        t(m, "spawn_hostiles", "{USER} SPAWNED {AMOUNT} MOB{S}!", "HOLO", red, "minecraft:zombie_head", 1);
        t(m, "spawn_wardens", "{USER} SPAWNED {AMOUNT} WARDEN{S}!", "SONIC", blue, "minecraft:sculk_shrieker", 2);
        t(m, "spawn_withers", "{USER} SUMMONED {AMOUNT} WITHER{S}!", "NUCLEAR", "#5A5A5A", "minecraft:wither_skeleton_skull", 3);
        // helpful
        t(m, "heal", "{USER} HEALED YOU!", "HEAL", green, "minecraft:glistering_melon_slice", 1);
        t(m, "give_item", "{USER} SENT YOU A GIFT!", "LEGENDARY", gold, "minecraft:chest", 1);
        t(m, "effect", "{USER} GAVE YOU A POTION EFFECT!", "HEAL", teal, "minecraft:potion", 1);
        t(m, "invincibility", "{USER} MADE YOU INVINCIBLE!", "LEGENDARY", gold, "minecraft:enchanted_golden_apple", 2);
        t(m, "regeneration", "{USER} GAVE YOU REGENERATION!", "HEAL", green, "minecraft:ghast_tear", 1);
        t(m, "protection", "{USER} PROTECTED YOU!", "HEAL", teal, "minecraft:shield", 1);
        t(m, "diamond_gear", "{USER} GAVE YOU DIAMOND GEAR!", "LEGENDARY", "#4FE6FF", "minecraft:diamond_chestplate", 2);
        t(m, "clear_mobs", "{USER} WIPED OUT THE MOBS!", "HEAL", green, "minecraft:diamond_sword", 1);
        // disasters
        t(m, "meteor_shower", "{USER} STARTED A METEOR SHOWER!", "FIRE", orange, "minecraft:fire_charge", 2);
        t(m, "creeper_avalanche", "{USER} UNLEASHED A CREEPER AVALANCHE!", "NUCLEAR", "#4CFF4C", "minecraft:creeper_head", 2);
        t(m, "mob_tornado", "{USER} SUMMONED A MOB TORNADO!", "STORM", "#B0C4DE", "minecraft:zombie_head", 2);
        t(m, "gravity_chaos", "{USER} BROKE GRAVITY!", "PORTAL", purple, "minecraft:feather", 2);
        t(m, "tnt_rain", "{USER} MADE IT RAIN TNT!", "NUCLEAR", red, "minecraft:tnt", 2);
        t(m, "black_hole", "{USER} OPENED A BLACK HOLE!", "NUCLEAR", purple, "minecraft:obsidian", 3);
        t(m, "wither_storm", "{USER} SUMMONED THE WITHER STORM!", "NUCLEAR", purple, "minecraft:wither_skeleton_skull", 3);
        t(m, "anvil_rain", "{USER} MADE IT RAIN ANVILS!", "CRACK", "#9A9A9A", "minecraft:anvil", 2);
        t(m, "nuke", "{USER} JUST NUKED YOU!", "NUCLEAR", red, "minecraft:end_crystal", 3);
        // specials
        t(m, "apocalypse", "{USER} STARTED THE APOCALYPSE!", "NUCLEAR", red, "minecraft:wither_skeleton_skull", 3);
        t(m, "roulette", "{USER} SPUN THE DISASTER ROULETTE!", "PORTAL", gold, "minecraft:nether_star", 2);
        t(m, "rng_spin", "{USER} ACTIVATED LEGENDARY RNG!", "LEGENDARY", gold, "minecraft:nether_star", 2);
        return m;
    }

    public Template templateFor(String eventId) {
        Template t = templates.get(eventId);
        return t != null ? t : fallback;
    }

    // ---------------- validation ----------------
    private static double clampD(double v, double lo, double hi) { return Double.isNaN(v) ? lo : Math.max(lo, Math.min(hi, v)); }
    private static int clamp(int v, int lo, int hi) { return Math.max(lo, Math.min(hi, v)); }

    private static boolean isColor(String c) { return c != null && c.matches("#[0-9a-fA-F]{6}"); }
    private static boolean isId(String s) { return s != null && s.matches("[a-z0-9_.\\-]+:[a-z0-9_./\\-]+"); }

    private static void fixTemplate(Template t, Template def, List<String> fixes, String name) {
        if (t.text == null || t.text.isBlank()) t.text = def.text;
        if (t.text.length() > 80) t.text = t.text.substring(0, 80);
        t.text = t.text.replace('§', ' ');
        t.style = t.style == null ? def.style : t.style.toUpperCase(Locale.ROOT);
        if (!STYLES.contains(t.style)) { fixes.add(name + ".style -> " + def.style); t.style = def.style; }
        if (!isColor(t.color)) t.color = def.color;
        if (!isId(t.icon)) t.icon = def.icon;
        t.priority = clamp(t.priority, 0, 3);
    }

    /** @param eventExists EventCatalog::exists */
    public List<String> validate(Predicate<String> eventExists) {
        List<String> fixes = new ArrayList<>();
        viewers = viewers == null ? "EVERYONE" : viewers.toUpperCase(Locale.ROOT);
        if (!viewers.equals("EVERYONE") && !viewers.equals("STREAMERS")) { fixes.add("viewers -> EVERYONE"); viewers = "EVERYONE"; }
        displaySeconds = clampD(displaySeconds, 1, 20);
        minDisplaySeconds = clampD(minDisplaySeconds, 0.5, displaySeconds);
        maxVisible = clamp(maxVisible, 1, 5);
        maxPending = clamp(maxPending, 1, 500);
        groupWindowSeconds = clampD(groupWindowSeconds, 0, 30);
        highValueDiamonds = Math.max(0, Math.min(highValueDiamonds, 10_000_000L));
        resendOnJoinSeconds = clamp(resendOnJoinSeconds, 0, 60);
        anchor = anchor == null ? "TOP_CENTER" : anchor.toUpperCase(Locale.ROOT);
        if (!Set.of("TOP_CENTER", "TOP_LEFT", "TOP_RIGHT", "BOTTOM_CENTER", "BOTTOM_LEFT", "BOTTOM_RIGHT").contains(anchor)) { fixes.add("anchor -> TOP_CENTER"); anchor = "TOP_CENTER"; }
        offsetX = clamp(offsetX, -4000, 4000);
        offsetY = clamp(offsetY, -4000, 4000);
        scale = clampD(scale, 0.4, 3);
        nameScale = clampD(nameScale, 1, 3);
        opacity = clampD(opacity, 0.1, 1);
        intensity = clampD(intensity, 0, 2);
        maxScreenHeight = clampD(maxScreenHeight, 0.15, 0.6);
        if (!isColor(nameColor)) nameColor = "#FFFFFF";
        feedSize = clamp(feedSize, 1, 10);
        volume = clampD(volume, 0, 2);
        if (styleSounds == null) styleSounds = defaultSounds();
        for (String st : STYLES) styleSounds.putIfAbsent(st, defaultSounds().get(st));
        styleSounds.replaceAll((k, v) -> isId(v) ? v : defaultSounds().getOrDefault(k, "minecraft:block.amethyst_block.chime"));
        if (fallback == null) fallback = new Template();
        fixTemplate(fallback, new Template(), fixes, "fallback");
        if (templates == null) templates = defaultTemplates();
        Map<String, Template> defs = defaultTemplates();
        templates.entrySet().removeIf(e -> {
            boolean bad = e.getValue() == null || !eventExists.test(e.getKey());
            if (bad) fixes.add("removed template for unknown event " + e.getKey());
            return bad;
        });
        for (Map.Entry<String, Template> e : templates.entrySet()) {
            fixTemplate(e.getValue(), defs.getOrDefault(e.getKey(), fallback), fixes, "templates." + e.getKey());
        }
        return fixes;
    }
}
