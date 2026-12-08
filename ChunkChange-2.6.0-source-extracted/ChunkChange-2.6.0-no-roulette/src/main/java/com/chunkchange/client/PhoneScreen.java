package com.chunkchange.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/** Transparent, non-pausing cursor screen to click the phone's pause/play button. Esc closes it. */
public class PhoneScreen extends Screen {
    public PhoneScreen() { super(Component.literal("LIVE Chat Phone")); }

    @Override public boolean isPauseScreen() { return false; }

    @Override public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float delta) { }

    @Override
    public boolean mouseClicked(MouseButtonEvent e, boolean doubleClick) {
        if (PhoneOverlay.clickAt(e.x(), e.y(), width, height)) return true;
        onClose();   // clicking anywhere else gives control back
        return true;
    }

    @Override
    public void tick() { if (!PhoneOverlay.visible()) onClose(); }
}
