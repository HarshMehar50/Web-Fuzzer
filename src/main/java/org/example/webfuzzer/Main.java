package org.example.webfuzzer;

import org.example.webfuzzer.config.FuzzConfig;
import org.example.webfuzzer.engine.FuzzEngine;
import org.example.webfuzzer.engine.FuzzSummary;
import org.example.webfuzzer.filter.NumberSet;
import org.example.webfuzzer.filter.ResultFilter;
import org.example.webfuzzer.http.HttpExecutor;
import org.example.webfuzzer.output.ConsoleReporter;
import org.example.webfuzzer.request.Header;
import org.example.webfuzzer.request.RequestOptions;
import picocli.CommandLine;
import picocli.CommandLine.Command;
import picocli.CommandLine.Option;
import picocli.CommandLine.Spec;
import picocli.CommandLine.Model.CommandSpec;

import java.io.PrintWriter;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.Callable;

@Command(
        name = "fuzzer",
        mixinStandardHelpOptions = true,
        version = "fuzzer 0.1.0",
        description = "A simple web fuzzer. Replaces FUZZ in the URL, headers, cookies or body with each word "
                + "from the wordlist.%n"
                + "Only use it against systems you own or have permission to test.",
        sortOptions = false
)
public class Main implements Callable<Integer> {

    // ---- target and wordlist ----

    @Option(names = {"-u", "--url"}, required = true, paramLabel = "URL",
            description = "Target URL, e.g. http://localhost:8080/FUZZ")
    String url;

    @Option(names = {"-w", "--wordlist"}, required = true, paramLabel = "FILE",
            description = "Path to the wordlist file (one word per line)")
    Path wordlist;

    // ---- request ----

    @Option(names = {"-X", "--method"}, paramLabel = "METHOD",
            description = "HTTP method (default: GET, or POST when -d is given)")
    String method;

    @Option(names = {"-H", "--header"}, paramLabel = "'Name: value'",
            description = "Extra header, repeatable, e.g. -H 'Authorization: Bearer x' -H 'Host: FUZZ.site.test'")
    List<String> headers;

    @Option(names = {"-b", "--cookie"}, paramLabel = "COOKIES",
            description = "Cookies to send, e.g. 'session=abc; role=FUZZ'")
    String cookie;

    @Option(names = {"-d", "--data"}, paramLabel = "BODY",
            description = "Request body, e.g. 'user=admin&pass=FUZZ'")
    String body;

    @Option(names = {"-r", "--follow-redirects"},
            description = "Follow redirects and report the final response")
    boolean followRedirects;

    @Option(names = {"--timeout"}, paramLabel = "SECONDS", defaultValue = "" + FuzzConfig.DEFAULT_TIMEOUT_SECONDS,
            description = "Request timeout in seconds (default: ${DEFAULT-VALUE})")
    int timeoutSeconds;

    @Option(names = {"-t", "--threads"}, paramLabel = "N", defaultValue = "" + FuzzConfig.DEFAULT_THREADS,
            description = "Number of concurrent requests (default: ${DEFAULT-VALUE})")
    int threads;

    // ---- matching and filtering ----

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

    // ---- output ----

    @Option(names = {"--no-color"}, description = "Disable coloured output")
    boolean noColor;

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
            RequestOptions request = RequestOptions.create(method, headers, cookie, body, followRedirects);
            config = new FuzzConfig(url, wordlist, Duration.ofSeconds(timeoutSeconds), threads, filter, request);
            config.validate();
        } catch (IllegalArgumentException e) {
            throw new CommandLine.ParameterException(spec.commandLine(), e.getMessage());
        }

        PrintWriter out = spec.commandLine().getOut();
        PrintWriter err = spec.commandLine().getErr();
        printBanner(out, config);

        // Only draw progress and colours in a real terminal (System.console() is null when output is redirected).
        boolean interactive = System.console() != null;
        ConsoleReporter reporter = new ConsoleReporter(out, err, interactive, interactive && !noColor);
        FuzzSummary summary = new FuzzEngine(config, HttpExecutor.forConfig(config), reporter).run();

        // Non-zero exit if nothing got through (e.g. the target is down).
        return summary.requests() > 0 && summary.errors() == summary.requests() ? 1 : 0;
    }

    private static void printBanner(PrintWriter out, FuzzConfig config) {
        RequestOptions req = config.request();
        out.println("== Web Fuzzer ==");
        out.println("Target   : " + req.method() + " " + config.url());
        for (Header h : req.headers()) {
            out.println("Header   : " + h);
        }
        if (req.body() != null) {
            out.println("Body     : " + req.body());
        }
        out.println("Wordlist : " + config.wordlist().toAbsolutePath());
        out.println("Threads  : " + config.threads() + "   Timeout: " + config.timeout().toSeconds() + " s"
                + "   Redirects: " + (req.followRedirects() ? "follow" : "don't follow"));
        out.println("Match    : status " + config.filter().matchCodes());
        String filters = config.filter().describeFilters();
        if (!filters.isEmpty()) {
            out.println("Filter   : " + filters);
        }
        out.println();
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
