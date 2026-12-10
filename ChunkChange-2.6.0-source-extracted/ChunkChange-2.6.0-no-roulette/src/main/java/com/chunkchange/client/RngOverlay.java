package com.chunkchange.client;

import com.google.gson.JsonArray;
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
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Random;

/**
 * LEGENDARY RNG on-screen slot reel. Purely a HUD overlay: it never touches the player, input, camera or world.
 * The server decides the outcome and sends the whole reel; this class only animates it so that the reel
 * always stops exactly on the cell the server marked as the winner.
 */
public final class RngOverlay {

    private static final class Cell {
        String name; ItemStack icon; String kind; int color;
        String rarity = "COMMON"; int rarityColor = 0xB0C3D9; String sound = "";
        boolean big() { return rarity.equals("LEGENDARY") || rarity.equals("MYTHIC"); }
    }

    private static final class Particle {
        float x, y, vx, vy, life, max; int color; float size;
    }

    private static final class Spin {
        long id;
        String viewer;
        boolean preview;
        int spinMs, revealMs, stop;
        double chance;
        List<Cell> cells = new ArrayList<>();
        int[] reel;
        JsonObject style;
        long startNanos;
        long elapsedMs;              // >0 when joining a spin already in progress
        long endRequestedNanos = -1;   // server said "end" (or stop) -> fade out from here
        int lastTickCell = Integer.MIN_VALUE;
        long lastTickSoundNanos;
        boolean revealed;
        String message = "";
        int lastSuspenseCell = Integer.MIN_VALUE;
    }

    private static boolean warned;
    private static volatile Spin pending;   // set from the network thread, picked up on the render thread
    private static volatile String pendingEnd;
    private static Spin spin;
    private static final List<Particle> particles = new ArrayList<>();
    private static final Random RND = new Random();
    private static long lastFrameNanos;

    private RngOverlay() {}

    // ------------------------------------------------------------------ network

    /** Called from ClientPlayNetworking (runs on the client thread). */
    public static void accept(String json) {
        try {
            JsonObject o = JsonParser.parseString(json).getAsJsonObject();
            String type = o.get("type").getAsString();
            if (type.equals("spin")) {
                pending = parse(o);
            } else {
                pendingEnd = type + ":" + (o.has("id") ? o.get("id").getAsLong() : -1);
            }
        } catch (Exception e) {
            // malformed message: ignore, never crash the client (logged once so a broken install is visible)
            if (!warned) { warned = true; com.chunkchange.ChunkChange.LOG.warn("[ChunkChange] Ignored a malformed RNG packet: {}", e.toString()); }
        }
    }

    /** Screen rect {x, y, w, h} of the reel last frame, or null when nothing is on screen (alerts avoid it). */
    private static volatile int[] lastRect;

    public static int[] lastRect() { return lastRect; }

    public static void clear() {
        lastRect = null;
        pending = null;
        pendingEnd = null;
        spin = null;
        particles.clear();
    }

    private static Spin parse(JsonObject o) {
        Spin s = new Spin();
        s.id = o.get("id").getAsLong();
        s.viewer = o.get("viewer").getAsString();
        s.preview = o.get("preview").getAsBoolean();
        s.spinMs = o.get("spinMs").getAsInt();
        s.revealMs = o.get("revealMs").getAsInt();
        s.stop = o.get("stop").getAsInt();
        s.chance = o.get("chance").getAsDouble();
        for (JsonElement el : o.getAsJsonArray("cells")) {
            JsonObject c = el.getAsJsonObject();
            Cell cell = new Cell();
            cell.name = c.get("name").getAsString();
            cell.kind = c.get("kind").getAsString();
            cell.color = c.get("color").getAsInt();
            cell.icon = icon(c.get("icon").getAsString());
            if (c.has("rarity")) cell.rarity = c.get("rarity").getAsString();
            if (c.has("rarityColor")) cell.rarityColor = c.get("rarityColor").getAsInt();
            if (c.has("sound")) cell.sound = c.get("sound").getAsString();
            s.cells.add(cell);
        }
        JsonArray reel = o.getAsJsonArray("reel");
        s.reel = new int[reel.size()];
        for (int i = 0; i < s.reel.length; i++) s.reel[i] = Math.max(0, Math.min(s.cells.size() - 1, reel.get(i).getAsInt()));
        s.style = o.getAsJsonObject("style");
        s.message = o.has("message") ? o.get("message").getAsString().replace("\u00a7", "") : "";
        if (s.message.length() > 80) s.message = s.message.substring(0, 80);
        s.elapsedMs = o.has("elapsedMs") ? Math.max(0, o.get("elapsedMs").getAsLong()) : 0;
        if (s.cells.isEmpty() || s.reel.length == 0 || s.stop < 0 || s.stop >= s.reel.length) throw new IllegalArgumentException("bad spin");
        return s;
    }

