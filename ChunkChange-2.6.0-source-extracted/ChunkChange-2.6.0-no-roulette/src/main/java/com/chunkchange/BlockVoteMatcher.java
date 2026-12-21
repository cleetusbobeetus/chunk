package com.chunkchange;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.BambooStalkBlock;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.BigDripleafBlock;
import net.minecraft.world.level.block.BushBlock;
import net.minecraft.world.level.block.CactusBlock;
import net.minecraft.world.level.block.CaveVinesBlock;
import net.minecraft.world.level.block.DragonEggBlock;
import net.minecraft.world.level.block.KelpBlock;
import net.minecraft.world.level.block.WaterlilyBlock;
import net.minecraft.world.level.block.MangroveRootsBlock;
import net.minecraft.world.level.block.MultifaceBlock;
import net.minecraft.world.level.block.PointedDripstoneBlock;
import net.minecraft.world.level.block.SeagrassBlock;
import net.minecraft.world.level.block.SmallDripleafBlock;
import net.minecraft.world.level.block.SporeBlossomBlock;
import net.minecraft.world.level.block.SugarCaneBlock;
import net.minecraft.world.level.block.SweetBerryBushBlock;
import net.minecraft.world.level.block.TwistingVinesBlock;
import net.minecraft.world.level.block.VineBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.DoublePlantBlock;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.FallingBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

/**
 * 1) Builds the pool of strict 1x1x1 blocks that may be voted for.
 * 2) Fuzzy-matches free-form chat text to a block in that pool.
 */
public final class BlockVoteMatcher {

    private record Entry(Block block, String path, String name, String normPath, String normName, Set<String> tokens) {}

    private static final List<Entry> ENTRIES = new ArrayList<>();
    private static final Map<String, Entry> BY_NORM = new HashMap<>();
    private static final Map<String, Entry> BY_PATH = new HashMap<>();
    private static final Map<Block, Entry> BY_BLOCK = new HashMap<>();
    private static boolean ready = false;

    /** normalised chat phrase -> registry path */
    private static final Map<String, String> ALIASES = new HashMap<>();
    static {
        ALIASES.put("grass", "grass_block");
        ALIASES.put("dirt block", "dirt");
        ALIASES.put("stone block", "stone");
        ALIASES.put("cobble", "cobblestone");
        ALIASES.put("wood", "oak_planks");
        ALIASES.put("planks", "oak_planks");
        ALIASES.put("plank", "oak_planks");
        ALIASES.put("glass block", "glass");
        ALIASES.put("sand block", "sand");
        ALIASES.put("obsidian block", "obsidian");
        ALIASES.put("log", "oak_log");
        ALIASES.put("logs", "oak_log");
        ALIASES.put("brick", "bricks");
        ALIASES.put("netherite", "netherite_block");
        ALIASES.put("diamond block", "diamond_block");
        ALIASES.put("gold block", "gold_block");
        ALIASES.put("iron block", "iron_block");
        ALIASES.put("emerald block", "emerald_block");
        ALIASES.put("redstone block", "redstone_block");
        ALIASES.put("coal block", "coal_block");
        ALIASES.put("quartz block", "quartz_block");
        ALIASES.put("lapis block", "lapis_block");
        ALIASES.put("lapis", "lapis_block");
    }

    private static final Set<String> STOP = Set.of(
            "the", "a", "an", "of", "please", "pls", "plz", "vote", "for", "i", "want", "give", "me", "us",
            "to", "and", "its", "it", "is", "this", "that", "with", "some", "lets", "let", "go", "add",
            "put", "place", "next", "chunk", "my", "we", "you", "make", "do");

    private static final Set<String> NOISE = Set.of(
            "hello", "hi", "hey", "lol", "lmao", "gg", "what", "who", "why", "how", "yes", "no", "ok",
            "okay", "wow", "omg", "nice", "cool", "good", "bad", "haha", "hahaha", "first", "there",
            "world", "great", "thanks", "thank", "love");

    /** Extra blocks that are single-cell and safe but fail the "full cube" test. */
    private static final Set<String> EXTRA_ALLOWED = Set.of(
            "honey_block", "soul_sand", "mud", "ender_chest", "turtle_egg");

