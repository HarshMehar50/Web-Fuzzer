package org.example.webfuzzer.config;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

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
    void nonHttpSchemeFails() throws IOException {
        Path w = wordlist();
        assertThrows(IllegalArgumentException.class, () -> new FuzzConfig("ftp://host/FUZZ", w).validate());
        assertThrows(IllegalArgumentException.class, () -> new FuzzConfig("localhost/FUZZ", w).validate());
    }

    @Test
    void missingWordlistFails() {
        var e = assertThrows(IllegalArgumentException.class,
                () -> new FuzzConfig("http://localhost/FUZZ", tmp.resolve("nope.txt")).validate());
        assertTrue(e.getMessage().contains("Wordlist not found"));
    }
}
