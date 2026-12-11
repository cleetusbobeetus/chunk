package com.chunkchange.client;

import com.chunkchange.alert.AlertQueue;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.joml.Matrix3x2fStack;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.ConcurrentLinkedQueue;

/**
 * Holographic "WHO DID THIS" username alerts for paid viewer actions.
 * The server decides WHO and WHAT (from the real TikTok event); this class only queues and animates.
 * Stays clear of the RNG reel, the vote panel and the crosshair; fits a 9:16 crop.
 */
public final class AlertOverlay {
    private static final AlertQueue Q = new AlertQueue();
    private static final ConcurrentLinkedQueue<String> INBOX = new ConcurrentLinkedQueue<>();
    private static final IdentityHashMap<AlertQueue.Alert, Fx> FX = new IdentityHashMap<>();
    private static final Random RND = new Random();
    private static JsonObject layout = new JsonObject();
    private static long lastFrameNanos;

    private static final class Fx {
        final long seed = RND.nextLong();
        boolean played;
        ItemStack icon;
        float[] crack;
        double emit;
        final List<P> parts = new ArrayList<>();
    }

    private static final class P {
        float x, y, vx, vy, life, max;
        int color, size;
    }

    private AlertOverlay() {}

    // ------------------------------------------------------------------ intake

    public static void accept(String json) {
        if (INBOX.size() < 400) INBOX.add(json);
    }

    public static void clear() {
        INBOX.clear();
        Q.clear();
        FX.clear();
    }

    private static void drain(long now) {
        String j;
        int n = 0;
        while (n++ < 100 && (j = INBOX.poll()) != null) {
            try {
                JsonObject o = JsonParser.parseString(j).getAsJsonObject();
                String type = s(o, "type", "");
                if (type.equals("clear")) { Q.clear(); FX.clear(); continue; }
                if (!type.equals("alert")) continue;
                if (o.has("layout") && o.get("layout").isJsonObject()) applyLayout(o.getAsJsonObject("layout"));
                AlertQueue.Alert a = new AlertQueue.Alert();
                a.id = o.has("id") ? o.get("id").getAsLong() : 0;
                a.sender = s(o, "sender", "VIEWER");
                a.eventId = s(o, "event", "");
                a.text = s(o, "text", "");
                a.sub = s(o, "sub", "");
                a.style = s(o, "style", "HOLO").toUpperCase(Locale.ROOT);
                a.color = i(o, "color", 0x33E1FF);
                a.nameColor = i(o, "nameColor", 0xFFFFFF);
                a.icon = s(o, "icon", "minecraft:nether_star");
                a.priority = i(o, "priority", 1);
                a.failed = b(o, "failed", false);
                a.sample = b(o, "sample", false);
                Q.add(a, now);
            } catch (Exception ignored) {
                // malformed packet: ignore (server is the source of truth)
            }
        }
    }

    private static void applyLayout(JsonObject l) {
        layout = l;
        Q.displayMs = Math.round(d(l, "displaySeconds", 4) * 1000);
        Q.minDisplayMs = Math.min(Q.displayMs, Math.round(d(l, "minDisplaySeconds", 1.5) * 1000));
        Q.groupWindowMs = Math.round(d(l, "groupWindowSeconds", 4) * 1000);
        Q.maxVisible = Math.max(1, Math.min(5, i(l, "maxVisible", 2)));
        Q.maxPending = Math.max(1, Math.min(500, i(l, "maxPending", 40)));
    }

    // ------------------------------------------------------------------ json helpers

    private static String s(JsonObject o, String k, String def) {
        JsonElement e = o.get(k);
        return e == null || e.isJsonNull() ? def : e.getAsString();
    }
    private static int i(JsonObject o, String k, int def) {
        try { JsonElement e = o.get(k); return e == null ? def : e.getAsInt(); } catch (Exception x) { return def; }
    }
    private static double d(JsonObject o, String k, double def) {
        try { JsonElement e = o.get(k); return e == null ? def : e.getAsDouble(); } catch (Exception x) { return def; }
    }
    private static boolean b(JsonObject o, String k, boolean def) {
        try { JsonElement e = o.get(k); return e == null ? def : e.getAsBoolean(); } catch (Exception x) { return def; }
    }

