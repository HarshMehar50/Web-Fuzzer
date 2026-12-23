package org.example.webfuzzer;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * A tiny local HTTP server for tests, on a random free port. Handles requests in parallel.
 * <ul>
 *   <li>/admin  -> 200 "hello world\nsecond line\n"</li>
 *   <li>/login  -> 302 redirect to /admin</li>
 *   <li>/slow   -> 200 after {@link #SLOW_DELAY_MS} ms (used to measure concurrency)</li>
 *   <li>anything else -> 404 "not found"</li>
 * </ul>
 */
public final class TestServer implements AutoCloseable {

    public static final String ADMIN_BODY = "hello world\nsecond line\n";
    public static final long SLOW_DELAY_MS = 200;

    private final HttpServer server;
    private final ExecutorService executor = Executors.newCachedThreadPool();
    private final AtomicInteger inFlight = new AtomicInteger();
    private final AtomicInteger maxInFlight = new AtomicInteger();
    private final List<Recorded> received = new CopyOnWriteArrayList<>();

    public TestServer() throws IOException {
        server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 100);
        server.createContext("/", this::handle);
        server.setExecutor(executor);
        server.start();
    }

    /** Base URL without a trailing slash, e.g. http://127.0.0.1:54321 */
    public String baseUrl() {
        return "http://127.0.0.1:" + server.getAddress().getPort();
    }

    /** Highest number of requests that were being handled at the same moment. */
    public int maxInFlight() {
        return maxInFlight.get();
    }

    /** What the server received, with header names in lower case. */
    public record Recorded(String method, String path, Map<String, String> headers, String body) {
        public String header(String name) {
            return headers.get(name.toLowerCase(Locale.ROOT));
        }
    }

    /** Every request received so far, in arrival order. */
    public List<Recorded> received() {
        return List.copyOf(received);
    }

    private void handle(HttpExchange ex) throws IOException {
        int now = inFlight.incrementAndGet();
        maxInFlight.accumulateAndGet(now, Math::max);
        try {
            Map<String, String> headers = new HashMap<>();
            ex.getRequestHeaders().forEach((k, v) -> headers.put(k.toLowerCase(Locale.ROOT), String.join(",", v)));
            String body = new String(ex.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
            received.add(new Recorded(ex.getRequestMethod(), ex.getRequestURI().getRawPath(), headers, body));

            String path = ex.getRequestURI().getPath();
            switch (path) {
                case "/admin" -> respond(ex, 200, ADMIN_BODY);
                case "/login" -> {
                    ex.getResponseHeaders().add("Location", "/admin");
                    respond(ex, 302, "");
                }
                case "/slow" -> {
                    sleep(SLOW_DELAY_MS);
                    respond(ex, 200, "slow");
                }
                default -> respond(ex, 404, "not found");
            }
        } finally {
            inFlight.decrementAndGet();
        }
    }

    private static void sleep(long ms) {
        try {
            Thread.sleep(ms);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    private static void respond(HttpExchange ex, int status, String body) throws IOException {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        ex.sendResponseHeaders(status, bytes.length == 0 ? -1 : bytes.length);
        try (OutputStream os = ex.getResponseBody()) {
            os.write(bytes);
        }
    }

    @Override
    public void close() {
        server.stop(0);
        executor.shutdownNow();
    }
}
