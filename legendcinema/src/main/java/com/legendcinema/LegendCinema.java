package com.legendcinema;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.phys.Vec3;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * The server's half: one movie at a time per player, the rest wait their turn. While a movie plays the player cannot be
 * hurt; nothing else about them changes (no game mode, no teleport), so there is nothing to put back if they quit.
 * The movie's effect (the kit, the End, the bomb) happens on its cue, and it always happens: also if they leave early.
 */
public final class LegendCinema implements ModInitializer {
    public static final String ID = "legendcinema";
    public static final Logger LOG = LoggerFactory.getLogger("LegendCinema");

    /** One gift's movie. */
    public static final class Show {
        final Score.Movie movie; final String viewer; final Vec3 at; final int radius; final Runnable cue; final boolean gift;
        private long started = -1; private boolean cued, over;
        Show(Score.Movie m, String viewer, Vec3 at, int radius, Runnable cue, boolean gift) { this.movie = m; this.viewer = viewer; this.at = at; this.radius = radius; this.cue = cue; this.gift = gift; }
        /** Ticks since it began, or -1 while it waits for another movie to end. */
        public long age() { return started < 0 ? -1 : now - started; }
        public boolean over() { return over; }
        private void fire() { if (cued) return; cued = true; if (cue != null) try { cue.run(); } catch (Exception e) { LOG.error("[LegendCinema] the {} cue failed", movie.id, e); } }
    }
    private static final int REST = 8;                 // ticks between two movies
    private static final int QUICK_WITHIN = 20 * 90;   // a second one this soon after the last is short
    private static final Map<UUID, Deque<Show>> QUEUES = new HashMap<>();
    private static final Map<String, Long> LAST = new HashMap<>();
    private static MinecraftServer server;
    private static long now, pausedUntil;

    @Override
    public void onInitialize() {
        Net.register();
        ServerLifecycleEvents.SERVER_STARTED.register(s -> { server = s; now = 0; pausedUntil = 0; QUEUES.clear(); LAST.clear(); });
        ServerLifecycleEvents.SERVER_STOPPING.register(s -> { new ArrayList<>(QUEUES.keySet()).forEach(LegendCinema::finishNow); server = null; });
        ServerTickEvents.END_SERVER_TICK.register(s -> tick());
        ServerPlayConnectionEvents.DISCONNECT.register((h, s) -> finishNow(h.player.getUUID()));
        ServerLivingEntityEvents.ALLOW_DAMAGE.register((e, src, amount) -> !(e instanceof ServerPlayer p) || !watching(p) || src.is(DamageTypeTags.BYPASSES_INVULNERABILITY));
        CommandRegistrationCallback.EVENT.register((d, reg, env) -> d.register(Commands.literal("cinema").requires(c -> c.hasPermission(2))
                .then(Commands.literal("stop").executes(c -> { int n = stopAll(); c.getSource().sendSuccess(() -> Component.literal(n + " movie(s) stopped"), false); return n; }))
                .then(preview("nuke")).then(preview("nuke_quick")).then(preview("god_kit")).then(preview("santa")).then(preview("santa_hop")).then(preview("elf")).then(preview("moon")).then(preview("moon_quick")).then(preview("elf_nuke")).then(preview("elf_nuke_quick")).then(preview("gold")).then(preview("gold_quick")).then(preview("elf_zip")).then(preview("dragon")).then(preview("jail")).then(preview("nether"))
                .then(Commands.literal("next").then(ride("hop")).then(ride("short")).then(nuke("moon")).then(nuke("classic")).then(nuke("elf_nuke")).then(nuke("gold")).then(clear("elf")).then(clear("elf_zip")).then(clear("dragon")))));
        LOG.info("[LegendCinema] ready");
    }
    private static com.mojang.brigadier.builder.LiteralArgumentBuilder<net.minecraft.commands.CommandSourceStack> preview(String id) {
        return Commands.literal(id).executes(c -> preview(c.getSource().getPlayerOrException(), id)).then(Commands.argument("player", EntityArgument.player()).executes(c -> preview(EntityArgument.getPlayer(c, "player"), id)));
    }
    /** Which movie of a gift comes next: any of them, but never the one this player saw last. */
    private static String pick(ServerPlayer p, String gift, String... of) { String last = SHOWN.get(p.getUUID() + gift); List<String> l = new ArrayList<>(List.of(of)); if (l.size() > 1) l.remove(last); String s = l.get(java.util.concurrent.ThreadLocalRandom.current().nextInt(l.size())); SHOWN.put(p.getUUID() + gift, s); return s; }
    private static final Map<String, String> SHOWN = new HashMap<>();
    /** The next Clear Inventory is that one, once (/cinema next). Empty: nobody knows which. */
    private static String nextClear = "";
    private static com.mojang.brigadier.builder.LiteralArgumentBuilder<net.minecraft.commands.CommandSourceStack> clear(String which) { return Commands.literal(which).executes(c -> { nextClear = which; c.getSource().sendSuccess(() -> Component.literal("the next Clear Inventory: " + which), false); return 1; }); }
    /** "moon", "classic", "elf_nuke" or "gold": the next nuke is that one, once (/cinema next). Empty: nobody knows which. */
    private static String nextNuke = "";
    private static com.mojang.brigadier.builder.LiteralArgumentBuilder<net.minecraft.commands.CommandSourceStack> nuke(String which) { return Commands.literal(which).executes(c -> { nextNuke = which; c.getSource().sendSuccess(() -> Component.literal("the next nuke: " + which), false); return 1; }); }
    /** "hop" or "short": the next ride to the End is that one, once (/cinema next). Empty: nobody knows which. */
    private static String nextRide = "";
    private static com.mojang.brigadier.builder.LiteralArgumentBuilder<net.minecraft.commands.CommandSourceStack> ride(String which) { return Commands.literal(which).executes(c -> { nextRide = which; c.getSource().sendSuccess(() -> Component.literal("the next ride to the End: " + which), false); return 1; }); }
    /** Only the pictures: no kit, no bomb, no End. */
    private static int preview(ServerPlayer p, String id) { return play(p, Score.Movie.of(id), "PREVIEW", p.position(), 20, null, false) == null ? 0 : 1; }

