package com.chunkchange.game;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Deaths, survival streaks and survived-disaster challenges per player. Pure Java; saved as JSON. */
public final class SurvivalStats {

    public static final class Player {
        public String name = "";
        public int deaths = 0;
        public long aliveSinceMs = -1;       // start of the current survival streak (-1 = unknown)
        public long bestStreakSeconds = 0;
        public int disastersSurvived = 0;
        public int challengesCompleted = 0;
        public transient boolean diedDuringDisaster = false;

        public long currentStreakSeconds(long nowMs) {
            return aliveSinceMs < 0 ? 0 : Math.max(0, (nowMs - aliveSinceMs) / 1000);
        }
    }

    public Map<String, Player> players = new LinkedHashMap<>();
    /** survive this many disasters in a row without dying = 1 challenge */
    public int challengeDisasters = 3;

    private Player get(String name, long nowMs) {
        String k = name.toLowerCase(Locale.ROOT);
        Player p = players.get(k);
        if (p == null) {
            p = new Player();
            p.name = name;
            p.aliveSinceMs = nowMs;
            players.put(k, p);
        }
        return p;
    }

    public void onJoin(String name, long nowMs) {
        Player p = get(name, nowMs);
        if (p.aliveSinceMs < 0) p.aliveSinceMs = nowMs;
    }

    public void onDeath(String name, long nowMs) {
        Player p = get(name, nowMs);
        p.bestStreakSeconds = Math.max(p.bestStreakSeconds, p.currentStreakSeconds(nowMs));
        p.deaths++;
        p.aliveSinceMs = nowMs;
        p.diedDuringDisaster = true;
        streakDisasters.put(name.toLowerCase(Locale.ROOT), 0);
    }

    private final transient Map<String, Integer> streakDisasters = new LinkedHashMap<>();

    public void onDisasterStart(List<String> online) {
        for (String n : online) get(n, System.currentTimeMillis()).diedDuringDisaster = false;
    }

    /** @return names who completed a challenge with this survival */
    public List<String> onDisasterEnd(List<String> online, long nowMs) {
        List<String> completed = new ArrayList<>();
        for (String n : online) {
            Player p = get(n, nowMs);
            if (p.diedDuringDisaster) continue;
            p.disastersSurvived++;
            String k = n.toLowerCase(Locale.ROOT);
            int s = streakDisasters.merge(k, 1, Integer::sum);
            if (s >= Math.max(1, challengeDisasters)) {
                p.challengesCompleted++;
                streakDisasters.put(k, 0);
                completed.add(p.name);
            }
        }
        return completed;
    }

    public Player view(String name) { return players.get(name.toLowerCase(Locale.ROOT)); }
}
