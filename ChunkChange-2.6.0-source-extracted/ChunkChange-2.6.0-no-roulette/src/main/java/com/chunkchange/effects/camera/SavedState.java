package com.chunkchange.effects.camera;

/**
 * What a player had before the cinematic took over. Stored in config/chunkchange-effects/camera-state.json
 * before the camera is locked and deleted after a successful restore, so it survives a crash or kill and is
 * restored on the player's next join. Pure Java (unit-tested); same text format as NukeStrike 1.1.
 */
public record SavedState(String gameMode, String dimension, double x, double y, double z, float yaw, float pitch,
                         boolean mayFly, boolean flying) {

    private static final String VERSION = "v1";

    public String serialize() {
        return String.join(";", VERSION, gameMode, dimension, Double.toString(x), Double.toString(y),
                Double.toString(z), Float.toString(yaw), Float.toString(pitch),
                Boolean.toString(mayFly), Boolean.toString(flying));
    }

    /** @return the state, or null if the text is missing or corrupt. */
    public static SavedState parse(String s) {
        if (s == null) return null;
        String[] p = s.split(";", -1);
        if (p.length != 10 || !VERSION.equals(p[0]) || p[1].isEmpty() || p[2].isEmpty()) return null;
        try {
            double x = Double.parseDouble(p[3]), y = Double.parseDouble(p[4]), z = Double.parseDouble(p[5]);
            if (!Double.isFinite(x) || !Double.isFinite(y) || !Double.isFinite(z)) return null;
            return new SavedState(p[1], p[2], x, y, z, Float.parseFloat(p[6]), Float.parseFloat(p[7]),
                    Boolean.parseBoolean(p[8]), Boolean.parseBoolean(p[9]));
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
