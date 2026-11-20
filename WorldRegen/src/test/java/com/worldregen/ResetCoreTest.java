package com.worldregen;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

class ResetCoreTest {

    private static void writeWorld(Path gameDir) throws Exception {
        Path w = gameDir.resolve("world");
        Files.createDirectories(w.resolve("region"));
        Files.createDirectories(w.resolve("DIM1/region"));
        Files.createDirectories(w.resolve("DIM-1/region"));
        Files.createDirectories(w.resolve("playerdata"));
        Files.write(w.resolve("level.dat"), new byte[]{1, 2, 3});
        Files.write(w.resolve("region/r.0.0.mca"), new byte[]{4, 5, 6, 7});
        Files.write(w.resolve("DIM1/region/r.0.0.mca"), new byte[]{8, 9});
        Files.write(w.resolve("DIM-1/region/r.0.0.mca"), new byte[]{10});
        Files.write(w.resolve("playerdata/abc.dat"), new byte[]{11, 12});
    }

    private static void writeProps(Path gameDir) throws Exception {
        Files.writeString(gameDir.resolve("server.properties"),
                "#Minecraft server properties\nlevel-name=world\nlevel-seed=\nserver-port=25567\n");
    }

    @Test
    void noMarkerMeansNoChange(@TempDir Path gameDir) throws Exception {
        writeWorld(gameDir);
        writeProps(gameDir);
        assertNull(ResetCore.runIfPending(gameDir, "world"));
        assertTrue(Files.isRegularFile(gameDir.resolve("world/level.dat")));
    }

    @Test
    void scheduledResetReplacesWorldAndSeed(@TempDir Path gameDir) throws Exception {
        writeWorld(gameDir);
        writeProps(gameDir);
        ResetCore.schedule(gameDir, "tester");
        assertTrue(ResetCore.isPending(gameDir));

        ResetCore.Result r = ResetCore.runIfPending(gameDir, "world");
        assertNotNull(r);
        assertTrue(r.ok(), r.message());
        assertEquals(5, r.files());
        assertEquals(3 + 4 + 2 + 1 + 2, r.bytes());

        // Old world is gone and the marker is cleared (no backup is kept).
        assertFalse(Files.exists(gameDir.resolve("world")));
        assertFalse(ResetCore.isPending(gameDir));

        // New seed was written, other properties kept.
        String seed = ResetCore.property(gameDir.resolve("server.properties"), "level-seed", "");
        assertFalse(seed.isEmpty());
        assertEquals("25567", ResetCore.property(gameDir.resolve("server.properties"), "server-port", ""));
    }

    @Test
    void seedIsDifferentEveryReset(@TempDir Path gameDir) throws Exception {
        writeProps(gameDir);
        String a = ResetCore.rollSeed(gameDir.resolve("server.properties"));
        String b = ResetCore.rollSeed(gameDir.resolve("server.properties"));
        assertNotEquals(a, b);
        assertEquals(b, ResetCore.property(gameDir.resolve("server.properties"), "level-seed", ""));
    }

    @Test
    void missingWorldFolderIsHarmlessAndClearsMarker(@TempDir Path gameDir) throws Exception {
        ResetCore.schedule(gameDir, "tester");
        ResetCore.Result r = ResetCore.runIfPending(gameDir, "world");
        assertTrue(r.ok());
        assertFalse(ResetCore.isPending(gameDir));
    }

    @Test
    void cancelRemovesMarker(@TempDir Path gameDir) throws Exception {
        ResetCore.schedule(gameDir, "tester");
        assertTrue(ResetCore.cancel(gameDir));
        assertFalse(ResetCore.isPending(gameDir));
        assertFalse(ResetCore.cancel(gameDir));
    }

    @Test
    void propertyParsingIgnoresCommentsAndWhitespace(@TempDir Path gameDir) throws Exception {
        Path p = gameDir.resolve("server.properties");
        Files.writeString(p, "# level-name=nope\n  level-name = myworld \nlevel-seed=\n");
        assertEquals("myworld", ResetCore.property(p, "level-name", "world"));
        assertEquals("", ResetCore.property(p, "level-seed", "fallback"));
        assertEquals("fallback", ResetCore.property(p, "missing", "fallback"));
    }
}
