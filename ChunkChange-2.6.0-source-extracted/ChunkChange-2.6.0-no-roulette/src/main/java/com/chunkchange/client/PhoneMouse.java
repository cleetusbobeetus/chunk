package com.chunkchange.client;

import net.minecraft.client.Minecraft;
import org.joml.Vector2f;
import org.lwjgl.glfw.GLFW;

/**
 * The mouse while the phone is out, the same as the FREEFALL dropper phone (ShooterClient PhoneMouse). There is no
 * screen, so the player keeps moving, sprinting and jumping the whole time:
 * <ul>
 *   <li>the wheel scrolls the chat (the camera still turns with the mouse);</li>
 *   <li>middle mouse frees the cursor: drag the chat or its bar with the left button, the camera holds still; middle
 *   mouse again (or putting the phone away) takes the mouse back.</li>
 * </ul>
 * Only with the phone out; everywhere else the mouse is untouched.
 */
public final class PhoneMouse {
    private static final double WHEEL_PIXELS = 18;
    private static boolean cursor;
    private static boolean draggingBar, draggingText;
    private static double lastY;

    private PhoneMouse() {}

    private static boolean live() {
        Minecraft mc = Minecraft.getInstance();
        return mc.player != null && mc.screen == null && PhoneOverlay.raised() && !mc.options.hideGui;
    }

    public static boolean cursor() { return cursor; }

    public static void enterCursor() {
        cursor = true;
        Minecraft.getInstance().mouseHandler.releaseMouse();
    }

    public static void leaveCursor() {
        boolean was = cursor;
        cursor = false;
        draggingBar = draggingText = false;
        Minecraft mc = Minecraft.getInstance();
        if (was && mc.screen == null && !mc.mouseHandler.isMouseGrabbed()) mc.mouseHandler.grabMouse();
    }

    /** Once per tick: cursor mode ends when the phone goes away or a menu (Esc, inventory) took the mouse. */
    public static void tick(Minecraft mc) {
        if (!cursor) return;
        if (mc.player == null || !PhoneOverlay.raised()) { leaveCursor(); return; }
        if (mc.screen == null && mc.mouseHandler.isMouseGrabbed()) { cursor = false; draggingBar = draggingText = false; }
    }

    /** Wheel notch. True = taken by the phone. */
    public static boolean scroll(double notches) {
        if (!live() || notches == 0) return false;
        PhoneChatView.scrollBy(notches * WHEEL_PIXELS, PhoneOverlay.maxScroll());
        return true;
    }

    /** Mouse button (action 1 press, 0 release). True = taken by the phone. */
    public static boolean button(int button, int action) {
        Minecraft mc = Minecraft.getInstance();
        boolean press = action == GLFW.GLFW_PRESS;
        // Middle mouse (pick block) with the phone out frees the cursor; again takes the mouse back.
        if (button == GLFW.GLFW_MOUSE_BUTTON_MIDDLE && live()) {
            if (press) { if (cursor) leaveCursor(); else enterCursor(); }
            return true;
        }
        if (!cursor) return false;
        if (!live()) { leaveCursor(); return false; }
        if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
            if (!press) { draggingBar = draggingText = false; return true; }
            Vector2f l = local(mc);
            if (PhoneOverlay.onBar(l.x, l.y)) { draggingBar = true; PhoneOverlay.jumpBar(l.y); }
            else if (PhoneOverlay.onChat(l.x, l.y)) { draggingText = true; lastY = l.y; }
            return true;
        }
        return true; // no attacking or placing with the cursor out
    }

    /** Each frame while drawing the phone: follows a drag. */
    static void frame() {
        if (!cursor || !(draggingBar || draggingText)) return;
        Vector2f l = local(Minecraft.getInstance());
        if (draggingBar) PhoneOverlay.jumpBar(l.y);
        else {
            PhoneChatView.scrollBy(l.y - lastY, PhoneOverlay.maxScroll()); // drag down = older lines, like a phone
            lastY = l.y;
        }
    }

    /** The mouse in phone units (the phone is scaled and tilted). */
    private static Vector2f local(Minecraft mc) {
        double mx = mc.mouseHandler.getScaledXPos(mc.getWindow()), my = mc.mouseHandler.getScaledYPos(mc.getWindow());
        return PhoneOverlay.toLocal(mx, my, mc.getWindow().getGuiScaledWidth(), mc.getWindow().getGuiScaledHeight());
    }
}
