package com.chunkchange.client;

import com.chunkchange.stronghold.MissionMath;
import com.chunkchange.stronghold.StrongholdMath;
import com.chunkchange.stronghold.StrongholdPayload;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * Top-centre objective tracker. Shows only what the server reports from real game state (MissionMath stages).
 * Text is rebuilt only when the rounded value changes; no per-frame allocations on the steady path.
 */
public final class StrongholdHud {
    private static final long DELTA_SAMPLE_MS = 3000, DELTA_SHOW_MS = 2500, POP_MS = 600;
    private static StrongholdPayload state = new StrongholdPayload(0, 0, 0, 0, 0, 0, 0);
    private static float shownAngle;
    private static long lastFrame, stageChangedAt;
    private static ItemStack eye;

    // journey progress + distance-change state
    private static double journeyStart = -1, sampleDist = -1;
    private static long sampleAt, deltaAt;
    private static String deltaText = "";
    private static int deltaColor;

    // cached strings
    private static long cachedMeters = Long.MIN_VALUE;
    private static String metersText = "";
    private static int cachedStage = -1, cachedA = Integer.MIN_VALUE, cachedB = Integer.MIN_VALUE;
    private static String title = "", detail = "";

    private StrongholdHud() {}

    public static int tikStatus() { return state.tik(); }

