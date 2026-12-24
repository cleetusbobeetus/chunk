package com.chunkchange.game;

import com.chunkchange.ChunkChange;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * The jail (owner, 2026-12-24: "entirely unbreakable and forced to be there till timer is over"). While it stands nothing changes its
 * blocks: no explosion, water, piston, chunk event or other mod (mixin/jail asks {@link #guards} first; whatever writes past that is put
 * back within a tick). The player stays in it: a pearl, a teleport or a portal brings them back, a death too after the respawn, and the clock
 * waits while they are offline. Only the timer, a new run, a reset or an emergency stop opens it.
 * Used the same way in AnyChunk, RANDOM VOTE and Type a Mob: change it in all three.
 */
public final class Jails {
    private Jails() {}

    /** Offline this long: the cage goes, so it never stands in the world for ever. */
    private static final int AWAY_TICKS = 5 * 60 * 20;
    private static final int QUIET = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS;

    private static final class Cage {
        final ServerLevel level;
        final BlockPos center;
        String jailer;
        int ticks, away;
        String journalId = "";
        final Map<BlockPos, BlockState> saved = new LinkedHashMap<>();    // what was there before
        final Map<BlockPos, BlockState> built = new LinkedHashMap<>();    // what stands there now
        final List<BlockPos> left = new ArrayList<>();                    // chests and the like in the wall: left in place, guarded too
        Cage(ServerLevel level, BlockPos center, String jailer, int ticks) { this.level = level; this.center = center; this.jailer = jailer; this.ticks = ticks; }
    }

    private static final Map<UUID, Cage> JAILS = new HashMap<>();
    private static final List<Cage> PRISONS = new ArrayList<>();
    private static final Map<Level, LongOpenHashSet> GUARDED = new IdentityHashMap<>();
    private static volatile boolean any;
    private static boolean working;      // our own hands: building, repairing, taking down

    // ------------------------------------------------------------------ asking

    /** True when nobody may change this block now. Asked for every block change on the server, so it is one check when nobody is in jail. */
    public static boolean guards(Level level, BlockPos pos) {
        if (!any || working || level.isClientSide()) return false;
        return isProtected(level, pos);
    }
    public static boolean isProtected(Level level, BlockPos pos) {
        if (!any) return false;
        LongOpenHashSet s = GUARDED.get(level);
        return s != null && s.contains(pos.asLong());
    }
    public static boolean isJailed(UUID id) { return JAILS.containsKey(id); }
    public static int active() { return JAILS.size(); }
    public static int activePrisons() { return PRISONS.size(); }
    public static int ticksLeft(UUID id) { Cage c = JAILS.get(id); return c == null ? 0 : c.ticks; }
    public static String jailer(UUID id) { Cage c = JAILS.get(id); return c == null ? "" : c.jailer; }

    private static final Set<String> MOVES = Set.of("tp_nether", "tp_end", "tp_random", "time_rewind", "launch", "orbital_strike");
    /** @return why this event has to wait, or null. Gifts that take the player somewhere wait for the end of the jail, so none is lost. */
    public static String mustWait(String eventId, ServerPlayer p) {
        if (p == null) return null;
        if (MOVES.contains(eventId) && (isJailed(p.getUUID()) || COMING.containsKey(p.getUUID()) || com.legendcinema.LegendCinema.coming(p, "jail"))) return "in jail, waits until it is over";
        if ("jail".equals(eventId) && !isJailed(p.getUUID()) && com.legendcinema.LegendCinema.busy(p)) return "a movie is playing, the jail waits for its end";
        return null;
    }

    // ------------------------------------------------------------------ building

    /** Arrested in the movie, not locked up yet (they died, left or have no room for the cage): it is built as soon as it can be. */
    private static final class Sentence {
        final String jailer; final int seconds, max; int waited;
        Sentence(String jailer, int seconds, int max) { this.jailer = jailer; this.seconds = seconds; this.max = max; }
    }
    private static final Map<UUID, Sentence> COMING = new HashMap<>();

    /** The gift: the arrest as a movie (Legend Cinema), and on its cue the real cage; at once when there is no movie to show. @return "OK: ..." or "FAIL: ..." */
    public static String arrest(ServerPlayer p, String jailer, int seconds, int maxSeconds) {
        UUID id = p.getUUID();
        int before = stops;
        if (isJailed(id) || !room((ServerLevel) p.level(), feet(p))
                || !com.legendcinema.LegendCinema.jail(p, jailer, () -> { if (before == stops) COMING.put(id, new Sentence(jailer, seconds, maxSeconds)); })) return jail(p, jailer, seconds, maxSeconds);
        return "OK: Arrested by " + jailer;
    }
    private static void lockUp(MinecraftServer server) {
        for (UUID id : new ArrayList<>(COMING.keySet())) {
            Sentence s = COMING.get(id);
            ServerPlayer p = server.getPlayerList().getPlayer(id);
            if (p == null || p.isDeadOrDying() || p.isSpectator()) { if (++s.waited > AWAY_TICKS) COMING.remove(id); continue; }
            String r = jail(p, s.jailer, s.seconds, s.max);
            if (r.startsWith("OK") || ++s.waited > AWAY_TICKS) COMING.remove(id);
        }
    }
    private static BlockPos feet(ServerPlayer p) { return BlockPos.containing(p.getX(), p.getY() + 0.5, p.getZ()); }     // on a slab or honey the feet are in the block above
    private static boolean room(ServerLevel level, BlockPos c) { return c.getY() - 1 >= level.getMinY() && c.getY() + 3 <= level.getMinY() + level.getHeight() - 1; }

    /** Locks the player up, or adds the time when they already are. @return "OK: ..." or "FAIL: ..." */
    public static String jail(ServerPlayer p, String jailer, int seconds, int maxSeconds) {
        int add = seconds * 20, max = maxSeconds * 20;
        Cage now = JAILS.get(p.getUUID());
        if (now != null) {
            now.ticks = Math.min(now.ticks + add, max);
            now.jailer = jailer;
            return "OK: Jail time extended by " + jailer + " (" + now.ticks / 20 + "s left, max " + maxSeconds + "s)";
        }
        ServerLevel level = (ServerLevel) p.level();
        BlockPos c = feet(p);
        if (!room(level, c)) return "FAIL: Not enough vertical room to build the jail here";
        Cage cage = new Cage(level, c, jailer, Math.min(add, max));
        BlockState iron = Blocks.IRON_BLOCK.defaultBlockState(), bars = Blocks.IRON_BARS.defaultBlockState(), air = Blocks.AIR.defaultBlockState();
        Map<BlockPos, BlockState> plan = new LinkedHashMap<>();
        for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) for (int dy = -1; dy <= 3; dy++)
            plan.put(c.offset(dx, dy, dz), dy == -1 || dy == 3 ? iron : dx == 0 && dz == 0 ? air : bars);
        build(cage, plan, "jail-" + p.getUUID());
        JAILS.put(p.getUUID(), cage);
        p.stopRiding();
        putBack(p, cage);
        ChunkChange.LOG.info("[ChunkChange] {} jailed by {} at {} {} {} for {}s", p.getScoreboardName(), jailer, c.getX(), c.getY(), c.getZ(), cage.ticks / 20);
        return "OK: Jailed by " + jailer;
    }

    /** Any other temporary, unbreakable structure (the glass chunk prison): it stands for its time and is taken down. @return blocks built */
    public static int prison(ServerLevel level, BlockPos center, String by, int ticks, Map<BlockPos, BlockState> plan, String journalId) {
        Cage cage = new Cage(level, center, by, ticks);
        build(cage, plan, journalId);
        PRISONS.add(cage);
        return cage.saved.size();
    }

    private static void build(Cage cage, Map<BlockPos, BlockState> plan, String journalId) {
        for (BlockPos pos : plan.keySet()) {
            if (isProtected(cage.level, pos)) continue;                                          // another cage's wall
            if (cage.level.getBlockEntity(pos) != null) cage.left.add(pos);                      // its contents could not be put back
            else cage.saved.put(pos, cage.level.getBlockState(pos));
        }
        cage.journalId = journalId;
        RestoreJournal.begin(journalId, cage.level, cage.saved);   // written before building, so a crash is put right at the next start
        boolean before = working; working = true;
        try {
            for (BlockPos pos : cage.saved.keySet()) cage.level.setBlock(pos, plan.get(pos), Block.UPDATE_CLIENTS);   // with shape updates: the bars connect
            for (BlockPos pos : cage.saved.keySet()) cage.built.put(pos, cage.level.getBlockState(pos));
        } finally { working = before; }
        guard(cage);
    }
    private static void guard(Cage cage) {
        LongOpenHashSet s = GUARDED.computeIfAbsent(cage.level, l -> new LongOpenHashSet());
        for (BlockPos p : cage.saved.keySet()) s.add(p.asLong());
        for (BlockPos p : cage.left) s.add(p.asLong());
        any = true;
    }

    private static void takeDown(Cage cage) {
        LongOpenHashSet s = GUARDED.get(cage.level);
        if (s != null) {
            for (BlockPos p : cage.saved.keySet()) s.remove(p.asLong());
            for (BlockPos p : cage.left) s.remove(p.asLong());
            if (s.isEmpty()) GUARDED.remove(cage.level);
        }
        any = !GUARDED.isEmpty();
        boolean before = working; working = true;
        try {
            for (Map.Entry<BlockPos, BlockState> e : cage.saved.entrySet()) {
                try { cage.level.setBlock(e.getKey(), e.getValue(), Block.UPDATE_CLIENTS); }
                catch (Exception ex) { ChunkChange.LOG.error("[ChunkChange] Could not restore the jail's block at {}: {}", e.getKey(), ex.toString()); }
            }
        } finally { working = before; }
        if (!cage.journalId.isEmpty()) RestoreJournal.end(cage.journalId);
    }

    // ------------------------------------------------------------------ every tick

    /** @return true when a cage was taken down */
    public static boolean tick(MinecraftServer server) {
        boolean changed = false;
        if (!COMING.isEmpty()) { lockUp(server); changed = true; }
        if (JAILS.isEmpty() && PRISONS.isEmpty()) return changed;
        for (Iterator<Map.Entry<UUID, Cage>> it = JAILS.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<UUID, Cage> en = it.next();
            Cage c = en.getValue();
            ServerPlayer p = server.getPlayerList().getPlayer(en.getKey());
            boolean over = p == null ? ++c.away > AWAY_TICKS : --c.ticks <= 0;      // leaving the game does not shorten it
            if (over) { it.remove(); takeDown(c); changed = true; if (p != null && !p.isDeadOrDying()) GameManager.onRespawn(p); continue; }      // a ride to the End that waited starts now
            repair(c);
            if (p == null) continue;
            c.away = 0;
            if (p.isDeadOrDying() || p.isSpectator()) continue;                     // back in as soon as they respawn
            if (p.isPassenger()) p.stopRiding();
            if (!inside(p, c)) putBack(p, c);
        }
        for (Iterator<Cage> it = PRISONS.iterator(); it.hasNext(); ) {
            Cage c = it.next();
            if (--c.ticks <= 0) { it.remove(); takeDown(c); changed = true; }
        }
        return changed;
    }
    private static boolean inside(ServerPlayer p, Cage c) {
        double x = p.getX() - c.center.getX() - 0.5, y = p.getY() - c.center.getY(), z = p.getZ() - c.center.getZ() - 0.5;
        return p.level() == c.level && Math.abs(x) < 1 && Math.abs(z) < 1 && y > -0.6 && y < 2;
    }
    private static void putBack(ServerPlayer p, Cage c) {
        p.teleportTo(c.level, c.center.getX() + 0.5, c.center.getY(), c.center.getZ() + 0.5, Set.of(), p.getYRot(), p.getXRot(), true);
        p.setDeltaMovement(Vec3.ZERO);
        p.hurtMarked = true;
        p.resetFallDistance();
    }
    private static void repair(Cage c) {
        if (!c.level.isLoaded(c.center)) return;
        for (Map.Entry<BlockPos, BlockState> e : c.built.entrySet()) {
            if (c.level.getBlockState(e.getKey()) == e.getValue()) continue;
            boolean before = working; working = true;
            try { c.level.setBlock(e.getKey(), e.getValue(), QUIET); } finally { working = before; }
        }
    }

    /** A reset or an emergency stop: whoever is still being arrested in a movie is not locked up after it. (A new run keeps it: the gift was paid for.) */
    public static void cancelArrests() { COMING.clear(); stops++; }
    private static int stops;

    /** A new run, a reset, an emergency stop or the server's end: every cage goes at once. @return how many players were let out */
    public static int releaseAll() {
        int n = JAILS.size();
        List<Cage> all = new ArrayList<>(JAILS.values());
        all.addAll(PRISONS);
        JAILS.clear();
        PRISONS.clear();
        for (Cage c : all) try { takeDown(c); } catch (Exception e) { ChunkChange.LOG.error("[ChunkChange] Could not take a jail down", e); }
        GUARDED.clear();
        any = false;
        return n;
    }
}
