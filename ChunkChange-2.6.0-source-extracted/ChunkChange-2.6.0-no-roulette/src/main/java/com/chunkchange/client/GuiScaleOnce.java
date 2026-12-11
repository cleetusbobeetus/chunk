package com.chunkchange.client;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;

import java.nio.file.Files;
import java.nio.file.Path;

/**
 * LeveL Up Legends games are laid out for GUI scale 2: the held phone, its chat and the HUD are sized from it. A new PC
 * often starts on Auto (4 on a 1080p screen) and the phone was too small to read until the player changed the GUI scale
 * by hand (owner, 2026-12-10). On the first join on this PC the scale is set to 2 and the screen layout is redone, once:
 * a scale the player picks afterwards is kept. The marker is shared by every LeveL Up Legends mod (AnyChunk, Mob Spawn,
 * FREEFALL), so it happens only once whichever game is played first.
 */
public final class GuiScaleOnce {
    static final String MARKER = "level-up-legends-guiscale-2.done";

    private GuiScaleOnce() {}

    public static void onJoin() {
        Minecraft mc = Minecraft.getInstance();
        mc.execute(() -> {
            Path marker = FabricLoader.getInstance().getConfigDir().resolve(MARKER);
            if (Files.exists(marker)) return;
            try {
                if (mc.options.guiScale().get() != 2) {
                    mc.options.guiScale().set(2);
                    mc.options.save();
                }
                mc.resizeDisplay();
                Files.createDirectories(marker.getParent());
                Files.writeString(marker, "GUI scale 2 was set once by LeveL Up Legends. Change it any time in Options > Video Settings.\n");
            } catch (Exception ignored) {
                // a read-only config folder: try again next join
            }
        });
    }
}
