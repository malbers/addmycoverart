package com.malbers.addmycoverart.core;

import static org.junit.Assert.*;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;

import org.junit.After;
import org.junit.Test;

/** Against a local socket server: "busy" answers are retried, real errors are not. */
public class UrlHttpTest {
    private ServerSocket server;
    /** Sent with every answer when set. */
    private volatile String retryAfter;

    /** Answers call N with codes[N] (the last code repeats), body "call N". */
    private String serve(int... codes) throws Exception {
        server = new ServerSocket(0, 10, InetAddress.getLoopbackAddress());
        Thread t = new Thread(() -> {
            for (int i = 0; !server.isClosed(); i++) {
                try (Socket s = server.accept()) {
                    BufferedReader in = new BufferedReader(new InputStreamReader(s.getInputStream(), StandardCharsets.US_ASCII));
                    String line;
                    while ((line = in.readLine()) != null && !line.isEmpty()) { /* drain request headers */ }
                    int code = codes[Math.min(i, codes.length - 1)];
                    byte[] body = ("call " + (i + 1)).getBytes(StandardCharsets.US_ASCII);
                    OutputStream o = s.getOutputStream();
                    o.write(("HTTP/1.1 " + code + " X\r\nContent-Length: " + body.length + (retryAfter == null ? "" : "\r\nRetry-After: " + retryAfter) + "\r\nConnection: close\r\n\r\n").getBytes(StandardCharsets.US_ASCII));
                    o.write(body);
                    o.flush();
                } catch (Exception e) {
                    return;
                }
            }
        });
        t.setDaemon(true);
        t.start();
        return "http://127.0.0.1:" + server.getLocalPort() + "/x";
    }

    @After
    public void stop() throws Exception {
        if (server != null) server.close();
    }

    @Test
    public void retriesBusyThenSucceeds() throws Exception {
        Http.Response r = new UrlHttp("t", 10).get(serve(503, 503, 200));
        assertEquals(200, r.code);
        assertEquals("call 3", new String(r.body, StandardCharsets.US_ASCII));
    }

    @Test
    public void busyIsAskedEightTimesThenGivesUp() throws Exception {
        Http.Response r = new UrlHttp("t", 10).get(serve(503));
        assertEquals(503, r.code);
        assertEquals("call 8", new String(r.body, StandardCharsets.US_ASCII));
    }

    @Test
    public void busySevenTimesStillGetsThrough() throws Exception {
        Http.Response r = new UrlHttp("t", 10).get(serve(503, 503, 429, 503, 503, 503, 503, 200));
        assertEquals(200, r.code);
        assertEquals("call 8", new String(r.body, StandardCharsets.US_ASCII));
    }

    @Test
    public void waitsAsLongAsTheServerAsksButNotForever() throws Exception {
        retryAfter = "1";
        long t0 = System.nanoTime();
        assertEquals(200, new UrlHttp("t", 10).get(serve(503, 200)).code);
        assertTrue(System.nanoTime() - t0 >= 900_000_000L);
        server.close();
        retryAfter = "120";   // too long to sit and wait: say busy at once
        Http.Response r = new UrlHttp("t", 10).get(serve(503, 200));
        assertEquals(503, r.code);
        assertEquals("call 1", new String(r.body, StandardCharsets.US_ASCII));
        assertEquals(0, UrlHttp.seconds(null));
        assertEquals(0, UrlHttp.seconds("Wed, 30 Dec 2026 21:00:00 GMT"));
    }

    @Test
    public void transportFailureNamesTheHost() throws Exception {
        // nothing listens on this port: connection refused, wrapped with the host, after two retries
        java.net.ServerSocket s = new java.net.ServerSocket(0, 1, InetAddress.getLoopbackAddress());
        int port = s.getLocalPort();
        s.close();
        try {
            new UrlHttp("t", 1).get("http://127.0.0.1:" + port + "/x");
            fail("expected a failure");
        } catch (NetFailure e) {
            assertEquals("127.0.0.1", e.host);
            assertTrue(NetFailure.looksOffline(e));
        }
    }

    @Test
    public void notFoundIsNotRetried() throws Exception {
        Http.Response r = new UrlHttp("t", 10).get(serve(404, 200));
        assertEquals(404, r.code);
        assertEquals("call 1", new String(r.body, StandardCharsets.US_ASCII));
    }
}
