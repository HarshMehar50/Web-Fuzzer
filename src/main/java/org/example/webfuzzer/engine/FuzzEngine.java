package org.example.webfuzzer.engine;

import org.example.webfuzzer.config.FuzzConfig;
import org.example.webfuzzer.http.HttpExecutor;
import org.example.webfuzzer.model.FuzzResult;
import org.example.webfuzzer.output.ResultListener;
import org.example.webfuzzer.request.FuzzRequest;
import org.example.webfuzzer.request.RequestBuilder;
import org.example.webfuzzer.wordlist.WordlistReader;

import java.io.IOException;
import java.net.URI;
import java.time.Duration;
import java.util.Iterator;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Semaphore;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Stream;

/*
  Runs the fuzzing loop: for every word, build the request, send it, report the result.

  Each request runs on its own virtual thread. A semaphore with config.threads() permits caps how many
  are in flight at once. The main thread waits for a free permit before reading the next word, so even a
  huge wordlist is streamed instead of being queued in memory.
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
        RequestBuilder builder = new RequestBuilder(config.url(), config.request());
        AtomicInteger requests = new AtomicInteger();
        AtomicInteger matched = new AtomicInteger();
        AtomicInteger errors = new AtomicInteger();
        Semaphore slots = new Semaphore(config.threads());

        listener.onStart(WordlistReader.count(config.wordlist()));
        long start = System.nanoTime();

        // Resources close in reverse order: the pool first (waits for running requests), then the file.
        try (Stream<String> words = WordlistReader.words(config.wordlist());
             ExecutorService pool = Executors.newVirtualThreadPerTaskExecutor()) {
            Iterator<String> it = words.iterator();
            while (it.hasNext()) {
                String word = it.next();
                slots.acquire();
                requests.incrementAndGet();
                pool.execute(() -> {
                    try {
                        fuzzOne(builder, word, matched, errors);
                    } finally {
                        slots.release();
                    }
                });
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }

        FuzzSummary summary = new FuzzSummary(requests.get(), matched.get(), errors.get(),
                Duration.ofNanos(System.nanoTime() - start));
        listener.onFinish(summary);
        return summary;
    }

    private void fuzzOne(RequestBuilder builder, String word, AtomicInteger matched, AtomicInteger errors) {
        URI uri = null;
        try {
            FuzzRequest request = builder.build(word);
            uri = request.uri();
            FuzzResult result = http.send(word, request);
            if (config.filter().matches(result)) {
                matched.incrementAndGet();
                listener.onResult(result);
            } else {
                listener.onFiltered(result);
            }
        } catch (IOException | RuntimeException e) {
            errors.incrementAndGet();
            listener.onError(word, uri != null ? uri.toString() : word, e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
