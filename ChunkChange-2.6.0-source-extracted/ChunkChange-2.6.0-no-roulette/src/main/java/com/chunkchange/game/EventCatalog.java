package com.chunkchange.game;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Every interactive event the mod can run, with its category, safety flags and default parameters. Pure Java. */
public final class EventCatalog {

    public enum Category { CHUNK, PLAYER, DISASTER, META }

    /**
     * @param destructive edits blocks (respects protected zones / dimensions)
     * @param disaster    long-running; only {@code maxConcurrentDisasters} may run at once
     */
    public record Def(String id, Category category, String label, boolean destructive, boolean disaster,
                      Map<String, String> defaults) {
        public String param(Map<String, String> overrides, String key) {
            if (overrides != null && overrides.containsKey(key)) return overrides.get(key);
            return defaults.get(key);
        }
    }

    private static final Map<String, Def> DEFS = new LinkedHashMap<>();

    private static void add(String id, Category c, String label, boolean destructive, boolean disaster, String... kv) {
        Map<String, String> m = new LinkedHashMap<>();
        for (int i = 0; i + 1 < kv.length; i += 2) m.put(kv[i], kv[i + 1]);
        DEFS.put(id, new Def(id, c, label, destructive, disaster, Collections.unmodifiableMap(m)));
    }

