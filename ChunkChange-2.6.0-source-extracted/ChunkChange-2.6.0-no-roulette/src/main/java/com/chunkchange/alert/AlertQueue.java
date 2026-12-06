package com.chunkchange.alert;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/**
 * Display queue for username alerts (used by the client HUD; pure Java so it is unit-tested).
 *
 *  - Sequential: at most maxVisible alerts on screen; the rest wait, highest priority first, FIFO otherwise.
 *  - Grouping: the SAME sender doing the SAME action within the group window becomes one alert "x3".
 *    The group key always contains the sender, so a newer donor is never credited for an older event.
 *  - Never loses a name: every alert goes into the recent-gift feed first; if the waiting list is full the alert is
 *    only shown in the feed (counted), never silently dropped.
 *  - Adaptive duration: the busier the queue, the shorter each alert (down to minDisplay).
 */
public final class AlertQueue {

    public static final class Alert {
        public long id;                 // attribution id (or sample id)
        public String sender = "";
        public String eventId = "";
        public String text = "";
        public String sub = "";         // gift line
        public String style = "HOLO";
        public int color = 0x33E1FF;
        public int nameColor = 0xFFFFFF;
        public String icon = "minecraft:nether_star";
        public int priority = 1;
        public boolean failed;
        public boolean sample;          // dashboard/test preview: shown with a SAMPLE badge
        public int multiplier = 1;
        public long arrivedMs;
        public long shownAtMs = -1;
        public long endAtMs = -1;
        public long exitAtMs = -1;
        public long lastMergeMs;

        public String groupKey() {
            return sender.toLowerCase(java.util.Locale.ROOT) + "|" + eventId + "|" + failed + "|" + sample;
        }
    }

    public record FeedItem(long at, String sender, String text, String style, int color, boolean failed, int multiplier, boolean sample) {}

    public long displayMs = 4000, minDisplayMs = 1500, groupWindowMs = 4000, exitMs = 450;
    public int maxVisible = 2, maxPending = 40, feedMax = 50;

    private final ArrayList<Alert> pending = new ArrayList<>();
    private final ArrayList<Alert> visible = new ArrayList<>();
    private final ArrayList<Alert> exiting = new ArrayList<>();
    private final ArrayDeque<FeedItem> feed = new ArrayDeque<>();
    private long overflowed = 0, total = 0;

    /** Add an alert (already formatted). */
    public void add(Alert a, long now) {
        total++;
        a.arrivedMs = now;
        a.lastMergeMs = now;
        // 1) merge into a recent alert from the same sender for the same action
        if (groupWindowMs > 0) {
            Alert same = find(visible, a, now);
            if (same == null) same = find(pending, a, now);
            if (same != null) {
                same.multiplier += Math.max(1, a.multiplier);
                same.lastMergeMs = now;
                if (same.shownAtMs >= 0) same.endAtMs = Math.max(same.endAtMs, now + Math.min(displayMs, 2000));
                bumpFeed(same);
                return;
            }
        }
        // 2) always recorded in the feed
        feed.addFirst(new FeedItem(now, a.sender, a.text, a.style, a.color, a.failed, a.multiplier, a.sample));
        while (feed.size() > feedMax) feed.removeLast();
        // 3) waiting list (bounded)
        if (pending.size() >= maxPending) {
            overflowed++;
            return;
        }
        int i = 0;
        while (i < pending.size() && pending.get(i).priority >= a.priority) i++;
        pending.add(i, a);
    }

    private Alert find(List<Alert> list, Alert a, long now) {
        String k = a.groupKey();
        for (Alert x : list) {
            if (x.groupKey().equals(k) && now - x.lastMergeMs <= groupWindowMs) return x;
        }
        return null;
    }

    private void bumpFeed(Alert a) {
        Iterator<FeedItem> it = feed.iterator();
        List<FeedItem> rebuilt = new ArrayList<>();
        boolean done = false;
        while (it.hasNext()) {
            FeedItem f = it.next();
            if (!done && f.sender().equalsIgnoreCase(a.sender) && f.text().equals(a.text) && f.failed() == a.failed) {
                rebuilt.add(new FeedItem(f.at(), f.sender(), f.text(), f.style(), f.color(), f.failed(), a.multiplier, f.sample()));
                done = true;
            } else rebuilt.add(f);
        }
        feed.clear();
        feed.addAll(rebuilt);
    }

    /** Current display time for the next alert, shortened when the queue is busy. */
    public long effectiveDisplayMs() {
        double load = Math.min(1.0, pending.size() / 10.0);
        return Math.max(minDisplayMs, Math.round(displayMs - (displayMs - minDisplayMs) * load));
    }

    /** Advance time: expire finished alerts, start waiting ones. */
    public void tick(long now) {
        for (Iterator<Alert> it = visible.iterator(); it.hasNext(); ) {
            Alert a = it.next();
            if (now >= a.endAtMs) {
                it.remove();
                a.exitAtMs = now;
                exiting.add(a);
            }
        }
        exiting.removeIf(a -> now - a.exitAtMs > exitMs);
        while (visible.size() < maxVisible && !pending.isEmpty()) {
            Alert a = pending.remove(0);
            a.shownAtMs = now;
            a.endAtMs = now + effectiveDisplayMs();
            visible.add(a);
        }
    }

    public void clear() {
        pending.clear();
        visible.clear();
        exiting.clear();
    }

    public List<Alert> visible() { return visible; }
    public List<Alert> exiting() { return exiting; }
    public int pendingCount() { return pending.size(); }
    public long overflowed() { return overflowed; }
    public long total() { return total; }

    public List<FeedItem> feed(int n) {
        List<FeedItem> out = new ArrayList<>();
        for (FeedItem f : feed) {
            if (out.size() >= n) break;
            out.add(f);
        }
        return out;
    }

    public List<Alert> pendingSnapshot() { return new ArrayList<>(pending); }
}
