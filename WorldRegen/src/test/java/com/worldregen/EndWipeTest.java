package com.worldregen;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** The outer End wipe finds every saved chunk and never touches the main island arena. */
class EndWipeTest {
    private static void mark(byte[] head, int localX, int localZ) {
        int i = 4 * (localX + localZ * 32);
        head[i + 2] = 2;   // sector offset 2
        head[i + 3] = 1;   // one sector
    }

    @Test
    void readsEveryChunkInTheRegionLocationTables(@TempDir Path dir) throws Exception {
        byte[] a = new byte[8192];
        mark(a, 0, 0); mark(a, 31, 31); mark(a, 5, 9);
        Files.write(dir.resolve("r.0.0.mca"), a);
        byte[] b = new byte[8192];
        mark(b, 31, 0);
        Files.write(dir.resolve("r.-2.1.mca"), b);
        Files.write(dir.resolve("r.bad.0.mca"), a);       // not a region name: skipped
        Files.write(dir.resolve("r.3.3.mca"), new byte[10]); // cut short: nothing in it
        List<Long> found = EndWipe.sorted(EndReset.savedChunks(dir));
        assertEquals(EndWipe.sorted(List.of(EndReset.pack(0, 0), EndReset.pack(31, 31), EndReset.pack(5, 9),
                EndReset.pack(-64 + 31, 32))), found);
    }

    @Test
    void packingRoundTrips() {
        for (int[] c : new int[][] {{0, 0}, {-1, 5}, {123456, -98765}, {-64 + 31, 32}}) {
            long p = EndReset.pack(c[0], c[1]);
            assertEquals(c[0], EndReset.x(p));
            assertEquals(c[1], EndReset.z(p));
        }
    }

    @Test
    void missingFolderIsEmpty(@TempDir Path dir) {
        assertTrue(EndReset.savedChunks(dir.resolve("nope")).isEmpty());
    }

    @Test
    void arenaIsTheMainIslandOnly() {
        assertTrue(EndReset.inArena(0, 0));
        assertTrue(EndReset.inArena(-8, 8));
        assertFalse(EndReset.inArena(9, 0));
        assertFalse(EndReset.inArena(0, -9));
        assertFalse(EndReset.inArena(64, 0));   // outer islands start about 1000 blocks out
    }

    static final class EndWipe {
        static List<Long> sorted(List<Long> in) { return in.stream().sorted().toList(); }
    }
}