    // ------------------------------------------------------------------ for the games

    /** Whether this player's game has the movies (their client has this mod). */
    public static boolean canWatch(ServerPlayer p) { return p != null && p.connection != null && ServerPlayNetworking.canSend(p, Net.Play.TYPE); }

    /** Whether everybody near a spot has them (then the old particles can be left out). */
    public static boolean allCanWatch(ServerLevel l, Vec3 c, double radius) { for (ServerPlayer p : l.players()) if (p.position().distanceTo(c) < radius && !canWatch(p)) return false; return true; }

    /** True while a movie plays or waits for this player. */
    public static boolean busy(ServerPlayer p) { Deque<Show> q = QUEUES.get(p.getUUID()); return q != null && !q.isEmpty(); }
    /** True while this movie plays or waits for them and its effect has not happened yet. */
    public static boolean coming(ServerPlayer p, String id) { Deque<Show> q = QUEUES.get(p.getUUID()); if (q != null) for (Show s : q) if (!s.cued && s.movie.id.equals(id)) return true; return false; }
    public static boolean watching(ServerPlayer p) { Deque<Show> q = QUEUES.get(p.getUUID()); return q != null && !q.isEmpty() && q.peek().started >= 0; }

    /** True while anybody watches: a game can hold what would be unfair meanwhile (One Block's crumbling island). */
    public static boolean anyoneWatching() { for (Deque<Show> q : QUEUES.values()) if (!q.isEmpty() && q.peek().started >= 0) return true; return false; }

    /** True when the same movie ended so recently that this one should be short (or skipped). */
    public static boolean seenLately(ServerPlayer p, String kind) { Long t = LAST.get(p.getUUID() + kind); return t != null && now - t < QUICK_WITHIN; }

