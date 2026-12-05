package com.chunkchange.client;

import com.chunkchange.ChunkChange;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.ResourceLocation;

/**
 * The Legendary Stone display font (assets/chunkchange/font/legendary.ttf, from LegendaryStone-WebFont-Kit).
 *
 * <p>Text drawn through this class uses the stone font. Characters the kit has no glyph for (emoji, most
 * non-Latin letters from player names) are drawn in Minecraft's normal font instead, so they never show
 * up as empty boxes.
 */
public final class StoneFont {
    public static final ResourceLocation ID =
            ResourceLocation.fromNamespaceAndPath(ChunkChange.MOD_ID, "legendary");

    private static final Style STONE = Style.EMPTY.withFont(new FontDescription.Resource(ID));

    /** Codepoints the kit's flat font has glyphs for (177 mappings, from its cmap). */
    private static final int[] COVERED = {
        32,33,34,35,36,37,38,39,40,41,42,43,44,45,46,47,48,49,50,51,52,53,54,55,56,57,58,59,60,61,62,63,64,65,66,
        67,68,69,70,71,72,73,74,75,76,77,78,79,80,81,82,83,84,85,86,87,88,89,90,91,92,93,94,95,96,97,98,99,100,
        101,102,103,104,105,106,107,108,109,110,111,112,113,114,115,116,117,118,119,120,121,122,123,124,125,126,
        160,163,169,174,176,192,193,194,195,196,197,198,199,200,201,202,203,204,205,206,207,208,209,210,211,212,
        213,214,215,216,217,218,219,220,221,222,223,224,225,226,227,228,229,230,231,232,233,234,235,236,237,238,
        239,240,241,242,243,244,245,246,247,248,249,250,251,252,253,254,255,338,339,8211,8212,8216,8217,8218,
        8220,8221,8222,8226,8230,8364
    };

    private StoneFont() {}

    private static boolean covered(int cp) {
        for (int c : COVERED) {
            if (c == cp) return true;
        }
        return false;
    }

    /** Text as a component: covered runs in the stone font, everything else in the default font. */
    public static MutableComponent of(String text) {
        MutableComponent out = Component.empty();
        if (text == null || text.isEmpty()) return out;
        StringBuilder run = new StringBuilder();
        boolean runStone = true;
        for (int i = 0; i < text.length(); ) {
            int cp = text.codePointAt(i);
            boolean stone = covered(cp);
            if (!run.isEmpty() && stone != runStone) {
                out.append(piece(run.toString(), runStone));
                run.setLength(0);
            }
            runStone = stone;
            run.appendCodePoint(cp);
            i += Character.charCount(cp);
        }
        out.append(piece(run.toString(), runStone));
        return out;
    }

    private static MutableComponent piece(String s, boolean stone) {
        return Component.literal(s).setStyle(stone ? STONE : Style.EMPTY);
    }

    public static int width(Font font, String text) {
        return font.width(of(text));
    }

    public static void draw(GuiGraphics g, Font font, String text, int x, int y, int color) {
        g.drawString(font, of(text), x, y, color, false);
    }

    public static void draw(GuiGraphics g, Font font, String text, int x, int y, int color, boolean shadow) {
        g.drawString(font, of(text), x, y, color, shadow);
    }

    public static void drawCentered(GuiGraphics g, Font font, String text, int x, int y, int color) {
        g.drawCenteredString(font, of(text), x, y, color);
    }
}