    public static void accept(StrongholdPayload p) {
        StrongholdPayload old = state;
        if (p.stage() != old.stage()) {
            if (p.stage() > old.stage() && old.stage() > 0 && p.stage() > MissionMath.LOCATE && ClientSettings.milestoneSounds()) {
                Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(
                        p.stage() == MissionMath.VICTORY ? SoundEvents.UI_TOAST_CHALLENGE_COMPLETE : SoundEvents.PLAYER_LEVELUP, 1.0f, 0.7f));
            }
            stageChangedAt = System.currentTimeMillis();
        }
        if (p.x() != old.x() || p.z() != old.z() || p.stage() != old.stage()) { journeyStart = -1; sampleDist = -1; deltaText = ""; }
        state = p;
    }

    public static void clear() { state = new StrongholdPayload(0, 0, 0, 0, 0, 0, 0); journeyStart = -1; sampleDist = -1; }

    private static volatile int[] lastRect;
    private static int boxW, boxH;

    private static int bossBars(Minecraft mc) {
        try {
            return ((com.chunkchange.mixin.client.BossHealthOverlayAccessor) mc.gui.getBossOverlay()).chunkchange$events().size();
        } catch (RuntimeException e) {
            return 0;
        }
    }

    /** The tracker's box on screen {x, y, w, h} this frame, or null when hidden: other overlays keep clear of it. */
    public static int[] lastRect() { return lastRect; }

    public static void render(GuiGraphics g, DeltaTracker delta) {
        lastRect = null;
        boxW = boxH = 0;
        int stage = state.stage();
        if (stage == MissionMath.HIDE) return;   // hidden: no work
        if (!ClientSettings.missionsEnabled() && stage > MissionMath.PORTAL_ROOM) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.options.hideGui) return;
        Font font = mc.font;
        long now = System.currentTimeMillis();
        boolean arrowStage = stage == MissionMath.LOCATE || stage == MissionMath.PORTAL_ROOM
                || stage == MissionMath.ACTIVATE || stage == MissionMath.ENTER_END;
        // End objectives: compact, normal HUD size, and below the dragon's boss bar (vanilla bar ends ~y=17)
        float scale = arrowStage ? ClientSettings.trackerScale() : 1f;
        float y = ClientSettings.trackerOffsetY();
        if (stage == MissionMath.CRYSTALS || stage == MissionMath.DRAGON) y = Math.max(y, 0) + 22;
        // Boss bars (nuke, Wither Storm, Black Hole, a wither...) are drawn at the top centre too: the tracker goes under
        // them, one 19-pixel row per bar, instead of covering them.
        int bars = bossBars(mc);
        if (bars > 0) y = Math.max(y, 3 + 19 * Math.min(bars, 4) + 2);
        if (ClientSettings.milestoneAnimations() && now - stageChangedAt < POP_MS) {   // milestone pop
            float k = (now - stageChangedAt) / (float) POP_MS;
            scale *= 1f + (arrowStage ? 0.18f : 0.08f) * (float) Math.sin(k * Math.PI);
        }
        g.pose().pushMatrix();
        g.pose().translate(g.guiWidth() / 2f, y);
        g.pose().scale(scale, scale);
        try {
            if (stage == MissionMath.LOCATE && state.a() == 0) panel(g, font, "Stronghold not located", null, 0xAAAAAA, -1f, false);
            else if (stage == MissionMath.PORTAL_ROOM && state.a() == 0) panel(g, font, "Explore the stronghold", "portal room not mapped", 0xFFE155, -1f, false);
            else if (arrowStage) tracker(g, font, mc, delta, now);
            else objective(g, font, now);
        } finally {
            g.pose().popMatrix();
        }
        if (boxW > 0) lastRect = new int[]{(int) Math.floor(g.guiWidth() / 2f - boxW * scale / 2f) - 2, (int) Math.floor(y),
                (int) Math.ceil(boxW * scale) + 4, (int) Math.ceil(boxH * scale) + 2};
    }

    /** Arrow + big distance (+ progress / vertical / eyes). Origin = top centre. */
    private static void tracker(GuiGraphics g, Font font, Minecraft mc, DeltaTracker delta, long now) {
        int stage = state.stage();
        float pt = delta.getGameTimeDeltaPartialTick(true);
        double px = mc.player.xo + (mc.player.getX() - mc.player.xo) * pt;
        double pz = mc.player.zo + (mc.player.getZ() - mc.player.zo) * pt;
        double tx = state.x() + 0.5, tz = state.z() + 0.5;
        double dist = StrongholdMath.distance(px, pz, tx, tz);
        float target = (float) StrongholdMath.relative(px, pz, mc.player.getViewYRot(pt), tx, tz);
        long nanos = System.nanoTime();
        float dt = lastFrame == 0 ? 1f : Math.min(0.25f, (nanos - lastFrame) / 1e9f);
        lastFrame = nanos;
        shownAngle = (float) StrongholdMath.wrap(shownAngle + StrongholdMath.wrap(target - shownAngle) * (1f - (float) Math.exp(-dt * 16f)));

        long m = Math.round(dist);
        if (m != cachedMeters) { cachedMeters = m; metersText = MissionMath.meters(m); }
        if (journeyStart < dist) journeyStart = dist;   // farthest point of this journey = 0 %
        if (sampleDist < 0 || now - sampleAt > DELTA_SAMPLE_MS) {
            if (sampleDist >= 0 && Math.abs(dist - sampleDist) >= 50) {
                deltaText = MissionMath.delta(dist - sampleDist);
                deltaColor = dist < sampleDist ? 0x7CFF8A : 0xFF7C7C;
                deltaAt = now;
            }
            sampleDist = dist; sampleAt = now;
        }
        int color = MissionMath.color(dist);

        String label;
        String sub = null;
        if (stage == MissionMath.LOCATE) label = dist < 150 ? "STRONGHOLD NEARBY" : "STRONGHOLD";
        else if (stage == MissionMath.PORTAL_ROOM) {
            label = "FIND THE PORTAL ROOM";
            int dy = state.y() - (int) Math.floor(mc.player.getY());
            sub = dy == 0 ? "same level" : (dy > 0 ? "↑ " + dy + "m up" : "↓ " + (-dy) + "m down");
        } else {
            refreshObjectiveText();
            label = title;
            sub = detail;
        }

        int bigW = font.width(metersText) * 2;
        int w = Math.max(150, 24 + 16 + 8 + bigW + 10);
        int h = 30 + (sub != null ? 10 : 0) + (ClientSettings.trackerProgressBar() && stage == MissionMath.LOCATE ? 4 : 0);
        int x0 = -w / 2;
        boxW = w; boxH = h;
        g.fill(x0, 0, x0 + w, h, 0x9C000000);
        g.fill(x0, 0, x0 + w, 1, 0x40FFFFFF);
        if (eye == null) eye = new ItemStack(Items.ENDER_EYE);
        g.renderItem(eye, x0 + 4, 7);

        // arrow
        float ax = x0 + 4 + 16 + 12, ay = 15;
        g.pose().pushMatrix();
        g.pose().translate(ax, ay);
        g.pose().rotate((float) Math.toRadians(shownAngle));
        int col = 0xFF000000 | color;
        for (int pass = 0; pass < 2; pass++) {
            int o = pass == 0 ? 1 : 0, c = pass == 0 ? 0x90000000 : col;
            for (int i = 0; i < 6; i++) g.fill(-i + o, -9 + i + o, i + 1 + o, -8 + i + o, c);   // head
            g.fill(-2 + o, -3 + o, 3 + o, 9 + o, c);                                             // shaft
        }
        g.fill(-1, -7, 0, -3, 0x60FFFFFF);   // highlight
        g.pose().popMatrix();

        // distance (biggest), label above it
        int tx0 = (int) ax + 13;
        g.drawString(font, label, tx0, 3, 0xFFB8C0D0, true);
        g.pose().pushMatrix();
        g.pose().translate(tx0, 12);
        g.pose().scale(2f, 2f);
        g.drawString(font, metersText, 0, 0, col, true);
        g.pose().popMatrix();
        if (!deltaText.isEmpty() && now - deltaAt < DELTA_SHOW_MS) {
            int a = (int) Math.max(0x20, 255 - (now - deltaAt) * 255 / DELTA_SHOW_MS);
            g.drawString(font, deltaText, tx0 + bigW + 4, 14, (a << 24) | deltaColor, true);
        }
        int yy = 30;
        if (sub != null) { g.drawString(font, sub, tx0, yy - 1, 0xFFDDE2EE, true); yy += 10; }
        if (ClientSettings.trackerProgressBar() && stage == MissionMath.LOCATE && journeyStart > 0) {
            float prog = (float) Math.max(0, Math.min(1, 1 - dist / journeyStart));
            g.fill(x0 + 4, yy, x0 + w - 4, yy + 2, 0x60FFFFFF);
            g.fill(x0 + 4, yy, x0 + 4 + Math.round((w - 8) * prog), yy + 2, col);
        }
    }

    /** Text-only stages: crystals, dragon, victory. */
    private static void objective(GuiGraphics g, Font font, long now) {
        refreshObjectiveText();
        int stage = state.stage();
        int color = stage == MissionMath.VICTORY ? 0xFFD34A : (stage == MissionMath.DRAGON ? 0xE070FF : 0xFFFFFF);
        float prog = stage == MissionMath.CRYSTALS && state.b() > 0 ? state.a() / (float) state.b() : -1f;
        compact(g, font, title, detail, color, prog, stage == MissionMath.VICTORY);
    }

    /** Small two-line objective card (1x title) so the boss bar and the arena stay visible. */
    private static void compact(GuiGraphics g, Font font, String head, String sub, int color, float progress, boolean shimmer) {
        int w = Math.max(font.width(head), sub == null ? 0 : font.width(sub)) + 12;
        int h = 12 + (sub != null ? 10 : 0) + (progress >= 0 ? 4 : 0);
        int x0 = -w / 2;
        boxW = w; boxH = h;
        g.fill(x0, 0, x0 + w, h, 0x80000000);
        int border = shimmer ? 0xFF000000 | MissionMath.lerp(0xFFD34A, 0xFFF6C8, (float) (0.5 + 0.5 * Math.sin(System.currentTimeMillis() / 180.0))) : 0x40FFFFFF;
        g.fill(x0, 0, x0 + w, 1, border);
        if (shimmer) { g.fill(x0, h - 1, x0 + w, h, border); g.fill(x0, 0, x0 + 1, h, border); g.fill(x0 + w - 1, 0, x0 + w, h, border); }
        g.drawString(font, head, -font.width(head) / 2, 3, 0xFF000000 | color, true);
        int yy = 13;
        if (sub != null) { g.drawString(font, sub, -font.width(sub) / 2, yy, 0xFFC8CEDA, true); yy += 10; }
        if (progress >= 0) {
            g.fill(x0 + 4, yy, x0 + w - 4, yy + 2, 0x60FFFFFF);
            g.fill(x0 + 4, yy, x0 + 4 + Math.round((w - 8) * progress), yy + 2, 0xFF000000 | color);
        }
    }

    private static void refreshObjectiveText() {
        StrongholdPayload s = state;
        if (s.stage() == cachedStage && s.a() == cachedA && s.b() == cachedB) return;
        cachedStage = s.stage(); cachedA = s.a(); cachedB = s.b();
        switch (s.stage()) {
            case MissionMath.ACTIVATE -> {
                int need = Math.max(0, MissionMath.FRAMES - s.a() - s.b());
                title = "ACTIVATE THE PORTAL";
                detail = "Eyes " + s.a() + "/12  ·  " + s.b() + " in inventory" + (need > 0 ? "  ·  need " + need + " more" : "");
            }
            case MissionMath.ENTER_END -> { title = "PORTAL ACTIVE"; detail = "Jump in to enter the End"; }
            case MissionMath.CRYSTALS -> { title = "DESTROY END CRYSTALS"; detail = s.a() + "/" + s.b() + " destroyed"; }
            case MissionMath.DRAGON -> { title = "DEFEAT THE ENDER DRAGON"; detail = "Final objective"; }
            case MissionMath.VICTORY -> { title = "VICTORY!"; detail = "Play time " + MissionMath.duration(s.a()) + "  ·  Deaths " + s.b(); }
            default -> { title = ""; detail = ""; }
        }
    }

    private static void panel(GuiGraphics g, Font font, String head, String sub, int color, float progress, boolean shimmer) {
        int w = Math.max(font.width(head) * 2, sub == null ? 0 : font.width(sub)) + 20;
        int h = 22 + (sub != null ? 11 : 0) + (progress >= 0 ? 5 : 0);
        int x0 = -w / 2;
        boxW = w; boxH = h;
        g.fill(x0, 0, x0 + w, h, 0x9C000000);
        int border = shimmer ? 0xFF000000 | MissionMath.lerp(0xFFD34A, 0xFFF6C8, (float) (0.5 + 0.5 * Math.sin(System.currentTimeMillis() / 180.0))) : 0x40FFFFFF;
        g.fill(x0, 0, x0 + w, 1, border);
        if (shimmer) { g.fill(x0, h - 1, x0 + w, h, border); g.fill(x0, 0, x0 + 1, h, border); g.fill(x0 + w - 1, 0, x0 + w, h, border); }
        g.pose().pushMatrix();
        g.pose().translate(-font.width(head), 4);
        g.pose().scale(2f, 2f);
        g.drawString(font, head, 0, 0, 0xFF000000 | color, true);
        g.pose().popMatrix();
        int y = 22;
        if (sub != null) { g.drawString(font, sub, -font.width(sub) / 2, y, 0xFFDDE2EE, true); y += 11; }
        if (progress >= 0) {
            g.fill(x0 + 6, y, x0 + w - 6, y + 2, 0x60FFFFFF);
            g.fill(x0 + 6, y, x0 + 6 + Math.round((w - 12) * progress), y + 2, 0xFF000000 | color);
        }
    }
}
