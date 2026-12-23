package org.example.webfuzzer.engine;

import java.time.Duration;

/*
  Totals for a finished run. {@code requests} counts every word tried, including failed ones.
 */
public record FuzzSummary(int requests, int errors, Duration elapsed) {

    public long requestsPerSecond() {
        long millis = elapsed.toMillis();
        return millis > 0 ? Math.round(requests * 1000.0 / millis) : requests;
    }
}
