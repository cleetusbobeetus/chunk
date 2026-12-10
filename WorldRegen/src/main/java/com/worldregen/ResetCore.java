package com.worldregen;

import java.io.IOException;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.StandardCopyOption;
import java.nio.file.attribute.BasicFileAttributes;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Stream;

/**
 * Pure file logic for the world reset. It has no Minecraft dependencies so it can be unit tested.
 *
 * Reset order: roll a new level-seed, delete the old world, clear the marker.
 *
 * Failures are caught: the marker is cleared so a bad reset never retries on every start.
 */
public final class ResetCore {
    public static final String MARKER_NAME = "worldregen-pending.txt";
    public static final String KEEP_MARKER_NAME = "worldregen-keep.txt";
    private static final DateTimeFormatter STAMP = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss");
    private static final SecureRandom RANDOM = new SecureRandom();

    private ResetCore() {}

    public record Result(boolean ok, String message, Path backup, long files, long bytes) {}

    /** Relative path -> size for every file in a tree. Two trees match when these maps are equal. */
    record Tree(Map<String, Long> files) {
        long bytes() {
            return files.values().stream().mapToLong(Long::longValue).sum();
        }
    }

    public static Path markerPath(Path gameDir) {
        return gameDir.resolve("config").resolve(MARKER_NAME);
    }

    /** Marker written by /worldregen restart keep: the next start keeps the world instead of starting fresh. */
    public static Path keepMarkerPath(Path gameDir) {
        return gameDir.resolve("config").resolve(KEEP_MARKER_NAME);
    }

    public static boolean isPending(Path gameDir) {
        return Files.exists(markerPath(gameDir));
    }

    public static void schedule(Path gameDir, String by) throws IOException {
        Path marker = markerPath(gameDir);
        Files.createDirectories(marker.getParent());
        Files.writeString(marker, "scheduled " + LocalDateTime.now() + " by " + by + "\n");
    }

    public static boolean cancel(Path gameDir) throws IOException {
        return Files.deleteIfExists(markerPath(gameDir));
    }

    /** Returns null when no reset is pending. Called at server start, before any world loads. */
    public static Result runIfPending(Path gameDir, String levelName) {
        if (!isPending(gameDir)) return null;
        return reset(gameDir, levelName);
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

    public static Result reset(Path gameDir, String levelName) {
        Path world = gameDir.resolve(levelName);
        Path marker = markerPath(gameDir);
        try {
            if (!Files.isDirectory(world)) {
                Files.deleteIfExists(marker);
                return new Result(true, "no world folder at " + world + "; nothing to reset", null, 0, 0);
            }

            String seed = rollSeed(gameDir.resolve("server.properties"));
            Tree before = scan(world);
            deleteTree(world);
            Files.deleteIfExists(marker);
            return new Result(true,
                    "world reset with new level-seed " + seed + ". Old world deleted (no backup).",
                    null, before.files().size(), before.bytes());
        } catch (IOException | RuntimeException e) {
            // Clear the marker so a bad reset does not retry, and maybe delete again, on every start.
            try { Files.deleteIfExists(marker); } catch (IOException ignored) { }
            return new Result(false, "reset failed: " + e.getMessage(), null, 0, 0);
        }
    }

    /** Marker written by /worldregen restart: the next start clears saved player data so everyone spawns fresh. */
    public static Path freshSpawnMarker(Path gameDir) {
        return gameDir.resolve("config").resolve("worldregen-fresh-spawn.txt");
    }

    /** Deletes saved player data (inventory and position) for a level. Advancements and stats are kept. */
    public static int clearPlayerData(Path gameDir, String levelName) throws IOException {
        Path dir = gameDir.resolve(levelName).resolve("playerdata");
        if (!Files.isDirectory(dir)) return 0;
        int n = 0;
        try (Stream<Path> files = Files.list(dir)) {
            for (Path p : files.toList()) {
                String name = p.getFileName().toString();
                if (name.endsWith(".dat") || name.endsWith(".dat_old")) {
                    Files.delete(p);
                    n++;
                }
            }
        }
        return n;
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

    static Tree scan(Path root) throws IOException {
        Map<String, Long> files = new TreeMap<>();
        Files.walkFileTree(root, new SimpleFileVisitor<>() {
            @Override
            public FileVisitResult visitFile(Path file, BasicFileAttributes attrs) {
                if (attrs.isRegularFile()) {
                    files.put(root.relativize(file).toString().replace('\\', '/'), attrs.size());
                }
                return FileVisitResult.CONTINUE;
            }
        });
        return new Tree(files);
    }

    static void copyTree(Path from, Path to) throws IOException {
        Files.walkFileTree(from, new SimpleFileVisitor<>() {
            @Override
            public FileVisitResult preVisitDirectory(Path dir, BasicFileAttributes attrs) throws IOException {
                Files.createDirectories(to.resolve(from.relativize(dir)));
                return FileVisitResult.CONTINUE;
            }

            @Override
            public FileVisitResult visitFile(Path file, BasicFileAttributes attrs) throws IOException {
                Files.copy(file, to.resolve(from.relativize(file)), StandardCopyOption.COPY_ATTRIBUTES);
                return FileVisitResult.CONTINUE;
            }
        });
    }

    static void deleteTree(Path root) throws IOException {
        try (Stream<Path> walk = Files.walk(root)) {
            for (Path p : walk.sorted(Comparator.reverseOrder()).toList()) {
                Files.delete(p);
            }
        }
    }
}
