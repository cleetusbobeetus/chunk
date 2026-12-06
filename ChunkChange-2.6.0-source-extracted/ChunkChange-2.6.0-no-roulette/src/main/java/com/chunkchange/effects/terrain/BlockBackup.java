package com.chunkchange.effects.terrain;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import java.util.zip.GZIPOutputStream;

/**
 * Undo backups on disk: config/chunkchange-effects/backups/strike-&lt;id&gt;.ccfx.gz (pure Java, unit-tested).
 * A backup that was undone is renamed to *.undone so it can't be applied twice.
 */
public final class BlockBackup {
    private static final Pattern NAME = Pattern.compile("strike-(\\d+)\\.ccfx\\.gz");

    public record Info(long strikeId, Path file, long bytes) {}

    private BlockBackup() {}

    public static Path fileFor(Path dir, long strikeId) {
        return dir.resolve("strike-" + strikeId + ".ccfx.gz");
    }

    /** Opens a crash-tolerant writer (gzip with sync flush). */
    public static BackupCodec.Writer create(Path dir, BackupCodec.Header h) throws IOException {
        Files.createDirectories(dir);
        OutputStream raw = Files.newOutputStream(fileFor(dir, h.strikeId()));
        return new BackupCodec.Writer(new GZIPOutputStream(raw, 1 << 16, true), h);
    }

    /** Pending (not yet undone) backups, oldest first. */
    public static List<Info> list(Path dir) {
        List<Info> out = new ArrayList<>();
        if (!Files.isDirectory(dir)) return out;
        try (Stream<Path> s = Files.list(dir)) {
            s.forEach(p -> {
                Matcher m = NAME.matcher(p.getFileName().toString());
                if (!m.matches()) return;
                try {
                    out.add(new Info(Long.parseLong(m.group(1)), p, Files.size(p)));
                } catch (IOException | NumberFormatException ignored) {
                }
            });
        } catch (IOException ignored) {
        }
        out.sort(Comparator.comparingLong(Info::strikeId));
        return out;
    }

    /** Highest strike id ever used (pending or undone), so ids keep increasing after a restart. */
    public static long highestId(Path dir) {
        long max = 0;
        if (!Files.isDirectory(dir)) return 0;
        Pattern any = Pattern.compile("strike-(\\d+)\\.ccfx\\.gz.*");
        try (Stream<Path> s = Files.list(dir)) {
            for (Path p : (Iterable<Path>) s::iterator) {
                Matcher m = any.matcher(p.getFileName().toString());
                if (m.matches()) max = Math.max(max, Long.parseLong(m.group(1)));
            }
        } catch (IOException | NumberFormatException ignored) {
        }
        return max;
    }

    public static long folderBytes(Path dir) {
        if (!Files.isDirectory(dir)) return 0;
        long total = 0;
        try (Stream<Path> s = Files.list(dir)) {
            for (Path p : (Iterable<Path>) s::iterator) {
                try { total += Files.size(p); } catch (IOException ignored) { }
            }
        } catch (IOException ignored) {
        }
        return total;
    }

    /** Keep the newest {@code keep} pending backups and the newest {@code keep} undone ones; delete the rest. */
    public static int prune(Path dir, int keep) {
        int deleted = 0;
        List<Info> pending = list(dir);
        for (int i = 0; i < pending.size() - keep; i++) {
            try { Files.deleteIfExists(pending.get(i).file()); deleted++; } catch (IOException ignored) { }
        }
        if (!Files.isDirectory(dir)) return deleted;
        List<Path> undone = new ArrayList<>();
        try (Stream<Path> s = Files.list(dir)) {
            s.filter(p -> p.getFileName().toString().endsWith(".undone")).forEach(undone::add);
        } catch (IOException ignored) {
        }
        undone.sort(Comparator.comparingLong(p -> {
            Matcher m = Pattern.compile("strike-(\\d+).*").matcher(p.getFileName().toString());
            return m.matches() ? Long.parseLong(m.group(1)) : 0;
        }));
        for (int i = 0; i < undone.size() - keep; i++) {
            try { Files.deleteIfExists(undone.get(i)); deleted++; } catch (IOException ignored) { }
        }
        return deleted;
    }

    public static void markUndone(Path file) throws IOException {
        Files.move(file, file.resolveSibling(file.getFileName() + ".undone"));
    }
}
