package com.chunkchange.game;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Predicate;

/**
 * Bounded, rate-limited event queue.
 *
 *  - {@link #submit} is thread-safe (dashboard thread, commands) and never blocks.
 *    The lock-free inbox is capped; overflow is dropped and counted.
 *  - Everything else runs on the server thread: {@link #poll} moves inbox items into a bounded pending list
 *    and returns the requests allowed to execute this tick (global per-second budget, per-event min interval,
 *    delayed requests, and a caller-supplied "can start now" check, e.g. one disaster at a time).
 *  - Pure Java, driven by a tick counter, so it is unit- and load-tested.
 */
public final class EventQueue {

    /**
     * @param priority used for effects that viewers already SAW decided (RNG): never dropped by cooldowns,
     *                 the global rate limit or expiry. It still waits for the canStart gate (one disaster at a time).
     */
    public record Request(String eventId, Map<String, String> params, String source, String user,
                          long notBeforeTick, boolean priority) {
        public Request {
            params = params == null ? Map.of() : Map.copyOf(params);
            source = source == null ? "?" : source;
            user = user == null ? "" : user;
        }
        public Request(String eventId, Map<String, String> params, String source, String user, long notBeforeTick) {
            this(eventId, params, source, user, notBeforeTick, false);
        }
        public Request(String eventId, Map<String, String> params, String source, String user) {
            this(eventId, params, source, user, 0, false);
        }
    }

    public enum Drop { INBOX_FULL, PENDING_FULL, COOLDOWN, EXPIRED, RATE }

    public interface Limits {
        int inboxCapacity();
        int pendingCapacity();
        int maxPerTick();
        double maxPerSecond();
        /** minimum ticks between two runs of the same event (0 = none) */
        int minIntervalTicks(String eventId);
        /** pending requests older than this are dropped (0 = never) */
        int maxWaitTicks();
        /**
         * A request a viewer paid for: it waits its turn however long that takes and is never dropped for age or a
         * full pending list (perf audit 2026-12-19: gifts queued during a pause or on the death screen expired
         * silently). It still keeps the rate limit and any cooldown the streamer set.
         */
        default boolean keep(Request r) { return false; }
    }

    private final ConcurrentLinkedQueue<Request> inbox = new ConcurrentLinkedQueue<>();
    private final AtomicInteger inboxSize = new AtomicInteger();
    private final AtomicLong submitted = new AtomicLong();
    private final AtomicLong droppedInbox = new AtomicLong();

    // ---- server-thread state ----
    private final ArrayDeque<Entry> pending = new ArrayDeque<>();
    private final Map<String, Long> lastRun = new HashMap<>();
    private final Map<Drop, Long> drops = new HashMap<>();
    private double tokens = 0;
    private long lastRefillTick = Long.MIN_VALUE;
    private long executed = 0;
    private volatile boolean paused = false;
    private final Limits limits;

    private record Entry(Request req, long enqueuedTick) {}

    public EventQueue(Limits limits) { this.limits = limits; }

    /** Thread-safe. @return false if dropped because the inbox is full. */
    public boolean submit(Request r) {
        submitted.incrementAndGet();
        // priority requests (bought nukes) are never refused at intake; the inbox drains every tick anyway
        if (inboxSize.incrementAndGet() > limits.inboxCapacity() && !r.priority()) {
            inboxSize.decrementAndGet();
            droppedInbox.incrementAndGet();
            return false;
        }
        inbox.add(r);
        return true;
    }

    /**
     * Server thread only: add a priority request straight to pending, bypassing the inbox and pending caps
     * (the RNG spin queue already bounds how many of these can exist).
     */
    public void addPriority(Request r, long tick) {
        pending.addFirst(new Entry(r, tick));
    }

    public void setPaused(boolean p) { paused = p; }
    public boolean isPaused() { return paused; }

    /** Emergency stop: forget everything waiting. */
    public void clear() {
        inbox.clear();
        inboxSize.set(0);
        pending.clear();
    }

    private void drop(Drop d) { drops.merge(d, 1L, Long::sum); }

    /**
     * Server thread. Returns requests that may execute now (in order).
     * @param canStart extra gate (e.g. disaster lock); a request that fails it simply waits.
     */
    public List<Request> poll(long tick, Predicate<Request> canStart) {
        // 1. inbox -> pending (bounded)
        Request r;
        while ((r = inbox.poll()) != null) {
            inboxSize.decrementAndGet();
            if (pending.size() >= limits.pendingCapacity() && !r.priority() && !limits.keep(r)) { drop(Drop.PENDING_FULL); continue; }
            pending.add(new Entry(r, tick));
        }
        if (paused || pending.isEmpty()) {
            refill(tick);
            return Collections.emptyList();
        }
        refill(tick);

        // 2. pick ready requests
        List<Request> out = new ArrayList<>();
        Iterator<Entry> it = pending.iterator();
        int max = limits.maxPerTick();
        while (it.hasNext() && out.size() < max) {
            Entry e = it.next();
            Request q = e.req();
            if (q.priority()) {
                if (q.notBeforeTick() > tick || !canStart.test(q)) continue;
                it.remove();
                lastRun.put(q.eventId(), tick);
                executed++;
                out.add(q);
                continue;
            }
            if (limits.maxWaitTicks() > 0 && tick - Math.max(e.enqueuedTick(), q.notBeforeTick()) > limits.maxWaitTicks()
                    && !limits.keep(q)) {
                it.remove();
                drop(Drop.EXPIRED);
                continue;
            }
            if (q.notBeforeTick() > tick) continue;               // scheduled for later
            int interval = limits.minIntervalTicks(q.eventId());
            Long last = lastRun.get(q.eventId());
            if (interval > 0 && last != null && tick - last < interval) {
                it.remove();                                      // spam during cooldown is dropped, not stockpiled
                drop(Drop.COOLDOWN);
                continue;
            }
            if (!canStart.test(q)) continue;                       // waits (e.g. another disaster running)
            if (tokens < 1) break;                                 // global rate limit: try again next tick
            tokens -= 1;
            it.remove();
            lastRun.put(q.eventId(), tick);
            executed++;
            out.add(q);
        }
        return out;
    }

    private void refill(long tick) {
        double perTick = Math.max(0.0001, limits.maxPerSecond()) / 20.0;
        double cap = Math.max(1, limits.maxPerSecond());
        if (lastRefillTick == Long.MIN_VALUE) { tokens = cap; lastRefillTick = tick; return; }
        long dt = Math.max(0, tick - lastRefillTick);
        tokens = Math.min(cap, tokens + dt * perTick);
        lastRefillTick = tick;
    }

    /** Upcoming (scheduled or waiting) requests, oldest first — for "upcoming threats" alerts. */
    public List<Request> pendingSnapshot(int max) {
        List<Request> out = new ArrayList<>();
        for (Entry e : pending) {
            if (out.size() >= max) break;
            out.add(e.req());
        }
        return out;
    }

    public int pendingSize() { return pending.size(); }
    public int inboxSize() { return Math.max(0, inboxSize.get()); }
    public long submittedCount() { return submitted.get(); }
    public long executedCount() { return executed; }
    public long dropped(Drop d) {
        if (d == Drop.INBOX_FULL) return droppedInbox.get();
        return drops.getOrDefault(d, 0L);
    }
    public long droppedTotal() {
        long t = droppedInbox.get();
        for (long v : drops.values()) t += v;
        return t;
    }
}
