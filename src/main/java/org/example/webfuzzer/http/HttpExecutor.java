package org.example.webfuzzer.http;

import org.example.webfuzzer.model.FuzzResult;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;

/*
  Sends one request and turns the response into a {@link FuzzResult}.
  Redirects are not followed: a 301/302 is itself an interesting result.
 */
public class HttpExecutor {

    static final String USER_AGENT = "WebFuzzer/0.1";

    private final HttpClient client;
    private final Duration timeout;

    public HttpExecutor(Duration timeout) {
        this.timeout = timeout;
        this.client = HttpClient.newBuilder()
                .connectTimeout(timeout)
                // Plain HTTP/1.1: no h2c upgrade attempt, which some servers handle badly.
                .version(HttpClient.Version.HTTP_1_1)
                .followRedirects(HttpClient.Redirect.NEVER)
                .build();
    }

    public FuzzResult send(String word, URI uri) throws IOException, InterruptedException {
        HttpRequest request = HttpRequest.newBuilder(uri)
                .GET()
                .timeout(timeout)
                .header("User-Agent", USER_AGENT)
                .build();

        long start = System.nanoTime();
        HttpResponse<byte[]> response = client.send(request, HttpResponse.BodyHandlers.ofByteArray());
        Duration elapsed = Duration.ofNanos(System.nanoTime() - start);

        return FuzzResult.of(word, uri, response.statusCode(), response.body(), elapsed);
    }
}
