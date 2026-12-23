package org.example.webfuzzer.request;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;

/*
  How each request is sent: method, headers, body and redirect handling. Any of them may contain FUZZ.
  body is null when no body is sent.
 */
public record RequestOptions(String method, List<Header> headers, String body, boolean followRedirects) {

    // Headers Java's HttpClient always sets itself and refuses to take from us.
    // ("Host" is also restricted by default, but HttpExecutor unlocks it so virtual hosts can be fuzzed.)
    static final Set<String> FORBIDDEN_HEADERS = Set.of("connection", "content-length", "expect", "upgrade");

    static final String FORM_CONTENT_TYPE = "application/x-www-form-urlencoded";

    public RequestOptions {
        Objects.requireNonNull(method, "method");
        method = method.toUpperCase(Locale.ROOT);
        headers = List.copyOf(headers);
    }

    // A plain GET with no extra headers, no body, redirects not followed.
    public static RequestOptions defaults() {
        return new RequestOptions("GET", List.of(), null, false);
    }

    /*
      Builds options from command-line values, with curl-like defaults:
      - a cookie string becomes a "Cookie" header
      - with a body and no method given, the method is POST
      - with a body and no Content-Type header, Content-Type is application/x-www-form-urlencoded
      Any argument except followRedirects may be null.
     */
    public static RequestOptions create(String method, List<String> rawHeaders, String cookie, String body,
                                        boolean followRedirects) {
        List<Header> headers = new ArrayList<>();
        if (rawHeaders != null) {
            for (String raw : rawHeaders) {
                headers.add(Header.parse(raw));
            }
        }
        if (cookie != null && !cookie.isBlank()) {
            headers.add(new Header("Cookie", cookie.strip()));
        }
        if (body != null && headers.stream().noneMatch(h -> h.hasName("Content-Type"))) {
            headers.add(new Header("Content-Type", FORM_CONTENT_TYPE));
        }
        String m = method != null ? method : (body != null ? "POST" : "GET");
        return new RequestOptions(m, headers, body, followRedirects);
    }

    public boolean containsKeyword(String keyword) {
        return (body != null && body.contains(keyword)) || headers.stream().anyMatch(h -> h.contains(keyword));
    }

    // Throws IllegalArgumentException with a readable message if something is wrong.
    public void validate() {
        if (!method.matches("[A-Z]+")) {
            throw new IllegalArgumentException("Invalid HTTP method: '" + method + "'");
        }
        for (Header h : headers) {
            if (FORBIDDEN_HEADERS.contains(h.name().toLowerCase(Locale.ROOT))) {
                throw new IllegalArgumentException(
                        "Header '" + h.name() + "' is set automatically and cannot be overridden");
            }
        }
    }
}
