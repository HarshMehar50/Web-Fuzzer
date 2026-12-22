package org.example.webfuzzer.engine;

import org.example.webfuzzer.TestServer;
import org.example.webfuzzer.config.FuzzConfig;
import org.example.webfuzzer.http.HttpExecutor;
import org.example.webfuzzer.model.FuzzResult;
import org.example.webfuzzer.output.ResultListener;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.net.ServerSocket;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;

class FuzzEngineTest {

    @TempDir
    Path tmp;

    private TestServer server;
    private final List<FuzzResult> results = new ArrayList<>();
    private final List<String> errors = new ArrayList<>();

    private final ResultListener collector = new ResultListener() {
        @Override
        public void onResult(FuzzResult r) {
            results.add(r);
        }

        @Override
        public void onError(String word, String target, Exception e) {
            errors.add(word);
        }
    };

    @BeforeEach
    void start() throws Exception {
        server = new TestServer();
    }

    @AfterEach
    void stop() {
        server.close();
    }

    private FuzzSummary run(String url, String wordlist) throws Exception {
        Path words = Files.writeString(tmp.resolve("words.txt"), wordlist);
        FuzzConfig config = new FuzzConfig(url, words, Duration.ofSeconds(5));
        return new FuzzEngine(config, new HttpExecutor(config.timeout()), collector).run();
    }

    @Test
    void reportsStatusSizeWordsAndLines() throws Exception {
        FuzzSummary summary = run(server.baseUrl() + "/FUZZ", "admin\nlogin\nnothing-here\n");

        assertEquals(3, summary.requests());
        assertEquals(0, summary.errors());

        Map<String, FuzzResult> byWord = results.stream()
                .collect(Collectors.toMap(FuzzResult::word, Function.identity()));

        FuzzResult admin = byWord.get("admin");
        assertEquals(200, admin.status());
        assertEquals(TestServer.ADMIN_BODY.length(), admin.size());
        assertEquals(4, admin.words());
        assertEquals(2, admin.lines());

        assertEquals(302, byWord.get("login").status(), "redirects must not be followed");
        assertEquals(404, byWord.get("nothing-here").status());
    }

    @Test
    void skipsCommentsAndBlankLines() throws Exception {
        FuzzSummary summary = run(server.baseUrl() + "/FUZZ", "# header\n\nadmin\n");
        assertEquals(1, summary.requests());
        assertEquals("admin", results.get(0).word());
    }

    @Test
    void connectionFailuresAreCountedAsErrors() throws Exception {
        int closedPort;
        try (ServerSocket s = new ServerSocket(0)) {
            closedPort = s.getLocalPort();
        }
        FuzzSummary summary = run("http://127.0.0.1:" + closedPort + "/FUZZ", "a\nb\n");

        assertEquals(2, summary.requests());
        assertEquals(2, summary.errors());
        assertEquals(List.of("a", "b"), errors);
        assertTrue(results.isEmpty());
    }
}