    private static ItemStack icon(String id) {
        ResourceLocation rl = ResourceLocation.tryParse(id);
        Item item = rl == null ? null : BuiltInRegistries.ITEM.getOptional(rl).orElse(null);
        if (item == null || item == Items.AIR) item = Items.BARRIER;
        return new ItemStack(item);
    }

    // ------------------------------------------------------------------ style helpers

    private static double d(JsonObject st, String k, double def) {
        try { return st.has(k) ? st.get(k).getAsDouble() : def; } catch (Exception e) { return def; }
    }
    private static int i(JsonObject st, String k, int def) {
        try { return st.has(k) ? st.get(k).getAsInt() : def; } catch (Exception e) { return def; }
    }
    private static boolean b(JsonObject st, String k, boolean def) {
        try { return st.has(k) ? st.get(k).getAsBoolean() : def; } catch (Exception e) { return def; }
    }
    private static String s(JsonObject st, String k, String def) {
        try { return st.has(k) ? st.get(k).getAsString() : def; } catch (Exception e) { return def; }
    }
    private static int hex(JsonObject st, String k, int def) {
        String v = s(st, k, null);
        try { return v != null && v.startsWith("#") ? Integer.parseInt(v.substring(1), 16) : def; } catch (Exception e) { return def; }
    }

    static int argb(int rgb, double alpha) {
        int a = (int) Math.round(Math.max(0, Math.min(1, alpha)) * 255);
        return (a << 24) | (rgb & 0xFFFFFF);
    }

    static int mix(int rgb, int other, double t) {
        int r = (int) (((rgb >> 16) & 255) * (1 - t) + ((other >> 16) & 255) * t);
        int g = (int) (((rgb >> 8) & 255) * (1 - t) + ((other >> 8) & 255) * t);
        int bl = (int) ((rgb & 255) * (1 - t) + (other & 255) * t);
        return (r << 16) | (g << 8) | bl;
    }

    private static void soundId(JsonObject st, String id, float pitch, double volumeMul) {
        JsonObject tmp = new JsonObject();
        tmp.addProperty("sounds", b(st, "sounds", true));
        tmp.addProperty("volume", d(st, "volume", 1.0));
        tmp.addProperty("x", id);
        sound(tmp, "x", id, pitch, volumeMul);
    }

    private static void sound(JsonObject st, String key, String def, float pitch, double volumeMul) {
        if (!b(st, "sounds", true)) return;
        try {
            ResourceLocation rl = ResourceLocation.tryParse(s(st, key, def));
            if (rl == null) return;
            float vol = (float) (d(st, "volume", 1.0) * volumeMul);
            if (vol <= 0) return;
            Minecraft.getInstance().getSoundManager().play(
                    SimpleSoundInstance.forUI(SoundEvent.createVariableRangeEvent(rl), pitch, vol));
        } catch (Exception ignored) {
        }
    }

    // ------------------------------------------------------------------ render