    private static boolean wearsKit(ServerPlayer p) { return p.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.CHEST).is(net.minecraft.world.item.Items.NETHERITE_CHESTPLATE); }
    /** The suit-up. The kit is handed over on the white flash. @return false if the caller should give it now */
    public static boolean godKit(ServerPlayer p, String viewer, Runnable give) {
        if (!canWatch(p) || p.isDeadOrDying() || wearsKit(p) && seenLately(p, "god_kit") || queued(p, Score.Movie.GOD_KIT)) return false;
        return play(p, Score.Movie.GOD_KIT, viewer, p.position(), 0, give, true) != null;
    }
    /** Clear Inventory, one of three and nobody knows which: the elf who takes it off them piece by piece, the little thief who is gone in three seconds, or the dragon. Everything is gone on the cue. @return false if the caller should clear it now */
    public static boolean clearInventory(ServerPlayer p, String viewer, Runnable clear) {
        if (!canWatch(p) || p.isDeadOrDying() || queued(p, Score.Movie.ELF) || queued(p, Score.Movie.ELF_ZIP) || queued(p, Score.Movie.DRAGON)) return false;
        boolean all = ServerPlayNetworking.canSend(p, Net.Little.TYPE); String which = !all ? "elf" : nextClear.isEmpty() ? pick(p, "clear", "elf", "elf_zip", "dragon") : nextClear; nextClear = "";
        return play(p, Score.Movie.of(which), viewer, p.position(), 0, clear, true) != null;
    }
    /** Santa's ride: the one with the host or the hop with Jenny, and nobody knows which. The player is moved under the last shot, so the loading screen is never seen. @return false if the caller should move them now */
    public static boolean santa(ServerPlayer p, String viewer, Runnable arrive) {
        if (!canWatch(p) || p.isDeadOrDying() || queued(p, Score.Movie.SANTA) || queued(p, Score.Movie.SANTA_HOP)) return false;
        boolean hop = nextRide.isEmpty() ? java.util.concurrent.ThreadLocalRandom.current().nextBoolean() : nextRide.equals("hop"); nextRide = "";
        return play(p, hop ? Score.Movie.SANTA_HOP : Score.Movie.SANTA, viewer, p.position(), 1, arrive, true) != null;
    }
    private static boolean knowsNaughty(ServerPlayer p) { return canWatch(p) && ServerPlayNetworking.canSend(p, Net.Naughty.TYPE); }
    /** The arrest. The real jail is built on the cue, round wherever they stand. @return false if the caller should build it now */
    public static boolean jail(ServerPlayer p, String viewer, Runnable lock) {
        if (!knowsNaughty(p) || p.isDeadOrDying() || queued(p, Score.Movie.JAIL)) return false;
        return play(p, Score.Movie.JAIL, viewer, p.position(), 0, lock, true) != null;
    }
    /** Santa's trapdoor to the Nether. The player is moved under the last shot. @return false if the caller should move them now */
    public static boolean nether(ServerPlayer p, String viewer, Runnable arrive) {
        if (!knowsNaughty(p) || p.isDeadOrDying() || queued(p, Score.Movie.NETHER)) return false;
        return play(p, Score.Movie.NETHER, viewer, p.position(), 1, arrive, true) != null;
    }
    /** The nuke: one of four, and nobody knows which: the host's show, TO THE MOON, the angry elf or the angry leprechaun. The caller follows {@link Show#age()} and does the damage itself at {@link #impactTick}. */
    public static Show nuke(ServerPlayer p, String viewer, Vec3 target, int radius) {
        if (!canWatch(p) || p.isDeadOrDying()) return null;
        List<String> can = new ArrayList<>(List.of("classic")); if (ServerPlayNetworking.canSend(p, Net.Storm.TYPE)) can.add("moon"); if (ServerPlayNetworking.canSend(p, Net.Little.TYPE)) { can.add("elf_nuke"); can.add("gold"); }      // an older game does not know them yet
        String which = can.contains(nextNuke) ? nextNuke : pick(p, "nuke", can.toArray(String[]::new)), id = which.equals("classic") ? "nuke" : which; nextNuke = "";
        return play(p, Score.Movie.of(seenLately(p, id) ? id + "_quick" : id), viewer, target, radius, null, false);
    }
    public static int impactTick(Show s) { return Score.ticks(s.movie.cue); }
    /** The nuke landed: ends its movie (the player can be hurt from now on) and shows the blast to everyone near. */
    public static void blast(Show s, ServerLevel level, Vec3 c, int radius, double reach) {
        if (s != null) s.over = true;
        for (Deque<Show> q : QUEUES.values()) if (q.peek() == s && s != null) { q.poll(); mark(q, s); break; }
        for (ServerPlayer p : level.players()) if (p.position().distanceTo(c) < reach && canWatch(p)) ServerPlayNetworking.send(p, new Net.Blast(c.x, c.y, c.z, radius));
    }
    /** Takes one show away (a cancelled nuke) without its effect. */
    public static void cancel(Show s) {
        if (s == null || s.over) return;
        s.over = true;
        QUEUES.forEach((id, q) -> { boolean head = q.peek() == s; if (q.remove(s) && head && s.started >= 0) tell(id); });
    }
    /** Ends every movie; gifts that were waiting are still given. */
    public static int stopAll() { int n = 0; for (UUID id : new ArrayList<>(QUEUES.keySet())) { n += QUEUES.get(id).size(); finishNow(id); } return n; }

    // ------------------------------------------------------------------ inside

    private static boolean queued(ServerPlayer p, Score.Movie m) { Deque<Show> q = QUEUES.get(p.getUUID()); if (q != null) for (Show s : q) if (s.movie == m) return true; return false; }
    private static Show play(ServerPlayer p, Score.Movie m, String viewer, Vec3 at, int radius, Runnable cue, boolean gift) {
        if (m == null || !canWatch(p)) return null;
        String v = viewer == null || viewer.isBlank() ? "A VIEWER" : viewer.length() > 40 ? viewer.substring(0, 40) : viewer;
        Show s = new Show(m, v, at, radius, cue, gift);
        QUEUES.computeIfAbsent(p.getUUID(), k -> new ArrayDeque<>()).add(s);
        return s;
    }
    private static void mark(Deque<Show> q, Show s) { QUEUES.forEach((id, x) -> { if (x == q) LAST.put(id + s.movie.kind(), now); }); }
    private static void tell(UUID id) { ServerPlayer p = server == null ? null : server.getPlayerList().getPlayer(id); if (canWatch(p)) ServerPlayNetworking.send(p, new Net.Stop()); }

    private static void tick() {
        now++;
        if (now < pausedUntil) return;
        for (UUID id : new ArrayList<>(QUEUES.keySet())) {
            Deque<Show> q = QUEUES.get(id); Show s = q.peek(); ServerPlayer p = server.getPlayerList().getPlayer(id);
            if (s == null || p == null) { QUEUES.remove(id); continue; }
            if (s.started < 0) {
                if (p.isDeadOrDying() || now < LAST.getOrDefault(id + "end", -1L)) continue;
                s.started = now; p.stopUsingItem(); p.closeContainer();
                Vec3 at = s.at;
                ServerPlayNetworking.send(p, new Net.Play(s.movie.id, s.viewer, at.x, at.y, at.z, s.radius));
                continue;
            }
            p.setAirSupply(p.getMaxAirSupply()); p.clearFire(); p.resetFallDistance();
            long age = s.age();
            if (age >= Score.ticks(s.movie.cue)) s.fire();
            // a nuke is ended by its blast; if its owner never sends one, it ends by itself
            if (age >= Score.ticks(s.movie.beats) + (s.cue == null && s.radius > 0 ? 40 : 0)) { s.over = true; if (q.peek() == s) q.poll(); mark(q, s); LAST.put(id + "end", now + REST); }
        }
    }
    /** The player leaves or the server stops: what they were given is still theirs. */
    private static void finishNow(UUID id) {
        Deque<Show> q = QUEUES.remove(id); if (q == null) return;
        tell(id);
        for (Show s : q) { s.over = true; s.fire(); }
    }
    static void freshRun() {
        for (UUID id : new ArrayList<>(QUEUES.keySet())) {
            Deque<Show> q = QUEUES.get(id), keep = new ArrayDeque<>(); boolean on = q.peek() != null && q.peek().started >= 0;
            for (Show s : q) { s.over = true; if (s.gift && !s.cued) keep.add(new Show(s.movie, s.viewer, s.at, s.radius, s.cue, true)); }
            if (on) tell(id);
            if (keep.isEmpty()) QUEUES.remove(id); else QUEUES.put(id, keep);
        }
        pausedUntil = now + 60;     // the new world is on screen first
    }
    public static List<String> status() { List<String> l = new ArrayList<>(); QUEUES.forEach((id, q) -> q.forEach(s -> l.add(s.movie.id + " age " + s.age()))); return l; }
}