    /** Registry-path fragments that are never votable. */
    private static final String[] BAD_PATH_PARTS = {
            "command_block", "structure_block", "structure_void", "jigsaw", "test_block", "test_instance",
            "spawner", "vault", "end_portal", "end_gateway", "portal", "barrier", "bedrock",
            "moving_piston", "piston_head", "reinforced_deepslate", "bubble_column"
    };
    /** Blocks that pop, explode, decay or chain-react when a whole chunk is made of them. */
    private static final String[] DANGEROUS_PATH_PARTS = {
            "sea_pickle", "candle", "carpet", "leaves",
            "piston", "observer", "pressure_plate", "frosted_ice"
    };

    private BlockVoteMatcher() {}

    // =====================================================================
    //  A. Registry filter
    // =====================================================================

    public static synchronized void init() {
        if (ready) return;
        for (Block block : BuiltInRegistries.BLOCK) {
            ResourceLocation id = BuiltInRegistries.BLOCK.getKey(block);
            String path = id.getPath();
            if (!isAllowedBlock(block, path)) continue;

            String name;
            try {
                name = block.getName().getString();
            } catch (Exception e) {
                name = titleCase(path);
            }
            String normPath = normalize(path);
            String normName = normalize(name);
            Set<String> tokens = new TreeSet<>();
            tokens.addAll(Arrays.asList(normPath.split(" ")));
            tokens.addAll(Arrays.asList(normName.split(" ")));
            tokens.remove("");

            Entry e = new Entry(block, path, name, normPath, normName, tokens);
            ENTRIES.add(e);
            BY_NORM.putIfAbsent(normPath, e);
            BY_NORM.putIfAbsent(normName, e);
            BY_PATH.put(path, e);
            BY_BLOCK.put(block, e);
        }
        ready = true;
        ChunkChange.LOG.info("[ChunkChange] Votable block pool: {} blocks", ENTRIES.size());
    }

