package com.chunkchange.rng;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;

/**
 * Pure RNG state machine, driven by server ticks (20/s). No Minecraft classes.
 *
 *   IDLE -> SPINNING (spinSeconds) -> REVEAL (revealSeconds) -> next spin or IDLE
 *
 * Guarantees (unit-tested):
 *  - the winner is chosen BEFORE the animation starts and is written into the reel at the stop cell,
 *    so the reel always stops on exactly the outcome that will run;
 *  - the effect fires exactly once per real spin, at fireDelaySeconds into the reveal;
 *  - previews never fire; stop() cancels the current spin without firing and empties the queue;
 *  - the queue is bounded; overflow is counted, never silently swapped for another result.
 */
public final class RngEngine {

    public enum Phase { IDLE, SPINNING, REVEAL }

    /** att = gift attribution id ("" when none): carried to the effect so the right viewer is credited. */
    public record Request(String viewer, String source, boolean preview, String forcedOutcomeId, String att) {
        public Request(String viewer, String source, boolean preview, String forcedOutcomeId) {
            this(viewer, source, preview, forcedOutcomeId, "");
        }
    }

    /** A spin that has been decided. reel[stopIndex] == winnerIndex (index into outcomes). */
    public record Spin(long id, String viewer, String source, boolean preview, List<RngConfig.Outcome> outcomes,
                       int winnerIndex, int[] reel, int stopIndex, double chance, int spinTicks, int revealTicks,
                       int fireTick, String att) {
        public RngConfig.Outcome winner() { return outcomes.get(winnerIndex); }
    }

    /** What the caller must do this tick. */
    public interface Listener {
        void onSpinStart(Spin spin);                 // send the overlay to clients
        void onFire(Spin spin);                      // run the winning event (real spins only)
        void onSpinEnd(Spin spin);                   // overlay finished
        void onDropped(Request r, String reason);    // queue full / disabled / cooldown
    }

    private final ArrayDeque<Request> queue = new ArrayDeque<>();
    private final Map<String, Long> viewerReadyAt = new HashMap<>();
    private Phase phase = Phase.IDLE;
    private Spin current;
    private int age;
    private boolean fired;
    private long nextId = 1;
    private long tick = 0;
    private long nextStartTick = 0;
    private long spins = 0, fires = 0, dropped = 0;
    private final Random rnd;

    public RngEngine(Random rnd) { this.rnd = rnd; }

    /** Add a spin request. @return null if queued, else the reason it was refused. */
    public String request(Request r, RngConfig cfg, Listener l) {
        String why = null;
        if (!cfg.enabled && !r.preview()) why = "RNG is disabled";
        else if (cfg.totalWeight() <= 0) why = "no enabled outcomes";
        else if (queue.size() >= cfg.queueCapacity) why = "spin queue full (" + cfg.queueCapacity + ")";
        else if (!r.preview() && cfg.perViewerCooldownSeconds > 0 && r.viewer() != null) {
            Long ready = viewerReadyAt.get(r.viewer().toLowerCase(Locale.ROOT));
            if (ready != null && ready > tick) why = r.viewer() + " is on RNG cooldown";
        }
        if (why != null) {
            dropped++;
            l.onDropped(r, why);
            return why;
        }
        if (!r.preview() && cfg.perViewerCooldownSeconds > 0 && r.viewer() != null) {
            viewerReadyAt.put(r.viewer().toLowerCase(Locale.ROOT), tick + Math.round(cfg.perViewerCooldownSeconds * 20));
        }
        queue.add(r);
        return null;
    }

    /** Emergency stop: cancel the current spin WITHOUT firing and clear the queue. @return true if anything was active. */
    public boolean stop(Listener l) {
        boolean any = phase != Phase.IDLE || !queue.isEmpty();
        queue.clear();
        if (current != null) {
            Spin s = current;
            current = null;
            phase = Phase.IDLE;
            l.onSpinEnd(s);
        }
        phase = Phase.IDLE;
        return any;
    }