    public static void render(GuiGraphics g, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        long now = System.nanoTime();
        float dt = lastFrameNanos == 0 ? 0 : Math.min(0.1f, (now - lastFrameNanos) / 1e9f);
        lastFrameNanos = now;

        Spin incoming = pending;
        if (incoming != null) {
            pending = null;
            incoming.startNanos = now - incoming.elapsedMs * 1_000_000L;
            spin = incoming;
            particles.clear();
            sound(spin.style, "startSoundId", "minecraft:block.note_block.chime", 1.2f, 1.0);
        }
        String end = pendingEnd;
        if (end != null) {
            pendingEnd = null;
            if (spin != null) {
                long id = Long.parseLong(end.substring(end.indexOf(':') + 1));
                boolean stopAll = end.startsWith("stop");
                if (stopAll || id == spin.id || id < 0) {
                    double t = (now - spin.startNanos) / 1e6;
                    // mid-spin "end" = cancelled (RNG stop): fade immediately; after the reveal it is a normal end
                    if (t < spin.spinMs) spin.endRequestedNanos = now;
                    else if (spin.endRequestedNanos < 0) spin.endRequestedNanos = now;
                }
            }
        }

        Spin sp = spin;
        if (sp == null) { lastRect = null; return; }
        JsonObject st = sp.style;
        if (mc.options.hideGui && !b(st, "showWhenHudHidden", true)) { lastRect = null; return; }

        double tMs = (now - sp.startNanos) / 1e6;
        double fadeMs = 350;
        double total = sp.spinMs + sp.revealMs;
        double fade = 1;
        if (sp.endRequestedNanos >= 0) {
            double since = (now - sp.endRequestedNanos) / 1e6;
            fade = 1 - since / fadeMs;
        } else if (tMs > total) {
            fade = 1 - (tMs - total) / fadeMs;
        }
        if (fade <= 0) {
            lastRect = null;
            spin = null;
            particles.clear();
            return;
        }

        Font font = mc.font;
        int sw = mc.getWindow().getGuiScaledWidth();
        int sh = mc.getWindow().getGuiScaledHeight();

        int visible = Math.max(3, i(st, "visibleCells", 5) | 1);
        int cell = Math.max(24, i(st, "cellSize", 46));
        double opacity = d(st, "opacity", 0.92) * fade;
        int accent = hex(st, "accentColor", 0xF5B942);
        String title = s(st, "title", "LEGENDARY RNG");

        // ---- layout (unscaled units) ----
        int pad = 8;
        int reelW = visible * cell;
        int panelW = reelW + pad * 2;
        int titleH = 18, viewerH = b(st, "showViewer", true) ? 11 : 0;
        int labelH = b(st, "announceViewer", true) ? 38 : 26;
        int panelH = pad + titleH + viewerH + 4 + cell + 6 + labelH + pad;

        double scale = d(st, "scale", 1.0);
        if (b(st, "verticalSafeArea", true)) {
            double safeW = Math.min(sw, sh * 9.0 / 16.0) * 0.96;
            if (panelW * scale > safeW) scale = safeW / panelW;
        }
        if (panelW * scale > sw - 4) scale = (sw - 4) / (double) panelW;
        int pw = (int) Math.round(panelW * scale), ph = (int) Math.round(panelH * scale);
        int ox = i(st, "offsetX", 0), oy = i(st, "offsetY", 8);
        int x, y;
        switch (s(st, "anchor", "TOP_CENTER")) {
            case "CENTER" -> { x = (sw - pw) / 2 + ox; y = (sh - ph) / 2 + oy; }
            case "BOTTOM_CENTER" -> { x = (sw - pw) / 2 + ox; y = sh - ph - oy - 40; }
            case "TOP_LEFT" -> { x = ox; y = oy; }
            case "TOP_RIGHT" -> { x = sw - pw - ox; y = oy; }
            case "BOTTOM_LEFT" -> { x = ox; y = sh - ph - oy; }
            case "BOTTOM_RIGHT" -> { x = sw - pw - ox; y = sh - ph - oy; }
            default -> { x = (sw - pw) / 2 + ox; y = oy; }
        }
        // never overlap the vote panel
        int[] vote = ChunkChangeHud.lastPanelRect();
        if (b(st, "avoidVotePanel", true) && vote != null
                && x < vote[0] + vote[2] && x + pw > vote[0] && y < vote[1] + vote[3] && y + ph > vote[1]) {
            int below = vote[1] + vote[3] + 4, above = vote[1] - ph - 4;
            if (below + ph <= sh) y = below;
            else if (above >= 0) y = above;
            else x = vote[0] + vote[2] + 4;
        }

        // never over the stronghold tracker (top centre): the reel goes under it
        int[] tracker = StrongholdHud.lastRect();
        if (tracker != null && x < tracker[0] + tracker[2] && x + pw > tracker[0] && y < tracker[1] + tracker[3] && y + ph > tracker[1]) {
            int below = tracker[1] + tracker[3] + 4;
            // a top reel stays above the crosshair: shrink it to the room between the tracker and the crosshair
            int room = sh / 2 - 14 - below;
            if (y < sh / 2 && ph > room && room > 40) {
                double k = room / (double) ph;
                scale *= k;
                int npw = (int) Math.round(panelW * scale), nph = (int) Math.round(panelH * scale);
                x += (pw - npw) / 2;
                pw = npw; ph = nph;
            }
            if (below + ph <= sh) y = below;
        }

        lastRect = new int[]{x, y, pw, ph};

        // ---- animation state ----
        boolean spinning = tMs < sp.spinMs;
        double prog = Math.min(1, tMs / Math.max(1, sp.spinMs));
        double pos = com.chunkchange.rng.RngAnim.position(s(st, "easing", "QUINT"), sp.stop, tMs, sp.spinMs);
        int centerIndex = (int) Math.floor(pos + 0.5);
        Cell winner = sp.cells.get(sp.reel[sp.stop]);
        double revealMs = tMs - sp.spinMs;

        // ---- sound design: one mechanical click per item that crosses the centre marker ----
        // centerIndex changes exactly when an item's centre passes the marker, so click rate follows the real reel
        // velocity. At top speed several items can pass in one frame: those collapse into one click (no spam).
        if (spinning && centerIndex != sp.lastTickCell) {
            sp.lastTickCell = centerIndex;
            if (b(st, "tickSound", true) && now - sp.lastTickSoundNanos > 30_000_000L) {
                sp.lastTickSoundNanos = now;
                boolean rising = "RISING".equals(s(st, "tickStyle", "CASE"));
                float pitch = rising ? (float) (0.9 + 1.1 * (1 - prog))
                        : (float) (d(st, "tickPitch", 1.8) + (RND.nextDouble() - 0.5) * 0.10);   // alive, not robotic
                sound(st, "tickSoundId", "minecraft:block.tripwire.click_on", pitch, d(st, "tickVolume", 0.55));
                if (b(st, "tickLayer", true)) {
                    sound(st, "tickLayerSoundId", "minecraft:entity.experience_orb.pickup",
                            (float) (0.8 + 0.9 * prog), d(st, "tickLayerVolume", 0.25));
                }
            }
            // suspense: the last N items before the stop get a rising note
            int remaining = sp.stop - centerIndex;
            int n = i(st, "suspenseCells", 5);
            if (b(st, "suspense", true) && remaining >= 0 && remaining < n && centerIndex != sp.lastSuspenseCell) {
                sp.lastSuspenseCell = centerIndex;
                float pitch = (float) (0.9 + 0.9 * (n - remaining) / (double) Math.max(1, n));
                sound(st, "suspenseSoundId", "minecraft:block.note_block.pling", pitch, d(st, "suspenseVolume", 0.35));
            }
        }

        // shake during the reveal
        float shakeX = 0, shakeY = 0;
        if (!spinning && b(st, "shake", true) && revealMs < 600 && sp.endRequestedNanos < 0) {
            double amp = d(st, "shakeStrength", 6) * (1 - revealMs / 600.0);
            shakeX = (float) ((RND.nextDouble() * 2 - 1) * amp);
            shakeY = (float) ((RND.nextDouble() * 2 - 1) * amp);
        }

        // reveal moment: sound + particles (once)
        int winCx = (int) Math.round(x + (pad + reelW / 2.0) * scale);
        int winCy = (int) Math.round(y + (pad + titleH + viewerH + 4 + cell / 2.0) * scale);
        if (!spinning && !sp.revealed && sp.endRequestedNanos < 0) {
            sp.revealed = true;
            sound(st, "lockSoundId", "minecraft:block.iron_trapdoor.close", 1.3f, d(st, "lockVolume", 0.6));   // the lock
            boolean rareFx = b(st, "rareEffects", true) && winner.big();
            if (rareFx) {
                sound(st, winner.rarity.equals("MYTHIC") ? "mythicSoundId" : "legendarySoundId",
                        winner.rarity.equals("MYTHIC") ? "minecraft:entity.ender_dragon.growl" : "minecraft:item.totem.use",
                        1.0f, d(st, "revealVolume", 0.9) * 0.8);
            }
            String key = switch (winner.kind) { case "HELPFUL" -> "helpfulSoundId"; case "RARE" -> "rareSoundId"; default -> "dangerSoundId"; };
            String def = switch (winner.kind) { case "HELPFUL" -> "minecraft:entity.player.levelup"; case "RARE" -> "minecraft:ui.toast.challenge_complete"; default -> "minecraft:entity.wither.spawn"; };
            double rv = d(st, "revealVolume", 0.9) * (winner.kind.equals("DANGER") ? 0.6 : 1.0);
            if (!winner.sound.isEmpty()) soundId(st, winner.sound, 1.0f, rv); else sound(st, key, def, 1.0f, rv);
            if (b(st, "particles", true)) {
                int n = Math.max(0, Math.min(300, i(st, "particleCount", 70))) * (rareFx ? 2 : 1);
                for (int k = 0; k < n; k++) {
                    Particle p = new Particle();
                    double a = RND.nextDouble() * Math.PI * 2, v = 40 + RND.nextDouble() * 160;
                    p.x = winCx; p.y = winCy;
                    p.vx = (float) (Math.cos(a) * v); p.vy = (float) (Math.sin(a) * v - 60);
                    p.max = p.life = 0.7f + RND.nextFloat() * 0.8f;
                    p.size = 1 + RND.nextInt(3);
                    int roll = RND.nextInt(3);
                    p.color = roll == 0 ? 0xFFFFFF : roll == 1 ? (rareFx ? winner.rarityColor : accent) : winner.color;
                    particles.add(p);
                }
            }
        }

        // ---- flash (full screen, behind nothing; very short) ----
        if (!spinning && b(st, "flash", true) && revealMs < 380 && sp.endRequestedNanos < 0) {
            double a = d(st, "flashStrength", 0.55) * (1 - revealMs / 380.0) * (b(st, "rareEffects", true) && winner.big() ? 1.3 : 0.7);
            g.fill(0, 0, sw, sh, argb(mix(b(st, "rareEffects", true) && winner.big() ? winner.rarityColor : winner.color, 0xFFFFFF, 0.55), Math.min(0.8, a)));
        }

        Matrix3x2fStack pose = g.pose();
        pose.pushMatrix();
        pose.translate(x + shakeX, y + shakeY);
        pose.scale((float) scale, (float) scale);

        // ---- panel ----
        int bgTop = argb(0x0E1018, opacity), bgBottom = argb(0x05060A, opacity);
        g.fillGradient(0, 0, panelW, panelH, bgTop, bgBottom);
        int edge = argb(spinning ? accent : winner.color, Math.min(1, opacity + 0.1));
        g.fill(0, 0, panelW, 1, edge);
        g.fill(0, panelH - 1, panelW, panelH, edge);
        g.fill(0, 0, 1, panelH, edge);
        g.fill(panelW - 1, 0, panelW, panelH, edge);

        // ---- title ----
        pose.pushMatrix();
        pose.translate(panelW / 2f, pad);
        pose.scale(1.5f, 1.5f);
        g.drawCenteredString(font, title, 0, 0, argb(accent, fade));
        pose.popMatrix();
        int cy = pad + titleH;
        if (viewerH > 0) {
            String who = sp.preview ? "PREVIEW • no effect" : "— @" + sp.viewer + " —";
            g.drawCenteredString(font, who, panelW / 2, cy, argb(sp.preview ? 0x8FD3FF : 0xC8CCD8, fade));
            cy += viewerH;
        }
        cy += 4;

        // ---- reel (clipped) ----
        int reelX = pad;
        g.fill(reelX - 1, cy - 1, reelX + reelW + 1, cy + cell + 1, argb(0x000000, opacity));
        g.enableScissor(reelX, cy, reelX + reelW, cy + cell);
        double first = pos - visible / 2.0 - 1;
        for (int idx = (int) Math.floor(first); idx <= (int) Math.ceil(pos + visible / 2.0 + 1); idx++) {
            if (idx < 0 || idx >= sp.reel.length) continue;
            Cell c = sp.cells.get(sp.reel[idx]);
            double cx = reelX + reelW / 2.0 + (idx - pos) * cell;
            int x0 = (int) Math.round(cx - cell / 2.0) + 1, x1 = x0 + cell - 2;
            boolean isWinner = !spinning && idx == sp.stop;
            double dist = Math.abs(idx - pos) / (visible / 2.0 + 0.5);
            double dim = Math.max(0, Math.min(1, dist));
            int base = mix(c.color, 0x000000, 0.55 + 0.25 * dim);
            g.fillGradient(x0, cy + 1, x1, cy + cell - 1, argb(mix(base, c.color, 0.35), fade), argb(base, fade));
            g.fill(x0, cy + 1, x1, cy + 3, argb(c.color, fade * (isWinner ? 1 : 0.8)));
            g.fill(x0, cy + cell - 4, x1, cy + cell - 1, argb(c.rarityColor, fade));          // CS-style rarity strip
            if (!c.rarity.equals("COMMON") && !c.rarity.equals("UNCOMMON")) {              // rare+: animated border
                int len = (x1 - x0) * 2 + (cell - 2) * 2;
                int head = (int) ((now / 6_000_000L + idx * 37) % Math.max(1, len));
                for (int k = 0; k < 14; k++) {
                    int q = (head + k) % len, px, py, w = x1 - x0, hgt = cell - 2;
                    if (q < w) { px = x0 + q; py = cy + 1; }
                    else if (q < w + hgt) { px = x1 - 1; py = cy + 1 + (q - w); }
                    else if (q < 2 * w + hgt) { px = x1 - 1 - (q - w - hgt); py = cy + cell - 2; }
                    else { px = x0; py = cy + cell - 2 - (q - 2 * w - hgt); }
                    g.fill(px, py, px + 1, py + 1, argb(mix(c.rarityColor, 0xFFFFFF, 0.5), fade * (k / 14.0)));
                }
            }
            // icon, 2x
            pose.pushMatrix();
            float iconScale = isWinner ? (float) (2.0 + 0.25 * Math.sin(revealMs / 90.0)) : 2.0f;
            pose.translate((float) cx, cy + cell / 2f);
            pose.scale(iconScale * cell / 46f, iconScale * cell / 46f);
            g.renderItem(c.icon, -8, -8);
            pose.popMatrix();
        }
        g.disableScissor();
        // side shading so the centre pops
        for (int k = 0; k < 6; k++) {
            int w = cell / 6;
            int a = argb(0x000000, opacity * (0.55 - k * 0.09));
            g.fill(reelX + k * w, cy, reelX + (k + 1) * w, cy + cell, a);
            g.fill(reelX + reelW - (k + 1) * w, cy, reelX + reelW - k * w, cy + cell, a);
        }
        // centre indicator
        int ccx = reelX + reelW / 2;
        int frame = argb(spinning ? accent : winner.color, fade);
        if (spinning && prog > 0.55) {              // glow + pulse as the reel approaches the stop
            double glow = (prog - 0.55) / 0.45 * (0.55 + 0.45 * Math.sin(now / 55_000_000.0));
            for (int k = 1; k <= 4; k++) {
                int a = argb(accent, fade * glow * (0.35 - k * 0.07));
                int gx0 = ccx - cell / 2 - 2 - k, gx1 = ccx + cell / 2 + 2 + k;
                g.fill(gx0, cy - 2 - k, gx1, cy - 1 - k, a);
                g.fill(gx0, cy + cell + 1 + k, gx1, cy + cell + 2 + k, a);
                g.fill(gx0, cy - 2 - k, gx0 + 1, cy + cell + 2 + k, a);
                g.fill(gx1 - 1, cy - 2 - k, gx1, cy + cell + 2 + k, a);
            }
        }
        int fx0 = ccx - cell / 2, fx1 = ccx + cell / 2;
        int thick = spinning ? 2 : 3;
        g.fill(fx0, cy - 2, fx1, cy - 2 + thick, frame);
        g.fill(fx0, cy + cell + 2 - thick, fx1, cy + cell + 2, frame);
        g.fill(fx0, cy - 2, fx0 + thick, cy + cell + 2, frame);
        g.fill(fx1 - thick, cy - 2, fx1, cy + cell + 2, frame);
        for (int k = 0; k < 5; k++) {   // triangles pointing at the winner
            g.fill(ccx - (5 - k), cy - 8 + k, ccx + (5 - k), cy - 7 + k, frame);
            g.fill(ccx - (5 - k), cy + cell + 7 - k, ccx + (5 - k), cy + cell + 8 - k, frame);
        }
        boolean rareReveal = !spinning && b(st, "rareEffects", true) && winner.big();
        if (rareReveal) {
            // bigger centred icon over the winning tile
            float pop = (float) Math.min(1, revealMs / 220.0);
            float sc = (float) ((2.0 + 1.6 * pop) * cell / 46f + 0.15 * Math.sin(revealMs / 120.0));
            g.fill(ccx - cell, cy - 4, ccx + cell, cy + cell + 4, argb(winner.rarityColor, fade * 0.18 * pop));
            pose.pushMatrix();
            pose.translate((float) ccx, cy + cell / 2f);
            pose.scale(sc, sc);
            g.renderItem(winner.icon, -8, -8);
            pose.popMatrix();
            // animated rarity border around the whole panel
            int len = 2 * panelW + 2 * panelH, head = (int) ((now / 3_000_000L) % len);
            for (int k = 0; k < 60; k++) {
                int q = (head + k * 3) % len, px, py;
                if (q < panelW) { px = q; py = 0; }
                else if (q < panelW + panelH) { px = panelW - 2; py = q - panelW; }
                else if (q < 2 * panelW + panelH) { px = panelW - 2 - (q - panelW - panelH); py = panelH - 2; }
                else { px = 0; py = panelH - 2 - (q - 2 * panelW - panelH); }
                g.fill(px, py, px + 2, py + 2, argb(mix(winner.rarityColor, 0xFFFFFF, k % 3 == 0 ? 0.6 : 0.1), fade));
            }
        }
        cy += cell + 6;

        // ---- label strip ----
        Cell centre = sp.cells.get(sp.reel[Math.max(0, Math.min(sp.reel.length - 1, centerIndex))]);
        if (spinning) {
            g.drawCenteredString(font, centre.name, panelW / 2, cy + 4, argb(0xFFFFFF, fade * 0.85));
        } else {
            float pulse = (float) (1.6 + 0.12 * Math.sin(revealMs / 110.0));
            pose.pushMatrix();
            pose.translate(panelW / 2f, cy + 1);
            pose.scale(pulse, pulse);
            g.drawCenteredString(font, winner.name, 0, 0, argb(mix(winner.color, 0xFFFFFF, 0.15), fade));
            pose.popMatrix();
            if (b(st, "showChance", true)) {
                String tag = winner.rarity + String.format(Locale.ROOT, sp.chance < 0.01 ? " • %.2f%% CHANCE" : " • %.1f%% CHANCE", sp.chance * 100);
                g.drawCenteredString(font, tag, panelW / 2, cy + 16, argb(mix(winner.rarityColor, 0xFFFFFF, 0.35), fade));
            }
            if (b(st, "announceViewer", true) && !sp.message.isEmpty()) {
                int mw = font.width(sp.message);
                float ms = mw > panelW - 8 ? (panelW - 8) / (float) mw : 1f;
                pose.pushMatrix();
                pose.translate(panelW / 2f, cy + 27);
                pose.scale(ms, ms);
                g.drawCenteredString(font, sp.message, 0, 0, argb(0xFFFFFF, fade));
                pose.popMatrix();
            }
        }
        pose.popMatrix();

        // ---- particles (screen space) ----
        for (Iterator<Particle> it = particles.iterator(); it.hasNext(); ) {
            Particle p = it.next();
            p.life -= dt;
            if (p.life <= 0) { it.remove(); continue; }
            p.vy += 220 * dt;
            p.x += p.vx * dt;
            p.y += p.vy * dt;
            float a = (float) (Math.min(1, p.life / p.max * 1.4) * fade);
            int sz = Math.max(1, Math.round(p.size * (float) scale));
            g.fill(Math.round(p.x), Math.round(p.y), Math.round(p.x) + sz, Math.round(p.y) + sz, argb(p.color, a));
        }
    }
}
