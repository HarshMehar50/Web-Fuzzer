package org.example.webfuzzer.engine;

import org.example.webfuzzer.TestServer;
import org.example.webfuzzer.config.FuzzConfig;
import org.example.webfuzzer.filter.NumberSet;
import org.example.webfuzzer.filter.ResultFilter;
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
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.*;

class FuzzEngineTest {

    @TempDir
    Path tmp;

    private TestServer server;
    // Thread-safe lists: the engine calls the listener from many threads.
    private final List<FuzzResult> results = new CopyOnWriteArrayList<>();
    private final List<FuzzResult> filtered = new CopyOnWriteArrayList<>();
    private final List<String> errors = new CopyOnWriteArrayList<>();
    private final AtomicLong startTotal = new AtomicLong(-1);
    private final List<FuzzSummary> finished = new CopyOnWriteArrayList<>();

    private final ResultListener collector = new ResultListener() {
        @Override
        public void onStart(long totalWords) {
            startTotal.set(totalWords);
        }

        @Override
        public void onResult(FuzzResult r) {
            results.add(r);
        }

        @Override
        public void onFiltered(FuzzResult r) {
            filtered.add(r);
        }

        @Override
        public void onError(String word, String target, Exception e) {
            errors.add(word);
        }

        @Override
        public void onFinish(FuzzSummary summary) {
            finished.add(summary);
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

    // Shows every result, so tests can inspect 404s too.
    private FuzzSummary run(String url, String wordlist, int threads) throws Exception {
        return run(url, wordlist, threads, ResultFilter.showAll());
    }

    private FuzzSummary run(String url, String wordlist, int threads, ResultFilter filter) throws Exception {
        Path words = Files.writeString(tmp.resolve("words.txt"), wordlist);
        FuzzConfig config = new FuzzConfig(url, words, Duration.ofSeconds(5), threads, filter);
        return new FuzzEngine(config, new HttpExecutor(config.timeout()), collector).run();
    }

    private List<String> shownWords() {
        return results.stream().map(FuzzResult::word).sorted().toList();
    }

    @Test
    void defaultFilterHidesNotFound() throws Exception {
        FuzzSummary summary = run(server.baseUrl() + "/FUZZ", "admin\nlogin\nnothing-here\n", 4,
                ResultFilter.defaults());

        assertEquals(List.of("admin", "login"), shownWords());
        assertEquals(List.of("nothing-here"), filtered.stream().map(FuzzResult::word).toList());
        assertEquals(3, summary.requests());
        assertEquals(2, summary.matched());
    }

    @Test
    void filterBySizeHidesMatchingResponses() throws Exception {
        ResultFilter hideAdminSize = new ResultFilter(NumberSet.ALL, NumberSet.NONE,
                NumberSet.parse(String.valueOf(TestServer.ADMIN_BODY.length())), NumberSet.NONE, NumberSet.NONE);
        run(server.baseUrl() + "/FUZZ", "admin\nlogin\n", 2, hideAdminSize);

        assertEquals(List.of("login"), shownWords());
    }

    @Test
    void filterByStatusOverridesMatcher() throws Exception {
        ResultFilter hide302 = new ResultFilter(NumberSet.ALL, NumberSet.parse("302"),
                NumberSet.NONE, NumberSet.NONE, NumberSet.NONE);
        run(server.baseUrl() + "/FUZZ", "admin\nlogin\nnothing-here\n", 2, hide302);

        assertEquals(List.of("admin", "nothing-here"), shownWords());
    }

    /** n words that all hit /slow, made unique with a query string: slow?n=0, slow?n=1, ... */
    private static String slowWords(int n) {
        return IntStream.range(0, n).mapToObj(i -> "slow?n=" + i).collect(Collectors.joining("\n"));
    }

    @Test
    void reportsStatusSizeWordsAndLines() throws Exception {
        FuzzSummary summary = run(server.baseUrl() + "/FUZZ", "admin\nlogin\nnothing-here\n", 4);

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
        FuzzSummary summary = run(server.baseUrl() + "/FUZZ", "# header\n\nadmin\n", 4);
        assertEquals(1, summary.requests());
        assertEquals("admin", results.get(0).word());
    }

    @Test
    void connectionFailuresAreCountedAsErrors() throws Exception {
        int closedPort;
        try (ServerSocket s = new ServerSocket(0)) {
            closedPort = s.getLocalPort();
        }
        FuzzSummary summary = run("http://127.0.0.1:" + closedPort + "/FUZZ", "a\nb\n", 4);

        assertEquals(2, summary.requests());
        assertEquals(2, summary.errors());
        assertEquals(List.of("a", "b"), errors.stream().sorted().toList());
        assertTrue(results.isEmpty());
    }

    @Test
    void everyWordGetsExactlyOneResult() throws Exception {
        int n = 200;
        String words = IntStream.range(0, n).mapToObj(i -> "w" + i).collect(Collectors.joining("\n"));
        FuzzSummary summary = run(server.baseUrl() + "/FUZZ", words, 20);

        assertEquals(n, summary.requests());
        assertEquals(n, results.size());
        assertEquals(n, results.stream().map(FuzzResult::word).distinct().count(), "no duplicates");
    }

    @Test
    void requestsRunInParallel() throws Exception {
        // 10 requests of 200 ms each: about 2 s one at a time, about 0.2 s with 10 threads.
        FuzzSummary summary = run(server.baseUrl() + "/FUZZ", slowWords(10), 10);

        assertEquals(10, results.size());
        assertTrue(summary.elapsed().toMillis() < 1000,
                "expected parallel run, took " + summary.elapsed().toMillis() + " ms");
    }

    @Test
    void neverExceedsThreadLimit() throws Exception {
        run(server.baseUrl() + "/FUZZ", slowWords(12), 3);

        assertEquals(12, results.size());
        assertTrue(server.maxInFlight() <= 3, "max in flight was " + server.maxInFlight());
        assertTrue(server.maxInFlight() > 1, "requests did not overlap at all");
    }

    @Test
    void singleThreadRunsSequentially() throws Exception {
        run(server.baseUrl() + "/FUZZ", slowWords(3), 1);
        assertEquals(1, server.maxInFlight());
    }

    @Test
    void listenerGetsStartAndFinish() throws Exception {
        FuzzSummary summary = run(server.baseUrl() + "/FUZZ", "# c\na\nb\nc\n", 2);
        assertEquals(3, startTotal.get());
        assertEquals(List.of(summary), finished);
    }
}
