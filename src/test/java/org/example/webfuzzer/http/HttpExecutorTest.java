package org.example.webfuzzer.http;

import org.example.webfuzzer.TestServer;
import org.example.webfuzzer.model.FuzzResult;
import org.example.webfuzzer.request.FuzzRequest;
import org.example.webfuzzer.request.Header;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.net.URI;
import java.net.http.HttpTimeoutException;
import java.time.Duration;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class HttpExecutorTest {

    private TestServer server;

    @BeforeEach
    void start() throws Exception {
        server = new TestServer();
    }

    @AfterEach
    void stop() {
        server.close();
    }

    private FuzzRequest request(String path, String method, List<Header> headers, String body) {
        return new FuzzRequest(URI.create(server.baseUrl() + path), method, headers, body);
    }

    private TestServer.Recorded lastReceived() {
        List<TestServer.Recorded> all = server.received();
        return all.get(all.size() - 1);
    }

    @Test
    void sendsMethodHeadersAndBody() throws Exception {
        new HttpExecutor(Duration.ofSeconds(5)).send("w", request("/admin", "POST",
                List.of(new Header("X-Test", "hello"), new Header("Cookie", "a=1")), "user=admin"));

        TestServer.Recorded r = lastReceived();
        assertEquals("POST", r.method());
        assertEquals("hello", r.header("X-Test"));
        assertEquals("a=1", r.header("Cookie"));
        assertEquals("user=admin", r.body());
    }

    @Test
    void sendsDefaultUserAgentUnlessOverridden() throws Exception {
        HttpExecutor http = new HttpExecutor(Duration.ofSeconds(5));
        http.send("w", request("/admin", "GET", List.of(), null));
        assertEquals(HttpExecutor.USER_AGENT, lastReceived().header("User-Agent"));

        http.send("w", request("/admin", "GET", List.of(new Header("user-agent", "Custom/1")), null));
        assertEquals("Custom/1", lastReceived().header("User-Agent"));
    }

    @Test
    void customHostHeaderIsSent() throws Exception {
        new HttpExecutor(Duration.ofSeconds(5)).send("w",
                request("/admin", "GET", List.of(new Header("Host", "dev.example.test")), null));
        assertEquals("dev.example.test", lastReceived().header("Host"));
    }

    @Test
    void headRequestWorks() throws Exception {
        FuzzResult r = new HttpExecutor(Duration.ofSeconds(5)).send("w", request("/admin", "HEAD", List.of(), null));
        assertEquals(200, r.status());
        assertEquals(0, r.size());
        assertEquals("HEAD", lastReceived().method());
    }

    @Test
    void redirectsAreFollowedOnlyWhenEnabled() throws Exception {
        FuzzRequest login = request("/login", "GET", List.of(), null);
        assertEquals(302, new HttpExecutor(Duration.ofSeconds(5), false).send("login", login).status());

        FuzzResult followed = new HttpExecutor(Duration.ofSeconds(5), true).send("login", login);
        assertEquals(200, followed.status());
        assertEquals(TestServer.ADMIN_BODY.length(), followed.size());
    }

    @Test
    void slowResponseTimesOut() {
        HttpExecutor http = new HttpExecutor(Duration.ofMillis(50));
        assertThrows(HttpTimeoutException.class, () -> http.send("w", request("/slow", "GET", List.of(), null)));
    }
}
