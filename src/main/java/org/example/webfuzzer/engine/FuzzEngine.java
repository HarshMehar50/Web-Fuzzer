package org.example.webfuzzer.engine;

import org.example.webfuzzer.config.FuzzConfig;
import org.example.webfuzzer.http.HttpExecutor;
import org.example.webfuzzer.output.ResultListener;
import org.example.webfuzzer.request.RequestBuilder;
import org.example.webfuzzer.wordlist.WordlistReader;

import java.io.IOException;
import java.net.URI;
import java.time.Duration;
import java.util.Iterator;
import java.util.stream.Stream;

/*
  Runs the fuzzing loop: for every word, build the URL, send the request, report the result.
  Stage 2 sends requests one at a time; Stage 3 adds a thread pool.
 */
public class FuzzEngine {

    private final FuzzConfig config;
    private final HttpExecutor http;
    private final ResultListener listener;

    public FuzzEngine(FuzzConfig config, HttpExecutor http, ResultListener listener) {
        this.config = config;
        this.http = http;
        this.listener = listener;
    }

    public FuzzSummary run() {
        RequestBuilder builder = new RequestBuilder(config.url());
        int requests = 0;
        int errors = 0;
        long start = System.nanoTime();

        try (Stream<String> words = WordlistReader.words(config.wordlist())) {
            Iterator<String> it = words.iterator();
            while (it.hasNext()) {
                String word = it.next();
                requests++;
                URI uri = null;
                try {
                    uri = builder.build(word);
                    listener.onResult(http.send(word, uri));
                } catch (IllegalArgumentException | IOException e) {
                    errors++;
                    listener.onError(word, uri != null ? uri.toString() : word, e);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    break;
                }
            }
        }

        return new FuzzSummary(requests, errors, Duration.ofNanos(System.nanoTime() - start));
    }
}
