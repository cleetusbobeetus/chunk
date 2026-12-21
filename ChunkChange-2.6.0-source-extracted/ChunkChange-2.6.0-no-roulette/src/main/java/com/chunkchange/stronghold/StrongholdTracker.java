package com.chunkchange.stronghold;

import com.chunkchange.ChunkChange;
import com.chunkchange.ChunkChangeConfig;
import com.chunkchange.ConfigData;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.tags.StructureTags;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EndPortalFrameBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.dimension.end.EndDragonFight;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.BuiltinStructures;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.structures.StrongholdPieces;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Objective tracker (stronghold -> portal room -> portal -> End -> crystals -> dragon -> victory), real state only.
 * Every 2 s on the server thread. Stronghold lookups (Eye of Ender logic) happen only when a player needs one or moved
 * 400+ blocks; portal-room bounds come from the structure start once per stronghold and are cached; eyes are counted
 * only while the portal room is already loaded. Nothing is force-loaded.
 */
public final class StrongholdTracker {
    private static final int EVERY_TICKS = 40;
    private static final double RELOCATE_DIST = 400;
    /** Close to the stronghold the tracker updates every 4 ticks, so the next step shows up right away. */
    private static final int CLOSE_TICKS = 4;
    private static final double CLOSE_DIST = 48;
    private static final int TOTAL_CRYSTALS = 10;
    private static final long VICTORY_MS = 30_000;

    private record Info(BoundingBox stronghold, BoundingBox portal) {}
    private static final class P {
        BlockPos target; boolean located; double fromX, fromZ; boolean looked;
        int stage; long victoryUntil; StrongholdPayload sent;
        boolean close, reached;   // close: within CLOSE_DIST of the stronghold; reached: was within MissionMath.REACHED_M
    }

    private static final Map<UUID, P> PLAYERS = new HashMap<>();
    private static final Map<Long, Info> INFO = new HashMap<>();   // per stronghold start, never changes
    private static int tick;

    private StrongholdTracker() {}

