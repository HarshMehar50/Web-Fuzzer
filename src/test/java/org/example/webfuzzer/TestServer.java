package org.example.webfuzzer;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;

/**
 * A tiny local HTTP server for tests, on a random free port.
 * <ul>
 *   <li>/admin  -> 200 "hello world\nsecond line\n"</li>
 *   <li>/login  -> 302 redirect to /admin</li>
 *   <li>anything else -> 404 "not found"</li>
 * </ul>
 */
public final class TestServer implements AutoCloseable {

    public static final String ADMIN_BODY = "hello world\nsecond line\n";

    private final HttpServer server;

    public TestServer() throws IOException {
        server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        server.createContext("/", this::handle);
        server.start();
    }

    /** Base URL without a trailing slash, e.g. http://127.0.0.1:54321 */
    public String baseUrl() {
        return "http://127.0.0.1:" + server.getAddress().getPort();
    }

    private void handle(HttpExchange ex) throws IOException {
        String path = ex.getRequestURI().getPath();
        switch (path) {
            case "/admin" -> respond(ex, 200, ADMIN_BODY);
            case "/login" -> {
                ex.getResponseHeaders().add("Location", "/admin");
                respond(ex, 302, "");
            }
            default -> respond(ex, 404, "not found");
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
    }
}
