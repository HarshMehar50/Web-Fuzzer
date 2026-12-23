package org.example.webfuzzer;

import org.example.webfuzzer.config.FuzzConfig;
import org.example.webfuzzer.engine.FuzzEngine;
import org.example.webfuzzer.engine.FuzzSummary;
import org.example.webfuzzer.filter.NumberSet;
import org.example.webfuzzer.filter.ResultFilter;
import org.example.webfuzzer.http.HttpExecutor;
import org.example.webfuzzer.output.ConsoleReporter;
import picocli.CommandLine;
import picocli.CommandLine.Command;
import picocli.CommandLine.Option;
import picocli.CommandLine.Spec;
import picocli.CommandLine.Model.CommandSpec;

import java.io.PrintWriter;
import java.nio.file.Path;
import java.util.concurrent.Callable;

@Command(
        name = "fuzzer",
        mixinStandardHelpOptions = true,
        version = "fuzzer 0.1.0",
        description = "A simple web fuzzer. Replaces FUZZ in the URL with each word from the wordlist.%n"
                + "Only use it against systems you own or have permission to test.",
        sortOptions = false
)
public class Main implements Callable<Integer> {

    @Option(names = {"-u", "--url"}, required = true, paramLabel = "URL",
            description = "Target URL containing the FUZZ keyword, e.g. http://localhost:8080/FUZZ")
    String url;

    @Option(names = {"-w", "--wordlist"}, required = true, paramLabel = "FILE",
            description = "Path to the wordlist file (one word per line)")
    Path wordlist;

    @Option(names = {"-t", "--threads"}, paramLabel = "N", defaultValue = "" + FuzzConfig.DEFAULT_THREADS,
            description = "Number of concurrent requests (default: ${DEFAULT-VALUE})")
    int threads;

    @Option(names = {"-mc", "--match-code"}, paramLabel = "CODES", defaultValue = ResultFilter.DEFAULT_MATCH_CODES,
            description = "Show only these status codes, e.g. 200,301-399 or 'all' (default: ${DEFAULT-VALUE})")
    String matchCodes;

    @Option(names = {"-fc", "--filter-code"}, paramLabel = "CODES",
            description = "Hide these status codes, e.g. 404,500-599")
    String filterCodes;

    @Option(names = {"-fs", "--filter-size"}, paramLabel = "BYTES",
            description = "Hide responses of this size in bytes, e.g. 0,1234 or 100-200")
    String filterSizes;

    @Option(names = {"-fw", "--filter-words"}, paramLabel = "N",
            description = "Hide responses with this many words")
    String filterWords;

    @Option(names = {"-fl", "--filter-lines"}, paramLabel = "N",
            description = "Hide responses with this many lines")
    String filterLines;

    @Spec
    CommandSpec spec;

    @Override
    public Integer call() {
        FuzzConfig config;
        try {
            ResultFilter filter = new ResultFilter(
                    parseOption("-mc", matchCodes),
                    parseOption("-fc", filterCodes),
                    parseOption("-fs", filterSizes),
                    parseOption("-fw", filterWords),
                    parseOption("-fl", filterLines));
            config = new FuzzConfig(url, wordlist, FuzzConfig.DEFAULT_TIMEOUT, threads, filter);
            config.validate();
        } catch (IllegalArgumentException e) {
            throw new CommandLine.ParameterException(spec.commandLine(), e.getMessage());
        }

        PrintWriter out = spec.commandLine().getOut();
        PrintWriter err = spec.commandLine().getErr();
        out.println("== Web Fuzzer ==");
        out.println("Target   : " + config.url());
        out.println("Wordlist : " + config.wordlist().toAbsolutePath());
        out.println("Threads  : " + config.threads());
        out.println("Match    : status " + config.filter().matchCodes());
        String filters = config.filter().describeFilters();
        if (!filters.isEmpty()) {
            out.println("Filter   : " + filters);
        }
        out.println();

        // Only draw the progress line in a real terminal (System.console() is null when output is redirected).
        boolean interactive = System.console() != null;
        ConsoleReporter reporter = new ConsoleReporter(out, err, interactive);
        FuzzSummary summary = new FuzzEngine(config, new HttpExecutor(config.timeout()), reporter).run();

        // Non-zero exit if nothing got through (e.g. the target is down).
        return summary.requests() > 0 && summary.errors() == summary.requests() ? 1 : 0;
    }

    private static NumberSet parseOption(String name, String value) {
        try {
            return NumberSet.parse(value);
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("Invalid value for " + name + ": " + e.getMessage());
        }
    }

    public static void main(String[] args) {
        int exitCode = new CommandLine(new Main()).execute(args);
        System.exit(exitCode);
    }
}