    static int argb(int rgb, double alpha) {
        int a = (int) Math.round(Math.max(0, Math.min(1, alpha)) * 255);
        return (a << 24) | (rgb & 0xFFFFFF);
    }

    private static ItemStack icon(String id) {
        ResourceLocation rl = ResourceLocation.tryParse(id == null ? "" : id);
        Item item = rl == null ? null : BuiltInRegistries.ITEM.getOptional(rl).orElse(null);
        if (item == null || item == Items.AIR) item = Items.NETHER_STAR;
        return new ItemStack(item);
    }

    private static void sound(String style) {
        if (!b(layout, "sounds", true)) return;
        try {
            String id = "minecraft:block.amethyst_block.chime";
            if (layout.has("styleSounds") && layout.get("styleSounds").isJsonObject()) {
                id = s(layout.getAsJsonObject("styleSounds"), style, id);
            }
            ResourceLocation rl = ResourceLocation.tryParse(id);
            float vol = (float) d(layout, "volume", 0.8);
            if (rl == null || vol <= 0) return;
            Minecraft.getInstance().getSoundManager().play(
                    SimpleSoundInstance.forUI(SoundEvent.createVariableRangeEvent(rl), 1.0f, vol));
        } catch (Exception ignored) {
        }
    }

    // ------------------------------------------------------------------ drawing helpers

    private static void outline(GuiGraphics g, int x0, int y0, int x1, int y1, int c) {
        g.fill(x0, y0, x1, y0 + 1, c);
        g.fill(x0, y1 - 1, x1, y1, c);
        g.fill(x0, y0, x0 + 1, y1, c);
        g.fill(x1 - 1, y0, x1, y1, c);
    }

    private static void line(GuiGraphics g, float x0, float y0, float x1, float y1, int c) {
        int steps = (int) Math.max(1, Math.max(Math.abs(x1 - x0), Math.abs(y1 - y0)));
        for (int k = 0; k <= steps; k++) {
            int x = Math.round(x0 + (x1 - x0) * k / steps), y = Math.round(y0 + (y1 - y0) * k / steps);
            g.fill(x, y, x + 1, y + 1, c);
        }
    }

    private static float easeOutBack(double t) {
        double c1 = 1.70158, c3 = c1 + 1;
        return (float) (1 + c3 * Math.pow(t - 1, 3) + c1 * Math.pow(t - 1, 2));
    }

    // ------------------------------------------------------------------ render

    /** Card size in unscaled GUI units. */
    private static int cardW(Font f, AlertQueue.Alert a, double nameScale) {
        int name = (int) Math.ceil(f.width(a.sender) * nameScale) + (a.multiplier > 1 ? 26 : 0);
        int text = f.width(a.text);
        int sub = f.width(a.sub);
        return Math.max(170, Math.min(300, 40 + Math.max(name, Math.max(text, sub)) + 10));
    }

    private static int cardH(AlertQueue.Alert a, double nameScale) {
        return 7 + (int) Math.ceil(9 * nameScale) + 3 + 9 + (a.sub.isEmpty() ? 0 : 10) + 6;
    }

    private static boolean overlaps(int x, int y, int w, int h, int[] r) {
        return r != null && x < r[0] + r[2] && x + w > r[0] && y < r[1] + r[3] && y + h > r[1];
    }

    private static boolean overlapsAny(int x, int y, int w, int h, int[][] rs) {
        for (int[] r : rs) if (overlaps(x, y, w, h, r)) return true;
        return false;
    }

