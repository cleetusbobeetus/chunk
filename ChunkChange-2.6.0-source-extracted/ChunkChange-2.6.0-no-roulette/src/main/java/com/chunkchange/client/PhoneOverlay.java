package com.chunkchange.client;

import com.chunkchange.ChunkChange;
import com.chunkchange.phone.PhoneCallPayload;
import com.chunkchange.phone.PhoneChatPayload;
import com.chunkchange.phone.PhoneLayout;
import com.chunkchange.phone.PhoneText;
import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.PlayerModelType;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector2f;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayDeque;
import java.util.List;

/**
 * The LIVE chat phone: a HUD-layer phone held in the player's left (offhand-side) hand. There is no phone item:
 * L pulls it out (the server empties the real offhand into the inventory) and puts it away again.
 * Full-bright screen, chat on the glass, premium gift cards while raised. All state on the client main thread.
 */
public final class PhoneOverlay {
    private static final long EQUIP_MS = 240, FADE_MS = 220, LIVE_WINDOW_MS = 30_000;
    private static final long CARD_MS = 5000, CARD_FAST_MS = 2500, CARD_IN_MS = 260, CARD_OUT_MS = 260;
    private static final int LW = PhoneLayout.LW, LH = PhoneLayout.LH;
    private static final int SX0 = 5, SY0 = 6, SX1 = LW - 5, SY1 = LH - 6;   // glass (thin bezel)
    private static final int TX = 10;                                     // text left
    private static final int BX0 = LW - 24, BY0 = 18, BX1 = LW - 9, BY1 = 31;   // pause/play button
    private static final int MAX_CARDS = 6;

    // black long sleeve matching the right arm, skin-coloured hand (flat pixel art, never a missing texture)
    private static final int SLEEVE = 0xFF141417, SLEEVE_DARK = 0xFF0B0B0D, SLEEVE_HI = 0xFF2A2A30;
    private static final int SKIN = 0xFFC8946A, SKIN_DARK = 0xFFA4724C, SKIN_HI = 0xFFDBA97F;

    private static final class Line {
        final String user, text; final int color; List<FormattedCharSequence> rows; float rowsScale;
        Line(String user, String text, int color) { this.user = user; this.text = text; this.color = color; }
    }
    private static final class Card {
        final PhoneCallPayload p; final String amount, sent; long start;
        Card(PhoneCallPayload p) {
            this.p = p;
            this.amount = String.format(java.util.Locale.ROOT, "%,d coins", p.coins());
            this.sent = "sent " + p.count() + "x " + p.gift();
        }
    }

    private static final PhoneText.Feed<Line> FEED = new PhoneText.Feed<>(ClientSettings.chatHistory());
    private static final ArrayDeque<Card> CARDS = new ArrayDeque<>();
    private static final float[] POSE = new float[4];
    private static KeyMapping toggleKey, pauseKey, clickKey;
    private static KeyMapping[] vanillaClash;
    private static boolean raisedFlag, leftHand = true;
    private static volatile boolean raiseOnJoin;
    private static final Anim SHOWN = new Anim(), RAISED = new Anim();
    private static long lastMsgMs, fadeStart, equipAt;

    /** Eased 0..1 value (ease in-out cubic). */
    private static final class Anim {
        float from, to; long start;
        void set(boolean on) {
            float t = on ? 1f : 0f;
            if (t == to) return;
            from = get(); to = t; start = System.currentTimeMillis();
        }
        float get() {
            float k = Math.min(1f, (System.currentTimeMillis() - start) / (float) EQUIP_MS);
            float e = k < 0.5f ? 4 * k * k * k : 1 - (float) Math.pow(-2 * k + 2, 3) / 2;
            return from + (to - from) * e;
        }
    }

    private PhoneOverlay() {}

    public static void init() {
        KeyMapping.Category cat = KeyMapping.Category.register(ResourceLocation.fromNamespaceAndPath(ChunkChange.MOD_ID, "main"));
        toggleKey = KeyBindingHelper.registerKeyBinding(new KeyMapping("key.chunkchange.phone", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_RIGHT, cat));
        pauseKey = KeyBindingHelper.registerKeyBinding(new KeyMapping("key.chunkchange.phone_pause", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_M, cat));
        clickKey = KeyBindingHelper.registerKeyBinding(new KeyMapping("key.chunkchange.phone_click", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_I, cat));
        com.chunkchange.phone.PhoneItem.clientToggle = () -> setRaised(!raisedFlag);
    }

