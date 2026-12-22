package org.example.webfuzzer;

import org.example.webfuzzer.config.FuzzConfig;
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

    @Spec
    CommandSpec spec;

    @Override
    public Integer call() {
        FuzzConfig config = new FuzzConfig(url, wordlist);
        try {
            config.validate();
        } catch (IllegalArgumentException e) {
            throw new CommandLine.ParameterException(spec.commandLine(), e.getMessage());
        }

        PrintWriter out = spec.commandLine().getOut();
        out.println("== Web Fuzzer ==");
        out.println("Target   : " + config.url());
        out.println("Wordlist : " + config.wordlist().toAbsolutePath());
        out.println();
        out.println("Configuration OK. Sending requests comes in Stage 2.");
        out.flush();
        return 0;
    }

    public static void main(String[] args) {
        int exitCode = new CommandLine(new Main()).execute(args);
        System.exit(exitCode);
    }
}