    private static boolean isAllowedBlock(Block block, String path) {
        BlockState state = block.defaultBlockState();
        if (state.isAir()) return false;
        if (path.equals("water")) return true;                 // water is votable
        if (block instanceof LiquidBlock) return false;        // lava etc. stay banned
        if (block instanceof FallingBlock) return false;       // sand, gravel, concrete powder, anvils
        if (isPlantOrFalling(block)) return false;           // every plant, and blocks that fall or drop (owner, 2026-12-19)
        if (block instanceof BedBlock || block instanceof DoorBlock
                || block instanceof DoublePlantBlock) return false;
        if (path.equals("light")) return false;                // only the invisible light block
        if (path.equals("ice")) return false;                  // melts into water when broken
        if (state.hasBlockEntity()) return false;              // heads, chests, furnaces, hoppers...
        if (path.contains("chain") || path.contains("pot")) return false;
        // Never votable (owner, 2026-12-12/13): panes, fences, walls, bars, lightning rods and the hard list below.
        if (isNeverSpawnable(path)) return false;
        for (String bad : BAD_PATH_PARTS) {
            if (path.contains(bad)) return false;
        }
        for (String bad : DANGEROUS_PATH_PARTS) {
            if (path.contains(bad)) return false;
        }
        if (EXTRA_ALLOWED.contains(path)) return true;
        if (isThinButSolid(path)) return true;
        if (block instanceof SlabBlock || block instanceof StairBlock) return true;
        try {
            return Block.isShapeFullBlock(state.getShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO));
        } catch (Throwable t) {
            return false;
        }
    }

    /** Thin blocks you can still stand on / catch yourself on. */
    private static boolean isThinButSolid(String path) {
        return path.endsWith("_trapdoor");
    }

    /**
     * Blocks no one can ever spawn by typing (chat votes, manual swaps, the dashboard, swap_chunk), whatever the
     * server's blacklist says (owner, 2026-12-13). Mirrors the default blacklist in ConfigData.
     */
    private static final Set<String> NEVER = Set.of(
            "air", "cave_air", "void_air", "lava", "cobweb", "barrier", "end_portal", "nether_portal",
            "powder_snow", "chorus_flower", "chorus_plant", "tnt", "kelp", "kelp_plant", "vine",
            "glow_lichen", "sculk_vein", "bedrock", "firefly_bush", "resin_clump");

    /**
     * Plants of every kind (flowers, grass, ferns, saplings, crops, mushrooms, vines, kelp, cactus, sugar cane, bamboo,
     * sweet berries, glow lichen, resin clump, cave and dripleaf plants) and blocks that fall or drop when placed (sand,
     * gravel, anvils, concrete powder, pointed dripstone, dragon eggs). Never votable, never a chunk swap, whatever the
     * server's blacklist says (owner, 2026-12-19: plant crashes and falling blocks cost whole audiences).
     */
    static boolean isPlantOrFalling(Block block) {
        return block instanceof BushBlock || block instanceof MultifaceBlock || block instanceof SugarCaneBlock
                || block instanceof CactusBlock || block instanceof BambooStalkBlock || block instanceof WaterlilyBlock
                || block instanceof SeagrassBlock || block instanceof SweetBerryBushBlock || block instanceof CaveVinesBlock
                || block instanceof TwistingVinesBlock || block instanceof MangroveRootsBlock || block instanceof SporeBlossomBlock
                || block instanceof BigDripleafBlock || block instanceof SmallDripleafBlock || block instanceof KelpBlock
                || block instanceof VineBlock || block instanceof FallingBlock || block instanceof PointedDripstoneBlock
                || block instanceof DragonEggBlock;
    }

    static boolean isNeverSpawnable(String path) {
        return NEVER.contains(path) || isPaneOrFence(path)
                || path.endsWith("_wall")                                   // every wall
                || path.equals("iron_bars") || path.endsWith("copper_bars")   // bars, every copper stage + waxed
                || path.endsWith("lightning_rod");                           // every copper stage + waxed
    }

    /** Glass panes (every colour) and fences and fence gates (every wood, nether brick). */
    static boolean isPaneOrFence(String path) {
        return path.equals("glass_pane") || path.endsWith("_pane")
                || path.endsWith("_fence") || path.endsWith("_fence_gate");
    }
    /** True only for a pool block that is not on the server blacklist: the one check every typed block passes. */
    public static boolean canSpawn(Block block) {
        return isInPool(block) && !isPlantOrFalling(block) && !ChunkChangeConfig.isBlacklisted(block);
    }

    public static boolean isInPool(Block block) {
        init();
        return BY_BLOCK.containsKey(block);
    }

    /** Random non-blacklisted block from the vote pool (Random Block Chunk). */
    public static synchronized Block randomBlock(java.util.Random rnd) {
        init();
        List<Entry> usable = new ArrayList<>();
        for (Entry e : ENTRIES) if (usable(e)) usable.add(e);
        return usable.isEmpty() ? null : usable.get(rnd.nextInt(usable.size())).block();
    }

    public static String displayName(Block block) {
        init();
        Entry e = BY_BLOCK.get(block);
        if (e != null) return e.name();
        try {
            return block.getName().getString();
        } catch (Exception ex) {
            return titleCase(BuiltInRegistries.BLOCK.getKey(block).getPath());
        }
    }

    // =====================================================================
    //  B. Fuzzy matcher
    // =====================================================================

    /** @return the block voted for, or null if the text is not a (non-blacklisted) block vote. */
    public static synchronized Block match(String comment) {
        init();
        String norm = normalize(comment);
        if (norm.length() < 2) return null;
        List<String> words = Arrays.asList(norm.split(" "));

        // 1+2: exact / alias match on any contiguous phrase of the message, longest first
        int n = Math.min(words.size(), 12);
        for (int len = n; len >= 1; len--) {
            for (int i = 0; i + len <= n; i++) {
                String phrase = String.join(" ", words.subList(i, i + len));
                Entry e = lookupExact(phrase);
                if (e != null && usable(e)) return e.block();
            }
        }

        // A chat command ("/pearl", "!lava") votes only when it names a block exactly: "/pearl" is the pearl command,
        // not Pearlescent Froglight (perf audit 2026-12-19).
        if (isCommand(comment)) return null;

        // 3+4: token overlap / substring, then typo tolerance (short messages only)
        List<String> content = contentWords(words);
        if (content.isEmpty() || content.size() > 4) return null;
        if (content.size() == 1 && content.get(0).length() < 3) return null;

        Entry e = best(content, false);
        if (e == null) e = best(content, true);
        return e == null ? null : e.block();
    }

    /** A chat line that starts with / or ! is a command for the launcher, not free text. */
    static boolean isCommand(String comment) {
        String t = comment == null ? "" : comment.strip();
        return t.startsWith("/") || t.startsWith("!");
    }

    /**
     * The words that can name a block: no stop words, no chat noise, and nothing when the message is only "block(s)"
     * (that named no block, yet voted for the shortest block name, Note Block).
     */
    static List<String> contentWords(List<String> words) {
        List<String> content = new ArrayList<>();
        boolean named = false;
        for (String w : words) {
            if (w.isEmpty() || STOP.contains(w) || NOISE.contains(w)) continue;
            content.add(w);
            if (!w.equals("block") && !w.equals("blocks")) named = true;
        }
        return named ? content : new ArrayList<>();
    }

    private static boolean usable(Entry e) {
        return !ChunkChangeConfig.isBlacklisted(e.block());
    }

    private static Entry lookupExact(String phrase) {
        Entry e = BY_NORM.get(phrase);
        if (e != null) return e;
        String aliasPath = ALIASES.get(phrase);
        if (aliasPath != null && BY_PATH.containsKey(aliasPath)) return BY_PATH.get(aliasPath);
        if (phrase.endsWith(" block")) {
            String stripped = phrase.substring(0, phrase.length() - 6);
            e = BY_NORM.get(stripped);
            if (e != null) return e;
            aliasPath = ALIASES.get(stripped);
            if (aliasPath != null && BY_PATH.containsKey(aliasPath)) return BY_PATH.get(aliasPath);
        }
        return null;
    }

    private static Entry best(List<String> content, boolean fuzzy) {
        Entry best = null;
        double bestScore = 0;
        for (Entry e : ENTRIES) {
            if (!usable(e)) continue;
            double s = score(content, e, fuzzy);
            if (s <= 0) continue;
            if (s > bestScore || (s == bestScore && best != null && e.name().length() < best.name().length())) {
                best = e;
                bestScore = s;
            }
        }
        return best;
    }

    /** Every content word must match some token of the block; "block" itself is optional. */
    private static double score(List<String> content, Entry e, boolean fuzzy) {
        double total = 0;
        int counted = 0;
        for (String t : content) {
            double bestTok = 0;
            for (String et : e.tokens()) bestTok = Math.max(bestTok, tokenSim(t, et, fuzzy));
            if (bestTok == 0) {
                if (t.equals("block") || t.equals("blocks")) continue;
                return 0;
            }
            total += bestTok;
            counted++;
        }
        if (counted == 0) return 0;
        double avg = total / counted;
        double coverage = counted / (double) e.tokens().size();
        return avg * 100.0 + coverage * 10.0 - e.tokens().size() * 0.1;
    }

    static double tokenSim(String t, String et, boolean fuzzy) {
        if (t.equals(et)) return 1.0;
        if (t.length() > 3 && t.endsWith("s") && t.substring(0, t.length() - 1).equals(et)) return 0.95;
        if (t.length() >= 4 && et.length() > t.length()) {
            if (et.startsWith(t)) return 0.8;
            // the last word of a compound ("stone" in cobblestone, blackstone), never a word hidden inside another
            // word: "make it rain" voted Brain Coral Block (perf audit 2026-12-19)
            if (et.endsWith(t) && et.length() - t.length() >= 3) return 0.7;
        }
        if (fuzzy && t.length() >= 5 && et.length() >= 4) {
            int limit = t.length() >= 7 ? 2 : 1;
            if (Math.abs(t.length() - et.length()) <= limit && levenshtein(t, et) <= limit) return 0.6;
        }
        return 0;
    }

    // =====================================================================
    //  helpers
    // =====================================================================

    static String normalize(String s) {
        s = s.toLowerCase(Locale.ROOT).replace("'", "").replace("\u2019", "");
        s = s.replace('_', ' ').replace('-', ' ');
        s = s.replaceAll("[^\\p{L}\\p{N} ]", " ");
        return s.trim().replaceAll("\\s+", " ");
    }

    private static String titleCase(String path) {
        StringBuilder sb = new StringBuilder();
        for (String part : path.split("_")) {
            if (part.isEmpty()) continue;
            if (sb.length() > 0) sb.append(' ');
            sb.append(Character.toUpperCase(part.charAt(0))).append(part.substring(1));
        }
        return sb.toString();
    }

    static int levenshtein(String a, String b) {
        int[] prev = new int[b.length() + 1];
        int[] cur = new int[b.length() + 1];
        for (int j = 0; j <= b.length(); j++) prev[j] = j;
        for (int i = 1; i <= a.length(); i++) {
            cur[0] = i;
            for (int j = 1; j <= b.length(); j++) {
                int cost = a.charAt(i - 1) == b.charAt(j - 1) ? 0 : 1;
                cur[j] = Math.min(Math.min(cur[j - 1] + 1, prev[j] + 1), prev[j - 1] + cost);
            }
            int[] tmp = prev; prev = cur; cur = tmp;
        }
        return prev[b.length()];
    }
}
