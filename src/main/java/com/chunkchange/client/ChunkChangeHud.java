package com.chunkchange.client;

import com.chunkchange.HudStatePayload;
import com.chunkchange.PanelAnchor;
import com.chunkchange.VoteRound;
import net.minecraft.ChatFormatting;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.joml.Matrix3x2fStack;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Client HUD.
 *  - Private vote panel (only if the server marks this player as a panel viewer, the local /ccpanel switch is on
 *    and F1 is off): leading block with icon, countdown bar, top 5 with icons and share bars.
 *  - Jail popup for the jailed player.
 * Exposes the panel's last screen rectangle so the RNG overlay never overlaps it.
 */
public final class ChunkChangeHud {
    private static volatile HudStatePayload state;
    private static volatile long recvNanos;
    private static volatile int[] panelRect;     // x, y, w, h in GUI pixels (null when hidden)

    private static final VoteRound.Phase[] PHASES = VoteRound.Phase.values();
    private static final PanelAnchor[] ANCHORS = PanelAnchor.values();
    private static final Map<String, ItemStack> ICONS = new HashMap<>();

    private static final int GOLD = 0xF5B942, PANEL_TOP = 0x141821, PANEL_BOTTOM = 0x0B0D12;

    private ChunkChangeHud() {}

    public static void accept(HudStatePayload payload) {
        state = payload;
        recvNanos = System.nanoTime();
    }

    public static void clear() {
        state = null;
        panelRect = null;
    }

    /** Where the vote panel was last drawn, or null if not visible. */
    public static int[] lastPanelRect() { return panelRect; }

    private static String secs(long ms) {
        return String.format(Locale.ROOT, "%.1f", Math.max(0, ms) / 1000.0);
    }

    static ItemStack icon(String id) {
        if (id == null || id.isEmpty()) return ItemStack.EMPTY;
        return ICONS.computeIfAbsent(id, k -> {
            ResourceLocation rl = ResourceLocation.tryParse(k);
            Item item = rl == null ? null : BuiltInRegistries.ITEM.getOptional(rl).orElse(null);
            return item == null || item == Items.AIR ? ItemStack.EMPTY : new ItemStack(item);
        });
    }

    /** Called every frame by Fabric's HudElementRegistry. */
    public static void render(GuiGraphics g, DeltaTracker deltaTracker) {
        HudStatePayload s = state;
        Minecraft mc = Minecraft.getInstance();
        if (s == null || mc.options.hideGui) { panelRect = null; return; }
        Font font = mc.font;
        long elapsed = (System.nanoTime() - recvNanos) / 1_000_000L;

        VoteRound.Phase phase = s.phase() >= 0 && s.phase() < PHASES.length ? PHASES[s.phase()] : VoteRound.Phase.IDLE;
        if (s.showPanel() && ClientSettings.panelShown() && phase != VoteRound.Phase.IDLE) {
            drawVotePanel(g, mc, font, s, phase, elapsed);
        } else {
            panelRect = null;
        }

        // ---------- jail popup (only the jailed player receives jailMsLeft > 0) ----------
        long jailLeft = s.jailMsLeft() - elapsed;
        if (s.showJailPopup() && s.jailMsLeft() > 0 && jailLeft > 0) {
            Component text = StoneFont.of("JAILED BY " + s.jailer() + " — " + secs(jailLeft) + "s")
                    .withStyle(ChatFormatting.BOLD);
            int sw = mc.getWindow().getGuiScaledWidth();
            int sh = mc.getWindow().getGuiScaledHeight();
            float scale = s.hudScale() * 1.5f;
            int w = font.width(text);
            Matrix3x2fStack pose = g.pose();
            pose.pushMatrix();
            pose.translate(sw / 2f + s.jailHudX(), sh / 2f + s.jailHudY());
            pose.scale(scale, scale);
            g.fill(-w / 2 - 6, -6, w / 2 + 6, 15, 0xA0000000);
            g.drawString(font, text, -w / 2, 0, 0xFFFF5555);
            pose.popMatrix();
        }
    }

