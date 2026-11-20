package com.chunkchange;

/** Where the private streamer panel sits on screen. Offsets (hudX/hudY) move it away from the edge. */
public enum PanelAnchor {
    TOP_LEFT, LEFT_CENTER, BOTTOM_LEFT, TOP_RIGHT, RIGHT_CENTER, BOTTOM_RIGHT;

    /** @return {x, y} top-left corner of a panel of the given (already scaled) size. */
    public int[] place(int screenW, int screenH, int panelW, int panelH, int offX, int offY) {
        int x, y;
        switch (this) {
            case TOP_LEFT -> { x = offX; y = offY; }
            case BOTTOM_LEFT -> { x = offX; y = screenH - panelH - offY; }
            case TOP_RIGHT -> { x = screenW - panelW - offX; y = offY; }
            case RIGHT_CENTER -> { x = screenW - panelW - offX; y = (screenH - panelH) / 2 + offY; }
            case BOTTOM_RIGHT -> { x = screenW - panelW - offX; y = screenH - panelH - offY; }
            default -> { x = offX; y = (screenH - panelH) / 2 + offY; } // LEFT_CENTER
        }
        return new int[]{x, y};
    }
}
