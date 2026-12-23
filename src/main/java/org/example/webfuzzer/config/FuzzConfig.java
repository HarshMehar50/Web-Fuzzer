package org.example.webfuzzer.config;

import org.example.webfuzzer.filter.ResultFilter;

import java.net.URI;
import java.net.URISyntaxException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Objects;

/*
  All settings for one fuzzing run. Later stages add headers, method and so on.
 */
public record FuzzConfig(String url, Path wordlist, Duration timeout, int threads, ResultFilter filter) {

    // The placeholder that gets replaced by each word from the wordlist.
    public static final String KEYWORD = "FUZZ";

    public static final Duration DEFAULT_TIMEOUT = Duration.ofSeconds(10);
    public static final int DEFAULT_THREADS = 40;
    public static final int MAX_THREADS = 1000;

    public FuzzConfig {
        Objects.requireNonNull(url, "url");
        Objects.requireNonNull(wordlist, "wordlist");
        Objects.requireNonNull(timeout, "timeout");
        Objects.requireNonNull(filter, "filter");
    }

    public FuzzConfig(String url, Path wordlist, Duration timeout, int threads) {
        this(url, wordlist, timeout, threads, ResultFilter.defaults());
    }

    public FuzzConfig(String url, Path wordlist) {
        this(url, wordlist, DEFAULT_TIMEOUT, DEFAULT_THREADS);
    }

    /*
      Checks the settings and throws {@link IllegalArgumentException} with a readable message if something is wrong.
     */
    public void validate() {
        if (!url.contains(KEYWORD)) {
            throw new IllegalArgumentException(
                    "URL must contain the " + KEYWORD + " keyword, e.g. http://localhost:8080/" + KEYWORD);
        }

        // Swap in a harmless value so the URL can be parsed even with FUZZ in it.
        URI uri;
        try {
            uri = new URI(url.replace(KEYWORD, "test"));
        } catch (URISyntaxException e) {
            throw new IllegalArgumentException("Invalid URL: " + e.getMessage());
        }
        String scheme = uri.getScheme();
        if (scheme == null || !(scheme.equalsIgnoreCase("http") || scheme.equalsIgnoreCase("https"))) {
            throw new IllegalArgumentException("URL must start with http:// or https://");
        }
        if (uri.getHost() == null) {
            throw new IllegalArgumentException("URL has no host: " + url);
        }

        if (!Files.isRegularFile(wordlist)) {
            throw new IllegalArgumentException("Wordlist not found: " + wordlist);
        }
        if (!Files.isReadable(wordlist)) {
            throw new IllegalArgumentException("Wordlist is not readable: " + wordlist);
        }

        if (threads < 1 || threads > MAX_THREADS) {
            throw new IllegalArgumentException("Threads must be between 1 and " + MAX_THREADS + ", got " + threads);
        }

        if (filter.matchCodes().isEmpty()) {
            throw new IllegalArgumentException("Match codes (-mc) cannot be empty; use 'all' to show everything");
        }
    }
}