    public static void render(GuiGraphics g, DeltaTracker delta) {
        long now = System.currentTimeMillis();
        long nano = System.nanoTime();
        float dt = lastFrameNanos == 0 ? 0 : Math.min(0.1f, (nano - lastFrameNanos) / 1e9f);
        lastFrameNanos = nano;
        drain(now);
        Q.tick(now);
        FX.keySet().removeIf(a -> !Q.visible().contains(a) && !Q.exiting().contains(a));

        boolean feedOn = b(layout, "feedVisible", true);
        int feedSize = Math.max(0, Math.min(10, i(layout, "feedSize", 4)));
        List<AlertQueue.FeedItem> feed = new ArrayList<>();
        if (feedOn && feedSize > 0) {
            for (AlertQueue.FeedItem f : Q.feed(feedSize + Q.visible().size() + 2)) {
                if (now - f.at() > 90_000) break;
                boolean onScreen = false;
                for (AlertQueue.Alert a : Q.visible()) if (a.sender.equals(f.sender()) && a.text.equals(f.text())) onScreen = true;
                if (!onScreen && feed.size() < feedSize) feed.add(f);
            }
        }
        List<AlertQueue.Alert> cards = new ArrayList<>(Q.exiting());
        cards.addAll(Q.visible());
        if (cards.isEmpty() && feed.isEmpty()) return;

        Minecraft mc = Minecraft.getInstance();
        Font font = mc.font;
        int sw = mc.getWindow().getGuiScaledWidth();
        int sh = mc.getWindow().getGuiScaledHeight();
        double nameScale = Math.max(1.0, Math.min(3.0, d(layout, "nameScale", 1.6)));
        double opacity = Math.max(0.2, Math.min(1.0, d(layout, "opacity", 0.85)));
        double intensity = Math.max(0, Math.min(2.0, d(layout, "intensity", 1.0)));
        boolean particlesOn = b(layout, "particles", true);

        // ---- measure the stack ----
        int gap = 4;
        int stackW = 170;
        int stackH = 0;
        for (AlertQueue.Alert a : Q.visible()) {
            stackW = Math.max(stackW, cardW(font, a, nameScale));
            stackH += cardH(a, nameScale) + gap;
        }
        for (AlertQueue.Alert a : Q.exiting()) stackW = Math.max(stackW, cardW(font, a, nameScale));
        int pending = Q.pendingCount();
        if (pending > 0) stackH += 11;
        int feedH = feed.isEmpty() ? 0 : feed.size() * 8 + 3;
        stackH += feedH;
        stackH = Math.max(stackH, 12);

        // ---- scale: user scale, 9:16 safe width, max screen height ----
        double scale = Math.max(0.4, Math.min(3.0, d(layout, "scale", 1.0)));
        if (b(layout, "verticalSafeArea", true)) {
            double safeW = Math.min(sw, sh * 9.0 / 16.0) * 0.96;
            if (stackW * scale > safeW) scale = safeW / stackW;
        }
        if (stackW * scale > sw - 4) scale = (sw - 4) / (double) stackW;
        double maxH = sh * Math.max(0.15, Math.min(0.9, d(layout, "maxScreenHeight", 0.38)));
        if (stackH * scale > maxH) scale = maxH / stackH;
        scale = Math.max(0.35, scale);
        int pw = (int) Math.round(stackW * scale), ph = (int) Math.round(stackH * scale);

        // ---- position ----
        int ox = i(layout, "offsetX", 0), oy = i(layout, "offsetY", 6);
        String anchor = s(layout, "anchor", "TOP_CENTER");
        boolean bottom = anchor.startsWith("BOTTOM");
        int x, y;
        switch (anchor) {
            case "TOP_LEFT" -> { x = ox + 4; y = oy; }
            case "TOP_RIGHT" -> { x = sw - pw - ox - 4; y = oy; }
            case "BOTTOM_LEFT" -> { x = ox + 4; y = sh - ph - oy - 40; }
            case "BOTTOM_RIGHT" -> { x = sw - pw - ox - 4; y = sh - ph - oy - 40; }
            case "BOTTOM_CENTER" -> { x = (sw - pw) / 2 + ox; y = sh - ph - oy - 52; }
            default -> { x = (sw - pw) / 2 + ox; y = oy; }
        }
        // keep clear of the trackers (stronghold, RNG reel, vote panel). Alerts never move to the side:
        // a top alert stacks under the trackers, a bottom alert stacks over them, in the same column.
        int[][] trackers = {StrongholdHud.lastRect(), RngOverlay.lastRect(), ChunkChangeHud.lastPanelRect()};
        if (b(layout, "avoidRng", true)) {
            for (int pass = 0; pass < 4 && overlapsAny(x, y, pw, ph, trackers); pass++) {
                for (int[] r : trackers) {
                    if (overlaps(x, y, pw, ph, r)) y = bottom ? r[1] - ph - 4 : r[1] + r[3] + 4;
                }
            }
        }
        // keep clear of the crosshair (centre 24x24), but only when stepping off it does not land on a tracker
        int cx0 = sw / 2 - 12, cy0 = sh / 2 - 12;
        if (overlaps(x, y, pw, ph, new int[]{cx0, cy0, 24, 24})) {
            int ny = !bottom ? Math.max(0, cy0 - ph - 2) : Math.min(sh - ph, cy0 + 26);
            if (!overlapsAny(x, ny, pw, ph, trackers)) y = ny;
        }
        x = Math.max(0, Math.min(sw - pw, x));
        y = Math.max(0, Math.min(sh - ph, y));

        Matrix3x2fStack pose = g.pose();
        pose.pushMatrix();
        pose.translate(x, y);
        pose.scale((float) scale, (float) scale);

        int cy = 0;
        boolean centered = anchor.endsWith("CENTER");
        // exiting cards are drawn where they were (top of the stack), fading out over the incoming ones
        for (AlertQueue.Alert a : Q.exiting()) {
            int w = cardW(font, a, nameScale);
            drawCard(g, font, a, centered ? (stackW - w) / 2 : 0, 0, w, now, dt, nameScale, opacity, intensity, particlesOn);
        }
        for (AlertQueue.Alert a : Q.visible()) {
            int w = cardW(font, a, nameScale);
            drawCard(g, font, a, centered ? (stackW - w) / 2 : 0, cy, w, now, dt, nameScale, opacity, intensity, particlesOn);
            cy += cardH(a, nameScale) + gap;
        }
        if (pending > 0) {
            String more = "+" + pending + " MORE INCOMING";
            int tw = font.width(more);
            int tx = centered ? (stackW - tw) / 2 : 2;
            g.fill(tx - 3, cy - 1, tx + tw + 3, cy + 9, argb(0x05070C, opacity * 0.8));
            g.drawString(font, more, tx, cy, argb(0x9AF6FF, 1.0), true);
            cy += 11;
        }
        // compact feed of recent paid actions (names stay visible even when the screen was busy)
        if (!feed.isEmpty()) {
            cy += 3;
            pose.pushMatrix();
            pose.translate(centered ? stackW / 2f : 0, cy);
            pose.scale(0.75f, 0.75f);
            int ly = 0;
            for (AlertQueue.FeedItem f : feed) {
                double age = (now - f.at()) / 1000.0;
                double fa = age > 80 ? Math.max(0, 1 - (age - 80) / 10.0) : 1;
                String line = "▸ " + f.text() + (f.multiplier() > 1 ? " x" + f.multiplier() : "") + (f.sample() ? "  [SAMPLE]" : "");
                int lw = font.width(line);
                int lx = centered ? -lw / 2 : 0;
                g.fill(lx - 2, ly - 1, lx + lw + 2, ly + 9, argb(0x05070C, opacity * 0.6 * fa));
                g.drawString(font, line, lx, ly, argb(f.failed() ? 0x9A9FAA : f.color(), 0.9 * fa), true);
                ly += 10;
            }
            pose.popMatrix();
        }
        pose.popMatrix();
    }

