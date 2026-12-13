package com.worldregen;

import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.RandomAccessFile;
import java.nio.channels.FileChannel;
import java.nio.channels.FileLock;
import java.nio.file.Files;
import java.nio.file.Path;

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
                "#Minecraft server properties\nlevel-name=world\nlevel-seed=123\nserver-port=25567\n");
    }

    private static String seed(Path gameDir) throws Exception {
        return ResetCore.property(gameDir.resolve("server.properties"), "level-seed", "");
    }

    @Test
    void resetDeletesTheWorldAndRollsTheSeed(@TempDir Path gameDir) throws Exception {
        writeWorld(gameDir);
        writeProps(gameDir);
        ResetCore.Result r = ResetCore.reset(gameDir, "world");
        assertTrue(r.ok(), r.message());
        assertFalse(Files.exists(gameDir.resolve("world")));
        assertFalse(Files.exists(gameDir.resolve(ResetCore.TRASH_DIR)) && Files.list(gameDir.resolve(ResetCore.TRASH_DIR)).findAny().isPresent(),
                "the moved old world is deleted");
        assertNotEquals("123", seed(gameDir));
        assertEquals("25567", ResetCore.property(gameDir.resolve("server.properties"), "server-port", ""));
    }

    @Test
    void missingWorldFolderChangesNothing(@TempDir Path gameDir) throws Exception {
        writeProps(gameDir);
        ResetCore.Result r = ResetCore.reset(gameDir, "world");
        assertTrue(r.ok(), r.message());
        assertEquals("123", seed(gameDir), "the launcher already rolled the seed when it moved the world");
    }

    @Test
    void aLockedWorldIsKeptWholeNeverHalfDeleted(@TempDir Path gameDir) throws Exception {
        Assumptions.assumeTrue(System.getProperty("os.name", "").toLowerCase().contains("win"),
                "only Windows refuses to move a folder with an open file");
        writeWorld(gameDir);
        writeProps(gameDir);
        Path region = gameDir.resolve("world/region/r.0.0.mca");
        try (RandomAccessFile f = new RandomAccessFile(region.toFile(), "rw"); FileChannel ch = f.getChannel(); FileLock lock = ch.lock()) {
            ResetCore.Result r = ResetCore.reset(gameDir, "world");
            assertFalse(r.ok(), r.message());
        }
        assertTrue(Files.isRegularFile(gameDir.resolve("world/level.dat")));
        assertTrue(Files.isRegularFile(gameDir.resolve("world/playerdata/abc.dat")));
        assertTrue(Files.isRegularFile(gameDir.resolve("world/DIM1/region/r.0.0.mca")));
        assertEquals(4, Files.size(region));
        assertEquals("123", seed(gameDir), "no new seed for a world that was kept");
    }

    @Test
    void oldWorldsLeftByAnEarlierStartAreCleared(@TempDir Path gameDir) throws Exception {
        writeProps(gameDir);
        Path left = gameDir.resolve(ResetCore.TRASH_DIR).resolve("world-old/region/r.0.0.mca");
        Files.createDirectories(left.getParent());
        Files.write(left, new byte[]{1});
        assertTrue(ResetCore.reset(gameDir, "world").ok());
        assertFalse(Files.exists(gameDir.resolve(ResetCore.TRASH_DIR)));
    }

    @Test
    void retiredMarkersAreRemoved(@TempDir Path gameDir) throws Exception {
        writeProps(gameDir);
        Files.createDirectories(gameDir.resolve("config"));
        Files.writeString(gameDir.resolve("config/worldregen-pending.txt"), "x");
        Files.writeString(gameDir.resolve("config/worldregen-fresh-spawn.txt"), "x");
        assertTrue(ResetCore.reset(gameDir, "world").ok());
        assertFalse(Files.exists(gameDir.resolve("config/worldregen-pending.txt")));
        assertFalse(Files.exists(gameDir.resolve("config/worldregen-fresh-spawn.txt")));
    }

    @Test
    void levelNameOutsideTheServerIsRefused(@TempDir Path gameDir) throws Exception {
        writeProps(gameDir);
        Path outside = gameDir.resolve("../outside-world");
        assertFalse(ResetCore.reset(gameDir, "../outside-world").ok());
        assertFalse(Files.exists(outside.resolve("level.dat")));
    }

    @Test
    void seedIsDifferentEveryReset(@TempDir Path gameDir) throws Exception {
        writeProps(gameDir);
        String a = ResetCore.rollSeed(gameDir.resolve("server.properties"));
        String b = ResetCore.rollSeed(gameDir.resolve("server.properties"));
        assertNotEquals(a, b);
        assertEquals(b, seed(gameDir));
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
