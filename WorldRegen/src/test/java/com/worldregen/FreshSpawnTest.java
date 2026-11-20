package com.worldregen;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class FreshSpawnTest {

    @Test
    void clearsPlayerPositionsButKeepsAdvancements(@TempDir Path gameDir) throws Exception {
        Path pd = gameDir.resolve("world/playerdata");
        Path adv = gameDir.resolve("world/advancements");
        Files.createDirectories(pd);
        Files.createDirectories(adv);
        Files.write(pd.resolve("abc.dat"), new byte[]{1});
        Files.write(pd.resolve("abc.dat_old"), new byte[]{2});
        Files.write(adv.resolve("abc.json"), new byte[]{3});

        assertEquals(2, ResetCore.clearPlayerData(gameDir, "world"));
        assertFalse(Files.exists(pd.resolve("abc.dat")));
        assertFalse(Files.exists(pd.resolve("abc.dat_old")));
        assertTrue(Files.exists(adv.resolve("abc.json")), "advancements must be kept");
    }

    @Test
    void missingPlayerFolderIsHarmless(@TempDir Path gameDir) throws Exception {
        assertEquals(0, ResetCore.clearPlayerData(gameDir, "world"));
    }
}