    private static void drawCard(GuiGraphics g, Font font, AlertQueue.Alert a, int x, int y, int w,
                                 long now, float dt, double nameScale, double opacity, double intensity, boolean particlesOn) {
        Fx fx = FX.computeIfAbsent(a, k -> new Fx());
        if (fx.icon == null) fx.icon = icon(a.icon);
        if (!fx.played && a.shownAtMs >= 0) {
            fx.played = true;
            sound(a.failed ? "GLITCH" : a.style);
        }
        int h = cardH(a, nameScale);
        double age = (now - Math.max(0, a.shownAtMs)) / 1000.0;
        double enter = Math.min(1, age / 0.32);
        double exit = a.exitAtMs >= 0 ? Math.min(1, (now - a.exitAtMs) / (double) Math.max(1, Q.exitMs)) : 0;
        double alpha = opacity * Math.min(1, enter * 1.4) * (1 - exit);
        if (alpha <= 0.01) return;
        double textAlpha = Math.min(1, enter * 1.4) * (1 - exit);
        String style = a.failed ? "GLITCH" : a.style;
        int col = a.failed ? 0x8A8F9C : a.color;
        Random r = new Random(fx.seed ^ (now / 90));   // jitter that changes ~11x per second

        Matrix3x2fStack pose = g.pose();
        pose.pushMatrix();
        float slide = (float) ((1 - easeOutBack(enter)) * -12);
        float pop = (float) (0.92 + 0.08 * Math.min(1, enter * 1.2));
        if (exit > 0) {
            if (style.equals("CRACK")) {
                slide = (float) (exit * exit * 40);
                pose.translate(x + w / 2f, y + h / 2f + slide);
                pose.rotate((float) (exit * 0.25));
                pose.translate(-(x + w / 2f), -(y + h / 2f));
                slide = 0;
            } else {
                slide = (float) (-exit * 10);
            }
        }
        float jx = 0;
        if (style.equals("GLITCH") && (age < 0.6 || r.nextInt(14) == 0)) jx = (r.nextInt(5) - 2) * (float) intensity;
        pose.translate(x + w / 2f + jx, y + h / 2f + slide);
        pose.scale(pop, pop);
        pose.translate(-w / 2f, -h / 2f);

        // ---- background ----
        int bgTop = argb(mixRgb(0x0A0E16, col, 0.16), alpha), bgBot = argb(0x04060B, alpha);
        g.fillGradient(0, 0, w, h, bgTop, bgBot);
        double pulse = 0.5 + 0.5 * Math.sin(age * 6);
        int edge = argb(col, Math.min(1, alpha + 0.15) * (0.75 + 0.25 * pulse));
        outline(g, 0, 0, w, h, edge);
        g.fill(0, 0, 3, h, argb(col, alpha));
        // holographic corner brackets
        int br = argb(0xFFFFFF, alpha * 0.8);
        g.fill(-2, -2, 7, -1, br); g.fill(-2, -2, -1, 7, br);
        g.fill(w - 7, h + 1, w + 2, h + 2, br); g.fill(w + 1, h - 7, w + 2, h + 2, br);

        // ---- style effects (behind text) ----
        styleFx(g, fx, style, col, w, h, age, alpha, intensity, dt, particlesOn, r);

        // ---- icon ----
        int iconCx = 18, iconCy = h / 2;
        g.fill(iconCx - 11, iconCy - 11, iconCx + 11, iconCy + 11, argb(col, alpha * 0.18));
        outline(g, iconCx - 11, iconCy - 11, iconCx + 11, iconCy + 11, argb(col, alpha * 0.6));
        if (textAlpha > 0.35) g.renderItem(fx.icon, iconCx - 8, iconCy - 8);

        // ---- name ----
        int tx = 36;
        pose.pushMatrix();
        pose.translate(tx, 7);
        pose.scale((float) nameScale, (float) nameScale);
        if (style.equals("GLITCH") || style.equals("NUCLEAR") && age < 0.5) {
            g.drawString(font, a.sender, -1, 0, argb(0xFF2A55, textAlpha * 0.7), false);
            g.drawString(font, a.sender, 1, 0, argb(0x2AF6FF, textAlpha * 0.7), false);
        }
        int nameCol = style.equals("LEGENDARY") ? mixRgb(a.nameColor, 0xFFE08A, 0.5 + 0.5 * Math.sin(age * 4)) : a.nameColor;
        g.drawString(font, a.sender, 0, 0, argb(nameCol, textAlpha), true);
        int nameW = font.width(a.sender);
        pose.popMatrix();
        if (a.multiplier > 1) {
            String m = "x" + a.multiplier;
            int mx = tx + (int) Math.ceil(nameW * nameScale) + 4;
            int my = 7 + (int) (9 * nameScale - 10) / 2;
            float bump = (float) Math.max(0, 1 - (now - a.lastMergeMs) / 250.0);
            g.fill(mx - 2, my - 1, mx + font.width(m) + 2, my + 9, argb(col, alpha * (0.6 + 0.4 * bump)));
            g.drawString(font, m, mx, my, argb(0xFFFFFF, textAlpha), true);
        }

        // ---- action + gift line ----
        int ty = 7 + (int) Math.ceil(9 * nameScale) + 3;
        g.drawString(font, a.text, tx, ty, argb(a.failed ? 0xB8BCC6 : mixRgb(col, 0xFFFFFF, 0.25), textAlpha), true);
        if (!a.sub.isEmpty()) g.drawString(font, a.sub, tx, ty + 10, argb(0xA8B0C0, textAlpha * 0.9), true);

        // ---- badges ----
        if (a.sample) badge(g, font, "SAMPLE", w, 0xFFB000, alpha, textAlpha);
        else if (a.failed) badge(g, font, "FAILED", w, 0xFF3B3B, alpha, textAlpha);

        pose.popMatrix();
    }