    /** Weighted pick over enabled outcomes. Exposed for tests. */
    public static int pick(List<RngConfig.Outcome> enabled, Random rnd) {
        double total = 0;
        for (RngConfig.Outcome o : enabled) total += o.weight;
        double x = rnd.nextDouble() * total;
        for (int i = 0; i < enabled.size(); i++) {
            x -= enabled.get(i).weight;
            if (x < 0) return i;
        }
        return enabled.size() - 1;
    }

    /** Decide a spin now (winner first, then a reel that stops on it). */
    Spin decide(Request r, RngConfig cfg) {
        List<RngConfig.Outcome> list = cfg.enabledOutcomes();
        int winner = -1;
        if (r.forcedOutcomeId() != null) {
            for (int i = 0; i < list.size(); i++) if (list.get(i).id.equalsIgnoreCase(r.forcedOutcomeId())) winner = i;
            if (winner < 0) {   // forced outcome may be disabled: show it anyway in a preview
                RngConfig.Outcome f = cfg.find(r.forcedOutcomeId());
                if (f != null) { list = new ArrayList<>(list); list.add(f); winner = list.size() - 1; }
            }
        }
        if (winner < 0) winner = pick(list, rnd);
        int len = (int) Math.round(cfg.reelLength * Math.max(0.3, cfg.style.speed));
        len = Math.max(len, cfg.style.visibleCells + 10);
        int[] reel = new int[len];
        for (int i = 0; i < len; i++) {
            int k = rnd.nextInt(list.size());
            if (list.size() > 2 && i > 0 && k == reel[i - 1]) k = (k + 1) % list.size();   // no identical neighbours
            reel[i] = k;
        }
        int stop = len - 1 - cfg.style.visibleCells / 2;   // cells keep coming after the stop
        reel[stop] = winner;
        int spinTicks = (int) Math.round(cfg.spinSeconds * 20);
        String tier = cfg.rarityOf(list.get(winner));
        boolean big = tier.equals("LEGENDARY") || tier.equals("MYTHIC");
        int revealTicks = (int) Math.round((cfg.revealSeconds + (big && cfg.style.rareEffects ? cfg.rareRevealExtraSeconds : 0)) * 20);
        int fireTick = spinTicks + (int) Math.round(cfg.fireDelaySeconds * 20);
        double chance = cfg.probability(list.get(winner));
        return new Spin(nextId++, r.viewer() == null ? "" : r.viewer(), r.source(), r.preview(), List.copyOf(list),
                winner, reel, stop, chance, spinTicks, revealTicks, fireTick, r.att() == null ? "" : r.att());
    }

    /** Advance one server tick. */
    public void tick(RngConfig cfg, Listener l) {
        tick++;
        if (phase == Phase.IDLE) {
            if (queue.isEmpty() || tick < nextStartTick) return;
            Request r = queue.poll();
            if (!cfg.enabled && !r.preview()) { dropped++; l.onDropped(r, "RNG is disabled"); return; }
            if (cfg.totalWeight() <= 0) { dropped++; l.onDropped(r, "no enabled outcomes"); return; }
            current = decide(r, cfg);
            phase = Phase.SPINNING;
            age = 0;
            fired = false;
            spins++;
            nextStartTick = tick + Math.round(cfg.cooldownSeconds * 20);
            l.onSpinStart(current);
            return;
        }
        age++;
        if (phase == Phase.SPINNING && age >= current.spinTicks()) phase = Phase.REVEAL;
        if (phase == Phase.REVEAL && !fired && age >= current.fireTick()) {
            fired = true;
            if (!current.preview()) {
                fires++;
                l.onFire(current);
            }
        }
        if (phase == Phase.REVEAL && age >= current.spinTicks() + current.revealTicks()) {
            if (!fired) {   // fireDelay == reveal: make sure it still fires once
                fired = true;
                if (!current.preview()) { fires++; l.onFire(current); }
            }
            Spin done = current;
            current = null;
            phase = Phase.IDLE;
            nextStartTick = Math.max(nextStartTick, tick + 4);   // short gap so overlays don't merge
            l.onSpinEnd(done);
        }
    }

    public Phase phase() { return phase; }
    public Spin current() { return current; }
    public int queued() { return queue.size(); }
    public long spins() { return spins; }
    public long fires() { return fires; }
    public long dropped() { return dropped; }
    public int age() { return age; }
}
