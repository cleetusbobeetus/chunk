package com.chunkchange.phone;

/**
 * Pure placement maths for the held phone (no Minecraft classes, unit-tested).
 * The phone sits below the crosshair, above hearts/hunger/hotbar, inside the centred 9:16 stream crop.
 */
public final class PhoneLayout {
    public static final int LW = 120, LH = 200;          // local phone units
    public static final float HUD_BOTTOM = 54f;           // hotbar + hearts/hunger/armour rows (gui px)
    public static final float CROSSHAIR_GAP = 14f;        // free space under the crosshair (gui px)

    private PhoneLayout() {}

    /** @return {centreX, centreY, scale (gui px per local unit), rotation (radians)} */
    public static float[] pose(int gw, int gh, float raised, float shown, float offX, float offY,
                               float scaleMul, float rotDeg) {
        return pose(gw, gh, raised, shown, offX, offY, scaleMul, rotDeg, 1);
    }

    /** @param side +1 = right hand, -1 = left/offhand (mirrored offset and tilt; lowered rests further out). */
    public static float[] pose(int gw, int gh, float raised, float shown, float offX, float offY,
                               float scaleMul, float rotDeg, int side) {
        return pose(gw, gh, raised, shown, offX, offY, scaleMul, rotDeg, side, new float[4]);
    }

    /** Allocation-free variant: writes {cx, cy, scale, rot} into {@code out}. */
    public static float[] pose(int gw, int gh, float raised, float shown, float offX, float offY,
                               float scaleMul, float rotDeg, int side, float[] out) {
        double rot = Math.toRadians(rotDeg * side * (1f + 1.5f * (1f - raised)));
        float c = (float) Math.abs(Math.cos(rot)), s = (float) Math.abs(Math.sin(rot));
        float lwr = LW * c + LH * s, lhr = LH * c + LW * s;   // rotated bounding box in local units
        float cropW = Math.min(gw, gh * 9f / 16f);
        float top = gh / 2f + CROSSHAIR_GAP, bottom = gh - HUD_BOTTOM;
        float availH = Math.max(40f, bottom - top);
        float fit = Math.min(availH / lhr, cropW * 0.84f / lwr);
        float sc = fit * Math.max(0.5f, Math.min(1f, scaleMul)) * (0.78f + 0.22f * raised);
        float halfW = sc * lwr / 2f, halfH = sc * lhr / 2f;
        float cy = bottom - halfH - Math.max(0f, (availH - fit * lhr) / 2f);
        cy = Math.max(top + halfH, Math.min(bottom - halfH, cy));
        cy += offY * gh;                                           // up/down arrows: the arm and phone move freely
        cy += (1f - shown) * gh * 0.75f;                           // pull-out / put-away slide
        float minX = gw / 2f - cropW / 2f + halfW + 2f, maxX = gw / 2f + cropW / 2f - halfW - 2f;
        float cx = gw / 2f + side * (offX * gh + (1f - raised) * 0.10f * gh);
        cx = minX > maxX ? gw / 2f : Math.max(minX, Math.min(maxX, cx));
        out[0] = cx; out[1] = cy; out[2] = sc; out[3] = (float) rot;
        return out;
    }

    /** Screen-space corners {x0,y0,x1,y1,...} of the phone body for a pose. */
    public static float[] corners(float[] p) {
        float[] out = new float[8];
        float[][] loc = {{-LW / 2f, -LH / 2f}, {LW / 2f, -LH / 2f}, {LW / 2f, LH / 2f}, {-LW / 2f, LH / 2f}};
        float c = (float) Math.cos(p[3]), s = (float) Math.sin(p[3]);
        for (int i = 0; i < 4; i++) {
            float x = loc[i][0] * p[2], y = loc[i][1] * p[2];
            out[i * 2] = p[0] + x * c - y * s;
            out[i * 2 + 1] = p[1] + x * s + y * c;
        }
        return out;
    }
}
