package com.chunkchange.game;

import com.chunkchange.ChunkChange;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.WebSocket;
import java.time.Duration;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/**
 * Optional direct connection to TikFinity Desktop's local event WebSocket (same endpoint the
 * Legendary Ups v0.5 connector uses). Runs on its own daemon thread; events are handed to
 * {@link GameManager#onLiveEvent} which is thread-safe. Off by default ("tikfinityEnabled").
 * Only local ws:// addresses are accepted (validated in EventsConfig).
 */
public final class TikFinityClient {
    private static volatile ScheduledExecutorService exec;
    private static volatile WebSocket socket;
    private static volatile String status = "off";
    private static volatile String url;
    private static volatile long received = 0;

    private TikFinityClient() {}

    public static synchronized void start(String wsUrl) {
        stop();
        url = wsUrl;
        exec = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "ChunkChange-TikFinity");
            t.setDaemon(true);
            return t;
        });
        status = "connecting";
        exec.execute(TikFinityClient::connect);
    }

    public static synchronized void stop() {
        WebSocket s = socket;
        socket = null;
        if (s != null) {
            try { s.abort(); } catch (Exception ignored) { }
        }
        if (exec != null) exec.shutdownNow();
        exec = null;
        status = "off";
    }

    public static String status() {
        return status + (received > 0 ? " (" + received + " events)" : "");
    }

    private static void scheduleReconnect() {
        ScheduledExecutorService e = exec;
        if (e == null || e.isShutdown()) return;
        status = "disconnected - retrying in 5s";
        try { e.schedule(TikFinityClient::connect, 5, TimeUnit.SECONDS); } catch (Exception ignored) { }
    }

    private static void connect() {
        if (exec == null) return;
        try {
            HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(4)).build();
            client.newWebSocketBuilder().connectTimeout(Duration.ofSeconds(4))
                    .buildAsync(URI.create(url), new Listener())
                    .whenComplete((ws, err) -> {
                        if (err != null) {
                            ChunkChange.LOG.debug("[ChunkChange] TikFinity connect failed: {}", err.toString());
                            scheduleReconnect();
                        } else {
                            socket = ws;
                            status = "connected";
                            GameManager.feed("system", "TikFinity socket connected");
                        }
                    });
        } catch (Exception e) {
            scheduleReconnect();
        }
    }

    private static final class Listener implements WebSocket.Listener {
        private final StringBuilder buf = new StringBuilder();

        @Override
        public CompletionStage<?> onText(WebSocket ws, CharSequence data, boolean last) {
            if (buf.length() < 1_000_000) buf.append(data);
            if (last) {
                String msg = buf.toString();
                buf.setLength(0);
                TriggerEngine.LiveEvent ev = TriggerEngine.fromTikFinityJson(msg);
                if (ev != null) {
                    received++;
                    GameManager.onLiveEvent(ev);
                }
            }
            ws.request(1);
            return null;
        }

        @Override
        public CompletionStage<?> onClose(WebSocket ws, int code, String reason) {
            socket = null;
            GameManager.feed("system", "TikFinity socket closed (" + code + ")");
            scheduleReconnect();
            return null;
        }

        @Override
        public void onError(WebSocket ws, Throwable error) {
            socket = null;
            scheduleReconnect();
        }
    }
}