    public static void accept(PhoneChatPayload p) {
        FEED.add(new Line(p.user(), p.text(), PhoneText.colorFor(p.user())));
        lastMsgMs = System.currentTimeMillis();
        if (!FEED.paused()) fadeStart = lastMsgMs;
    }

    /** Premium gift: a card on the raised phone only (when lowered, the existing alert overlay already shows it). */
    public static void ring(PhoneCallPayload p) {
        if (!raisedFlag) return;
        while (CARDS.size() >= MAX_CARDS) CARDS.pollFirst();
        CARDS.addLast(new Card(p));
    }

    private static void setRaised(boolean v) {
        raisedFlag = v; RAISED.set(v);
        equipAt = System.currentTimeMillis();
        sendEquip(v);
        if (!v) CARDS.clear();
    }

    /** Pull out: the server empties the real offhand into the inventory. Put away: it gives that item back. */
    private static void sendEquip(boolean out) {
        if (Minecraft.getInstance().player != null && ClientPlayNetworking.canSend(com.chunkchange.phone.PhoneEquipPayload.TYPE))
            ClientPlayNetworking.send(new com.chunkchange.phone.PhoneEquipPayload(out));
    }

    public static void togglePause() {
        FEED.setPaused(!FEED.paused());
        fadeStart = System.currentTimeMillis();   // resume: one soft fade to the newest, no replay of the queue
    }

    public static boolean visible() { return SHOWN.get() > 0.001f; }

    /** On join: the phone comes out as soon as the player exists and the server takes the equip packet. */
    public static void raiseWhenJoined() { raiseOnJoin = ClientSettings.phoneUpOnJoin(); }

    /** START of the client tick: runs before vanilla key handling, so a shared key (L = Advancements) can be swallowed. */
    public static void tick(Minecraft mc) {
        if (toggleKey == null) return;
        long now = System.currentTimeMillis();
        boolean pressed = false;
        if (raiseOnJoin && mc.player != null && ClientPlayNetworking.canSend(com.chunkchange.phone.PhoneEquipPayload.TYPE)) {
            raiseOnJoin = false;
            if (!raisedFlag) setRaised(true);
        }
        while (toggleKey.consumeClick()) { setRaised(!raisedFlag); pressed = true; }
        while (pauseKey.consumeClick()) { togglePause(); pressed = true; }
        if (pressed) {
            if (vanillaClash == null) vanillaClash = new KeyMapping[]{mc.options.keyAdvancements, mc.options.keySocialInteractions};
            for (KeyMapping k : vanillaClash) {
                if (k.same(toggleKey) || k.same(pauseKey)) while (k.consumeClick()) { }
            }
        }
        leftHand = mc.options.mainHand().get() == HumanoidArm.RIGHT;
        while (clickKey.consumeClick()) {
            if (raisedFlag && mc.screen == null) mc.setScreen(new PhoneScreen());
        }
        if (raisedFlag && mc.player != null && !mc.player.getOffhandItem().isEmpty() && now - equipAt > 1000) {
            equipAt = now;
            sendEquip(true);   // something landed in the left hand while the phone is out: back to the inventory
        }
        SHOWN.set(raisedFlag);
    }

    public static void clear() {
        FEED.clear();
        CARDS.clear();
        raisedFlag = false;
        raiseOnJoin = false;
        SHOWN.set(false); RAISED.set(false);
    }

    /** DEBUG: fill the phone with sample comments (local only, never sent anywhere). */
    public static int debugSamples(int n) {
        String[][] s = {
                {"legendary_ups", "LETS GOOO the chunk is changing!!"},
                {"minerMax", "type diamond ore next pls"},
                {"Sky Queen", "this is the best stream ever, been here since the first chunk"},
                {"cr33per_fan", "nuke it"},
                {"bob", "hi from Germany ❤"},
                {"pixel.pat", "can you build a house in the jail chunk lol"},
                {"zz_top_viewer", "W streamer"},
                {"luna", "what happens if two gifts land at the same time? asking for a friend who is about to send a lion and wants to see the whole thing explode"}};
        for (int i = 0; i < n; i++) {
            String[] m = s[i % s.length];
            accept(new PhoneChatPayload(m[0], PhoneText.clean(m[1] + (i >= s.length ? " #" + (i + 1) : ""), PhoneText.MAX_TEXT)));
        }
        if (!raisedFlag) setRaised(true);
        return n;
    }

