package com.chunkchange.client;

import java.io.OutputStream;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

/** Speaks text using the OS voice. Runs off-thread so the game never stutters. */
public final class TtsSpeaker {
    private static final ExecutorService EXEC = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "ChunkChange-TTS");
        t.setDaemon(true);
        return t;
    });
    private static final AtomicInteger pending = new AtomicInteger();

    private TtsSpeaker() {}

    public static void speak(String raw) {
        String text = raw.replaceAll("[^\\p{L}\\p{N} ]", " ").trim(); // sanitised: letters/numbers/spaces only
        if (text.isEmpty() || pending.get() >= 3) return;             // drop if the queue is backed up
        pending.incrementAndGet();
        EXEC.submit(() -> {
            try {
                run(text);
            } catch (Exception ignored) {
            } finally {
                pending.decrementAndGet();
            }
        });
    }

    private static void run(String text) throws Exception {
        String os = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
        ProcessBuilder pb;
        if (os.contains("win")) {
            pb = new ProcessBuilder("powershell", "-NoProfile", "-NonInteractive", "-Command",
                    "Add-Type -AssemblyName System.Speech; "
                            + "(New-Object System.Speech.Synthesis.SpeechSynthesizer).Speak('" + text + "')");
        } else if (os.contains("mac")) {
            pb = new ProcessBuilder("say", text);
        } else {
            pb = new ProcessBuilder("espeak", text);
        }
        pb.redirectErrorStream(true);
        Process p = pb.start();
        p.getInputStream().transferTo(OutputStream.nullOutputStream());
        if (!p.waitFor(20, TimeUnit.SECONDS)) p.destroyForcibly();
    }
}