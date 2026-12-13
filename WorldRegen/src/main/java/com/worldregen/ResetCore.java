package com.worldregen;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Stream;

/**
 * Pure file logic for the fresh world at server start. It has no Minecraft dependencies so it can be unit tested.
 *
 * Order: move the old world aside in one rename, roll a new level-seed, then delete the moved folder. A failed rename
 * changes nothing (the server loads the old world, whole); a failed delete leaves the moved folder for the next start
 * to clear. The live world folder is never left half-deleted.
 */
public final class ResetCore {
    public static final String KEEP_MARKER_NAME = "worldregen-keep.txt";
    /** Old worlds wait here to be deleted (same drive as the server, so moving them is a rename). */
    static final String TRASH_DIR = ".worldregen-old-worlds";
    /** Marker files of WorldRegen 1.0/1.1 (and Mob Spawn's old copy): nothing reads them any more. */
    private static final String[] RETIRED_MARKERS = {"worldregen-pending.txt", "worldregen-fresh-spawn.txt"};
    private static final DateTimeFormatter STAMP = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss-SSS");
    private static final SecureRandom RANDOM = new SecureRandom();

    private ResetCore() {}

    public record Result(boolean ok, String message) {}

    /** Marker written by /worldregen restart keep: the next start keeps the world instead of starting fresh. */
    public static Path keepMarkerPath(Path gameDir) {
        return gameDir.resolve("config").resolve(KEEP_MARKER_NAME);
    }

    /** Reads one key from server.properties, or returns the default when missing. */
    public static String property(Path serverProperties, String key, String fallback) throws IOException {
        if (!Files.isRegularFile(serverProperties)) return fallback;
        for (String raw : Files.readAllLines(serverProperties)) {
            String line = raw.trim();
            if (line.startsWith("#") || line.isEmpty()) continue;
            int eq = line.indexOf('=');
            if (eq > 0 && line.substring(0, eq).trim().equals(key)) {
                return line.substring(eq + 1).trim();
            }
        }
        return fallback;
    }

    /** A brand-new world at this start: called during mod loading, before the server opens the world folder. */
    public static Result reset(Path gameDir, String levelName) {
        Path world = gameDir.resolve(levelName).normalize();
        if (!world.getParent().equals(gameDir.normalize())) {
            return new Result(false, "level-name \"" + levelName + "\" is not a folder inside the server; the world was not changed");
        }
        String leftover = purgeTrash(gameDir);
        try {
            for (String m : RETIRED_MARKERS) Files.deleteIfExists(gameDir.resolve("config").resolve(m));
            if (!Files.isDirectory(world)) {
                // The launcher's Play already moved the world to legendary-ups-backups/last-world and rolled the seed.
                return new Result(true, "no world folder at " + world + "; nothing to reset" + leftover);
            }
            Path trash = gameDir.resolve(TRASH_DIR).resolve(levelName + "-" + LocalDateTime.now().format(STAMP));
            Files.createDirectories(trash.getParent());
            try {
                Files.move(world, trash, StandardCopyOption.ATOMIC_MOVE);
            } catch (IOException e) {
                // A file in the world is locked (another program has it open): keep the whole world, never half of it.
                return new Result(false, "could not move the old world aside (" + e + "); the world was kept as it is");
            }
            String seed = rollSeed(gameDir.resolve("server.properties"));
            boolean gone = deleteQuietly(trash);
            return new Result(true, "world reset with new level-seed " + seed + ". Old world deleted"
                    + (gone ? "" : " (some files were locked; they are removed at the next start)") + "." + leftover);
        } catch (IOException | RuntimeException e) {
            return new Result(false, "reset failed: " + e + "; the world folder was not touched");
        }
    }

    /** Deletes old worlds a locked file kept at an earlier start. Returns a note for the log ("" when nothing was left). */
    static String purgeTrash(Path gameDir) {
        Path trash = gameDir.resolve(TRASH_DIR);
        if (!Files.isDirectory(trash)) return "";
        return deleteQuietly(trash) ? " (cleared old worlds left by an earlier start)" : " (old worlds in " + TRASH_DIR + " are still locked)";
    }

    /** Writes a fresh random level-seed into server.properties (keeps every other line as it is). */
    static String rollSeed(Path serverProperties) throws IOException {
        String seed = Long.toString(RANDOM.nextLong());
        List<String> lines = Files.isRegularFile(serverProperties)
                ? Files.readAllLines(serverProperties)
                : new java.util.ArrayList<>();
        boolean replaced = false;
        for (int i = 0; i < lines.size(); i++) {
            String t = lines.get(i).trim();
            if (!t.startsWith("#") && t.startsWith("level-seed") && t.substring(10).trim().startsWith("=")) {
                lines.set(i, "level-seed=" + seed);
                replaced = true;
            }
        }
        if (!replaced) lines.add("level-seed=" + seed);
        Path tmp = serverProperties.resolveSibling(serverProperties.getFileName() + ".tmp");
        Files.write(tmp, lines);
        Files.move(tmp, serverProperties, StandardCopyOption.REPLACE_EXISTING);
        return seed;
    }

    /** Deletes a folder tree; returns false (keeping what could not be deleted) instead of throwing. */
    static boolean deleteQuietly(Path root) {
        boolean all = true;
        try (Stream<Path> walk = Files.walk(root)) {
            for (Path p : walk.sorted(Comparator.reverseOrder()).toList()) {
                try { Files.delete(p); } catch (IOException e) { all = false; }
            }
        } catch (IOException e) {
            return false;
        }
        return all;
    }
}