    private static void drawVotePanel(GuiGraphics g, Minecraft mc, Font font, HudStatePayload s, VoteRound.Phase phase, long elapsed) {
        final int pad = 6, rowH = 18, w = 150;
        boolean inter = phase == VoteRound.Phase.INTERMISSION;
        int rows = inter ? 0 : s.top().size();
        boolean flash = s.flashMsLeft() - elapsed > 0 && !s.flashName().isEmpty();
        int h = pad + 10 + (flash ? 12 : 0) + 22 + 8 + rows * rowH + 12 + pad;

        float scale = s.hudScale();
        int sw = mc.getWindow().getGuiScaledWidth();
        int sh = mc.getWindow().getGuiScaledHeight();
        int scaledW = Math.round(w * scale), scaledH = Math.round(h * scale);
        PanelAnchor anchor = s.anchor() >= 0 && s.anchor() < ANCHORS.length ? ANCHORS[s.anchor()] : PanelAnchor.LEFT_CENTER;
        int[] xy = anchor.place(sw, sh, scaledW, scaledH, s.hudX(), s.hudY());
        panelRect = new int[]{xy[0], xy[1], scaledW, scaledH};

        Matrix3x2fStack pose = g.pose();
        pose.pushMatrix();
        pose.translate(xy[0], xy[1]);
        pose.scale(scale, scale);

        g.fillGradient(0, 0, w, h, 0xE6000000 | PANEL_TOP, 0xE6000000 | PANEL_BOTTOM);
        g.fill(0, 0, w, 1, 0xFF000000 | GOLD);
        g.fill(0, 0, 1, h, 0x80000000 | GOLD);

        int y = pad;
        StoneFont.draw(g, font, "CHUNKCHANGE • PRIVATE", pad, y, 0xFF8A93A8, false);
        y += 10;
        if (flash) {
            StoneFont.draw(g, font, "WINNER: " + s.flashName(), pad, y, 0xFF55FF55);
            y += 12;
        }

        if (inter) {
            StoneFont.draw(g, font, "Next round in " + secs(s.msLeft() - elapsed) + "s", pad, y + 6, 0xFFFFFFFF);
            y += 22;
        } else {
            // leading block: big icon + name
            ItemStack lead = icon(s.leadingIcon());
            if (!lead.isEmpty()) {
                pose.pushMatrix();
                pose.translate(pad, y + 1);
                pose.scale(1.25f, 1.25f);
                g.renderItem(lead, 0, 0);
                pose.popMatrix();
            }
            String leadName = s.leading().isEmpty() ? "no votes yet" : s.leading();
            g.drawString(font, StoneFont.of(leadName).withStyle(ChatFormatting.BOLD), pad + 24, y + 2, 0xFF000000 | GOLD);
            StoneFont.draw(g, font, "Round " + s.round() + " • " + s.voters() + " voters", pad + 24, y + 12, 0xFFB8BECC, false);
            y += 22;
        }
        // countdown bar
        long left = Math.max(0, s.msLeft() - elapsed);
        double frac = s.totalMs() <= 0 ? 0 : Math.min(1, left / (double) s.totalMs());
        g.fill(pad, y, w - pad, y + 4, 0xFF0C0F16);
        int barColor = frac < 0.25 ? 0xFFE5484D : 0xFF000000 | GOLD;
        g.fill(pad, y, pad + (int) Math.round((w - pad * 2) * frac), y + 4, barColor);
        StoneFont.draw(g, font, secs(left) + "s", w - pad - StoneFont.width(font, secs(left) + "s"), y - 9, 0xFFFFFFFF);
        y += 8;

        // top entries
        int maxCount = 1;
        for (HudStatePayload.Entry e : s.top()) maxCount = Math.max(maxCount, e.count());
        for (int i = 0; i < rows; i++) {
            HudStatePayload.Entry e = s.top().get(i);
            int ry = y + i * rowH;
            int barW = (int) Math.round((w - pad * 2 - 20) * (e.count() / (double) maxCount));
            g.fill(pad + 20, ry + 2, pad + 20 + barW, ry + rowH - 2, i == 0 ? 0x5545C1FF : 0x33FFFFFF);
            ItemStack it = icon(e.icon());
            if (!it.isEmpty()) g.renderItem(it, pad, ry + 1);
            String name = e.name();
            while (StoneFont.width(font, name) > w - pad * 2 - 46 && name.length() > 3) name = name.substring(0, name.length() - 2);
            StoneFont.draw(g, font, name, pad + 23, ry + 5, i == 0 ? 0xFF55FFFF : 0xFFDDDDDD);
            String c = Integer.toString(e.count());
            StoneFont.draw(g, font, c, w - pad - StoneFont.width(font, c), ry + 5, 0xFFFFFFFF);
        }
        y += rows * rowH;
        StoneFont.draw(g, font, "jobs " + s.queuedJobs(), pad, y + 2, 0xFF6B7385, false);
        pose.popMatrix();
    }
}
