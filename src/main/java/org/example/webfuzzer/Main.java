package org.example.webfuzzer;

import org.example.webfuzzer.config.FuzzConfig;
import org.example.webfuzzer.engine.FuzzEngine;
import org.example.webfuzzer.engine.FuzzSummary;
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

    @Spec
    CommandSpec spec;

    @Override
    public Integer call() {
        FuzzConfig config = new FuzzConfig(url, wordlist, FuzzConfig.DEFAULT_TIMEOUT, threads);
        try {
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
        out.println();

        // Only draw the progress line in a real terminal (System.console() is null when output is redirected).
        boolean interactive = System.console() != null;
        ConsoleReporter reporter = new ConsoleReporter(out, err, interactive);
        FuzzSummary summary = new FuzzEngine(config, new HttpExecutor(config.timeout()), reporter).run();

        // Non-zero exit if nothing got through (e.g. the target is down).
        return summary.requests() > 0 && summary.errors() == summary.requests() ? 1 : 0;
    }

    public static void main(String[] args) {
        int exitCode = new CommandLine(new Main()).execute(args);
        System.exit(exitCode);
    }
}
