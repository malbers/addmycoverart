package com.malbers.addmycoverart.core;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;

/** HttpURLConnection client. Follows redirects across hosts and spaces MusicBrainz calls 1.1 s apart, as its rules ask. */
public final class UrlHttp implements Http {
    // MusicBrainz allows 1 request/s; stay well under it.
    private static final long MB_GAP_MS = 1500;
    private static final int MAX_BODY = 15 * 1024 * 1024;

    /**
     * 1.1.9 B5: a busy MusicBrainz answers 503 with "Retry-After: 1" and lets every few calls through (measured
     * 2026-12-30: 3 or 4 busy answers, then a good one). So ask again at a steady 2 s, up to 8 times in all, where
     * it used to wait 2, 4 and 8 s and give up after 4. A server that asks for longer gets it, up to 10 s.
     */
    static final int BUSY_TRIES = 8;
    private static final long MAX_RETRY_AFTER_MS = 10000;
    static final int TRANSPORT_RETRIES = 2;
    /** Cover Art Archive pictures are served by archive.org, which can take a while to start a reply. */
    private static final int READ_TIMEOUT_MS = 20000, ARCHIVE_READ_TIMEOUT_MS = 30000;

    private final String userAgent;
    private final long backoffMs;
    private long lastMb;
    /** The last answer's Retry-After, in ms; 0 when it had none. */
    private long retryAfterMs;

    public UrlHttp(String userAgent) {
        this(userAgent, 2000);
    }

    UrlHttp(String userAgent, long backoffMs) {
        this.userAgent = userAgent;
        this.backoffMs = backoffMs;
    }

    private static void sleep(long ms) {
        try {
            Thread.sleep(ms);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    /**
     * Retries "busy" answers (503/429), which MusicBrainz sends even to well-paced clients, at a steady pace
     * ({@link #BUSY_TRIES}), and transport failures with growing pauses ({@link #TRANSPORT_RETRIES}).
     */
    @Override
    public synchronized Response get(String url) throws IOException {
        int busy = 0, failed = 0;
        while (true) {
            try {
                Response r = once(url);
                if (r.code != 503 && r.code != 429) return r;
                if (++busy >= BUSY_TRIES || retryAfterMs > MAX_RETRY_AFTER_MS) return r;
                sleep(Math.max(backoffMs, retryAfterMs));
            } catch (IOException e) {
                // 1.1.0.1: two retries for a transport failure (was one); archive.org is sometimes slow, not down
                if (++failed > TRANSPORT_RETRIES) throw e;
                sleep(backoffMs << (failed - 1));
            }
        }
    }

    private Response once(String url) throws IOException {
        for (int hop = 0; hop < 5; hop++) {
            URL u = new URL(url);
            if (u.getHost().endsWith("musicbrainz.org")) pace();
            HttpURLConnection c = (HttpURLConnection) u.openConnection();
            c.setRequestProperty("User-Agent", userAgent);
            c.setRequestProperty("Accept", "application/json, image/*");
            c.setConnectTimeout(10000);
            c.setReadTimeout(u.getHost().endsWith("archive.org") ? ARCHIVE_READ_TIMEOUT_MS : READ_TIMEOUT_MS);
            c.setInstanceFollowRedirects(false);
            try {
                int code = c.getResponseCode();
                if (code >= 300 && code < 400 && c.getHeaderField("Location") != null) {
                    url = new URL(u, c.getHeaderField("Location")).toString();
                    continue;
                }
                retryAfterMs = seconds(c.getHeaderField("Retry-After")) * 1000;
                InputStream in = code < 400 ? c.getInputStream() : c.getErrorStream();
                return new Response(code, in == null ? new byte[0] : readAll(in));
            } catch (IOException e) {
                // 1.1.0.1: keep which host failed, so the screen can say so instead of "offline"
                throw e instanceof NetFailure ? e : new NetFailure(u.getHost(), e);
            } finally {
                c.disconnect();
            }
        }
        throw new IOException("too many redirects");
    }

    /** Retry-After as whole seconds; 0 when missing or a date. */
    static long seconds(String header) {
        try {
            return header == null ? 0 : Math.max(0, Long.parseLong(header.trim()));
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    private void pace() {
        long wait = lastMb + MB_GAP_MS - System.currentTimeMillis();
        if (wait > 0) {
            try {
                Thread.sleep(wait);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
        lastMb = System.currentTimeMillis();
    }

    private static byte[] readAll(InputStream in) throws IOException {
        try (InputStream s = in) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[16384];
            int n;
            while ((n = s.read(buf)) > 0) {
                out.write(buf, 0, n);
                if (out.size() > MAX_BODY) throw new IOException("response too large");
            }
            return out.toByteArray();
        }
    }
}