    /** DEBUG: a local premium gift card (raises the phone first). */
    public static void debugGift() {
        if (!raisedFlag) setRaised(true);
        ring(new PhoneCallPayload("Sky Queen", "Lion", 1, 29999, "Nuke"));
    }

    // ------------------------------------------------------------------ geometry

    private static float[] pose(int gw, int gh) {
        float[] p = PhoneLayout.pose(gw, gh, RAISED.get(), SHOWN.get(), ClientSettings.phoneX(), ClientSettings.phoneY(),
                ClientSettings.phoneScale(), ClientSettings.phoneRotation(), leftHand ? -1 : 1, POSE);
        long ms = System.currentTimeMillis();
        float k = ClientSettings.phoneAnim();
        if (k > 0f) {
            double t = (ms % 100_000L) / 1000.0;
            p[0] += (float) Math.sin(t * 1.1) * 0.6f * k;                       // breathing
            p[1] += (float) Math.sin(t * 1.7) * 0.5f * k;
            p[3] += (float) Math.toRadians(Math.sin(t * 0.9) * 0.25 * k);
            Minecraft mc = Minecraft.getInstance();
            if (mc.player != null) {   // restrained walk/sprint bob from horizontal speed only (jumps/falls don't shake it)
                Vec3 v = mc.player.getDeltaMovement();
                float speed = (float) Math.min(1.0, Math.sqrt(v.x * v.x + v.z * v.z) * 5.0);
                p[0] += (float) Math.sin(t * 5.0) * 1.0f * speed * k;
                p[1] += (float) Math.abs(Math.cos(t * 5.0)) * 1.3f * speed * k;
            }
        }
        Card c = CARDS.peekFirst();
        if (c != null && c.start > 0 && ms - c.start < 700 && ClientSettings.phoneVibration()) {   // short buzz on a premium gift
            double tv = ms / 1000.0;
            p[0] += (float) Math.sin(tv * 95) * 1.2f;
            p[3] += (float) Math.toRadians(Math.sin(tv * 70) * 0.8);
        }
        return p;
    }

    static Vector2f toLocal(double mx, double my, int gw, int gh) {
        float[] p = pose(gw, gh);
        float dx = (float) mx - p[0], dy = (float) my - p[1];
        float c = (float) Math.cos(-p[3]), sn = (float) Math.sin(-p[3]);
        return new Vector2f((dx * c - dy * sn) / p[2] + LW / 2f, (dx * sn + dy * c) / p[2] + LH / 2f);
    }

    static boolean clickAt(double mx, double my, int gw, int gh) {
        if (!visible()) return false;
        Vector2f l = toLocal(mx, my, gw, gh);
        if (l.x >= BX0 - 3 && l.x <= BX1 + 3 && l.y >= BY0 - 3 && l.y <= BY1 + 3) { togglePause(); return true; }
        return false;
    }

    // ------------------------------------------------------------------ render

    public static void render(GuiGraphics g, DeltaTracker delta) {
        if (SHOWN.get() <= 0.001f) return;   // hidden: no work
        Minecraft mc = Minecraft.getInstance();
        if (mc.options.hideGui || mc.player == null) return;
        float[] p = pose(g.guiWidth(), g.guiHeight());
        boolean slim = mc.player.getSkin().model() == PlayerModelType.SLIM;
        drawArm(g, p, slim);   // sleeve + wrist, behind the phone
        g.pose().pushMatrix();
        g.pose().translate(p[0], p[1]);
        g.pose().rotate(p[3]);
        g.pose().scale(p[2], p[2]);
        g.pose().translate(-LW / 2f, -LH / 2f);
        try {
            drawPalm(g);          // palm behind the lower edge
            drawPhone(g, mc.font);
            drawFingers(g);       // thumb + fingertips wrap over the frame
        } finally {
            g.pose().popMatrix();
        }
    }

    /** Mirror for the left hand so hand and phone share one transform. */
    private static void handSpace(GuiGraphics g) {
        if (leftHand) { g.pose().translate(LW, 0); g.pose().scale(-1f, 1f); }
    }

