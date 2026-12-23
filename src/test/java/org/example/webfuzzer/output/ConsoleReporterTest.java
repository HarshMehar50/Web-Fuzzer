package org.example.webfuzzer.output;

import org.example.webfuzzer.engine.FuzzSummary;
import org.example.webfuzzer.model.FuzzResult;
import org.junit.jupiter.api.Test;

import java.io.PrintWriter;
import java.io.StringWriter;
import java.net.URI;
import java.time.Duration;

import static org.junit.jupiter.api.Assertions.*;

class ConsoleReporterTest {

    private final StringWriter out = new StringWriter();
    private final StringWriter err = new StringWriter();

    private static FuzzResult result(String word, int status) {
        return new FuzzResult(word, URI.create("http://h/" + word), status, 10, 2, 1, Duration.ofMillis(5));
    }

    @Test
    void printsResultsAndSummary() {
        ConsoleReporter r = new ConsoleReporter(new PrintWriter(out), new PrintWriter(err), false);
        r.onStart(2);
        r.onResult(result("admin", 200));
        r.onError("x", "http://h/x", new java.io.IOException("refused"));
        r.onFinish(new FuzzSummary(2, 1, 1, Duration.ofSeconds(1)));

        String o = out.toString();
        assertTrue(o.contains("admin"), o);
        assertTrue(o.contains("Done: 2 requests, 1 matched, 1 errors"), o);
        assertTrue(o.contains("(2 req/s)"), o);
        assertTrue(err.toString().contains("[error] http://h/x -> refused"));
    }

    @Test
    void noProgressLineWhenDisabled() {
        ConsoleReporter r = new ConsoleReporter(new PrintWriter(out), new PrintWriter(err), false);
        r.onStart(1);
        r.onResult(result("a", 200));
        assertFalse(err.toString().contains("\r"));
    }

    @Test
    void progressLineShowsCountsAndIsClearedAtFinish() {
        ConsoleReporter r = new ConsoleReporter(new PrintWriter(out), new PrintWriter(err), true);
        r.onStart(2);
        r.onResult(result("a", 200));
        r.onError("b", "http://h/b", new java.io.IOException("x"));

        String e = err.toString();
        assertTrue(e.contains("[1/2]"), e);
        assertTrue(e.contains("[2/2]"), e);
        assertTrue(e.contains("errors: 1"), e);

        r.onFinish(new FuzzSummary(2, 1, 1, Duration.ofSeconds(1)));
        // After finishing, the last thing written to stderr is the clearing sequence ending in '\r'.
        assertTrue(err.toString().endsWith("\r"));
    }
}