    private static void badge(GuiGraphics g, Font font, String t, int w, int color, double alpha, double ta) {
        int bw = font.width(t) + 6;
        g.fill(w - bw - 3, 3, w - 3, 13, argb(color, alpha));
        g.drawString(font, t, w - bw, 4, argb(0x000000, ta), false);
    }

    static int mixRgb(int rgb, int other, double t) {
        t = Math.max(0, Math.min(1, t));
        int r = (int) (((rgb >> 16) & 255) * (1 - t) + ((other >> 16) & 255) * t);
        int gg = (int) (((rgb >> 8) & 255) * (1 - t) + ((other >> 8) & 255) * t);
        int bl = (int) ((rgb & 255) * (1 - t) + (other & 255) * t);
        return (r << 16) | (gg << 8) | bl;
    }

    private static void spawn(Fx fx, float x, float y, float vx, float vy, float life, int color, int size) {
        if (fx.parts.size() > 120) return;
        P p = new P();
        p.x = x; p.y = y; p.vx = vx; p.vy = vy; p.max = p.life = life; p.color = color; p.size = size;
        fx.parts.add(p);
    }

    private static void styleFx(GuiGraphics g, Fx fx, String style, int col, int w, int h, double age, double alpha,
                                double intensity, float dt, boolean particlesOn, Random r) {
        double I = intensity;
        switch (style) {
            case "NUCLEAR" -> {
                double pulse = 0.5 + 0.5 * Math.sin(age * 10);
                g.fill(0, 0, w, h, argb(0xFF1A1A, alpha * 0.18 * pulse * I));
                // moving hazard stripes along the top and bottom edge
                int off = (int) (age * 30) % 12;
                for (int sx = -12 + off; sx < w; sx += 12) {
                    int a0 = Math.max(0, sx), a1 = Math.min(w, sx + 6);
                    if (a1 > a0) {
                        g.fill(a0, 0, a1, 2, argb(0xFFD400, alpha));
                        g.fill(a0, h - 2, a1, h, argb(0xFFD400, alpha));
                    }
                }
                // shockwave on arrival
                if (age < 0.9) {
                    int rr = (int) (age / 0.9 * 30 * I);
                    outline(g, -rr, -rr, w + rr, h + rr, argb(0xFF3B3B, alpha * (1 - age / 0.9)));
                }
                fx.emit += dt * 30 * I;
            }
            case "LEGENDARY" -> {
                double band = ((age * 0.7) % 1.4 - 0.2) * w;
                for (int k = -8; k <= 8; k++) {
                    int bx = (int) band + k * 2;
                    if (bx < 1 || bx >= w - 1) continue;
                    g.fill(bx, 1, bx + 2, h - 1, argb(0xFFF1B0, alpha * 0.35 * (1 - Math.abs(k) / 9.0) * I));
                }
                fx.emit += dt * 18 * I;
            }
            case "GLITCH" -> {
                if (r.nextInt(3) == 0) {
                    int sy = r.nextInt(Math.max(1, h - 3));
                    g.fill(r.nextInt(6), sy, w - r.nextInt(6), sy + 1 + r.nextInt(3), argb(r.nextBoolean() ? 0xFF2A55 : 0x2AF6FF, alpha * 0.45 * I));
                }
                if (r.nextInt(5) == 0) g.fill(0, 0, w, h, argb(0xFFFFFF, alpha * 0.05 * I));
            }
            case "CRACK" -> {
                if (fx.crack == null) {
                    Random cr = new Random(fx.seed);
                    int n = 7;
                    fx.crack = new float[n * 2];
                    float px = w * (0.35f + cr.nextFloat() * 0.4f);
                    for (int k = 0; k < n; k++) {
                        fx.crack[k * 2] = px + (cr.nextFloat() - 0.5f) * 18;
                        fx.crack[k * 2 + 1] = h * k / (float) (n - 1);
                        px = fx.crack[k * 2];
                    }
                }
                double grow = Math.min(1, age / 0.45);
                int segs = (int) Math.ceil((fx.crack.length / 2 - 1) * grow);
                for (int k = 0; k < segs; k++) {
                    line(g, fx.crack[k * 2], fx.crack[k * 2 + 1], fx.crack[k * 2 + 2], fx.crack[k * 2 + 3], argb(0xFFFFFF, alpha * 0.7));
                    line(g, fx.crack[k * 2] + 1, fx.crack[k * 2 + 1], fx.crack[k * 2 + 2] + 1, fx.crack[k * 2 + 3], argb(0x000000, alpha * 0.6));
                }
                if (age < 0.5) fx.emit += dt * 40 * I;
            }
            case "FIRE" -> {
                g.fillGradient(1, h / 2, w - 1, h - 1, argb(0xFF5A00, 0), argb(0xFF5A00, alpha * 0.35 * I));
                fx.emit += dt * 26 * I;
            }
            case "PORTAL" -> {
                int cx = 18, cy = h / 2;
                for (int k = 0; k < 10; k++) {
                    double an = age * 3 + k * Math.PI * 2 / 10;
                    double rad = 14 + 2 * Math.sin(age * 5 + k);
                    int px = cx + (int) Math.round(Math.cos(an) * rad), py = cy + (int) Math.round(Math.sin(an) * rad * 0.8);
                    g.fill(px, py, px + 2, py + 2, argb(k % 2 == 0 ? 0xB04BFF : 0xFF6BF0, alpha));
                }
                g.fill(0, 0, w, h, argb(0x7A1CFF, alpha * 0.08 * (0.5 + 0.5 * Math.sin(age * 3)) * I));
                fx.emit += dt * 10 * I;
            }
            case "SONIC" -> {
                int cx = 18, cy = h / 2;
                for (int k = 0; k < 3; k++) {
                    double ph = (age * 0.9 + k / 3.0) % 1.0;
                    int rr = (int) (8 + ph * w * 0.55);
                    outline(g, cx - rr, cy - rr / 3, cx + rr, cy + rr / 3, argb(0x1E6BFF, alpha * (1 - ph) * 0.8 * I));
                }
                g.fill(0, 0, w, h, argb(0x001A44, alpha * 0.2));
            }
            case "STORM" -> {
                if (r.nextInt(9) == 0) {
                    g.fill(0, 0, w, h, argb(0xDDEBFF, alpha * 0.22 * I));
                    float lx = 40 + r.nextInt(Math.max(1, w - 50)), ly = 0;
                    for (int k = 0; k < 4; k++) {
                        float nx = lx + r.nextInt(13) - 6, ny = ly + h / 4f;
                        line(g, lx, ly, nx, ny, argb(0xFFFFFF, alpha));
                        lx = nx; ly = ny;
                    }
                }
            }
            case "HEAL" -> fx.emit += dt * 12 * I;
            default -> { // HOLO
                int sy = (int) ((age * 30) % Math.max(1, h));
                g.fill(1, sy, w - 1, sy + 1, argb(0x9AF6FF, alpha * 0.35 * I));
            }
        }

        // ---- particles (card-local) ----
        if (particlesOn) {
            while (fx.emit >= 1) {
                fx.emit -= 1;
                switch (style) {
                    case "NUCLEAR" -> spawn(fx, r.nextInt(w), h, (r.nextFloat() - 0.5f) * 20, -20 - r.nextFloat() * 30, 0.9f, r.nextBoolean() ? 0xFF3B3B : 0xFFB000, 1 + r.nextInt(2));
                    case "LEGENDARY" -> spawn(fx, r.nextInt(w), r.nextInt(h), 0, -6, 0.6f + r.nextFloat() * 0.5f, r.nextBoolean() ? 0xFFD54A : 0xFFFFFF, 1 + r.nextInt(2));
                    case "CRACK" -> spawn(fx, r.nextInt(w), h - 2, (r.nextFloat() - 0.5f) * 30, 10 + r.nextFloat() * 30, 0.7f, 0x8E8A84, 1 + r.nextInt(2));
                    case "FIRE" -> spawn(fx, r.nextInt(w), h - 1, (r.nextFloat() - 0.5f) * 10, -25 - r.nextFloat() * 25, 0.8f + r.nextFloat() * 0.4f, r.nextInt(3) == 0 ? 0xFFE066 : r.nextBoolean() ? 0xFF7A00 : 0xFF3300, 1 + r.nextInt(2));
                    case "PORTAL" -> spawn(fx, 18 + (r.nextFloat() - 0.5f) * 30, h / 2f + (r.nextFloat() - 0.5f) * 20, (r.nextFloat() - 0.5f) * 8, -12, 0.8f, 0xC66BFF, 1);
                    case "HEAL" -> spawn(fx, r.nextInt(w), h - 1, 0, -18 - r.nextFloat() * 10, 1.0f, 0x55FF7A, 2);
                    default -> { }
                }
            }
            for (Iterator<P> it = fx.parts.iterator(); it.hasNext(); ) {
                P p = it.next();
                p.life -= dt;
                if (p.life <= 0) { it.remove(); continue; }
                p.x += p.vx * dt;
                p.y += p.vy * dt;
                double pa = alpha * Math.min(1, p.life / p.max * 1.5);
                int px = Math.round(p.x), py = Math.round(p.y);
                if (style.equals("HEAL")) {
                    g.fill(px - 1, py, px + 2, py + 1, argb(p.color, pa));
                    g.fill(px, py - 1, px + 1, py + 2, argb(p.color, pa));
                } else {
                    g.fill(px, py, px + p.size, py + p.size, argb(p.color, pa));
                }
            }
        } else {
            fx.emit = 0;
            fx.parts.clear();
        }
    }

    /** For tests / debugging. */
    public static Map<String, Object> debugState() {
        return Map.of("visible", Q.visible().size(), "pending", Q.pendingCount(), "overflowed", Q.overflowed());
    }
}