    /** Arm from an off-screen shoulder (like the vanilla first-person arm) to the wrist at the phone's grip. */
    private static void drawArm(GuiGraphics g, float[] p, boolean slim) {
        int gw = g.guiWidth(), gh = g.guiHeight();
        float cropW = Math.min(gw, gh * 9f / 16f);
        float lx = (leftHand ? 6 : LW - 6) - LW / 2f, ly = 146 - LH / 2f;   // wrist point under the grip
        float c = (float) Math.cos(p[3]), s = (float) Math.sin(p[3]);
        float gx = p[0] + (lx * c - ly * s) * p[2], gy = p[1] + (lx * s + ly * c) * p[2];
        float shX = gw / 2f + (leftHand ? -1 : 1) * cropW * 0.62f, shY = gh + 24f;
        float vx = shX - gx, vy = shY - gy;
        float dist = (float) Math.sqrt(vx * vx + vy * vy) / p[2];
        float ang = (float) Math.atan2(vx, -vy);
        int aw = slim ? 30 : 40, len = (int) Math.ceil(dist) + 20;
        g.pose().pushMatrix();
        g.pose().translate(gx, gy);
        g.pose().rotate(ang);
        g.pose().scale(p[2], p[2]);
        g.fill(-aw / 2, -len, aw / 2, 0, SLEEVE);                       // long black sleeve
        g.fill(-aw / 2, -len, -aw / 2 + 4, 0, SLEEVE_HI);               // lit edge
        g.fill(aw / 2 - 5, -len, aw / 2, 0, SLEEVE_DARK);               // shadow edge
        for (int y = -len + 8; y < -16; y += 16) g.fill(-aw / 2 + 4, y, aw / 2 - 5, y + 2, SLEEVE_DARK);   // blocky folds
        g.fill(-aw / 2 - 1, -8, aw / 2 + 1, 0, SLEEVE_HI);              // cuff at the wrist
        g.fill(-aw / 2 + 3, 0, aw / 2 - 3, 10, SKIN_DARK);              // wrist into the hand
        g.pose().popMatrix();
    }

    private static void drawPalm(GuiGraphics g) {
        g.pose().pushMatrix();
        handSpace(g);
        g.fill(LW - 22, 118, LW + 6, 162, SKIN_DARK);   // palm behind the phone's lower edge
        g.fill(LW - 22, 118, LW + 6, 122, SKIN);
        g.pose().popMatrix();
    }

    private static void drawFingers(GuiGraphics g) {
        g.pose().pushMatrix();
        handSpace(g);
        g.fill(LW - 11, 120, LW + 5, 146, SKIN);        // thumb over the edge
        g.fill(LW - 11, 120, LW - 9, 146, SKIN_DARK);
        g.fill(LW - 9, 120, LW + 3, 122, SKIN_HI);
        for (int i = 0; i < 3; i++) {                   // fingertips curling round the far edge
            int y = 116 + i * 13;
            g.fill(-6, y, 5, y + 11, SKIN);
            g.fill(-6, y + 9, 5, y + 11, SKIN_DARK);
            g.fill(-6, y, -4, y + 11, SKIN_HI);
        }
        g.pose().popMatrix();
    }

