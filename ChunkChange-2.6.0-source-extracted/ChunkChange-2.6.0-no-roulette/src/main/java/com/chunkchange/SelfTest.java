package com.chunkchange;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

import java.util.ArrayList;
import java.util.List;

/**
 * /chunkchange selftest — read-only checks that run INSIDE the live game (real registries, real
 * matcher, real config). Never touches the world or the running vote.
 */
public final class SelfTest {
    private SelfTest() {}

    public static List<String> run() {
        List<String> out = new ArrayList<>();

        // 1. config ranges
        ConfigData c = ChunkChangeConfig.get();
        check(out, "voteDuration in 4-30", c.voteDuration >= 4 && c.voteDuration <= 30);
        check(out, "maxQueuedJobs in range", c.maxQueuedJobs >= 1 && c.maxQueuedJobs <= 81);
        check(out, "jobBudgetMs in range", c.jobBudgetMs >= 1 && c.jobBudgetMs <= 40);

        // 2. block matcher against the real registry
        BlockVoteMatcher.init();
        check(out, "pool contains diamond block", BlockVoteMatcher.isInPool(Blocks.DIAMOND_BLOCK));
        check(out, "pool excludes lava", !BlockVoteMatcher.isInPool(Blocks.LAVA));
        check(out, "pool excludes bedrock", !BlockVoteMatcher.isInPool(Blocks.BEDROCK));
        check(out, "pool excludes chests (block entities)", !BlockVoteMatcher.isInPool(Blocks.CHEST));
        // plants and falling blocks are never votable or spawnable (owner, 2026-12-19)
        for (Block b : new Block[]{Blocks.DANDELION, Blocks.FERN, Blocks.SHORT_GRASS, Blocks.OAK_SAPLING, Blocks.WHEAT,
                Blocks.RED_MUSHROOM, Blocks.SUGAR_CANE, Blocks.CACTUS, Blocks.GLOW_LICHEN, Blocks.RESIN_CLUMP,
                Blocks.SWEET_BERRY_BUSH, Blocks.SAND, Blocks.GRAVEL, Blocks.ANVIL, Blocks.DRAGON_EGG, Blocks.POINTED_DRIPSTONE}) {
            check(out, "pool excludes " + b, !BlockVoteMatcher.isInPool(b));
            check(out, "cannot spawn " + b, !BlockVoteMatcher.canSpawn(b));
        }
        check(out, "pool still has grass block (not a plant)", BlockVoteMatcher.isInPool(Blocks.GRASS_BLOCK));
        expect(out, "diamond block", Blocks.DIAMOND_BLOCK);
        expect(out, "pls GRASS!!", Blocks.GRASS_BLOCK);
        expect(out, "cobble", Blocks.COBBLESTONE);
        expectNone(out, "hello");
        expectNone(out, "lol gg");
        expectNone(out, "lava");

        // 3. a private vote round with real Block keys (independent of the live round)
        for (int secs : new int[]{4, 10, 20, 30}) {
            VoteRound<Block> r = new VoteRound<>();
            r.start(secs, 0);
            r.vote("alice", Blocks.STONE, 1);
            r.vote("ALICE", Blocks.DIRT, 1);          // duplicate (case-insensitive)
            r.vote("bob", Blocks.DIRT, 1);
            r.vote("carl", Blocks.DIRT, 1);
            VoteRound.Result<Block> res = null;
            int ticks = 0;
            while (res == null && ticks < 2000) { res = r.tick(); ticks++; }
            check(out, secs + "s round resolves after exactly " + (secs * 20) + " ticks",
                    res != null && ticks == secs * 20 && res.winner() == Blocks.DIRT && res.totalVoters() == 3);
        }
        return out;
    }

    private static void check(List<String> out, String name, boolean ok) {
        out.add((ok ? "PASS " : "FAIL ") + name);
    }

    private static void expect(List<String> out, String text, Block block) {
        Block got = ChunkChangeConfig.isBlacklisted(block) ? block : BlockVoteMatcher.match(text);
        check(out, "\"" + text + "\" -> " + ChunkChangeConfig.idOf(block)
                + (got == block ? "" : " (got " + (got == null ? "nothing" : ChunkChangeConfig.idOf(got)) + ")"), got == block);
    }

    private static void expectNone(List<String> out, String text) {
        Block got = BlockVoteMatcher.match(text);
        check(out, "\"" + text + "\" -> no vote" + (got == null ? "" : " (got " + ChunkChangeConfig.idOf(got) + ")"), got == null);
    }
}