    public static void tick(MinecraftServer server) {
        boolean full = ++tick % EVERY_TICKS == 0;
        if (!full && tick % CLOSE_TICKS != 0) return;
        ConfigData cfg = ChunkChangeConfig.get();
        boolean on = cfg == null || cfg.strongholdHudEnabled;
        int tik = 0;   // old live-connection indicator byte; kept in the packet so older clients still read it
        int lookups = 0;
        long now = System.currentTimeMillis();
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            if (!ServerPlayNetworking.canSend(p, StrongholdPayload.TYPE)) continue;
            P st = PLAYERS.computeIfAbsent(p.getUUID(), id -> new P());
            if (!full && !st.close) continue;   // in between full updates: only players right by the stronghold
            StrongholdPayload out;
            try {
                if (!on) out = hidden(tik);
                else if (p.level().dimension() == Level.OVERWORLD) {
                    if (needsLookup(st, p) && lookups < 1) { lookups++; locate(st, p); }
                    out = overworld(st, p, tik);
                } else if (p.level().dimension() == Level.END) out = end(st, p, tik, now);
                else out = hidden(tik);
            } catch (Exception e) {
                ChunkChange.LOG.warn("[ChunkChange] Objective tracker failed: {}", e.toString());
                out = hidden(tik);
            }
            st.stage = out.stage();
            if (!out.equals(st.sent)) { st.sent = out; ServerPlayNetworking.send(p, out); }
        }
        if (tick % 1200 == 0) PLAYERS.keySet().removeIf(id -> server.getPlayerList().getPlayer(id) == null);
    }

    public static void forget(UUID id) { PLAYERS.remove(id); }

    private static StrongholdPayload hidden(int tik) { return new StrongholdPayload(MissionMath.HIDE, 0, 0, 0, 0, 0, tik); }

    private static boolean needsLookup(P st, ServerPlayer p) {
        if (!st.looked) return true;
        if (StrongholdMath.distance(st.fromX, st.fromZ, p.getX(), p.getZ()) > RELOCATE_DIST) return true;   // teleport / long trip
        return !st.located && tick % (EVERY_TICKS * 15) == 0;
    }

    private static void locate(P st, ServerPlayer p) {
        st.looked = true; st.fromX = p.getX(); st.fromZ = p.getZ();
        BlockPos found = nearestStronghold((ServerLevel) p.level(), p.blockPosition());
        st.located = found != null;
        if (found == null || !found.equals(st.target)) st.reached = false;   // a different stronghold starts over
        st.target = found;
    }

    private static StrongholdPayload overworld(P st, ServerPlayer p, int tik) {
        if (!st.located || st.target == null) return new StrongholdPayload(MissionMath.LOCATE, 0, 0, 0, 0, 0, tik);
        ServerLevel lvl = (ServerLevel) p.level();
        Info info = info(lvl, st.target);
        BlockPos pos = p.blockPosition();
        // Standing within 5 m of the stronghold (even on the surface above it) is "found it": the tracker goes straight
        // to FIND THE PORTAL ROOM with the metres down. It stays there until the player walks well away again.
        double flat = StrongholdMath.distance(p.getX(), p.getZ(), st.target.getX() + 0.5, st.target.getZ() + 0.5);
        st.close = flat < CLOSE_DIST;
        st.reached = MissionMath.reached(flat, st.reached);
        boolean inStronghold = st.reached || (info.stronghold() != null && info.stronghold().inflatedBy(4).isInside(pos));
        boolean inPortal = info.portal() != null && info.portal().inflatedBy(3).isInside(pos);
        int eyes = info.portal() != null ? countEyes(lvl, info.portal()) : -1;
        int stage = MissionMath.overworldStage(inStronghold, inPortal, eyes);
        int held = eyesHeld(p.getInventory());
        return switch (stage) {
            case MissionMath.LOCATE -> new StrongholdPayload(stage, st.target.getX(), st.target.getY(), st.target.getZ(), 1, 0, tik);
            case MissionMath.PORTAL_ROOM -> {
                if (info.portal() == null) yield new StrongholdPayload(stage, st.target.getX(), st.target.getY(), st.target.getZ(), 0, 0, tik);
                BlockPos c = info.portal().getCenter();
                yield new StrongholdPayload(stage, c.getX(), info.portal().minY() + 1, c.getZ(), 1, 0, tik);
            }
            default -> {   // ACTIVATE / ENTER_END: target is the portal room
                BlockPos c = info.portal().getCenter();
                yield new StrongholdPayload(stage, c.getX(), info.portal().minY() + 1, c.getZ(), Math.max(0, eyes), held, tik);
            }
        };
    }

    private static StrongholdPayload end(P st, ServerPlayer p, int tik, long now) {
        EndDragonFight fight = ((ServerLevel) p.level()).getDragonFight();
        if (fight == null) return hidden(tik);
        int stage = MissionMath.endStage(fight.hasPreviouslyKilledDragon(), fight.getCrystalsAlive(), st.stage);
        if (stage == MissionMath.VICTORY) {
            if (st.stage != MissionMath.VICTORY) st.victoryUntil = now + VICTORY_MS;
            if (now > st.victoryUntil) return hidden(tik);
            int playSec = p.getStats().getValue(Stats.CUSTOM.get(Stats.PLAY_TIME)) / 20;
            int deaths = p.getStats().getValue(Stats.CUSTOM.get(Stats.DEATHS));
            return new StrongholdPayload(stage, 0, 0, 0, playSec, deaths, tik);
        }
        if (stage == MissionMath.CRYSTALS) {
            int alive = fight.getCrystalsAlive();
            return new StrongholdPayload(stage, 0, 0, 0, Math.max(0, TOTAL_CRYSTALS - alive), TOTAL_CRYSTALS, tik);
        }
        return new StrongholdPayload(stage, 0, 0, 0, 0, 0, tik);
    }

    /** Structure start of the stronghold (one chunk, STRUCTURE_STARTS status = what the Eye of Ender lookup already used). */
    // Nothing here loads a chunk on the server thread: a load there waits behind every queued chunk, and behind an
    // Orbital Strike's thousands the server froze for 60 s and the watchdog crashed it.

    /** The stronghold an Eye of Ender points to: the nearest ring position, read from the generator (no chunk loaded). */
    private static BlockPos nearestStronghold(ServerLevel lvl, BlockPos from) {
        var set = lvl.registryAccess().lookupOrThrow(Registries.STRUCTURE_SET)
                .get(net.minecraft.world.level.levelgen.structure.BuiltinStructureSets.STRONGHOLDS).orElse(null);
        if (set == null || !(set.value().placement() instanceof net.minecraft.world.level.levelgen.structure.placement.ConcentricRingsStructurePlacement rings)) {
            return lvl.findNearestMapStructure(StructureTags.EYE_OF_ENDER_LOCATED, from, 100, false);   // a data pack changed strongholds
        }
        java.util.List<net.minecraft.world.level.ChunkPos> ring = lvl.getChunkSource().getGeneratorState().getRingPositionsFor(rings);
        if (ring == null) return null;
        BlockPos best = null;
        double bestD = Double.MAX_VALUE;
        for (net.minecraft.world.level.ChunkPos c : ring) {
            BlockPos pos = rings.getLocatePos(c);
            double dx = pos.getX() - from.getX(), dz = pos.getZ() - from.getZ(), d = dx * dx + dz * dz;
            if (d < bestD) { bestD = d; best = pos; }
        }
        return best;
    }

    private static final java.util.Set<Long> LOADING = new java.util.HashSet<>();
    private static final Info NOT_YET = new Info(null, null);

    /** Portal-room bounds of a stronghold: read once its chunk is in; until then its chunk is asked for with a ticket. */
    private static Info info(ServerLevel lvl, BlockPos start) {
        long key = start.asLong();
        Info known = INFO.get(key);
        if (known != null) return known;
        int cx = start.getX() >> 4, cz = start.getZ() >> 4;
        if (lvl.getChunkSource().getChunkNow(cx, cz) != null) {
            Info info = loadInfo(lvl, start);
            INFO.put(key, info);
            return info;
        }
        if (LOADING.add(key)) {
            lvl.getChunkSource().addTicketAndLoadWithRadius(net.minecraft.server.level.TicketType.PLAYER_SPAWN,
                    new net.minecraft.world.level.ChunkPos(cx, cz), 0).whenComplete((r, err) -> lvl.getServer().execute(() -> {
                LOADING.remove(key);
                if (err == null && lvl.getChunkSource().getChunkNow(cx, cz) != null) INFO.put(key, loadInfo(lvl, start));
            }));
        }
        return NOT_YET;
    }

    private static Info loadInfo(ServerLevel lvl, BlockPos start) {
        try {
            var structure = lvl.registryAccess().lookupOrThrow(Registries.STRUCTURE).getValue(BuiltinStructures.STRONGHOLD);
            ChunkAccess chunk = lvl.getChunk(start.getX() >> 4, start.getZ() >> 4, ChunkStatus.STRUCTURE_STARTS, true);
            StructureStart s = structure == null || chunk == null ? null : chunk.getStartForStructure(structure);
            if (s == null || !s.isValid()) return new Info(null, null);
            BoundingBox portal = null;
            for (StructurePiece piece : s.getPieces()) {
                if (piece instanceof StrongholdPieces.PortalRoom) { portal = piece.getBoundingBox(); break; }
            }
            return new Info(s.getBoundingBox(), portal);
        } catch (Exception e) {
            ChunkChange.LOG.warn("[ChunkChange] Stronghold layout unavailable: {}", e.toString());
            return new Info(null, null);
        }
    }

    /** Eyes in the frames, or -1 if the portal room is not loaded right now (never loads it). */
    private static int countEyes(ServerLevel lvl, BoundingBox b) {
        if (!lvl.isLoaded(new BlockPos(b.minX(), b.minY(), b.minZ())) || !lvl.isLoaded(new BlockPos(b.maxX(), b.maxY(), b.maxZ()))) return -1;
        int eyes = 0;
        for (BlockPos q : BlockPos.betweenClosed(b.minX(), b.minY(), b.minZ(), b.maxX(), b.maxY(), b.maxZ())) {
            BlockState s = lvl.getBlockState(q);
            if (s.is(Blocks.END_PORTAL_FRAME) && s.getValue(EndPortalFrameBlock.HAS_EYE)) eyes++;
        }
        return Math.min(MissionMath.FRAMES, eyes);
    }

    private static int eyesHeld(Inventory inv) {
        int n = 0;
        for (int i = 0; i < inv.getContainerSize(); i++) if (inv.getItem(i).is(Items.ENDER_EYE)) n += inv.getItem(i).getCount();
        return n;
    }
}