    private static void drawPhone(GuiGraphics g, Font font) {
        long now = System.currentTimeMillis();
        // frame (rounded), side keys, edge highlights, thin bezel
        g.fill(4, 0, LW - 4, LH, 0xFF1F2128);
        g.fill(1, 2, LW - 1, LH - 2, 0xFF1F2128);
        g.fill(0, 4, LW, LH - 4, 0xFF1F2128);
        g.fill(1, 4, 2, LH - 4, 0xFF6A7084);            // lit edge
        g.fill(4, 0, LW - 4, 1, 0xFF5A6072);
        g.fill(LW - 2, 4, LW - 1, LH - 4, 0xFF0E0F13);  // shadow edge
        g.fill(4, LH - 1, LW - 4, LH, 0xFF0E0F13);
        g.fill(-2, 40, 0, 52, 0xFF343844);              // volume keys
        g.fill(-2, 56, 0, 72, 0xFF343844);
        g.fill(LW, 50, LW + 2, 70, 0xFF343844);         // power key
        g.fill(2, 2, LW - 2, LH - 2, 0xFF030305);       // bezel
        g.fillGradient(SX0, SY0, SX1, SY1, 0xFF16203A, 0xFF070A12);   // emissive glass
        g.fill(SX0, SY0, SX0 + 1, SY1, 0x18FFFFFF);     // glass edge sheen
        g.fill(LW / 2 - 14, 9, LW / 2 + 14, 15, 0xFF000000);          // dynamic island
        g.fill(LW / 2 + 7, 10, LW / 2 + 10, 13, 0xFF1A2440);          // lens
        g.fill(LW / 2 + 8, 10, LW / 2 + 9, 11, 0xFF7A9BF0);
        g.fill(LW / 2 - 18, LH - 10, LW / 2 + 18, LH - 8, 0xFFD7DBE6); // home indicator

        // status row: red LIVE pill + pause/play button
        boolean live = lastMsgMs > 0 && now - lastMsgMs < LIVE_WINDOW_MS;
        boolean blink = (now / 600) % 2 == 0;
        g.fill(TX, 18, TX + 33, 31, live ? 0xFFFE2C55 : 0xFF8A2238);
        g.fill(TX + 3, 23, TX + 7, 27, live && blink ? 0xFFFFFFFF : 0xFFFFB3C2);
        g.drawString(font, "LIVE", TX + 10, 21, 0xFFFFFFFF, false);
        boolean paused = FEED.paused();
        int btn = paused ? 0xFFFFD34A : 0xFF2E3448;
        g.fill(BX0 + 1, BY0, BX1 - 1, BY1, btn);
        g.fill(BX0, BY0 + 1, BX1, BY1 - 1, btn);
        if (paused) {   // play triangle
            for (int i = 0; i < 5; i++) g.fill(BX0 + 5 + i, BY0 + 2 + i, BX0 + 6 + i, BY1 - 2 - i, 0xFF141414);
        } else {        // pause bars
            g.fill(BX0 + 4, BY0 + 3, BX0 + 6, BY1 - 3, 0xFFFFFFFF);
            g.fill(BX0 + 9, BY0 + 3, BX0 + 11, BY1 - 3, 0xFFFFFFFF);
        }

        int top = 35;
        if (StrongholdHud.tikStatus() == 2) {   // TikFinity socket enabled but not connected
            g.fill(SX0 + 2, top - 1, SX1 - 2, top + 10, 0xFF3A1018);
            g.drawString(font, "TikFinity offline", TX, top + 1, 0xFFFF8A9A, false);
            top += 13;
        }
        if (paused) {
            g.fill(SX0 + 2, top - 1, SX1 - 2, top + 12, 0xFFFFD34A);
            int n = FEED.unread();
            g.drawString(font, n > 0 ? "PAUSED  +" + n + " new" : "PAUSED", TX, top + 2, 0xFF1A1400, false);
            top += 16;
        }
        int bottom = SY1 - 8;
        if (!CARDS.isEmpty() && drawCard(g, font, top, bottom, now)) return;
        if (FEED.isEmpty()) {
            g.drawString(font, "Waiting for chat...", TX, top + 6, 0xFF9AA0B4, false);
            return;
        }

        // newest at the bottom; as many whole comments as fit; wrapping cached per line and font size
        float ts = ClientSettings.chatScale();
        int tw = Math.round((SX1 - SX0 - 10) / ts);
        float fade = Math.min(1f, (now - fadeStart) / (float) FADE_MS);
        int lineH = Math.round(10 * ts), gap = Math.round(5 * ts);
        int liveLines = 3;   // long comments: 3 lines while live, full while paused
        float cy = bottom;
        boolean first = true;
        for (Line l : FEED.shown(PhoneText.MAX_MESSAGES)) {
            if (l.rows == null || l.rowsScale != ts) {
                Component c = Component.literal(l.user).withColor(l.color)
                        .append(Component.literal("  " + l.text).withColor(0xFFFFFF));
                l.rows = font.split(c, tw);
                l.rowsScale = ts;
            }
            boolean cut = !paused && l.rows.size() > liveLines;
            List<FormattedCharSequence> rows = cut ? l.rows.subList(0, liveLines) : l.rows;
            int h = rows.size() * lineH;
            if (cy - h - gap < top) break;
            cy -= h + gap;
            int alpha = first && fade < 1f ? Math.max(0x20, Math.round(255 * fade)) : 255;
            float slide = first && fade < 1f ? (1f - fade) * 8f : 0f;
            int y0 = Math.round(cy + slide);
            g.fill(SX0 + 2, y0 - 2, SX1 - 2, y0 + h + 1, (Math.round(alpha * 0.92f) << 24) | 0x0C1120);
            g.fill(SX0 + 2, y0 - 2, SX0 + 4, y0 + h + 1, (alpha << 24) | (l.color & 0xFFFFFF));   // name-colour accent
            g.pose().pushMatrix();
            g.pose().translate(TX, y0);
            g.pose().scale(ts, ts);
            for (int i = 0; i < rows.size(); i++) {
                g.drawString(font, rows.get(i), 0, i * 10, (alpha << 24) | 0xFFFFFF, true);
            }
            if (cut) g.drawString(font, "…", Math.min(font.width(rows.get(liveLines - 1)) + 1, tw - 6), (liveLines - 1) * 10, (alpha << 24) | 0xB8C0D8, true);
            g.pose().popMatrix();
            first = false;
        }
    }

