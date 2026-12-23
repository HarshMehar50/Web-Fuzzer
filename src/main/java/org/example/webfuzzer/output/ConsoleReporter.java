package org.example.webfuzzer.output;

import org.example.webfuzzer.engine.FuzzSummary;
import org.example.webfuzzer.model.FuzzResult;

import java.io.PrintWriter;

/*
  Prints one line per result, e.g.
  <pre>
  200      1234 B      87 W      20 L      15 ms  admin
  </pre>
  plus, when enabled, a progress line on stderr that is redrawn in place:
  <pre>
  [  120/4600]  35 req/s  errors: 0
  </pre>
  All methods are synchronized because the engine calls them from many threads.
 */
public class ConsoleReporter implements ResultListener {

    private static final long REDRAW_INTERVAL_NANOS = 100_000_000L; // 100 ms

    // ANSI colour codes
    static final String RESET = "\u001B[0m";
    static final String RED = "\u001B[31m";
    static final String GREEN = "\u001B[32m";
    static final String YELLOW = "\u001B[33m";
    static final String CYAN = "\u001B[36m";

    private final PrintWriter out;
    private final PrintWriter err;
    private final boolean showProgress;
    private final boolean color;

    private long total;
    private long done;
    private long errors;
    private long startNanos;
    private long lastDrawNanos;
    private int progressWidth; // length of the progress line currently on screen, 0 if none

    public ConsoleReporter(PrintWriter out, PrintWriter err) {
        this(out, err, false);
    }

    // showProgress should only be true when writing to a real terminal; '\r' redraws look messy in files.
    public ConsoleReporter(PrintWriter out, PrintWriter err, boolean showProgress) {
        this(out, err, showProgress, false);
    }

    // color: colour status codes and errors with ANSI codes (only sensible in a real terminal).
    public ConsoleReporter(PrintWriter out, PrintWriter err, boolean showProgress, boolean color) {
        this.out = out;
        this.err = err;
        this.showProgress = showProgress;
        this.color = color;
    }

    @Override
    public synchronized void onStart(long totalWords) {
        total = totalWords;
        startNanos = System.nanoTime();
        out.printf("%-6s %10s %9s %9s %9s  %s%n", "Status", "Size", "Words", "Lines", "Time", "Word");
        out.println("-".repeat(60));
        out.flush();
        drawProgress(true);
    }

    @Override
    public synchronized void onResult(FuzzResult r) {
        clearProgress();
        // Pad first, then colour, so the escape codes don't break column alignment.
        String status = paint(String.format("%-6d", r.status()), statusColor(r.status()));
        out.printf("%s %8d B %7d W %7d L %6d ms  %s%n",
                status, r.size(), r.words(), r.lines(), r.time().toMillis(), r.word());
        out.flush();
        done++;
        drawProgress(true);
    }

    @Override
    public synchronized void onFiltered(FuzzResult r) {
        done++;
        drawProgress(false); // nothing else printed, so throttle redraws
    }

    @Override
    public synchronized void onError(String word, String target, Exception error) {
        clearProgress();
        String reason = error.getMessage() != null ? error.getMessage() : error.getClass().getSimpleName();
        err.printf("%s %s -> %s%n", paint("[error]", RED), target, reason);
        err.flush();
        done++;
        errors++;
        drawProgress(true);
    }

    @Override
    public synchronized void onFinish(FuzzSummary s) {
        clearProgress();
        out.println("-".repeat(60));
        out.printf("Done: %d requests, %d matched, %d errors in %.2f s (%d req/s)%n",
                s.requests(), s.matched(), s.errors(), s.elapsed().toMillis() / 1000.0, s.requestsPerSecond());
        out.flush();
    }

    /*
      Redraws the progress line. With force=false it is throttled to once per REDRAW_INTERVAL_NANOS,
      for events that print nothing else (hidden results).
     */
    private void drawProgress(boolean force) {
        if (!showProgress) {
            return;
        }
        long now = System.nanoTime();
        if (!force && now - lastDrawNanos < REDRAW_INTERVAL_NANOS) {
            return;
        }
        lastDrawNanos = now;

        double seconds = (now - startNanos) / 1e9;
        long rate = seconds > 0 ? Math.round(done / seconds) : 0;
        int digits = String.valueOf(total).length();
        String line = String.format("[%" + digits + "d/%d]  %d req/s  errors: %d", done, total, rate, errors);

        // Pad with spaces so a shorter line fully covers the previous one.
        err.print("\r" + line + " ".repeat(Math.max(0, progressWidth - line.length())));
        err.flush();
        progressWidth = line.length();
    }

    static String statusColor(int status) {
        if (status >= 500) return RED;
        if (status >= 400) return YELLOW;
        if (status >= 300) return CYAN;
        if (status >= 200) return GREEN;
        return null;
    }

    private String paint(String text, String ansi) {
        return color && ansi != null ? ansi + text + RESET : text;
    }

    private void clearProgress() {
        if (!showProgress || progressWidth == 0) {
            return;
        }
        err.print("\r" + " ".repeat(progressWidth) + "\r");
        err.flush();
        progressWidth = 0;
    }
}
