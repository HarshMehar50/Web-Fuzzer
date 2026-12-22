package org.example.webfuzzer.output;

import org.example.webfuzzer.engine.FuzzSummary;
import org.example.webfuzzer.model.FuzzResult;

import java.io.PrintWriter;

/*
  Prints one line per result, e.g.
  <pre>
  200      1234 B      87 W      20 L      15 ms  admin
  </pre>
 */
public class ConsoleReporter implements ResultListener {

    private final PrintWriter out;
    private final PrintWriter err;

    public ConsoleReporter(PrintWriter out, PrintWriter err) {
        this.out = out;
        this.err = err;
    }

    public void printHeader() {
        out.printf("%-6s %10s %9s %9s %9s  %s%n", "Status", "Size", "Words", "Lines", "Time", "Word");
        out.println("-".repeat(60));
        out.flush();
    }

    @Override
    public void onResult(FuzzResult r) {
        out.printf("%-6d %8d B %7d W %7d L %6d ms  %s%n",
                r.status(), r.size(), r.words(), r.lines(), r.time().toMillis(), r.word());
        out.flush();
    }

    @Override
    public void onError(String word, String target, Exception error) {
        String reason = error.getMessage() != null ? error.getMessage() : error.getClass().getSimpleName();
        err.printf("[error] %s -> %s%n", target, reason);
        err.flush();
    }

    public void printSummary(FuzzSummary s) {
        out.println("-".repeat(60));
        out.printf("Done: %d requests, %d errors in %.2f s%n",
                s.requests(), s.errors(), s.elapsed().toMillis() / 1000.0);
        out.flush();
    }
}