    static {
        // ---- chunk events (target's current chunk) ----
        add("clear_chunk", Category.CHUNK, "Clear Chunk", true, false);
        add("clear9", Category.CHUNK, "Clear 3x3 Chunks", true, false);
        add("lava_chunk", Category.CHUNK, "Lava Chunk", true, false, "below", "-1", "above", "-1");
        add("water_chunk", Category.CHUNK, "Water Chunk", true, false, "below", "6", "above", "0");
        add("tnt_chunk", Category.CHUNK, "TNT Chunk", true, false, "below", "2", "above", "0", "ignite", "false");
        add("cobweb_chunk", Category.CHUNK, "Cobweb Chunk", true, false, "below", "-1", "above", "-1", "density", "1");
        add("turtle_egg_chunk", Category.CHUNK, "Turtle Egg Chunk", true, false, "below", "-1", "above", "-1");
        add("bedrock_chunk", Category.CHUNK, "Bedrock Chunk", true, false, "below", "4", "above", "0");
        add("random_chunk", Category.CHUNK, "Random Block Chunk", true, false);
        add("swap_chunk", Category.CHUNK, "Swap Chunk To Block", true, false, "block", "minecraft:diamond_block");
        add("chunk_shuffle", Category.CHUNK, "Chunk Shuffle", true, false, "below", "8", "above", "8");
        add("chunk_restore", Category.CHUNK, "Chunk Restore (undo)", true, false);
        add("chunk_prison", Category.CHUNK, "Temporary Chunk Prison", true, false, "seconds", "20", "height", "6");
        add("jail", Category.CHUNK, "Jail", true, false);
        // ---- player events (who = target | all | random) ----
        add("clear_inventory", Category.PLAYER, "Clear Inventory", false, false, "who", "target");
        add("god_kit", Category.PLAYER, "Give God Kit", false, false, "who", "target");
        add("cheap_kit", Category.PLAYER, "Heart Me Kit", false, false, "who", "target");
        add("randomize_inventory", Category.PLAYER, "Randomize Inventory", false, false, "who", "target");
        add("drop_held", Category.PLAYER, "Drop Held Item", false, false, "who", "target");
        add("drop_inventory", Category.PLAYER, "Drop Entire Inventory", false, false, "who", "target");
        add("launch", Category.PLAYER, "Launch Player", false, false, "who", "target", "power", "2.5");
        add("lightning", Category.PLAYER, "Lightning Strike", false, false, "who", "target", "count", "1");
        add("blindness", Category.PLAYER, "Blindness", false, false, "who", "target", "seconds", "8", "level", "0");
        add("slowness", Category.PLAYER, "Slowness", false, false, "who", "target", "seconds", "10", "level", "2");
        add("levitation", Category.PLAYER, "Levitation", false, false, "who", "target", "seconds", "4", "level", "1");
        add("tp_nether", Category.PLAYER, "Teleport to Nether", false, false, "who", "target");
        add("tp_end", Category.PLAYER, "Teleport to End", false, false, "who", "target");
        add("tp_random", Category.PLAYER, "Random Safe Teleport", false, false, "who", "target", "radius", "48");
        add("kill_player", Category.PLAYER, "Kill Player", false, false, "who", "target");
        add("spawn_hostiles", Category.PLAYER, "Spawn Hostile Mobs", false, false, "count", "5", "radius", "6");
        add("spawn_wardens", Category.PLAYER, "Spawn Wardens", false, false, "count", "1", "radius", "6");
        add("spawn_ghasts", Category.PLAYER, "Spawn Ghasts", false, false, "count", "250", "radius", "16");
        add("spawn_withers", Category.PLAYER, "Spawn Withers", true, false, "count", "1", "radius", "8");
        // ---- helpful player events (RNG rewards; usable anywhere) ----
        add("heal", Category.PLAYER, "Full Heal", false, false, "who", "target");
        add("give_item", Category.PLAYER, "Give Item", false, false, "who", "target", "item", "minecraft:golden_apple", "count", "8");
        add("effect", Category.PLAYER, "Potion Effect", false, false, "who", "target", "effect", "minecraft:speed", "seconds", "20", "level", "1");
        add("invincibility", Category.PLAYER, "Temporary Invincibility", false, false, "who", "target", "seconds", "20");
        add("regeneration", Category.PLAYER, "Regeneration", false, false, "who", "target", "seconds", "20", "level", "1");
        add("protection", Category.PLAYER, "Protection", false, false, "who", "target", "seconds", "30");
        add("diamond_gear", Category.PLAYER, "Diamond Gear", false, false, "who", "target");
        add("admin_sword", Category.PLAYER, "Admin Sword (Sharpness 1000)", false, false, "who", "target");
        add("clear_mobs", Category.PLAYER, "Clear Hostile Mobs", false, false, "radius", "48");
        add("join_bat", Category.PLAYER, "Join Bat", false, false);   // a viewer joined: a bat with their name (no alert)
        add("god_mode", Category.PLAYER, "God Mode", false, false, "who", "target", "seconds", "20");
        add("reverse_gravity", Category.PLAYER, "Reverse Gravity", false, false, "who", "target", "seconds", "6", "level", "2");
        add("time_rewind", Category.PLAYER, "Time Rewind", false, false, "who", "target", "seconds", "10");
        // ---- large-scale disasters (multi-tick, one at a time by default) ----
        add("meteor_shower", Category.DISASTER, "Meteor Shower", true, true, "seconds", "12", "count", "24", "radius", "24");
        add("creeper_avalanche", Category.DISASTER, "Creeper Avalanche", true, true, "seconds", "8", "count", "12", "radius", "10");
        add("mob_tornado", Category.DISASTER, "Mob Tornado", false, true, "seconds", "10", "count", "10", "radius", "6");
        add("gravity_chaos", Category.DISASTER, "Gravity Chaos", false, true, "seconds", "12", "who", "all");
        add("tnt_rain", Category.DISASTER, "TNT Rain", true, true, "seconds", "10", "count", "20", "radius", "16", "fuse", "60");
        add("anvil_rain", Category.DISASTER, "Anvil Rain", true, true, "seconds", "10", "count", "30", "radius", "10");
        add("black_hole", Category.DISASTER, "Black Hole", false, true, "seconds", "8", "radius", "14", "pull", "0.12", "damage", "2");
        add("tornado", Category.DISASTER, "Tornado", false, true, "seconds", "12", "radius", "5", "speed", "0.10", "lift", "0.45");
        add("floor_is_lava", Category.DISASTER, "Floor Is Lava", true, true, "seconds", "10", "radius", "5", "block", "minecraft:magma_block");
        add("ender_dragon", Category.DISASTER, "Ender Dragon", true, true, "seconds", "40", "health", "200");
        add("wither_storm", Category.DISASTER, "Wither Storm (mythic)", true, true);   // run by the Wither Storm mod
        add("goku", Category.DISASTER, "Goku (mythic fighter)", false, true, "seconds", "30", "health", "200", "name", "GOKU", "beam_damage", "6");
        add("nuke", Category.DISASTER, "Nuke", true, true, "radius", "0");   // 0 = nuke.radius from chunkchange-effects.json
        add("apocalypse", Category.META, "Apocalypse Sequence", true, false, "sequence", "apocalypse");
        add("twerk", Category.PLAYER, "Twerk", false, false, "who", "target");
        if (JennyHook.installed()) add("jenny", Category.PLAYER, "Jenny", false, false, "who", "target");   // run by the Jenny Companion mod
        add("orbital_strike", Category.DISASTER, "Orbital Strike (mythic)", true, true);
        add("rng_spin", Category.META, "LEGENDARY RNG Spin", false, false);
    }

    private EventCatalog() {}

    public static Def get(String id) { return id == null ? null : DEFS.get(id); }
    public static boolean exists(String id) { return DEFS.containsKey(id); }
    public static List<Def> all() { return List.copyOf(DEFS.values()); }
}
