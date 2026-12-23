package org.example.webfuzzer.http;

import org.example.webfuzzer.config.FuzzConfig;
import org.example.webfuzzer.model.FuzzResult;
import org.example.webfuzzer.request.FuzzRequest;
import org.example.webfuzzer.request.Header;

import java.io.IOException;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;

/*
  Sends one request and turns the response into a {@link FuzzResult}.
  By default redirects are not followed: a 301/302 is itself an interesting result.
 */
public class HttpExecutor {

    static final String USER_AGENT = "WebFuzzer/0.1";

    private static final String ALLOW_RESTRICTED = "jdk.httpclient.allowRestrictedHeaders";

    static {
        // HttpClient refuses a custom Host header unless this is set before it first loads.
        // Allowing it lets users fuzz virtual hosts: -H "Host: FUZZ.example.com".
        if (System.getProperty(ALLOW_RESTRICTED) == null) {
            System.setProperty(ALLOW_RESTRICTED, "host");
        }
    }

    private final HttpClient client;
    private final Duration timeout;

    public HttpExecutor(Duration timeout) {
        this(timeout, false);
    }

    public HttpExecutor(Duration timeout, boolean followRedirects) {
        this.timeout = timeout;
        this.client = HttpClient.newBuilder()
                .connectTimeout(timeout)
                // Plain HTTP/1.1: no h2c upgrade attempt, which some servers handle badly.
                .version(HttpClient.Version.HTTP_1_1)
                .followRedirects(followRedirects ? HttpClient.Redirect.NORMAL : HttpClient.Redirect.NEVER)
                .build();
    }

    public static HttpExecutor forConfig(FuzzConfig config) {
        return new HttpExecutor(config.timeout(), config.request().followRedirects());
    }

    public FuzzResult send(String word, FuzzRequest req) throws IOException, InterruptedException {
        HttpRequest.BodyPublisher body = req.body() == null
                ? HttpRequest.BodyPublishers.noBody()
                : HttpRequest.BodyPublishers.ofString(req.body());

        HttpRequest.Builder builder = HttpRequest.newBuilder(req.uri())
                .method(req.method(), body)
                .timeout(timeout);

        boolean customUserAgent = false;
        for (Header h : req.headers()) {
            builder.header(h.name(), h.value());
            customUserAgent |= h.hasName("User-Agent");
        }
        if (!customUserAgent) {
            builder.header("User-Agent", USER_AGENT);
        }

        long start = System.nanoTime();
        HttpResponse<byte[]> response = client.send(builder.build(), HttpResponse.BodyHandlers.ofByteArray());
        Duration elapsed = Duration.ofNanos(System.nanoTime() - start);

        return FuzzResult.of(word, req.uri(), response.statusCode(), response.body(), elapsed);
    }
}