    /** Premium gift card with an animated gold border, short entrance and exit. @return false once it expired. */
    private static boolean drawCard(GuiGraphics g, Font font, int top, int bottom, long now) {
        Card c = CARDS.peekFirst();
        if (c.start == 0) c.start = now;
        long dur = CARDS.size() > 2 ? CARD_FAST_MS : CARD_MS;   // rapid gifts: shorter cards
        long age = now - c.start;
        if (age > dur) { CARDS.pollFirst(); return false; }
        boolean anim = ClientSettings.milestoneAnimations();
        float in = anim ? Math.min(1f, age / (float) CARD_IN_MS) : 1f;
        float out = anim ? Math.min(1f, (dur - age) / (float) CARD_OUT_MS) : 1f;
        int a = Math.max(0x10, Math.round(255 * Math.min(in, out)));
        int x0 = SX0 + 4, x1 = SX1 - 4, y0 = top + 4 - Math.round((1f - in) * 16f), y1 = Math.min(bottom, y0 + 120);
        g.fill(x0, y0, x1, y1, (Math.round(a * 0.95f) << 24) | 0x1A1405);
        int gold = (a << 24) | 0xFFC83D, bright = (a << 24) | 0xFFF3B0;
        g.fill(x0, y0, x1, y0 + 2, gold); g.fill(x0, y1 - 2, x1, y1, gold);
        g.fill(x0, y0, x0 + 2, y1, gold); g.fill(x1 - 2, y0, x1, y1, gold);
        if (anim) {   // bright segment running round the border
            int w = x1 - x0, h = y1 - y0, per = 2 * (w + h), pos = (int) ((now / 4) % per), seg = 18;
            if (pos < w) g.fill(x0 + pos, y0, Math.min(x1, x0 + pos + seg), y0 + 2, bright);
            else if (pos < w + h) g.fill(x1 - 2, y0 + pos - w, x1, Math.min(y1, y0 + pos - w + seg), bright);
            else if (pos < 2 * w + h) g.fill(Math.max(x0, x1 - (pos - w - h) - seg), y1 - 2, x1 - (pos - w - h), y1, bright);
            else g.fill(x0, Math.max(y0, y1 - (pos - 2 * w - h) - seg), x0 + 2, y1 - (pos - 2 * w - h), bright);
        }
        int mid = LW / 2, gy = y0 + 8;
        g.fill(mid - 11, gy + 8, mid + 11, gy + 24, (a << 24) | 0xE8344E);   // gift box icon
        g.fill(mid - 13, gy + 4, mid + 13, gy + 9, (a << 24) | 0xFF5C72);
        g.fill(mid - 2, gy + 4, mid + 2, gy + 24, (a << 24) | 0xFFD34A);
        g.fill(mid - 8, gy, mid - 2, gy + 4, (a << 24) | 0xFFD34A);
        g.fill(mid + 2, gy, mid + 8, gy + 4, (a << 24) | 0xFFD34A);
        center(g, font, c.p.user(), gy + 32, (a << 24) | PhoneText.colorFor(c.p.user()), 1.25f);
        center(g, font, c.sent, gy + 48, (a << 24) | 0xFFFFFF, 1f);
        center(g, font, c.amount, gy + 62, (a << 24) | 0xFFD34A, 1.2f);
        if (!c.p.action().isEmpty()) center(g, font, "▶ " + c.p.action(), gy + 80, (a << 24) | 0x9AF6C0, 1f);
        if (CARDS.size() > 1) center(g, font, "+" + (CARDS.size() - 1) + " more", y1 - 12, (a << 24) | 0xC8A85A, 0.8f);
        return true;
    }

    private static void center(GuiGraphics g, Font font, String s, int y, int color, float scale) {
        int w = font.width(s);
        float sc = Math.min(scale, (SX1 - SX0 - 14) / (float) Math.max(1, w));
        g.pose().pushMatrix();
        g.pose().translate(LW / 2f - w * sc / 2f, y);
        g.pose().scale(sc, sc);
        g.drawString(font, s, 0, 0, color, true);
        g.pose().popMatrix();
    }
}
