package org.example.webfuzzer.config;

import org.example.webfuzzer.filter.NumberSet;
import org.example.webfuzzer.filter.ResultFilter;
import org.example.webfuzzer.request.RequestOptions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class FuzzConfigTest {

    @TempDir
    Path tmp;

    private Path wordlist() throws IOException {
        return Files.writeString(tmp.resolve("words.txt"), "admin\nlogin\n");
    }

    @Test
    void validConfigPasses() throws IOException {
        assertDoesNotThrow(() -> new FuzzConfig("http://localhost:8080/FUZZ", wordlist()).validate());
    }

    @Test
    void fuzzInQueryStringIsAllowed() throws IOException {
        assertDoesNotThrow(() -> new FuzzConfig("https://example.test/search?q=FUZZ", wordlist()).validate());
    }

    @Test
    void urlWithoutKeywordFails() throws IOException {
        var e = assertThrows(IllegalArgumentException.class,
                () -> new FuzzConfig("http://localhost:8080/admin", wordlist()).validate());
        assertTrue(e.getMessage().contains("FUZZ"));
    }

    @Test
    void keywordInHeaderOrBodyIsEnough() throws IOException {
        Path w = wordlist();
        RequestOptions inHeader = RequestOptions.create(null, List.of("Host: FUZZ.site.test"), null, null, false);
        RequestOptions inBody = RequestOptions.create(null, null, null, "pass=FUZZ", false);
        assertDoesNotThrow(() -> new FuzzConfig("http://site.test/", w, FuzzConfig.DEFAULT_TIMEOUT, 1,
                ResultFilter.defaults(), inHeader).validate());
        assertDoesNotThrow(() -> new FuzzConfig("http://site.test/login", w, FuzzConfig.DEFAULT_TIMEOUT, 1,
                ResultFilter.defaults(), inBody).validate());
    }

    @Test
    void timeoutMustBePositive() throws IOException {
        Path w = wordlist();
        assertThrows(IllegalArgumentException.class,
                () -> new FuzzConfig("http://h/FUZZ", w, Duration.ZERO, 1).validate());
    }

    @Test
    void invalidRequestOptionsFail() throws IOException {
        Path w = wordlist();
        RequestOptions bad = RequestOptions.create(null, List.of("Connection: close"), null, null, false);
        assertThrows(IllegalArgumentException.class, () -> new FuzzConfig("http://h/FUZZ", w,
                FuzzConfig.DEFAULT_TIMEOUT, 1, ResultFilter.defaults(), bad).validate());
    }

    @Test
    void nonHttpSchemeFails() throws IOException {
        Path w = wordlist();
        assertThrows(IllegalArgumentException.class, () -> new FuzzConfig("ftp://host/FUZZ", w).validate());
        assertThrows(IllegalArgumentException.class, () -> new FuzzConfig("localhost/FUZZ", w).validate());
    }

    @Test
    void threadCountMustBeInRange() throws IOException {
        Path w = wordlist();
        String url = "http://localhost/FUZZ";
        assertThrows(IllegalArgumentException.class,
                () -> new FuzzConfig(url, w, FuzzConfig.DEFAULT_TIMEOUT, 0).validate());
        assertThrows(IllegalArgumentException.class,
                () -> new FuzzConfig(url, w, FuzzConfig.DEFAULT_TIMEOUT, FuzzConfig.MAX_THREADS + 1).validate());
        assertDoesNotThrow(() -> new FuzzConfig(url, w, FuzzConfig.DEFAULT_TIMEOUT, 1).validate());
    }

    @Test
    void emptyMatchCodesFail() throws IOException {
        Path w = wordlist();
        ResultFilter noMatch = new ResultFilter(NumberSet.NONE, NumberSet.NONE, NumberSet.NONE,
                NumberSet.NONE, NumberSet.NONE);
        var e = assertThrows(IllegalArgumentException.class,
                () -> new FuzzConfig("http://localhost/FUZZ", w, FuzzConfig.DEFAULT_TIMEOUT, 1, noMatch).validate());
        assertTrue(e.getMessage().contains("all"));
    }

    @Test
    void missingWordlistFails() {
        var e = assertThrows(IllegalArgumentException.class,
                () -> new FuzzConfig("http://localhost/FUZZ", tmp.resolve("nope.txt")).validate());
        assertTrue(e.getMessage().contains("Wordlist not found"));
    }
}
